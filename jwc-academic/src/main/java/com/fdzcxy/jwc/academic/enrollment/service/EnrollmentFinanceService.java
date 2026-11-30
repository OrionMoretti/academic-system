package com.fdzcxy.jwc.academic.enrollment.service;

import com.fdzcxy.jwc.academic.enrollment.dto.EnrollmentDtos;
import com.fdzcxy.jwc.academic.enrollment.support.EnrollmentSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 模块 4 重修/刷分/补修/英语替换、学分收费与教材订购。
 *
 * <p>收费公式：学分单价 = 学年学费 × 标准学制 ÷ 毕业最低学分；
 * 公共基础课取 max(公式单价, 282)（P0-01 A）；首次重修 50%、再次全额；
 * 刷分默认 1.0 倍；全部由 sys_rule_config 控制。</p>
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EnrollmentFinanceService {

    private final JdbcTemplate jdbc;
    private final EnrollmentSupport support;

    // ==================== 重修/刷分 ====================

    public PageResult<Map<String, Object>> retakeApplies(String status, Long termId, long pageNum, long pageSize) {
        Long studentId = support.studentId();
        StringBuilder where = new StringBuilder(" WHERE a.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (!support.isAdmin()) {
            where.append(" AND a.student_id=? ");
            args.add(studentId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND a.status=? ");
            args.add(status);
        }
        if (termId != null) {
            where.append(" AND a.term_id=? ");
            args.add(termId);
        }
        String count = "SELECT COUNT(*) FROM enroll_retake_apply a " + where;
        String data = """
                SELECT a.id, a.apply_no AS applyNo, a.student_id AS studentId, s.student_no AS studentNo,
                       s.student_name AS studentName, a.course_id AS courseId, co.course_name AS courseName,
                       co.credit, a.term_id AS termId, a.retake_type AS retakeType, a.attempt_no AS attemptNo,
                       a.original_grade_id AS originalGradeId, a.reason, a.fee_amount AS feeAmount,
                       a.fee_status AS feeStatus, a.status, a.linked_selection_id AS linkedSelectionId,
                       a.apply_time AS applyTime, a.audit_time AS auditTime
                FROM enroll_retake_apply a
                JOIN base_student s ON s.id=a.student_id
                JOIN base_course co ON co.id=a.course_id
                """ + where + " ORDER BY a.id DESC";
        return support.page(count, data, args, pageNum, pageSize);
    }

    public Map<String, Object> retakeDetail(Long id) {
        Long studentId = support.isAdmin() ? null : support.studentId();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id, a.apply_no AS applyNo, a.student_id AS studentId, a.course_id AS courseId,
                       a.term_id AS termId, a.retake_type AS retakeType, a.attempt_no AS attemptNo,
                       a.original_grade_id AS originalGradeId, a.reason, a.fee_amount AS feeAmount,
                       a.fee_status AS feeStatus, a.status, a.linked_selection_id AS linkedSelectionId,
                       a.audit_by AS auditBy, a.audit_time AS auditTime, a.remark,
                       co.course_name AS courseName, co.credit
                FROM enroll_retake_apply a JOIN base_course co ON co.id=a.course_id
                WHERE a.id=? AND a.deleted=0
                """, id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.RETAKE_APPLY_NOT_FOUND);
        }
        Map<String, Object> row = rows.get(0);
        if (!support.isAdmin() && !Objects.equals(support.longVal(row, "studentId"), studentId)) {
            throw new BizException(ErrorCode.RETAKE_APPLY_NOT_FOUND);
        }
        return row;
    }

    @Transactional
    public Map<String, Object> applyRetake(EnrollmentDtos.RetakeApplyDTO dto) {
        Long studentId = support.studentId();
        String retakeType = dto.getRetakeType() == null ? "RETAKE" : dto.getRetakeType();
        Map<String, Object> grade = null;
        List<Map<String, Object>> grades = jdbc.queryForList("""
                SELECT g.id, g.course_id AS courseId, g.is_pass AS isPass, g.total_score AS totalScore,
                       g.attempt_no AS attemptNo, g.archive_score AS archiveScore
                FROM grade_record g
                WHERE g.student_id=? AND g.course_id=? AND g.is_effective=1 AND g.deleted=0
                ORDER BY g.attempt_no DESC LIMIT 1
                """, studentId, dto.getCourseId());
        if (!grades.isEmpty()) {
            grade = grades.get(0);
        }
        if ("RETAKE".equals(retakeType) || "SUPPLEMENT".equals(retakeType)) {
            if (grade == null || Integer.valueOf(1).equals(support.intVal(grade, "isPass", 0))) {
                throw new BizException(ErrorCode.RETAKE_ELIGIBLE, "只有未通过课程可申请重修");
            }
        }
        if ("SCORE_RETAKE".equals(retakeType)) {
            if (grade == null || !Integer.valueOf(1).equals(support.intVal(grade, "isPass", 0))) {
                throw new BizException(ErrorCode.RETAKE_ELIGIBLE, "刷分仅适用于已及格课程");
            }
        }
        Long pending = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enroll_retake_apply WHERE student_id=? AND course_id=? AND term_id=?
                  AND status IN ('PENDING','APPROVED') AND deleted=0
                """, Long.class, studentId, dto.getCourseId(), support.currentTermId());
        if (pending != null && pending > 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "本学期该课程已有重修申请");
        }
        Long attempts = jdbc.queryForObject("""
                SELECT COUNT(*) FROM grade_record WHERE student_id=? AND course_id=? AND deleted=0
                """, Long.class, studentId, dto.getCourseId());
        int attemptNo = (attempts == null ? 0 : attempts.intValue()) + 1;
        BigDecimal fee = calcRetakeFee(dto.getCourseId(), retakeType, attemptNo);
        String applyNo = "R" + System.currentTimeMillis() + (100 + (int) (Math.random() * 900));
        jdbc.update("""
                INSERT INTO enroll_retake_apply(apply_no, student_id, course_id, term_id, retake_type,
                    original_grade_id, attempt_no, reason, fee_amount, fee_status, status, apply_time,
                    create_by, update_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'UNPAID', 'PENDING', NOW(), ?, ?)
                """, applyNo, studentId, dto.getCourseId(), support.currentTermId(), retakeType,
                dto.getOriginalGradeId(), attemptNo, dto.getReason(), fee,
                support.loginUser().getUserId(), support.loginUser().getUserId());
        Long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return retakeDetail(id);
    }

    @Transactional
    public Map<String, Object> cancelRetake(Long id) {
        Map<String, Object> apply = retakeDetail(id);
        if (!"PENDING".equals(apply.get("status"))) {
            throw new BizException(ErrorCode.BIZ_RULE, "仅待审核申请可取消");
        }
        jdbc.update("UPDATE enroll_retake_apply SET status='CANCELED', update_by=? WHERE id=?",
                support.loginUser().getUserId(), id);
        return retakeDetail(id);
    }

    @Transactional
    public Map<String, Object> auditRetake(Long id, EnrollmentDtos.RetakeAuditDTO dto) {
        Map<String, Object> apply = retakeDetail(id);
        if (!"PENDING".equals(apply.get("status"))) {
            throw new BizException(ErrorCode.BIZ_RULE, "申请已处理");
        }
        if (!Boolean.TRUE.equals(dto.getApproved())) {
            jdbc.update("""
                    UPDATE enroll_retake_apply SET status='REJECTED', audit_by=?, audit_time=NOW(),
                        remark=?, update_by=? WHERE id=?
                    """, support.loginUser().getUserId(), dto.getRejectReason(),
                    support.loginUser().getUserId(), id);
            return retakeDetail(id);
        }
        Long studentId = support.longVal(apply, "studentId");
        Long courseId = support.longVal(apply, "courseId");
        Long termId = support.longVal(apply, "termId");
        // 找到本学期同课程教学班；没有则无法落选课
        List<Map<String, Object>> classes = jdbc.queryForList("""
                SELECT c.id AS classId FROM teach_class c
                WHERE c.course_id=? AND c.term_id=? AND c.status='OPEN' AND c.deleted=0
                  AND c.selected_count < c.capacity ORDER BY c.id LIMIT 1
                """, courseId, termId);
        if (classes.isEmpty()) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND, "本学期该课程暂无可插入的教学班");
        }
        Long classId = support.longVal(classes.get(0), "classId");
        jdbc.update("UPDATE teach_class SET selected_count=selected_count+1, version=version+1 WHERE id=?", classId);
        jdbc.update("""
                INSERT INTO enroll_selection(student_id, term_id, round_id, class_id, course_id, apply_type,
                    status, credits, selected_time, fee_status, source_apply_id, version, create_by, update_by)
                VALUES (?, ?, NULL, ?, ?, ?, 'SELECTED', (SELECT credit FROM base_course WHERE id=?),
                    NOW(), 'UNPAID', ?, 0, ?, ?)
                """, studentId, termId, classId, courseId,
                "SCORE_RETAKE".equals(apply.get("retakeType")) ? "SCORE_RETAKE" : "RETAKE",
                courseId, id, support.loginUser().getUserId(), support.loginUser().getUserId());
        Long selectionId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        BigDecimal fee = dto.getFeeAmount() == null ? support.decimal(apply.get("feeAmount")) : dto.getFeeAmount();
        BigDecimal credits = support.decimal(apply.get("credit"));
        int attemptNo = support.intVal(apply, "attemptNo", 1);
        BigDecimal multiplier = "SCORE_RETAKE".equals(apply.get("retakeType")) || attemptNo > 2
                ? BigDecimal.ONE : new BigDecimal("0.50");
        BigDecimal unitPrice = credits.signum() == 0 ? BigDecimal.ZERO
                : fee.divide(credits.multiply(multiplier), 2, RoundingMode.HALF_UP);
        Long billId = createBill(studentId, termId, "RETAKE", List.of(Map.of(
                "feeType", "RETAKE", "courseId", courseId, "classId", classId,
                "credits", credits, "unitPrice", unitPrice,
                "multiplier", multiplier, "amount", fee, "retakeAttemptNo", attemptNo)));
        jdbc.update("""
                UPDATE enroll_retake_apply SET status='APPROVED', fee_amount=?, fee_status='UNPAID',
                    linked_selection_id=?, audit_by=?, audit_time=NOW(), update_by=? WHERE id=?
                """, fee, selectionId, support.loginUser().getUserId(), support.loginUser().getUserId(), id);
        Map<String, Object> result = retakeDetail(id);
        result.put("feeBillId", billId);
        return result;
    }

    public List<Map<String, Object>> eligibleCourses() {
        Long studentId = support.studentId();
        return jdbc.queryForList("""
                SELECT g.course_id AS courseId, co.course_code AS courseCode, co.course_name AS courseName,
                       co.credit, co.is_public_basic AS isPublicBasic, g.is_pass AS isPass,
                       g.total_score AS totalScore, g.archive_score AS archiveScore, g.attempt_no AS attemptNo,
                       CASE WHEN g.is_pass=1 THEN 'SCORE_RETAKE' ELSE 'RETAKE' END AS suggestedType
                FROM grade_record g JOIN base_course co ON co.id=g.course_id
                WHERE g.student_id=? AND g.is_effective=1 AND g.deleted=0
                ORDER BY g.is_pass, co.course_name
                """, studentId);
    }

    public Map<String, Object> feePreview(Long courseId, String retakeType) {
        Long studentId = support.studentId();
        Long gradeCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM grade_record WHERE student_id=? AND course_id=? AND deleted=0
                """, Long.class, studentId, courseId);
        int attemptNo = (gradeCount == null ? 0 : gradeCount.intValue()) + 1;
        String type = retakeType == null ? "RETAKE" : retakeType;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("courseId", courseId);
        result.put("retakeType", type);
        result.put("attemptNo", attemptNo);
        result.put("feeAmount", calcRetakeFee(courseId, type, attemptNo));
        result.put("formula", "学分 × 学分单价 × 倍数；公共基础课单价不低于 282 元/学分");
        return result;
    }

    /**
     * 学分单价：学年学费 × 标准学制 ÷ 毕业最低学分。
     * 公共基础课取 max(公式单价, 282)；重修首次 50%、再次 100%、刷分 100%。
     */
    public BigDecimal calcRetakeFee(Long courseId, String retakeType, int attemptNo) {
        Map<String, Object> student = support.student();
        Map<String, Object> course = jdbc.queryForMap("""
                SELECT credit, is_public_basic AS isPublicBasic FROM base_course WHERE id=? AND deleted=0
                """, courseId);
        BigDecimal annualTuition = support.decimal(student.get("annualTuition"));
        BigDecimal years = support.decimal(student.get("standardDuration"));
        BigDecimal graduationCredits = support.decimal(student.get("graduationCredits"));
        if (graduationCredits.compareTo(BigDecimal.ZERO) <= 0) {
            graduationCredits = new BigDecimal("165");
        }
        BigDecimal unitPrice = annualTuition.multiply(years)
                .divide(graduationCredits, 2, RoundingMode.HALF_UP);
        if (Integer.valueOf(1).equals(support.intVal(course, "isPublicBasic", 0))) {
            BigDecimal floor = support.decimal(jdbc.queryForObject("""
                    SELECT config_value FROM sys_rule_config WHERE config_key='fee.unit_price.min.public_basic'
                      AND status=1 AND deleted=0 LIMIT 1
                    """, Object.class));
            unitPrice = unitPrice.max(floor);
        }
        BigDecimal multiplier;
        if ("SCORE_RETAKE".equals(retakeType) || "SUPPLEMENT".equals(retakeType)
                || "ENGLISH_REPLACE".equals(retakeType)) {
            multiplier = support.decimal(jdbc.queryForObject("""
                    SELECT config_value FROM sys_rule_config WHERE config_key='fee.retake.score_retake_multiplier'
                      AND status=1 AND deleted=0 LIMIT 1
                    """, Object.class));
        } else if (attemptNo <= 2) {
            multiplier = support.decimal(jdbc.queryForObject("""
                    SELECT config_value FROM sys_rule_config WHERE config_key='fee.retake.first_multiplier'
                      AND status=1 AND deleted=0 LIMIT 1
                    """, Object.class));
        } else {
            multiplier = support.decimal(jdbc.queryForObject("""
                    SELECT config_value FROM sys_rule_config WHERE config_key='fee.retake.repeat_multiplier'
                      AND status=1 AND deleted=0 LIMIT 1
                    """, Object.class));
        }
        if (multiplier.compareTo(BigDecimal.ZERO) <= 0) {
            multiplier = "SCORE_RETAKE".equals(retakeType) ? BigDecimal.ONE : new BigDecimal("0.50");
        }
        return support.decimal(course.get("credit")).multiply(unitPrice).multiply(multiplier)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // ==================== 收费 ====================

    public PageResult<Map<String, Object>> feeBills(Long termId, String status, long pageNum, long pageSize) {
        boolean admin = support.isAdmin();
        Long studentId = admin ? null : support.studentId();
        StringBuilder where = new StringBuilder(" WHERE b.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (!admin) {
            where.append(" AND b.student_id=? ");
            args.add(studentId);
        }
        if (termId != null) {
            where.append(" AND b.term_id=? ");
            args.add(termId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND b.status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(*) FROM fee_bill b " + where;
        String data = """
                SELECT b.id, b.bill_no AS billNo, b.student_id AS studentId, b.term_id AS termId,
                       b.bill_type AS billType, b.total_amount AS totalAmount, b.paid_amount AS paidAmount,
                       (b.total_amount - b.paid_amount) AS unpaidAmount,
                       b.discount_amount AS discountAmount, b.status, b.due_date AS dueDate,
                       b.paid_time AS paidTime, b.remark,
                       s.student_no AS studentNo, s.student_name AS studentName,
                       t.term_code AS termName
                FROM fee_bill b
                LEFT JOIN base_student s ON s.id=b.student_id
                LEFT JOIN base_term t ON t.id=b.term_id
                """ + where + " ORDER BY b.id DESC";
        return support.page(count, data, args, pageNum, pageSize);
    }

    public Map<String, Object> feeBillDetail(Long id) {
        Map<String, Object> bill = requireBill(id);
        bill.put("items", feeItems(id));
        return bill;
    }

    public List<Map<String, Object>> feeItems(Long billId) {
        requireBill(billId);
        return jdbc.queryForList("""
                SELECT fi.id, fi.fee_type AS feeType, fi.course_id AS courseId, co.course_name AS courseName,
                       fi.class_id AS classId, fi.credits, fi.unit_price AS unitPrice, fi.multiplier,
                       fi.amount, fi.retake_attempt_no AS retakeAttemptNo
                FROM fee_bill_item fi LEFT JOIN base_course co ON co.id=fi.course_id
                WHERE fi.bill_id=? AND fi.deleted=0 ORDER BY fi.id
                """, billId);
    }

    public Map<String, Object> feeSummary() {
        boolean admin = support.isAdmin();
        Long studentId = admin ? null : support.studentId();
        Map<String, Object> result = new LinkedHashMap<>();
        if (admin) {
            result.put("totalAmount", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(total_amount),0) FROM fee_bill WHERE deleted=0
                    """, Object.class));
            result.put("paidAmount", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(paid_amount),0) FROM fee_bill WHERE deleted=0
                    """, Object.class));
            result.put("unpaidCount", jdbc.queryForObject("""
                    SELECT COUNT(*) FROM fee_bill WHERE status <> 'PAID' AND deleted=0
                    """, Long.class));
            result.put("unpaidAmount", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(total_amount-paid_amount),0) FROM fee_bill
                    WHERE status <> 'PAID' AND deleted=0
                    """, Object.class));
        } else {
            result.put("totalAmount", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(total_amount),0) FROM fee_bill WHERE student_id=? AND deleted=0
                    """, Object.class, studentId));
            result.put("paidAmount", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(paid_amount),0) FROM fee_bill WHERE student_id=? AND deleted=0
                    """, Object.class, studentId));
            result.put("unpaidCount", jdbc.queryForObject("""
                    SELECT COUNT(*) FROM fee_bill WHERE student_id=? AND status <> 'PAID' AND deleted=0
                    """, Long.class, studentId));
            result.put("unpaidAmount", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(total_amount-paid_amount),0) FROM fee_bill
                    WHERE student_id=? AND status <> 'PAID' AND deleted=0
                    """, Object.class, studentId));
        }
        Long billCount = admin
                ? jdbc.queryForObject("SELECT COUNT(*) FROM fee_bill WHERE deleted=0", Long.class)
                : jdbc.queryForObject("SELECT COUNT(*) FROM fee_bill WHERE student_id=? AND deleted=0",
                Long.class, studentId);
        result.put("billCount", billCount);
        result.put("owes", support.decimal(result.get("unpaidAmount")).signum() > 0);
        return result;
    }

    @Transactional
    public Map<String, Object> paymentRecord(Long billId, EnrollmentDtos.PaymentRecordDTO dto) {
        Map<String, Object> bill = requireBill(billId);
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "缴费金额必须大于 0");
        }
        jdbc.update("""
                INSERT INTO fee_payment_record(bill_id, student_id, amount, payment_method, transaction_no,
                    paid_time, operator_id, status, create_by, update_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'SUCCESS', ?, ?)
                """, billId, bill.get("studentId"), amount,
                dto.getPaymentMethod() == null ? "BANK" : dto.getPaymentMethod(),
                dto.getTransactionNo(), support.dateTime(dto.getPaidTime()) == null ? LocalDateTime.now()
                        : support.dateTime(dto.getPaidTime()), support.loginUser().getUserId(),
                support.loginUser().getUserId(), support.loginUser().getUserId());
        BigDecimal paid = support.decimal(bill.get("paidAmount")).add(amount);
        BigDecimal total = support.decimal(bill.get("totalAmount"));
        String status = paid.compareTo(total) >= 0 ? "PAID" : "PARTIAL";
        jdbc.update("""
                UPDATE fee_bill SET paid_amount=?, status=?, paid_time=NOW(), update_by=? WHERE id=?
                """, paid, status, support.loginUser().getUserId(), billId);
        return feeBillDetail(billId);
    }

    // ==================== 教材 ====================

    public List<Map<String, Object>> textbookOrders() {
        boolean admin = support.isAdmin();
        Long studentId = admin ? null : support.studentId();
        StringBuilder sql = new StringBuilder("""
                SELECT o.id, o.order_no AS orderNo, o.student_id AS studentId, o.term_id AS termId,
                       o.total_amount AS totalAmount, o.status, o.order_time AS orderTime,
                       o.pickup_time AS pickupTime, s.student_no AS studentNo,
                       s.student_name AS studentName, t.term_code AS termName
                FROM enroll_textbook_order o
                LEFT JOIN base_student s ON s.id=o.student_id
                LEFT JOIN base_term t ON t.id=o.term_id
                WHERE o.deleted=0
                """);
        List<Object> args = new ArrayList<>();
        if (!admin) {
            sql.append(" AND o.student_id=? ");
            args.add(studentId);
        }
        sql.append(" ORDER BY o.id DESC");
        List<Map<String, Object>> orders = jdbc.queryForList(sql.toString(), args.toArray());
        for (Map<String, Object> order : orders) {
            order.put("items", jdbc.queryForList("""
                    SELECT oi.id, oi.class_id AS classId, oi.textbook_id AS textbookId,
                           tb.title AS bookName, tb.isbn, oi.quantity, oi.unit_price AS unitPrice,
                           oi.amount, oi.status
                    FROM enroll_textbook_order_item oi
                    LEFT JOIN base_textbook tb ON tb.id=oi.textbook_id
                    WHERE oi.order_id=? AND oi.deleted=0
                    """, order.get("id")));
        }
        return orders;
    }

    @Transactional
    public Map<String, Object> createTextbookOrder(EnrollmentDtos.TextbookOrderDTO dto) {
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new BizException(40001, "请选择要订购的教材");
        }
        Long studentId = support.studentId();
        Long termId = dto.getTermId() == null ? support.currentTermId() : dto.getTermId();
        String orderNo = "TB" + System.currentTimeMillis();
        BigDecimal total = BigDecimal.ZERO;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (EnrollmentDtos.TextbookItemDTO item : dto.getItems()) {
            Map<String, Object> tb = jdbc.queryForMap("""
                    SELECT t.textbook_id AS textbookId, COALESCE(t.discount_price, 0) AS price
                    FROM teach_textbook t WHERE t.class_id=? AND t.textbook_id=? AND t.deleted=0
                    """, item.getClassId(), item.getTextbookId());
            int quantity = item.getQuantity() == null ? 1 : item.getQuantity();
            BigDecimal amount = support.decimal(tb.get("price")).multiply(BigDecimal.valueOf(quantity));
            total = total.add(amount);
            rows.add(Map.of("classId", item.getClassId(), "textbookId", item.getTextbookId(),
                    "price", support.decimal(tb.get("price")), "quantity", quantity, "amount", amount));
        }
        jdbc.update("""
                INSERT INTO enroll_textbook_order(order_no, student_id, term_id, total_amount, status,
                    order_time, create_by, update_by) VALUES (?, ?, ?, ?, 'SUBMITTED', NOW(), ?, ?)
                """, orderNo, studentId, termId, total, support.loginUser().getUserId(),
                support.loginUser().getUserId());
        Long orderId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (Map<String, Object> row : rows) {
            jdbc.update("""
                    INSERT INTO enroll_textbook_order_item(order_id, class_id, textbook_id, quantity,
                        unit_price, amount, status, create_by, update_by)
                    VALUES (?, ?, ?, ?, ?, ?, 'ORDERED', ?, ?)
                    """, orderId, row.get("classId"), row.get("textbookId"), row.get("quantity"),
                    row.get("price"), row.get("amount"), support.loginUser().getUserId(),
                    support.loginUser().getUserId());
        }
        return textbookOrders().stream()
                .filter(o -> Objects.equals(support.longVal(o, "id"), orderId))
                .findFirst().orElse(Map.of("id", orderId, "orderNo", orderNo, "totalAmount", total));
    }

    @Transactional
    public Map<String, Object> cancelTextbookOrder(Long id) {
        Map<String, Object> order = requireOrder(id);
        if (!"SUBMITTED".equals(order.get("status"))) {
            throw new BizException(ErrorCode.BIZ_RULE, "仅待确认订单可取消");
        }
        jdbc.update("UPDATE enroll_textbook_order SET status='CANCELED', update_by=? WHERE id=?",
                support.loginUser().getUserId(), id);
        return requireOrder(id);
    }

    @Transactional
    public Map<String, Object> updateTextbookStatus(Long id, String status) {
        requireOrder(id);
        if (!List.of("CONFIRMED", "PICKED", "CANCELED").contains(status)) {
            throw new BizException(ErrorCode.BIZ_RULE, "不支持的订单状态");
        }
        jdbc.update("UPDATE enroll_textbook_order SET status=?, pickup_time=IF(?='PICKED',NOW(),pickup_time), update_by=? WHERE id=?",
                status, status, support.loginUser().getUserId(), id);
        return requireOrder(id);
    }

    // ==================== 内部 ====================

    private Map<String, Object> requireBill(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, bill_no AS billNo, student_id AS studentId, term_id AS termId, bill_type AS billType,
                       total_amount AS totalAmount, paid_amount AS paidAmount, discount_amount AS discountAmount,
                       status, due_date AS dueDate, paid_time AS paidTime, remark
                FROM fee_bill WHERE id=? AND deleted=0
                """, id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.FEE_BILL_NOT_FOUND);
        }
        if (!support.isAdmin() && !Objects.equals(support.longVal(rows.get(0), "studentId"), support.studentId())) {
            throw new BizException(ErrorCode.FEE_BILL_NOT_FOUND);
        }
        return rows.get(0);
    }

    private Map<String, Object> requireOrder(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, order_no AS orderNo, student_id AS studentId, term_id AS termId,
                       total_amount AS totalAmount, status, order_time AS orderTime, pickup_time AS pickupTime
                FROM enroll_textbook_order WHERE id=? AND deleted=0
                """, id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TEXTBOOK_ORDER_NOT_FOUND);
        }
        if (!support.isAdmin() && !Objects.equals(support.longVal(rows.get(0), "studentId"), support.studentId())) {
            throw new BizException(ErrorCode.TEXTBOOK_ORDER_NOT_FOUND);
        }
        return rows.get(0);
    }

    /** 生成账单主单+明细，返账单 ID。 */
    private Long createBill(Long studentId, Long termId, String billType, List<Map<String, Object>> items) {
        BigDecimal total = items.stream().map(i -> support.decimal(i.get("amount")))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String billNo = "B" + System.currentTimeMillis() + (100 + (int) (Math.random() * 900));
        jdbc.update("""
                INSERT INTO fee_bill(bill_no, student_id, term_id, bill_type, total_amount, paid_amount,
                    discount_amount, status, due_date, create_by, update_by)
                VALUES (?, ?, ?, ?, ?, 0, 0, 'UNPAID', DATE_ADD(CURDATE(), INTERVAL 30 DAY), ?, ?)
                """, billNo, studentId, termId, billType, total,
                support.loginUser().getUserId(), support.loginUser().getUserId());
        Long billId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (Map<String, Object> item : items) {
            jdbc.update("""
                    INSERT INTO fee_bill_item(bill_id, fee_type, course_id, class_id, credits, unit_price,
                        multiplier, amount, retake_attempt_no, create_by, update_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, billId, item.get("feeType"), item.get("courseId"), item.get("classId"),
                    item.get("credits"), item.get("unitPrice"), item.get("multiplier"), item.get("amount"),
                    item.get("retakeAttemptNo"), support.loginUser().getUserId(), support.loginUser().getUserId());
        }
        return billId;
    }
}