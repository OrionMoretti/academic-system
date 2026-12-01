package com.fdzcxy.jwc.academic.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.portal.service.CreditLedgerService;
import com.fdzcxy.jwc.academic.portal.service.ProgramResolver;
import com.fdzcxy.jwc.academic.student.dto.StudentDtos;
import com.fdzcxy.jwc.academic.student.entity.StuCertificate;
import com.fdzcxy.jwc.academic.student.entity.StuCreditRecognition;
import com.fdzcxy.jwc.academic.student.entity.StuDiscipline;
import com.fdzcxy.jwc.academic.student.entity.StuMajorHistory;
import com.fdzcxy.jwc.academic.student.entity.StuRegister;
import com.fdzcxy.jwc.academic.student.entity.StuStatusChange;
import com.fdzcxy.jwc.academic.student.mapper.StuCertificateMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuCreditRecognitionMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuDisciplineMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuMajorHistoryMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuRegisterMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuStatusChangeMapper;
import com.fdzcxy.jwc.academic.student.support.StudentSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageQuery;
import com.fdzcxy.jwc.common.api.PageResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 学籍管理服务：主档、注册、异动、专业历史、学分认定、处分与年限重算。
 */
@Service
public class StudentService {

    private final JdbcTemplate jdbc;
    private final StudentSupport support;
    private final StuRegisterMapper registerMapper;
    private final StuStatusChangeMapper statusChangeMapper;
    private final StuMajorHistoryMapper majorHistoryMapper;
    private final StuCreditRecognitionMapper recognitionMapper;
    private final StuDisciplineMapper disciplineMapper;
    private final StuCertificateMapper certificateMapper;
    private final ProgramResolver programResolver;
    private final CreditLedgerService creditLedgerService;

    public StudentService(JdbcTemplate jdbc, StudentSupport support, StuRegisterMapper registerMapper,
                          StuStatusChangeMapper statusChangeMapper, StuMajorHistoryMapper majorHistoryMapper,
                          StuCreditRecognitionMapper recognitionMapper, StuDisciplineMapper disciplineMapper,
                          StuCertificateMapper certificateMapper, ProgramResolver programResolver,
                          CreditLedgerService creditLedgerService) {
        this.jdbc = jdbc;
        this.support = support;
        this.registerMapper = registerMapper;
        this.statusChangeMapper = statusChangeMapper;
        this.majorHistoryMapper = majorHistoryMapper;
        this.recognitionMapper = recognitionMapper;
        this.disciplineMapper = disciplineMapper;
        this.certificateMapper = certificateMapper;
        this.programResolver = programResolver;
        this.creditLedgerService = creditLedgerService;
    }

