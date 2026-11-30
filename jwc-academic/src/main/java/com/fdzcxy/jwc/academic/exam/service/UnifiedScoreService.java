package com.fdzcxy.jwc.academic.exam.service;

import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.entity.ExamUnifiedScore;
import com.fdzcxy.jwc.academic.exam.mapper.ExamUnifiedScoreMapper;
import com.fdzcxy.jwc.academic.exam.support.ExamSupport;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统考成绩服务：计算机等级、英语等级等非课程考试成绩的录入/导入/查询。
 */
@Service
@RequiredArgsConstructor
public class UnifiedScoreService {

    private final ExamSupport support;
    private final GradeSupport gradeSupport;
    private final ExamUnifiedScoreMapper scoreMapper;
    private final JdbcTemplate jdbc;

    public PageResult<Map<String, Object>> page(String examType, String keyword, Long studentId,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE u.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (!support.isAdmin()) {
            where.append(" AND u.student_id=? ");
            args.add(support.studentId());
        } else if (studentId != null) {
            where.append(" AND u.student_id=? ");
            args.add(studentId);
        }
        if (examType != null && !examType.isBlank()) {
            where.append(" AND u.exam_type=? ");
            args.add(examType);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (u.exam_name LIKE ? OR st.student_no LIKE ? OR st.student_name LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        String from = " FROM exam_unified_score u JOIN base_student st ON st.id=u.student_id ";
        String countSql = "SELECT COUNT(*) " + from + where;
        String dataSql = "SELECT u.id,u.student_id AS studentId,u.exam_type AS examType,u.exam_name AS examName,"
                + "DATE_FORMAT(u.exam_date,'%Y-%m-%d') examDate,u.score,u.level_result AS levelResult,"
                + "u.certificate_no AS certificateNo,u.source,u.status,u.remark,"
                + "st.student_no AS studentNo,st.student_name AS studentName " + from + where
                + " ORDER BY u.exam_date DESC,u.id DESC";
        return gradeSupport.page(countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = support.first(
                "SELECT u.*,st.student_no,st.student_name FROM exam_unified_score u "
                        + "JOIN base_student st ON st.id=u.student_id WHERE u.deleted=0 AND u.id=?", id);
        if (row == null) {
            throw new BizException(ErrorCode.UNIFIED_SCORE_NOT_FOUND);
        }
        return row;
    }

    @Transactional
    public Long save(ExamDtos.UnifiedScoreSaveDTO dto) {
        Map<String, Object> student = support.first(
                "SELECT id FROM base_student WHERE deleted=0 AND id=?", dto.getStudentId());
        if (student == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        LocalDate examDate = dto.getExamDate() == null || dto.getExamDate().isBlank()
                ? null : support.date(dto.getExamDate());
        long exists = support.count(
                "SELECT COUNT(*) FROM exam_unified_score WHERE deleted=0 AND student_id=? AND exam_type=? "
                        + "AND exam_name=? AND (exam_date=? OR (exam_date IS NULL AND ? IS NULL)) "
                        + "AND (? IS NULL OR id<>?)",
                dto.getStudentId(), dto.getExamType(), dto.getExamName(), examDate, examDate,
                dto.getId(), dto.getId() == null ? -1L : dto.getId());
        if (exists > 0) {
            throw new BizException(ErrorCode.UNIFIED_SCORE_DUPLICATE);
        }
        ExamUnifiedScore score;
        if (dto.getId() == null) {
            score = new ExamUnifiedScore();
            score.setSource("MANUAL");
            score.setStatus("VALID");
        } else {
            score = scoreMapper.selectById(dto.getId());
            if (score == null) {
                throw new BizException(ErrorCode.UNIFIED_SCORE_NOT_FOUND);
            }
        }
        score.setStudentId(dto.getStudentId());
        score.setExamType(dto.getExamType());
        score.setExamName(dto.getExamName());
        score.setExamDate(examDate);
        score.setScore(dto.getScore());
        score.setLevelResult(dto.getLevelResult());
        score.setCertificateNo(dto.getCertificateNo());
        score.setRemark(dto.getRemark());
        if (dto.getId() == null) {
            scoreMapper.insert(score);
        } else {
            scoreMapper.updateById(score);
        }
        return score.getId();
    }

    @Transactional
    public void remove(Long id) {
        if (scoreMapper.selectById(id) == null) {
            throw new BizException(ErrorCode.UNIFIED_SCORE_NOT_FOUND);
        }
        scoreMapper.deleteById(id);
    }

    /**
     * CSV 导入：表头必须为 学号,考试类型,考试名称,考试日期,分数,等级结果,证书编号。
     * 已存在（同一学生、类型、名称、日期）则更新，不存在则新增。
     */
    @Transactional
    public Map<String, Object> importCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.BIZ_RULE, "请选择 CSV 文件");
        }
        List<Map<String, Object>> errors = new ArrayList<>();
        int success = 0;
        int updated = 0;
        try {
            String text = new String(file.getBytes(), StandardCharsets.UTF_8).replace("\uFEFF", "");
            String[] lines = text.split("\\r?\\n");
            for (int i = 1; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] cols = line.split(",", -1);
                if (cols.length < 4) {
                    errors.add(Map.of("line", i + 1, "message", "列数不足"));
                    continue;
                }
                String studentNo = cols[0].trim();
                Map<String, Object> student = support.first(
                        "SELECT id FROM base_student WHERE deleted=0 AND student_no=?", studentNo);
                if (student == null) {
                    errors.add(Map.of("line", i + 1, "message", "学号不存在: " + studentNo));
                    continue;
                }
                Long studentId = support.asLong(student.get("id"), 0L);
                String type = cols[1].trim();
                String name = cols[2].trim();
                String dateText = cols[3].trim();
                LocalDate date = null;
                try {
                    if (!dateText.isEmpty()) {
                        date = support.date(dateText);
                    }
                } catch (Exception e) {
                    errors.add(Map.of("line", i + 1, "message", "日期格式错误: " + dateText));
                    continue;
                }
                BigDecimal score = cols.length > 4 && !cols[4].trim().isEmpty()
                        ? new BigDecimal(cols[4].trim()) : null;
                String level = cols.length > 5 ? cols[5].trim() : null;
                String certNo = cols.length > 6 ? cols[6].trim() : null;
                Map<String, Object> existing = support.first(
                        "SELECT id FROM exam_unified_score WHERE deleted=0 AND student_id=? AND exam_type=? "
                                + "AND exam_name=? AND (exam_date=? OR (exam_date IS NULL AND ? IS NULL))",
                        studentId, type, name, date, date);
                ExamUnifiedScore entity;
                if (existing == null) {
                    entity = new ExamUnifiedScore();
                    entity.setStudentId(studentId);
                    entity.setExamType(type);
                    entity.setExamName(name);
                    entity.setExamDate(date);
                    entity.setSource("IMPORT");
                    entity.setStatus("VALID");
                } else {
                    entity = scoreMapper.selectById(support.asLong(existing.get("id"), 0L));
                    updated++;
                }
                entity.setScore(score);
                entity.setLevelResult(level);
                entity.setCertificateNo(certNo);
                if (entity.getId() == null) {
                    scoreMapper.insert(entity);
                } else {
                    scoreMapper.updateById(entity);
                }
                success++;
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.BIZ_RULE, "CSV 解析失败：" + e.getMessage());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", success);
        result.put("updated", updated);
        result.put("errors", errors);
        return result;
    }

    public List<Map<String, Object>> myScores(Long studentId) {
        return support.list(
                "SELECT id,exam_type AS examType,exam_name AS examName,DATE_FORMAT(exam_date,'%Y-%m-%d') examDate,"
                        + "score,level_result AS levelResult,certificate_no AS certificateNo,status "
                        + "FROM exam_unified_score WHERE deleted=0 AND student_id=? ORDER BY exam_date DESC,id DESC",
                studentId);
    }

    public String exportCsv(String examType) {
        StringBuilder where = new StringBuilder(" WHERE u.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (examType != null && !examType.isBlank()) {
            where.append(" AND u.exam_type=? ");
            args.add(examType);
        }
        List<Map<String, Object>> rows = support.list(
                "SELECT st.student_no,u.exam_type,u.exam_name,DATE_FORMAT(u.exam_date,'%Y-%m-%d') exam_date,"
                        + "u.score,u.level_result,u.certificate_no FROM exam_unified_score u "
                        + "JOIN base_student st ON st.id=u.student_id " + where + " ORDER BY st.student_no",
                args.toArray());
        StringBuilder sb = new StringBuilder("\uFEFF学号,考试类型,考试名称,考试日期,分数,等级,证书编号\n");
        for (Map<String, Object> row : rows) {
            sb.append(csv(row.get("student_no"))).append(',').append(csv(row.get("exam_type"))).append(',')
                    .append(csv(row.get("exam_name"))).append(',').append(csv(row.get("exam_date"))).append(',')
                    .append(csv(row.get("score"))).append(',').append(csv(row.get("level_result"))).append(',')
                    .append(csv(row.get("certificate_no"))).append('\n');
        }
        return sb.toString();
    }

    private String csv(Object value) {
        String s = support.str(value);
        return '"' + s.replace("\"", "\"\"") + '"';
    }
}