package com.fdzcxy.jwc.academic.student.service;

import com.fdzcxy.jwc.academic.student.dto.StudentDtos;
import com.fdzcxy.jwc.academic.student.entity.StuCertificate;
import com.fdzcxy.jwc.academic.student.entity.StuGraduationAudit;
import com.fdzcxy.jwc.academic.student.entity.StuGraduationAuditDetail;
import com.fdzcxy.jwc.academic.student.mapper.StuCertificateMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuGraduationAuditDetailMapper;
import com.fdzcxy.jwc.academic.student.mapper.StuGraduationAuditMapper;
import com.fdzcxy.jwc.academic.student.support.StudentSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageQuery;
import com.fdzcxy.jwc.common.api.PageResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

/**
 * 毕业审核与证书服务。
 */
@Service
public class GraduationService {

    private final JdbcTemplate jdbc;
    private final StudentSupport support;
    private final StuGraduationAuditMapper auditMapper;
    private final StuGraduationAuditDetailMapper detailMapper;
    private final StuCertificateMapper certificateMapper;

    public GraduationService(JdbcTemplate jdbc, StudentSupport support, StuGraduationAuditMapper auditMapper,
                             StuGraduationAuditDetailMapper detailMapper, StuCertificateMapper certificateMapper) {
        this.jdbc = jdbc;
        this.support = support;
        this.auditMapper = auditMapper;
        this.detailMapper = detailMapper;
        this.certificateMapper = certificateMapper;
    }