    public PageResult<Map<String, Object>> listStudents(PageQuery query, String keyword, Long deptId, Long majorId,
                                                       Long classId, Integer gradeYear, String studyStatus) {
        StringBuilder where = new StringBuilder(" FROM base_student s LEFT JOIN base_major m ON m.id=s.major_id "
                + "LEFT JOIN base_class c ON c.id=s.class_id LEFT JOIN sys_dept d ON d.id=s.dept_id "
                + "WHERE s.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append("AND (s.student_no LIKE ? OR s.student_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (deptId != null) {
            where.append("AND s.dept_id=? ");
            args.add(deptId);
        }
        if (majorId != null) {
            where.append("AND s.major_id=? ");
            args.add(majorId);
        }
        if (classId != null) {
            where.append("AND s.class_id=? ");
            args.add(classId);
        }
        if (gradeYear != null) {
            where.append("AND s.grade_year=? ");
            args.add(gradeYear);
        }
        if (studyStatus != null && !studyStatus.isBlank()) {
            where.append("AND s.study_status=? ");
            args.add(studyStatus);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT s.id, s.student_no, s.student_name, s.gender, s.study_status, s.grade_year, "
                + "s.enrollment_date, s.expected_graduation_date, s.max_study_end_date, s.phone, s.email, "
                + "m.major_name, d.dept_name, c.class_name " + where + "ORDER BY s.student_no ";
        Map<String, Object> page = support.page(count, data, args, query.getPageNum(), query.getPageSize());
        return toPage(page);
    }

    @SuppressWarnings("unchecked")
    private PageResult<Map<String, Object>> toPage(Map<String, Object> page) {
        List<Map<String, Object>> records = ((List<Map<String, Object>>) page.get("records"))
                .stream().map(support::camel).toList();
        return PageResult.of(records, ((Number) page.get("total")).longValue(),
                ((Number) page.get("pageNum")).intValue(), ((Number) page.get("pageSize")).intValue());
    }

    public Map<String, Object> detail360(Long id) {
        Map<String, Object> student = support.camel(support.studentById(id));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("student", student);
        out.put("registrations", rows("SELECT r.*, t.term_code AS termCode FROM stu_register r "
                + "LEFT JOIN base_term t ON t.id=r.term_id WHERE r.deleted=0 AND r.student_id=? "
                + "ORDER BY r.term_id DESC", id));
        out.put("statusChanges", rows("SELECT * FROM stu_status_change WHERE deleted=0 AND student_id=? "
                + "ORDER BY id DESC", id));
        out.put("majorHistories", rows("SELECT h.*, m.major_name AS majorName, c.class_name AS className "
                + "FROM stu_major_history h LEFT JOIN base_major m ON m.id=h.major_id "
                + "LEFT JOIN base_class c ON c.id=h.class_id WHERE h.deleted=0 AND h.student_id=? "
                + "ORDER BY h.id DESC", id));
        out.put("recognitions", rows("SELECT r.*, co.course_name AS courseName, cc.category_name AS categoryName "
                + "FROM stu_credit_recognition r LEFT JOIN base_course co ON co.id=r.course_id "
                + "LEFT JOIN base_course_category cc ON cc.id=r.category_id WHERE r.deleted=0 AND r.student_id=? "
                + "ORDER BY r.id DESC", id));
        out.put("disciplines", rows("SELECT * FROM stu_discipline WHERE deleted=0 AND student_id=? "
                + "ORDER BY id DESC", id));
        out.put("certificates", rows("SELECT * FROM stu_certificate WHERE deleted=0 AND student_id=? "
                + "ORDER BY id DESC", id));
        return out;
    }

    @Transactional
    public void updateStudent(Long id, StudentDtos.StudentUpdateDTO dto) {
        support.studentById(id);
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        if (dto.getPhone() != null) {
            sets.add("phone=?");
            args.add(dto.getPhone());
        }
        if (dto.getEmail() != null) {
            sets.add("email=?");
            args.add(dto.getEmail());
        }
        if (dto.getAddress() != null) {
            sets.add("address=?");
            args.add(dto.getAddress());
        }
        if (dto.getGuardianName() != null) {
            sets.add("guardian_name=?");
            args.add(dto.getGuardianName());
        }
        if (dto.getGuardianPhone() != null) {
            sets.add("guardian_phone=?");
            args.add(dto.getGuardianPhone());
        }
        if (dto.getBankName() != null) {
            sets.add("bank_name=?");
            args.add(dto.getBankName());
        }
        if (dto.getBankAccount() != null) {
            sets.add("bank_account=?");
            args.add(dto.getBankAccount());
        }
        if (sets.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有可修改的字段");
        }
        sets.add("update_time=NOW()");
        args.add(id);
        jdbc.update("UPDATE base_student SET " + String.join(",", sets) + " WHERE deleted=0 AND id=?", args.toArray());
    }

    @Transactional
    public Map<String, Object> importCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID);
        }
        int success = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        try {
            String text = new String(file.getBytes(), StandardCharsets.UTF_8).replace("\uFEFF", "");
            String[] lines = text.split("\\r?\\n");
            for (int i = 1; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] cells = line.split(",", -1);
                if (cells.length < 7) {
                    errors.add(error(i + 1, "列数不足，至少需要 学号,姓名,性别,院系ID,专业ID,班级ID,年级"));
                    continue;
                }
                String no = cells[0].trim();
                String name = cells[1].trim();
                if (no.isEmpty() || name.isEmpty()) {
                    errors.add(error(i + 1, "学号或姓名为空"));
                    continue;
                }
                Integer exists = jdbc.queryForObject("SELECT COUNT(1) FROM base_student WHERE deleted=0 AND student_no=?",
                        Integer.class, no);
                if (exists != null && exists > 0) {
                    errors.add(error(i + 1, "学号已存在：" + no));
                    continue;
                }
                try {
                    Long deptId = Long.valueOf(cells[3].trim());
                    Long majorId = Long.valueOf(cells[4].trim());
                    Long classId = Long.valueOf(cells[5].trim());
                    Integer grade = Integer.valueOf(cells[6].trim());
                    String sql = "INSERT INTO base_student(student_no,user_id,student_name,gender,dept_id,major_id,class_id,"
                            + "grade_year,enrollment_date,study_status) VALUES(?,?,?,?,?,?,?,?,?,?)";
                    jdbc.update(sql, no, 0L, name, "男".equals(cells[2].trim()) ? 1 : 0, deptId, majorId, classId,
                            grade, LocalDate.now(), "ENROLLED");
                    success++;
                } catch (Exception e) {
                    errors.add(error(i + 1, "导入失败：" + e.getMessage()));
                }
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "文件读取失败：" + e.getMessage());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", success);
        out.put("failed", errors.size());
        out.put("errors", errors);
        return out;
    }

