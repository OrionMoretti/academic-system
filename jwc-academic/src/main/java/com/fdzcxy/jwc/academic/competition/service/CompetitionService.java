package com.fdzcxy.jwc.academic.competition.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.competition.dto.CompetitionDtos;
import com.fdzcxy.jwc.academic.competition.entity.CompCompetition;
import com.fdzcxy.jwc.academic.competition.entity.CompRegistration;
import com.fdzcxy.jwc.academic.competition.mapper.CompCompetitionMapper;
import com.fdzcxy.jwc.academic.competition.mapper.CompRegistrationMapper;
import com.fdzcxy.jwc.academic.competition.support.CompetitionSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 竞赛项目、报名、审核与查询。
 */
@Service
public class CompetitionService {

    private static final Set<String> TYPES = Set.of("COLLEGE", "MATH_MODEL", "DISCIPLINE", "OTHER");
    private static final Set<String> LEVELS = Set.of("SCHOOL", "PROVINCIAL", "NATIONAL");
    private static final Set<String> STATUSES = Set.of("DRAFT", "PUBLISHED", "SIGNING", "CLOSED", "FINISHED");

    private final JdbcTemplate jdbc;
    private final CompetitionSupport support;
    private final CompCompetitionMapper competitionMapper;
    private final CompRegistrationMapper registrationMapper;

    public CompetitionService(JdbcTemplate jdbc, CompetitionSupport support,
                              CompCompetitionMapper competitionMapper,
                              CompRegistrationMapper registrationMapper) {
        this.jdbc = jdbc;
        this.support = support;
        this.competitionMapper = competitionMapper;
        this.registrationMapper = registrationMapper;
    }