    public PageResult<Map<String, Object>> listAudits(PageQuery query, Integer gradeYear, Long majorId, String result) {
        StringBuilder where = new StringBuilder(" FROM stu_graduation_audit a JOIN base_student s ON s.id=a.student_id "
                + "LEFT JOIN base_major m ON m.id=s.major_id WHERE a.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (gradeYear != null) {
            where.append("AND s.grade_year=? ");
            args.add(gradeYear);
        }
        if (majorId != null) {
            where.append("AND s.major_id=? ");
            args.add(majorId);
        }
        if (result != null && !result.isBlank()) {
            where.append("AND a.result=? ");
            args.add(result);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT a.*, s.student_no, s.student_name, m.major_name " + where + "ORDER BY a.id DESC ";
        return toPage(support.page(count, data, args, query.getPageNum(), query.getPageSize()));
    }

    @SuppressWarnings("unchecked")
    private PageResult<Map<String, Object>> toPage(Map<String, Object> page) {
        List<Map<String, Object>> records = ((List<Map<String, Object>>) page.get("records"))
                .stream().map(support::camel).toList();
        return PageResult.of(records, ((Number) page.get("total")).longValue(),
                ((Number) page.get("pageNum")).intValue(), ((Number) page.get("pageSize")).intValue());
    }

    public Map<String, Object> detail(Long id) {
        StuGraduationAudit audit = auditMapper.selectById(id);
        if (audit == null) {
            throw new BizException(ErrorCode.GRADUATION_AUDIT_NOT_FOUND);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("audit", audit);
        Map<String, Object> student = jdbc.queryForList("SELECT id,student_no,student_name,grade_year,major_id,study_status "
                + "FROM base_student WHERE deleted=0 AND id=?", audit.getStudentId()).stream().findFirst().orElse(null);
        out.put("student", student == null ? null : support.camel(student));
        out.put("details", jdbc.queryForList("SELECT d.*, c.category_name AS categoryName FROM stu_graduation_audit_detail d "
                        + "LEFT JOIN base_course_category c ON c.id=d.category_id WHERE d.deleted=0 AND d.audit_id=? "
                        + "ORDER BY d.id", id).stream().map(support::camel).toList());
        return out;
    }

    @Transactional
    public Map<String, Object> run(StudentDtos.GraduationRunDTO dto) {
        List<Map<String, Object>> students = jdbc.queryForList(
                "SELECT s.id AS studentId, s.student_no AS studentNo, s.major_id AS majorId, s.grade_year AS gradeYear, "
                        + "m.graduation_credits AS graduationCredits, m.standard_duration AS standardDuration "
                        + "FROM base_student s JOIN base_major m ON m.id=s.major_id WHERE s.deleted=0 "
                        + "AND s.grade_year=? AND s.study_status IN ('ENROLLED','RETAINED','SUSPENDED') "
                        + "AND (? IS NULL OR s.major_id=?) ORDER BY s.student_no",
                dto.getGradeYear(), dto.getMajorId(), dto.getMajorId());
        String batchNo = dto.getBatchNo() == null || dto.getBatchNo().isBlank()
                ? "GRAD-" + dto.getGradeYear() + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                : dto.getBatchNo().trim();
        int pass = 0;
        int fail = 0;
        int skipped = 0;
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> s : students) {
            Long studentId = support.asLong(s.get("studentId"));
            Long majorId = support.asLong(s.get("majorId"));
            Map<String, Object> program = latestProgram(majorId, support.asInt(s.get("gradeYear")));
            if (program == null) {
                skipped++;
                continue;
            }
            Long programId = support.asLong(program.get("id"));
            BigDecimal required = support.decimal(program.get("totalCredits"));
            if (required.compareTo(BigDecimal.ZERO) <= 0) {
                required = support.decimal(s.get("graduationCredits"));
            }
            BigDecimal earned = sumGrades(studentId, "1");
            BigDecimal recognized = sumRecognized(studentId);
            BigDecimal gpa = currentGpa(studentId);
            Integer activeDisciplines = jdbc.queryForObject("SELECT COUNT(1) FROM stu_discipline WHERE deleted=0 "
                    + "AND student_id=? AND status='ACTIVE'", Integer.class, studentId);
            boolean cleared = activeDisciplines == null || activeDisciplines == 0;
            BigDecimal total = earned.add(recognized);
            String result = total.compareTo(required) >= 0 && cleared ? "PASS" : "FAIL";

            StuGraduationAudit audit = new StuGraduationAudit();
            audit.setAuditBatchNo(batchNo);
            audit.setStudentId(studentId);
            audit.setProgramId(programId);
            audit.setTotalRequired(required);
            audit.setTotalEarned(total);
            audit.setTotalRecognized(recognized);
            audit.setGpa(gpa);
            audit.setDisciplineCleared(cleared ? 1 : 0);
            audit.setResult(result);
            audit.setAuditTime(LocalDateTime.now());
            audit.setAuditorId(support.userId());
            audit.setRuleSnapshot("{\"required\":" + required + ",\"earned\":" + earned + ",\"recognized\":" + recognized
                    + ",\"disciplineCleared\":" + cleared + "}");
            auditMapper.insert(audit);
            writeDetails(audit.getId(), studentId, programId);
            if ("PASS".equals(result)) {
                pass++;
            } else {
                fail++;
            }
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("studentId", studentId);
            one.put("studentNo", s.get("studentNo"));
            one.put("result", result);
            one.put("earned", total);
            one.put("required", required);
            results.add(one);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("batchNo", batchNo);
        out.put("total", students.size());
        out.put("pass", pass);
        out.put("fail", fail);
        out.put("skipped", skipped);
        out.put("results", results);
        return out;
    }

    private Map<String, Object> latestProgram(Long majorId, Integer gradeYear) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT id, total_credits AS totalCredits "
                + "FROM plan_program WHERE deleted=0 AND major_id=? AND grade_year=? AND status='PUBLISHED' "
                + "ORDER BY version_no DESC LIMIT 1", majorId, gradeYear);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private BigDecimal sumGrades(Long studentId, String effective) {
        BigDecimal v = jdbc.queryForObject("SELECT COALESCE(SUM(credit),0) FROM grade_record WHERE deleted=0 "
                + "AND student_id=? AND is_pass=1 AND is_effective=? AND status='PUBLISHED'", BigDecimal.class,
                studentId, Integer.parseInt(effective));
        return v == null ? BigDecimal.ZERO : v;
    }

    private BigDecimal sumRecognized(Long studentId) {
        BigDecimal v = jdbc.queryForObject("SELECT COALESCE(SUM(credits),0) FROM stu_credit_recognition "
                + "WHERE deleted=0 AND student_id=? AND status='APPROVED'", BigDecimal.class, studentId);
        return v == null ? BigDecimal.ZERO : v;
    }

    private BigDecimal currentGpa(Long studentId) {
        List<BigDecimal> rows = jdbc.queryForList("SELECT gpa FROM stu_gpa_snapshot WHERE deleted=0 AND student_id=? "
                + "AND stat_type='CUMULATIVE' ORDER BY id DESC LIMIT 1", BigDecimal.class, studentId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void writeDetails(Long auditId, Long studentId, Long programId) {
        List<Map<String, Object>> requirements = jdbc.queryForList(
                "SELECT category_id AS categoryId, required_credits AS requiredCredits FROM plan_credit_requirement "
                        + "WHERE deleted=0 AND program_id=? ORDER BY id", programId);
        for (Map<String, Object> req : requirements) {
            Long categoryId = support.asLong(req.get("categoryId"));
            BigDecimal required = support.decimal(req.get("requiredCredits"));
            BigDecimal earned = jdbc.queryForObject("SELECT COALESCE(SUM(g.credit),0) FROM grade_record g "
                    + "JOIN base_course c ON c.id=g.course_id WHERE g.deleted=0 AND g.student_id=? AND g.is_pass=1 "
                    + "AND g.is_effective=1 AND g.status='PUBLISHED' AND c.category_id=?", BigDecimal.class,
                    studentId, categoryId);
            BigDecimal recognized = jdbc.queryForObject("SELECT COALESCE(SUM(credits),0) FROM stu_credit_recognition "
                    + "WHERE deleted=0 AND student_id=? AND category_id=? AND status='APPROVED'", BigDecimal.class,
                    studentId, categoryId);
            BigDecimal got = (earned == null ? BigDecimal.ZERO : earned).add(recognized == null ? BigDecimal.ZERO : recognized);
            BigDecimal gap = required.subtract(got).max(BigDecimal.ZERO);
            StuGraduationAuditDetail detail = new StuGraduationAuditDetail();
            detail.setAuditId(auditId);
            detail.setCategoryId(categoryId);
            detail.setRequiredCredits(required);
            detail.setEarnedCredits(got);
            detail.setGapCredits(gap);
            detail.setPassFlag(gap.compareTo(BigDecimal.ZERO) == 0 ? 1 : 0);
            detailMapper.insert(detail);
        }
    }

    public byte[] exportAudits() {
        StringBuilder sb = new StringBuilder("\uFEFF批次,学号,姓名,专业,要求学分,已获学分,认定学分,GPA,处分,结论,审核时间\n");
        jdbc.queryForList("SELECT a.audit_batch_no, s.student_no, s.student_name, m.major_name, a.total_required, "
                        + "a.total_earned, a.total_recognized, a.gpa, a.discipline_cleared, a.result, a.audit_time "
                        + "FROM stu_graduation_audit a JOIN base_student s ON s.id=a.student_id "
                        + "LEFT JOIN base_major m ON m.id=s.major_id WHERE a.deleted=0 ORDER BY a.id DESC")
                .forEach(r -> sb.append(csv(r.get("audit_batch_no"))).append(',').append(csv(r.get("student_no"))).append(',')
                        .append(csv(r.get("student_name"))).append(',').append(csv(r.get("major_name"))).append(',')
                        .append(csv(r.get("total_required"))).append(',').append(csv(r.get("total_earned"))).append(',')
                        .append(csv(r.get("total_recognized"))).append(',').append(csv(r.get("gpa"))).append(',')
                        .append("1".equals(String.valueOf(r.get("discipline_cleared"))) ? "已解除" : "未解除").append(',')
                        .append(csv(r.get("result"))).append(',').append(csv(r.get("audit_time"))).append('\n'));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public PageResult<Map<String, Object>> listCertificates(PageQuery query, String type) {
        StringBuilder where = new StringBuilder(" FROM stu_certificate c JOIN base_student s ON s.id=c.student_id "
                + "WHERE c.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (type != null && !type.isBlank()) {
            where.append("AND c.certificate_type=? ");
            args.add(type);
        }
        String count = "SELECT COUNT(1) " + where;
        String data = "SELECT c.*, s.student_no, s.student_name " + where + "ORDER BY c.id DESC ";
        return toPage(support.page(count, data, args, query.getPageNum(), query.getPageSize()));
    }

    @Transactional
    public Map<String, Object> issue(StudentDtos.CertificateDTO dto) {
        Map<String, Object> student = support.studentById(dto.getStudentId());
        String type = dto.getCertificateType().toUpperCase();
        String no = type + "-" + LocalDate.now().getYear() + "-" + support.str(student.get("student_no"));
        Integer dup = jdbc.queryForObject("SELECT COUNT(1) FROM stu_certificate WHERE deleted=0 AND student_id=? "
                + "AND certificate_type=? AND status='VALID'", Integer.class, dto.getStudentId(), type);
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.CERTIFICATE_NO_DUPLICATE, "该类型有效证书已存在");
        }
        if ("GRADUATION".equals(type)) {
            Integer pass = jdbc.queryForObject("SELECT COUNT(1) FROM stu_graduation_audit WHERE deleted=0 "
                    + "AND student_id=? AND result='PASS'", Integer.class, dto.getStudentId());
            if (pass == null || pass == 0) {
                throw new BizException(ErrorCode.GRADUATION_CREDIT_NOT_ENOUGH, "毕业审核未通过，不能发毕业证");
            }
        }
        StuCertificate cert = new StuCertificate();
        cert.setStudentId(dto.getStudentId());
        cert.setCertificateType(type);
        cert.setCertificateNo(no);
        cert.setIssueDate(LocalDate.now());
        cert.setIssueOperatorId(support.userId());
        cert.setStatus("VALID");
        cert.setRemark(dto.getRemark());
        certificateMapper.insert(cert);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", cert.getId());
        out.put("certificateNo", no);
        return out;
    }

    @Transactional
    public Map<String, Object> replace(StudentDtos.CertificateReplaceDTO dto) {
        StuCertificate old = certificateMapper.selectById(dto.getOldCertificateId());
        if (old == null) {
            throw new BizException(ErrorCode.STUDENT_CERTIFICATE_NOT_FOUND);
        }
        if (!"VALID".equals(old.getStatus())) {
            throw new BizException(ErrorCode.CERTIFICATE_REPLACE_INVALID);
        }
        if ("COMPLETION".equals(old.getCertificateType()) && old.getIssueDate() != null
                && old.getIssueDate().isBefore(LocalDate.now().minusYears(1))) {
            throw new BizException(ErrorCode.CERTIFICATE_REPLACE_EXPIRED, "结业超过 1 年，不能换发毕业证");
        }
        Map<String, Object> student = support.studentById(old.getStudentId());
        StuCertificate cert = new StuCertificate();
        cert.setStudentId(old.getStudentId());
        cert.setCertificateType("COMPLETION".equals(old.getCertificateType()) ? "GRADUATION" : old.getCertificateType());
        cert.setCertificateNo(cert.getCertificateType() + "-" + LocalDate.now().getYear() + "-" + support.str(student.get("student_no")));
        cert.setIssueDate(LocalDate.now());
        cert.setIssueOperatorId(support.userId());
        cert.setStatus("VALID");
        cert.setReplacedCertificateId(old.getId());
        cert.setRemark(dto.getReason());
        certificateMapper.insert(cert);
        old.setStatus("REPLACED");
        certificateMapper.updateById(old);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", cert.getId());
        out.put("certificateNo", cert.getCertificateNo());
        return out;
    }

    @Transactional
    public void revoke(Long id) {
        StuCertificate cert = certificateMapper.selectById(id);
        if (cert == null) {
            throw new BizException(ErrorCode.STUDENT_CERTIFICATE_NOT_FOUND);
        }
        if (!"VALID".equals(cert.getStatus())) {
            throw new BizException(ErrorCode.CERTIFICATE_STATUS_INVALID);
        }
        cert.setStatus("REVOKED");
        certificateMapper.updateById(cert);
    }

    private String csv(Object value) {
        String s = value == null ? "" : String.valueOf(value);
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}