    private Map<String, Object> error(int row, String msg) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("row", row);
        e.put("message", msg);
        return e;
    }

    public byte[] exportStudents() {
        StringBuilder sb = new StringBuilder("\uFEFF学号,姓名,性别,院系,专业,班级,年级,学籍状态,入学日期,最长学习截止\n");
        rows("SELECT s.student_no, s.student_name, s.gender, d.dept_name, m.major_name, c.class_name, "
                + "s.grade_year, s.study_status, s.enrollment_date, s.max_study_end_date FROM base_student s "
                + "LEFT JOIN base_major m ON m.id=s.major_id LEFT JOIN base_class c ON c.id=s.class_id "
                + "LEFT JOIN sys_dept d ON d.id=s.dept_id WHERE s.deleted=0 ORDER BY s.student_no")
                .forEach(r -> sb.append(csv(r.get("studentNo"))).append(',').append(csv(r.get("studentName")))
                        .append(',').append("1".equals(String.valueOf(r.get("gender"))) ? "男" : "女").append(',')
                        .append(csv(r.get("deptName"))).append(',').append(csv(r.get("majorName"))).append(',')
                        .append(csv(r.get("className"))).append(',').append(csv(r.get("gradeYear"))).append(',')
                        .append(csv(r.get("studyStatus"))).append(',').append(csv(r.get("enrollmentDate"))).append(',')
                        .append(csv(r.get("maxStudyEndDate"))).append('\n'));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public Map<String, Object> myInfo() {
        Map<String, Object> student = support.camel(support.studentById(support.studentId()));
        student.put("idCardNo", support.mask(support.str(student.get("idCardNo"))));
        student.put("bankAccount", support.mask(support.str(student.get("bankAccount"))));
        student.put("guardianPhone", support.mask(support.str(student.get("guardianPhone"))));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("student", student);
        out.put("registrations", rows("SELECT r.*, t.term_code AS termCode FROM stu_register r "
                + "LEFT JOIN base_term t ON t.id=r.term_id WHERE r.deleted=0 AND r.student_id=? "
                + "ORDER BY r.term_id DESC", support.studentId()));
        out.put("statusChanges", rows("SELECT c.*, m.major_name AS targetMajorName, cl.class_name AS targetClassName "
                + "FROM stu_status_change c LEFT JOIN base_major m ON m.id=c.target_major_id "
                + "LEFT JOIN base_class cl ON cl.id=c.target_class_id "
                + "WHERE c.deleted=0 AND c.student_id=? ORDER BY c.id DESC", support.studentId()));
        out.put("majorHistories", rows("SELECT h.*, m.major_name AS majorName, cl.class_name AS className "
                + "FROM stu_major_history h LEFT JOIN base_major m ON m.id=h.major_id "
                + "LEFT JOIN base_class cl ON cl.id=h.class_id "
                + "WHERE h.deleted=0 AND h.student_id=? ORDER BY h.id DESC", support.studentId()));
        out.put("certificates", rows("SELECT * FROM stu_certificate WHERE deleted=0 AND student_id=? ORDER BY id DESC",
                support.studentId()));
        out.put("disciplines", rows("SELECT * FROM stu_discipline WHERE deleted=0 AND student_id=? ORDER BY id DESC",
                support.studentId()));
        return out;
    }

    public PageResult<Map<String, Object>> listRegistrations(PageQuery query, Long termId, String status) {
        StringBuilder where = new StringBuilder(" FROM stu_register r JOIN base_student s ON s.id=r.student_id "
                + "LEFT JOIN base_term t ON t.id=r.term_id WHERE r.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append("AND r.term_id=? ");
            args.add(termId);
        }
        if (status != null && !status.isBlank()) {
            where.append("AND r.register_status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT r.*, s.student_no, s.student_name, t.term_code AS termCode " + where
                + "ORDER BY r.term_id DESC, s.student_no ";
        return toPage(support.page(count, data, args, query.getPageNum(), query.getPageSize()));
    }

    public Map<String, Object> register(StudentDtos.RegisterDTO dto) {
        Map<String, Object> student = support.studentById(dto.getStudentId());
        if (!"ENROLLED".equals(support.str(student.get("study_status")))) {
            throw new BizException(ErrorCode.STUDENT_NOT_ENROLLED);
        }
        if (!"1".equals(support.str(support.asInt(support.currentTerm().get("id")).equals(dto.getTermId()) ? 1 : 0))) {
            // 允许历史学期补注册，仅要求学期存在
        }
        Integer termCount = jdbc.queryForObject("SELECT COUNT(1) FROM base_term WHERE deleted=0 AND id=?",
                Integer.class, dto.getTermId());
        if (termCount == null || termCount == 0) {
            throw new BizException(ErrorCode.TERM_NOT_ACTIVE);
        }
        Integer exists = jdbc.queryForObject("SELECT COUNT(1) FROM stu_register WHERE deleted=0 AND student_id=? "
                + "AND term_id=? AND register_status='REGISTERED'", Integer.class, dto.getStudentId(), dto.getTermId());
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.STUDENT_REGISTER_FAILED, "该学期已注册");
        }
        boolean feeCleared = feeCleared(dto.getStudentId(), dto.getTermId());
        if (!feeCleared) {
            throw new BizException(ErrorCode.STUDENT_REGISTER_FAILED, "学费未缴清，不能注册");
        }
        StuRegister register = new StuRegister();
        register.setStudentId(dto.getStudentId());
        register.setTermId(dto.getTermId());
        register.setRegisterType("NORMAL");
        register.setRegisterStatus("REGISTERED");
        register.setRegisterTime(LocalDateTime.now());
        register.setOperatorId(support.userId());
        register.setFeeCleared(1);
        register.setRemark(dto.getRemark());
        registerMapper.insert(register);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", register.getId());
        out.put("feeCleared", true);
        return out;
    }

    private boolean feeCleared(Long studentId, Long termId) {
        try {
            BigDecimal unpaid = jdbc.queryForObject("SELECT COALESCE(SUM(total_amount-paid_amount),0) FROM fee_bill "
                            + "WHERE deleted=0 AND student_id=? AND term_id=? AND bill_type='TUITION' "
                            + "AND status IN ('UNPAID','PARTIAL')", BigDecimal.class, studentId, termId);
            return unpaid == null || unpaid.compareTo(BigDecimal.ZERO) <= 0;
        } catch (Exception e) {
            return true;
        }
    }

    public Map<String, Object> batchRegister(StudentDtos.BatchRegisterDTO dto) {
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Long studentId : dto.getStudentIds()) {
            try {
                StudentDtos.RegisterDTO one = new StudentDtos.RegisterDTO();
                one.setStudentId(studentId);
                one.setTermId(dto.getTermId());
                one.setRemark("批量注册");
                register(one);
                success++;
            } catch (Exception e) {
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("studentId", studentId);
                f.put("message", e.getMessage());
                failures.add(f);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", success);
        out.put("failed", failures.size());
        out.put("failures", failures);
        return out;
    }

    public PageResult<Map<String, Object>> listStatusChanges(PageQuery query, String status, String changeType) {
        StringBuilder where = new StringBuilder(" FROM stu_status_change c JOIN base_student s ON s.id=c.student_id "
                + "WHERE c.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            where.append("AND c.status=? ");
            args.add(status);
        }
        if (changeType != null && !changeType.isBlank()) {
            where.append("AND c.change_type=? ");
            args.add(changeType);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT c.*, s.student_no, s.student_name " + where + "ORDER BY c.id DESC ";
        return toPage(support.page(count, data, args, query.getPageNum(), query.getPageSize()));
    }

    public Map<String, Object> statusChangeDetail(Long id) {
        StuStatusChange change = statusChangeMapper.selectById(id);
        if (change == null || change.getDeleted() != null && change.getDeleted() == 1) {
            throw new BizException(ErrorCode.STUDENT_STATUS_CHANGE_NOT_FOUND);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("change", change);
        out.put("student", rows("SELECT id,student_no,student_name,study_status,major_id,class_id FROM base_student "
                + "WHERE deleted=0 AND id=?", change.getStudentId()).stream().findFirst().orElse(null));
        return out;
    }

    public Map<String, Object> submitStatusChange(StudentDtos.StatusChangeDTO dto) {
        Map<String, Object> student = support.studentById(dto.getStudentId());
        String type = dto.getChangeType();
        if ("RESUME".equals(type)) {
            Integer suspend = jdbc.queryForObject("SELECT COUNT(1) FROM stu_status_change WHERE deleted=0 "
                    + "AND student_id=? AND change_type IN ('SUSPEND','RETAIN','ENLIST') AND status='APPROVED'",
                    Integer.class, dto.getStudentId());
            if (suspend == null || suspend == 0) {
                throw new BizException(ErrorCode.RESUME_WITHOUT_SUSPEND);
            }
        }
        if ("SUSPEND".equals(type) || "RETAIN".equals(type)) {
            BigDecimal used = suspensionYears(dto.getStudentId());
            BigDecimal thisYears = yearsBetween(dto.getEffectiveDate(), dto.getExpectedEndDate());
            BigDecimal limit = new BigDecimal(support.config("study.suspend.max_years", "2"));
            if (used.add(thisYears).compareTo(limit) > 0) {
                throw new BizException(ErrorCode.SUSPEND_YEARS_EXCEEDED);
            }
        }
        StuStatusChange change = new StuStatusChange();
        change.setChangeNo("XJ" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + ThreadLocalRandom.current().nextInt(100, 999));
        change.setStudentId(dto.getStudentId());
        change.setChangeType(type);
        change.setFromStatus(support.str(student.get("study_status")));
        change.setEffectiveDate(dto.getEffectiveDate());
        change.setExpectedEndDate(dto.getExpectedEndDate());
        change.setReason(dto.getReason());
        change.setStatus("PENDING");
        change.setApplyTime(LocalDateTime.now());
        change.setTargetMajorId(dto.getTargetMajorId());
        change.setTargetClassId(dto.getTargetClassId());
        change.setTargetDirectionId(dto.getTargetDirectionId());
        statusChangeMapper.insert(change);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", change.getId());
        out.put("changeNo", change.getChangeNo());
        return out;
    }

    private BigDecimal suspensionYears(Long studentId) {
        List<Map<String, Object>> list = jdbc.queryForList("SELECT effective_date, expected_end_date "
                + "FROM stu_status_change WHERE deleted=0 AND student_id=? AND change_type IN ('SUSPEND','RETAIN','ENLIST') "
                + "AND status='APPROVED'", studentId);
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> row : list) {
            total = total.add(yearsBetween(support.localDate(row.get("effective_date")),
                    support.localDate(row.get("expected_end_date"))));
        }
        return total;
    }

    private BigDecimal yearsBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null || !end.isAfter(start)) {
            return BigDecimal.ZERO;
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(start, end);
        return BigDecimal.valueOf(days).divide(BigDecimal.valueOf(365), 2, RoundingMode.HALF_UP);
    }

    @Transactional
    public void deptAudit(Long id, StudentDtos.AuditDTO dto) {
        StuStatusChange change = requireChange(id);
        if (!"PENDING".equals(change.getStatus())) {
            throw new BizException(ErrorCode.STATUS_CHANGE_STATUS_INVALID);
        }
        change.setStatus("DEPT_APPROVED");
        change.setRemark(dto.getOpinion());
        change.setOperatorId(support.userId());
        statusChangeMapper.updateById(change);
    }

    @Transactional
    public void academicAudit(Long id, StudentDtos.AuditDTO dto, boolean pass) {
        StuStatusChange change = requireChange(id);
        if (!"DEPT_APPROVED".equals(change.getStatus())) {
            throw new BizException(ErrorCode.STATUS_CHANGE_STATUS_INVALID);
        }
        change.setStatus(pass ? "APPROVED" : "REJECTED");
        change.setRemark(dto.getOpinion());
        change.setFinishTime(LocalDateTime.now());
        change.setOperatorId(support.userId());
        statusChangeMapper.updateById(change);
        if (pass) {
            applyChange(change);
        }
    }

    private StuStatusChange requireChange(Long id) {
        StuStatusChange change = statusChangeMapper.selectById(id);
        if (change == null) {
            throw new BizException(ErrorCode.STUDENT_STATUS_CHANGE_NOT_FOUND);
        }
        return change;
    }

    public void withdrawStatusChange(Long id) {
        StuStatusChange change = requireChange(id);
        if (!"PENDING".equals(change.getStatus()) && !"DEPT_APPROVED".equals(change.getStatus())) {
            throw new BizException(ErrorCode.STATUS_CHANGE_STATUS_INVALID);
        }
        change.setStatus("WITHDRAWN");
        change.setFinishTime(LocalDateTime.now());
        statusChangeMapper.updateById(change);
    }

    private void applyChange(StuStatusChange change) {
        String type = change.getChangeType();
        Long studentId = change.getStudentId();
        switch (type) {
            case "SUSPEND" -> jdbc.update("UPDATE base_student SET study_status='SUSPENDED' WHERE id=?", studentId);
            case "RETAIN" -> jdbc.update("UPDATE base_student SET study_status='RETAINED' WHERE id=?", studentId);
            case "RESUME" -> jdbc.update("UPDATE base_student SET study_status='ENROLLED' WHERE id=?", studentId);
            case "WITHDRAW" -> jdbc.update("UPDATE base_student SET study_status='WITHDRAWN' WHERE id=?", studentId);
            case "ENLIST" -> {
                jdbc.update("UPDATE base_student SET study_status='RETAINED' WHERE id=?", studentId);
                extendForService(change);
            }
            case "CHANGE_MAJOR", "SPLIT" -> changeMajor(change);
            default -> {
            }
        }
    }

    private void extendForService(StuStatusChange change) {
        LocalDate start = change.getEffectiveDate();
        LocalDate end = change.getExpectedEndDate();
        if (start == null || end == null || !end.isAfter(start)) {
            return;
        }
        long months = java.time.temporal.ChronoUnit.MONTHS.between(start, end);
        jdbc.update("UPDATE base_student SET max_study_end_date=DATE_ADD(max_study_end_date, INTERVAL ? MONTH) "
                + "WHERE id=? AND max_study_end_date IS NOT NULL", months, change.getStudentId());
    }

    private void changeMajor(StuStatusChange change) {
        if (change.getTargetMajorId() == null || change.getTargetClassId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "转专业/分流缺少目标专业或班级");
        }
        Long termId = support.currentTermId();
        jdbc.update("UPDATE stu_major_history SET end_term_id=?, status=0 WHERE deleted=0 AND student_id=? AND status=1",
                termId, change.getStudentId());
        jdbc.update("UPDATE base_student SET major_id=?, direction_id=?, class_id=? WHERE id=?",
                change.getTargetMajorId(), change.getTargetDirectionId(), change.getTargetClassId(),
                change.getStudentId());
        StuMajorHistory history = new StuMajorHistory();
        history.setStudentId(change.getStudentId());
        history.setMajorId(change.getTargetMajorId());
        history.setDirectionId(change.getTargetDirectionId());
        history.setClassId(change.getTargetClassId());
        history.setStartTermId(termId);
        history.setChangeType(change.getChangeType());
        history.setChangeRefId(change.getId());
        history.setStatus(1);
        majorHistoryMapper.insert(history);
    }

    public byte[] exportStatusChanges() {
        StringBuilder sb = new StringBuilder("\uFEFF异动编号,学号,姓名,类型,原状态,目标状态,生效日期,状态,申请时间\n");
        rows("SELECT c.change_no, s.student_no, s.student_name, c.change_type, c.from_status, c.to_status, "
                + "c.effective_date, c.status, c.apply_time FROM stu_status_change c "
                + "JOIN base_student s ON s.id=c.student_id WHERE c.deleted=0 ORDER BY c.id DESC")
                .forEach(r -> sb.append(csv(r.get("changeNo"))).append(',').append(csv(r.get("studentNo"))).append(',')
                        .append(csv(r.get("studentName"))).append(',').append(csv(r.get("changeType"))).append(',')
                        .append(csv(r.get("fromStatus"))).append(',').append(csv(r.get("toStatus"))).append(',')
                        .append(csv(r.get("effectiveDate"))).append(',').append(csv(r.get("status"))).append(',')
                        .append(csv(r.get("applyTime"))).append('\n'));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public PageResult<Map<String, Object>> listMajorHistories(PageQuery query, Long studentId) {
        StringBuilder where = new StringBuilder(" FROM stu_major_history h JOIN base_student s ON s.id=h.student_id "
                + "LEFT JOIN base_major m ON m.id=h.major_id LEFT JOIN base_class c ON c.id=h.class_id "
                + "WHERE h.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (studentId != null) {
            where.append("AND h.student_id=? ");
            args.add(studentId);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT h.*, s.student_no, s.student_name, m.major_name, c.class_name " + where
                + "ORDER BY h.id DESC ";
        return toPage(support.page(count, data, args, query.getPageNum(), query.getPageSize()));
    }

    public PageResult<Map<String, Object>> listRecognitions(PageQuery query, String status) {
        StringBuilder where = new StringBuilder(" FROM stu_credit_recognition r JOIN base_student s ON s.id=r.student_id "
                + "LEFT JOIN base_course c ON c.id=r.course_id WHERE r.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            where.append("AND r.status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT r.*, s.student_no, s.student_name, c.course_name " + where + "ORDER BY r.id DESC ";
        return toPage(support.page(count, data, args, query.getPageNum(), query.getPageSize()));
    }

    @Transactional
    public Map<String, Object> addRecognition(StudentDtos.RecognitionDTO dto) {
        support.studentById(dto.getStudentId());
        Integer leaf = jdbc.queryForObject("SELECT COUNT(1) FROM base_course_category WHERE deleted=0 AND id=? "
                + "AND status=1", Integer.class, dto.getCategoryId());
        if (leaf == null || leaf == 0) {
            throw new BizException(ErrorCode.RECOGNITION_CATEGORY_INVALID);
        }
        Integer dup = jdbc.queryForObject("SELECT COUNT(1) FROM stu_credit_recognition WHERE deleted=0 "
                + "AND student_id=? AND course_id=? AND status IN ('PENDING','APPROVED')", Integer.class,
                dto.getStudentId(), dto.getCourseId());
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.RECOGNITION_DUPLICATE);
        }
        StuCreditRecognition r = new StuCreditRecognition();
        r.setStudentId(dto.getStudentId());
        r.setSourceType(dto.getSourceType());
        r.setCourseId(dto.getCourseId());
        r.setCategoryId(dto.getCategoryId());
        r.setCredits(dto.getCredits());
        r.setTitle(dto.getTitle());
        r.setRecognitionTermId(support.currentTermId());
        r.setStatus("PENDING");
        r.setRemark(dto.getRemark());
        recognitionMapper.insert(r);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", r.getId());
        return out;
    }

    @Transactional
    public void auditRecognition(Long id, StudentDtos.RecognitionAuditDTO dto) {
        StuCreditRecognition r = recognitionMapper.selectById(id);
        if (r == null) {
            throw new BizException(ErrorCode.RECOGNITION_DUPLICATE, "认定记录不存在");
        }
        if (!"PENDING".equals(r.getStatus())) {
            throw new BizException(ErrorCode.APPLICATION_STATUS_INVALID);
        }
        r.setStatus(Boolean.TRUE.equals(dto.getPass()) ? "APPROVED" : "REJECTED");
        r.setRemark(dto.getOpinion());
        recognitionMapper.updateById(r);
        if (Boolean.TRUE.equals(dto.getPass())) {
            rebuildLedger(r.getStudentId());
        }
    }

    private void rebuildLedger(Long studentId) {
        try {
            Map<String, Object> student = support.camel(support.studentById(studentId));
            Map<String, Object> term = support.currentTerm();
            Map<String, Object> program = programResolver.resolve(student, term);
            creditLedgerService.rebuild(student, program);
        } catch (Exception ignored) {
            // 账本重算失败不回滚认定结果，可由账本页面惰性重建
        }
    }

    public byte[] exportRecognitions() {
        StringBuilder sb = new StringBuilder("\uFEFF学号,姓名,课程,类别,学分,来源,状态,认定学期\n");
        rows("SELECT s.student_no, s.student_name, c.course_name, cc.category_name, r.credits, r.source_type, "
                + "r.status, t.term_code FROM stu_credit_recognition r JOIN base_student s ON s.id=r.student_id "
                + "LEFT JOIN base_course c ON c.id=r.course_id LEFT JOIN base_course_category cc ON cc.id=r.category_id "
                + "LEFT JOIN base_term t ON t.id=r.recognition_term_id WHERE r.deleted=0 ORDER BY r.id DESC")
                .forEach(r -> sb.append(csv(r.get("studentNo"))).append(',').append(csv(r.get("studentName"))).append(',')
                        .append(csv(r.get("courseName"))).append(',').append(csv(r.get("categoryName"))).append(',')
                        .append(csv(r.get("credits"))).append(',').append(csv(r.get("sourceType"))).append(',')
                        .append(csv(r.get("status"))).append(',').append(csv(r.get("termCode"))).append('\n'));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public PageResult<Map<String, Object>> listDisciplines(PageQuery query) {
        String where = " FROM stu_discipline d JOIN base_student s ON s.id=d.student_id WHERE d.deleted=0 ";
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT d.*, s.student_no, s.student_name " + where + "ORDER BY d.id DESC ";
        return toPage(support.page(count, data, List.of(), query.getPageNum(), query.getPageSize()));
    }

    @Transactional
    public Map<String, Object> createDiscipline(StudentDtos.DisciplineDTO dto) {
        support.studentById(dto.getStudentId());
        StuDiscipline d = new StuDiscipline();
        d.setStudentId(dto.getStudentId());
        d.setDisciplineType(dto.getDisciplineType());
        d.setReason(dto.getReason());
        d.setDecisionNo(dto.getDecisionNo());
        d.setDecisionDate(dto.getDecisionDate());
        d.setStatus("ACTIVE");
        disciplineMapper.insert(d);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", d.getId());
        return out;
    }

    @Transactional
    public void removeDiscipline(Long id) {
        StuDiscipline d = disciplineMapper.selectById(id);
        if (d == null) {
            throw new BizException(ErrorCode.STUDENT_DISCIPLINE_NOT_FOUND);
        }
        if ("REMOVED".equals(d.getStatus())) {
            throw new BizException(ErrorCode.DISCIPLINE_ALREADY_REMOVED);
        }
        d.setStatus("REMOVED");
        d.setRemovedDate(LocalDate.now());
        disciplineMapper.updateById(d);
    }

    public Map<String, Object> recalculateStudyDuration(StudentDtos.StudyDurationDTO dto) {
        List<Map<String, Object>> students;
        if (dto != null && dto.getStudentIds() != null && !dto.getStudentIds().isEmpty()) {
            String in = String.join(",", dto.getStudentIds().stream().map(x -> "?").toList());
            students = rows("SELECT s.id, s.enrollment_date, m.standard_duration, s.study_form, s.max_study_end_date "
                    + "FROM base_student s JOIN base_major m ON m.id=s.major_id WHERE s.deleted=0 AND s.id IN (" + in + ")",
                    dto.getStudentIds().toArray());
        } else {
            students = rows("SELECT s.id, s.enrollment_date, m.standard_duration, s.study_form, s.max_study_end_date "
                    + "FROM base_student s JOIN base_major m ON m.id=s.major_id WHERE s.deleted=0");
        }
        int updated = 0;
        for (Map<String, Object> s : students) {
            LocalDate enrollment = support.localDate(s.get("enrollmentDate"));
            Integer standard = support.asInt(s.get("standardDuration"));
            if (enrollment == null || standard == null) {
                continue;
            }
            int maxExtension = "专升本".equals(support.str(s.get("studyForm"))) || standard <= 2
                    ? support.configInt("study.max_extension.upgrade", 1)
                    : support.configInt("study.max_extension.undergrad", 2);
            LocalDate expected = enrollment.plusYears(standard).minusDays(1);
            LocalDate max = expected.plusYears(maxExtension);
            jdbc.update("UPDATE base_student SET expected_graduation_date=?, max_study_end_date=? WHERE id=?",
                    expected, max, support.asLong(s.get("id")));
            updated++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("updated", updated);
        out.put("maxExtensionUndergrad", support.configInt("study.max_extension.undergrad", 2));
        out.put("maxExtensionUpgrade", support.configInt("study.max_extension.upgrade", 1));
        return out;
    }

    public PageResult<Map<String, Object>> listStudyDuration(PageQuery query) {
        String where = " FROM base_student s JOIN base_major m ON m.id=s.major_id WHERE s.deleted=0 ";
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT s.id, s.student_no, s.student_name, s.enrollment_date, s.expected_graduation_date, "
                + "s.max_study_end_date, s.study_status, m.standard_duration " + where + "ORDER BY s.student_no ";
        return toPage(support.page(count, data, List.of(), query.getPageNum(), query.getPageSize()));
    }

    private List<Map<String, Object>> rows(String sql, Object... args) {
        return jdbc.queryForList(sql, args).stream().map(support::camel).toList();
    }

    private String csv(Object value) {
        String s = value == null ? "" : String.valueOf(value);
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}