    public PageResult<Map<String, Object>> page(String keyword, String type, String level, String status,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE c.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (c.competition_name LIKE ? OR c.competition_code LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (type != null && !type.isBlank()) {
            where.append(" AND c.competition_type=? ");
            args.add(type);
        }
        if (level != null && !level.isBlank()) {
            where.append(" AND c.level=? ");
            args.add(level);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND c.status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(*) FROM comp_competition c" + where;
        String data = "SELECT c.id,c.competition_code,c.competition_name,c.competition_type,c.level,c.organizer," +
                "c.sign_start_time,c.sign_end_time,c.competition_date,c.status,c.description,c.attachment_file_id,c.remark," +
                "(SELECT COUNT(*) FROM comp_registration r WHERE r.deleted=0 AND r.competition_id=c.id AND r.status='APPROVED') AS approved_count," +
                "(SELECT COUNT(*) FROM comp_award a WHERE a.deleted=0 AND a.competition_id=c.id AND a.status='APPROVED') AS award_count " +
                "FROM comp_competition c" + where + " ORDER BY c.sign_end_time DESC, c.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, args, pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = competitionRow(id);
        Map<String, Object> result = support.camel(row);
        result.put("statistics", statistics(id));
        return result;
    }

    @Transactional
    public Long create(CompetitionDtos.CompetitionSaveDTO dto) {
        validate(dto);
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_competition WHERE deleted=0 AND competition_code=?",
                Long.class, dto.getCompetitionCode());
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "竞赛代码已存在");
        }
        CompCompetition entity = new CompCompetition();
        copy(dto, entity);
        entity.setStatus("DRAFT");
        competitionMapper.insert(entity);
        return entity.getId();
    }

    @Transactional
    public void update(Long id, CompetitionDtos.CompetitionSaveDTO dto) {
        CompCompetition entity = competitionMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        if (!"DRAFT".equals(entity.getStatus()) && !"PUBLISHED".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.COMPETITION_STATUS_INVALID);
        }
        if ("PUBLISHED".equals(entity.getStatus())
                && entity.getSignStartTime() != null
                && entity.getSignStartTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.COMPETITION_STATUS_INVALID, "报名已开始，不能修改竞赛");
        }
        validate(dto);
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_competition WHERE deleted=0 AND competition_code=? AND id<>?",
                Long.class, dto.getCompetitionCode(), id);
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "竞赛代码已存在");
        }
        copy(dto, entity);
        competitionMapper.updateById(entity);
    }

    @Transactional
    public void delete(Long id) {
        CompCompetition entity = competitionMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        if (!"DRAFT".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.COMPETITION_DELETE_FORBIDDEN);
        }
        competitionMapper.deleteById(id);
    }

    @Transactional
    public void publish(Long id) {
        CompCompetition entity = competitionMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        if (!"DRAFT".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.COMPETITION_STATUS_INVALID);
        }
        if (entity.getSignStartTime() == null || entity.getSignEndTime() == null
                || !entity.getSignStartTime().isBefore(entity.getSignEndTime())) {
            throw new BizException(ErrorCode.COMPETITION_SIGN_WINDOW, "报名开始时间必须早于结束时间");
        }
        if (entity.getCompetitionDate() != null
                && entity.getCompetitionDate().atStartOfDay().isBefore(entity.getSignEndTime())) {
            throw new BizException(ErrorCode.COMPETITION_SIGN_WINDOW, "比赛日期不能早于报名结束时间");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(entity.getSignStartTime())) {
            entity.setStatus("PUBLISHED");
        } else if (now.isBefore(entity.getSignEndTime())) {
            entity.setStatus("SIGNING");
        } else {
            entity.setStatus("CLOSED");
        }
        competitionMapper.updateById(entity);
    }

    @Transactional
    public void close(Long id) {
        CompCompetition entity = competitionMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        if (!"PUBLISHED".equals(entity.getStatus()) && !"SIGNING".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.COMPETITION_STATUS_INVALID);
        }
        entity.setStatus("CLOSED");
        competitionMapper.updateById(entity);
    }

    @Transactional
    public void finish(Long id) {
        CompCompetition entity = competitionMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        if (!"CLOSED".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.COMPETITION_STATUS_INVALID);
        }
        entity.setStatus("FINISHED");
        competitionMapper.updateById(entity);
    }

    public Map<String, Object> options() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("competitionTypes", List.of(
                Map.of("value", "COLLEGE", "label", "学院竞赛"),
                Map.of("value", "MATH_MODEL", "label", "数学建模竞赛"),
                Map.of("value", "DISCIPLINE", "label", "学科竞赛"),
                Map.of("value", "OTHER", "label", "其他竞赛")));
        result.put("levels", List.of(
                Map.of("value", "SCHOOL", "label", "校级"),
                Map.of("value", "PROVINCIAL", "label", "省级"),
                Map.of("value", "NATIONAL", "label", "国家级")));
        result.put("awardLevels", List.of(
                Map.of("value", "FIRST", "label", "一等奖"),
                Map.of("value", "SECOND", "label", "二等奖"),
                Map.of("value", "THIRD", "label", "三等奖"),
                Map.of("value", "EXCELLENT", "label", "优秀奖")));
        result.put("statuses", List.of(
                Map.of("value", "DRAFT", "label", "草稿"),
                Map.of("value", "PUBLISHED", "label", "已发布"),
                Map.of("value", "SIGNING", "label", "报名中"),
                Map.of("value", "CLOSED", "label", "已截止"),
                Map.of("value", "FINISHED", "label", "已结束")));
        return result;
    }

    public Map<String, Object> eligible(Long competitionId) {
        CompCompetition competition = competitionMapper.selectById(competitionId);
        if (competition == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        Long studentId = support.currentStudentId();
        Map<String, Object> result = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now();
        boolean inWindow = ("PUBLISHED".equals(competition.getStatus()) || "SIGNING".equals(competition.getStatus()))
                && competition.getSignStartTime() != null && competition.getSignEndTime() != null
                && !now.isBefore(competition.getSignStartTime()) && !now.isAfter(competition.getSignEndTime());
        result.put("competitionId", competitionId);
        result.put("status", competition.getStatus());
        result.put("inWindow", inWindow);
        long registered = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_registration WHERE deleted=0 AND competition_id=? AND student_id=?",
                Long.class, competitionId, studentId);
        long awarded = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_award WHERE deleted=0 AND competition_id=? AND student_id=?",
                Long.class, competitionId, studentId);
        boolean eligible = inWindow && registered == 0 && awarded == 0;
        result.put("registered", registered);
        result.put("awarded", awarded);
        result.put("eligible", eligible);
        if (!inWindow) {
            result.put("reason", "当前不在竞赛报名时间内");
        } else if (registered > 0) {
            result.put("reason", "已报名该竞赛，不能重复报名");
        } else if (awarded > 0) {
            result.put("reason", "该竞赛已登记获奖");
        }
        return result;
    }

    public PageResult<Map<String, Object>> registrations(Long competitionId, String keyword, String status,
                                                          long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE r.deleted=0 AND r.competition_id=? ");
        List<Object> args = new ArrayList<>();
        args.add(competitionId);
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (s.student_no LIKE ? OR s.student_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND r.status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(*) FROM comp_registration r JOIN base_student s ON s.id=r.student_id" + where;
        String data = "SELECT r.id,r.competition_id,r.student_id,r.team_name,r.team_role,r.advisor_teacher_id," +
                "r.contact_phone,r.status,r.apply_time,r.audit_by,r.audit_time,r.remark," +
                "s.student_no,s.student_name,s.class_id,cl.class_name," +
                "t.teacher_name AS advisor_teacher_name " +
                "FROM comp_registration r " +
                "JOIN base_student s ON s.id=r.student_id " +
                "LEFT JOIN base_class cl ON cl.id=s.class_id " +
                "LEFT JOIN base_teacher t ON t.id=r.advisor_teacher_id" + where +
                " ORDER BY r.apply_time DESC, r.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, args, pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    @Transactional
    public Map<String, Object> register(Long competitionId, CompetitionDtos.RegistrationSaveDTO dto) {
        CompCompetition competition = competitionMapper.selectById(competitionId);
        if (competition == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        if (!"PUBLISHED".equals(competition.getStatus()) && !"SIGNING".equals(competition.getStatus())) {
            throw new BizException(ErrorCode.COMPETITION_STATUS_INVALID);
        }
        if (competition.getSignStartTime() == null || competition.getSignEndTime() == null
                || now.isBefore(competition.getSignStartTime()) || now.isAfter(competition.getSignEndTime())) {
            throw new BizException(ErrorCode.COMPETITION_SIGN_WINDOW);
        }
        Long studentId = support.currentStudentId();
        List<CompRegistration> existing = registrationMapper.selectList(
                new LambdaQueryWrapper<CompRegistration>()
                        .eq(CompRegistration::getCompetitionId, competitionId)
                        .eq(CompRegistration::getStudentId, studentId));
        CompRegistration entity;
        if (!existing.isEmpty()) {
            entity = existing.get(0);
            if (!"CANCELED".equals(entity.getStatus())) {
                throw new BizException(ErrorCode.COMPETITION_REGISTERED);
            }
            entity.setStatus("PENDING");
            entity.setApplyTime(now);
            entity.setAuditBy(null);
            entity.setAuditTime(null);
        } else {
            entity = new CompRegistration();
            entity.setCompetitionId(competitionId);
            entity.setStudentId(studentId);
            entity.setApplyTime(now);
        }
        entity.setTeamName(dto.getTeamName());
        entity.setTeamRole(dto.getTeamRole() == null || dto.getTeamRole().isBlank()
                ? (dto.getTeamName() == null || dto.getTeamName().isBlank() ? "INDIVIDUAL" : "MEMBER")
                : dto.getTeamRole());
        entity.setAdvisorTeacherId(dto.getAdvisorTeacherId());
        entity.setContactPhone(dto.getContactPhone());
        entity.setRemark(dto.getRemark());
        if (entity.getId() == null) {
            registrationMapper.insert(entity);
        } else {
            registrationMapper.updateById(entity);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", entity.getId());
        result.put("status", entity.getStatus());
        return result;
    }

    @Transactional
    public void cancelRegistration(Long registrationId) {
        CompRegistration entity = registrationMapper.selectById(registrationId);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_REGISTRATION_NOT_FOUND);
        }
        if (!support.currentStudentId().equals(entity.getStudentId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"PENDING".equals(entity.getStatus()) && !"APPROVED".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID);
        }
        CompCompetition competition = competitionMapper.selectById(entity.getCompetitionId());
        if (competition == null || competition.getSignEndTime() == null
                || LocalDateTime.now().isAfter(competition.getSignEndTime())) {
            throw new BizException(ErrorCode.COMPETITION_SIGN_WINDOW, "报名已截止，不能取消");
        }
        entity.setStatus("CANCELED");
        registrationMapper.updateById(entity);
    }

    @Transactional
    public void auditRegistration(Long registrationId, CompetitionDtos.DecisionDTO dto) {
        CompRegistration entity = registrationMapper.selectById(registrationId);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_REGISTRATION_NOT_FOUND);
        }
        if (!"PENDING".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.REGISTRATION_STATUS_INVALID);
        }
        entity.setStatus("APPROVE".equals(dto.getDecision()) ? "APPROVED" : "REJECTED");
        entity.setAuditBy(support.currentUserId());
        entity.setAuditTime(LocalDateTime.now());
        if (dto.getComment() != null) {
            entity.setRemark(dto.getComment());
        }
        registrationMapper.updateById(entity);
    }

    public Map<String, Object> registrationDetail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT r.*, s.student_no, s.student_name, c.competition_name, c.competition_code " +
                        "FROM comp_registration r JOIN base_student s ON s.id=r.student_id " +
                        "JOIN comp_competition c ON c.id=r.competition_id WHERE r.deleted=0 AND r.id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.COMPETITION_REGISTRATION_NOT_FOUND);
        }
        return support.camel(rows.get(0));
    }

    public PageResult<Map<String, Object>> myRegistrations(long pageNum, long pageSize) {
        Long studentId = support.currentStudentId();
        String count = "SELECT COUNT(*) FROM comp_registration r WHERE r.deleted=0 AND r.student_id=?";
        String data = "SELECT r.id,r.competition_id,r.student_id,r.team_name,r.team_role,r.advisor_teacher_id," +
                "r.contact_phone,r.status,r.apply_time,r.audit_time,r.remark," +
                "c.competition_code,c.competition_name,c.competition_type,c.level,c.competition_date,c.status AS competition_status " +
                "FROM comp_registration r JOIN comp_competition c ON c.id=r.competition_id " +
                "WHERE r.deleted=0 AND r.student_id=? ORDER BY r.apply_time DESC, r.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, List.of(studentId), pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    public Map<String, Object> statistics(Long competitionId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("competitionId", competitionId);
        result.put("registrationCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_registration WHERE deleted=0 AND competition_id=?", Long.class, competitionId));
        result.put("approvedCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_registration WHERE deleted=0 AND competition_id=? AND status='APPROVED'",
                Long.class, competitionId));
        result.put("pendingCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_registration WHERE deleted=0 AND competition_id=? AND status='PENDING'",
                Long.class, competitionId));
        result.put("awardCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_award WHERE deleted=0 AND competition_id=? AND status='APPROVED'",
                Long.class, competitionId));
        return result;
    }

    public Map<String, Object> competitionRow(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM comp_competition WHERE deleted=0 AND id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        return rows.get(0);
    }

    public Map<String, Object> competitionBase(Long id) {
        Map<String, Object> row = competitionRow(id);
        return support.camel(row);
    }

    public Map<String, Object> listMyAwards(long pageNum, long pageSize) {
        Long studentId = support.currentStudentId();
        String count = "SELECT COUNT(*) FROM comp_award a WHERE a.deleted=0 AND a.student_id=?";
        String data = "SELECT a.id,a.competition_id,a.student_id,a.award_level,a.award_name,a.award_date," +
                "a.certificate_no,a.status,a.audit_time,a.remark,c.competition_code,c.competition_name," +
                "c.competition_type,c.level " +
                "FROM comp_award a JOIN comp_competition c ON c.id=a.competition_id " +
                "WHERE a.deleted=0 AND a.student_id=? ORDER BY a.award_date DESC, a.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, List.of(studentId), pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return Map.of("page", result, "credits", myCredits(studentId));
    }

    public PageResult<Map<String, Object>> myCredits(Long studentId) {
        String count = "SELECT COUNT(*) FROM stu_credit_recognition WHERE deleted=0 AND student_id=? AND source_type='COMPETITION'";
        String data = "SELECT r.id,r.student_id,r.source_ref_id,r.category_id,r.credits,r.title,r.recognition_term_id," +
                "r.status,r.remark,c.category_name " +
                "FROM stu_credit_recognition r LEFT JOIN base_course_category c ON c.id=r.category_id " +
                "WHERE r.deleted=0 AND r.student_id=? AND r.source_type='COMPETITION' ORDER BY r.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, List.of(studentId), 1, 100);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    public PageResult<Map<String, Object>> myCreditsPage(long pageNum, long pageSize) {
        Long studentId = support.currentStudentId();
        String count = "SELECT COUNT(*) FROM stu_credit_recognition WHERE deleted=0 AND student_id=? AND source_type='COMPETITION'";
        String data = "SELECT r.id,r.student_id,r.source_ref_id,r.category_id,r.credits,r.title,r.recognition_term_id," +
                "r.status,r.remark,c.category_name " +
                "FROM stu_credit_recognition r LEFT JOIN base_course_category c ON c.id=r.category_id " +
                "WHERE r.deleted=0 AND r.student_id=? AND r.source_type='COMPETITION' ORDER BY r.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, List.of(studentId), pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    public Map<String, Object> myAwardsPayload(long pageNum, long pageSize) {
        return listMyAwards(pageNum, pageSize);
    }

    private void validate(CompetitionDtos.CompetitionSaveDTO dto) {
        if (!TYPES.contains(dto.getCompetitionType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "竞赛类型不合法");
        }
        if (!LEVELS.contains(dto.getLevel())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "竞赛级别不合法");
        }
        if (dto.getSignStartTime() == null || dto.getSignEndTime() == null
                || !dto.getSignStartTime().isBefore(dto.getSignEndTime())) {
            throw new BizException(ErrorCode.COMPETITION_SIGN_WINDOW, "报名开始时间必须早于结束时间");
        }
        if (dto.getCompetitionDate() != null
                && dto.getCompetitionDate().isBefore(dto.getSignEndTime().toLocalDate())) {
            throw new BizException(ErrorCode.COMPETITION_SIGN_WINDOW, "比赛日期不能早于报名结束日期");
        }
    }

    private void copy(CompetitionDtos.CompetitionSaveDTO dto, CompCompetition entity) {
        entity.setCompetitionCode(dto.getCompetitionCode());
        entity.setCompetitionName(dto.getCompetitionName());
        entity.setCompetitionType(dto.getCompetitionType());
        entity.setLevel(dto.getLevel());
        entity.setOrganizer(dto.getOrganizer());
        entity.setSignStartTime(dto.getSignStartTime());
        entity.setSignEndTime(dto.getSignEndTime());
        entity.setCompetitionDate(dto.getCompetitionDate());
        entity.setDescription(dto.getDescription());
        entity.setAttachmentFileId(dto.getAttachmentFileId());
        entity.setRemark(dto.getRemark());
    }

    public List<Map<String, Object>> statusOptions() {
        return List.of(
                Map.of("value", "DRAFT", "label", "草稿"),
                Map.of("value", "PUBLISHED", "label", "已发布"),
                Map.of("value", "SIGNING", "label", "报名中"),
                Map.of("value", "CLOSED", "label", "已截止"),
                Map.of("value", "FINISHED", "label", "已结束"));
    }

    public boolean validStatus(String status) {
        return STATUSES.contains(status);
    }

    public LocalDate today() {
        return LocalDate.now();
    }
}