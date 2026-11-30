package com.fdzcxy.jwc.academic.competition.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.competition.dto.CompetitionDtos;
import com.fdzcxy.jwc.academic.competition.entity.CompAward;
import com.fdzcxy.jwc.academic.competition.entity.CompCreditRule;
import com.fdzcxy.jwc.academic.competition.entity.CompRegistration;
import com.fdzcxy.jwc.academic.competition.mapper.CompAwardMapper;
import com.fdzcxy.jwc.academic.competition.mapper.CompCompetitionMapper;
import com.fdzcxy.jwc.academic.competition.mapper.CompCreditRuleMapper;
import com.fdzcxy.jwc.academic.competition.mapper.CompRegistrationMapper;
import com.fdzcxy.jwc.academic.competition.support.CompetitionSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 竞赛获奖登记、审核与创新创业学分折算。
 */
@Service
public class CompetitionAwardService {

    private final JdbcTemplate jdbc;
    private final CompetitionSupport support;
    private final CompAwardMapper awardMapper;
    private final CompCreditRuleMapper ruleMapper;
    private final CompRegistrationMapper registrationMapper;
    private final CompCompetitionMapper competitionMapper;

    public CompetitionAwardService(JdbcTemplate jdbc, CompetitionSupport support,
                                   CompAwardMapper awardMapper, CompCreditRuleMapper ruleMapper,
                                   CompRegistrationMapper registrationMapper,
                                   CompCompetitionMapper competitionMapper) {
        this.jdbc = jdbc;
        this.support = support;
        this.awardMapper = awardMapper;
        this.ruleMapper = ruleMapper;
        this.registrationMapper = registrationMapper;
        this.competitionMapper = competitionMapper;
    }

    public PageResult<Map<String, Object>> page(String keyword, Long competitionId, String status,
                                                 long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE a.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (competitionId != null) {
            where.append(" AND a.competition_id=? ");
            args.add(competitionId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND a.status=? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (s.student_no LIKE ? OR s.student_name LIKE ? OR a.award_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String count = "SELECT COUNT(*) FROM comp_award a JOIN base_student s ON s.id=a.student_id" + where;
        String data = "SELECT a.id,a.competition_id,a.student_id,a.registration_id,a.award_level,a.award_name," +
                "a.award_date,a.certificate_no,a.certificate_file_id,a.status,a.audit_by,a.audit_time,a.remark," +
                "s.student_no,s.student_name,cl.class_name,c.competition_code,c.competition_name," +
                "c.competition_type,c.level " +
                "FROM comp_award a JOIN base_student s ON s.id=a.student_id " +
                "JOIN comp_competition c ON c.id=a.competition_id " +
                "LEFT JOIN base_class cl ON cl.id=s.class_id" + where + " ORDER BY a.award_date DESC, a.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, args, pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT a.*, s.student_no, s.student_name, c.competition_name, c.competition_code, " +
                        "c.competition_type, c.level, r.team_name, r.team_role " +
                        "FROM comp_award a JOIN base_student s ON s.id=a.student_id " +
                        "JOIN comp_competition c ON c.id=a.competition_id " +
                        "LEFT JOIN comp_registration r ON r.id=a.registration_id " +
                        "WHERE a.deleted=0 AND a.id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.COMPETITION_AWARD_NOT_FOUND);
        }
        Map<String, Object> result = support.camel(rows.get(0));
        result.put("credit", awardCredit(id));
        return result;
    }

    @Transactional
    public Long create(CompetitionDtos.AwardSaveDTO dto) {
        if (competitionMapper.selectById(dto.getCompetitionId()) == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        Long studentCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_student WHERE deleted=0 AND id=?", Long.class, dto.getStudentId());
        if (studentCount == null || studentCount == 0) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        Long registrationId = dto.getRegistrationId();
        if (registrationId == null) {
            List<Long> ids = jdbc.queryForList(
                    "SELECT id FROM comp_registration WHERE deleted=0 AND competition_id=? AND student_id=? " +
                            "AND status='APPROVED' ORDER BY id DESC LIMIT 1",
                    Long.class, dto.getCompetitionId(), dto.getStudentId());
            registrationId = ids.isEmpty() ? null : ids.get(0);
        }
        if (registrationId == null) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_APPROVED);
        }
        CompRegistration registration = registrationMapper.selectById(registrationId);
        if (registration == null || !"APPROVED".equals(registration.getStatus())) {
            throw new BizException(ErrorCode.REGISTRATION_NOT_APPROVED);
        }
        Long duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_award WHERE deleted=0 AND competition_id=? AND student_id=? " +
                        "AND status<>'REJECTED'", Long.class, dto.getCompetitionId(), dto.getStudentId());
        if (duplicate != null && duplicate > 0) {
            throw new BizException(ErrorCode.AWARD_DUPLICATE);
        }
        CompAward entity = new CompAward();
        entity.setCompetitionId(dto.getCompetitionId());
        entity.setStudentId(dto.getStudentId());
        entity.setRegistrationId(registrationId);
        entity.setAwardLevel(dto.getAwardLevel());
        entity.setAwardName(dto.getAwardName());
        entity.setAwardDate(dto.getAwardDate() == null ? LocalDate.now() : dto.getAwardDate());
        entity.setCertificateNo(dto.getCertificateNo());
        entity.setCertificateFileId(dto.getCertificateFileId());
        entity.setStatus("PENDING");
        entity.setRemark(dto.getRemark());
        awardMapper.insert(entity);
        return entity.getId();
    }

    @Transactional
    public Map<String, Object> audit(Long id, CompetitionDtos.DecisionDTO dto) {
        CompAward award = awardMapper.selectById(id);
        if (award == null) {
            throw new BizException(ErrorCode.COMPETITION_AWARD_NOT_FOUND);
        }
        if (!"PENDING".equals(award.getStatus())) {
            throw new BizException(ErrorCode.AWARD_STATUS_INVALID);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        if ("APPROVE".equals(dto.getDecision())) {
            award.setStatus("APPROVED");
            award.setAuditBy(support.currentUserId());
            award.setAuditTime(LocalDateTime.now());
            if (dto.getComment() != null) {
                award.setRemark(dto.getComment());
            }
            awardMapper.updateById(award);
            result.putAll(convert(id));
        } else {
            award.setStatus("REJECTED");
            award.setAuditBy(support.currentUserId());
            award.setAuditTime(LocalDateTime.now());
            if (dto.getComment() != null) {
                award.setRemark(dto.getComment());
            }
            awardMapper.updateById(award);
            result.put("creditGenerated", false);
        }
        result.put("status", award.getStatus());
        return result;
    }

    /**
     * 补折算：已审核通过的获奖按最新规则生成认定，按 source_ref_id 幂等。
     */
    @Transactional
    public Map<String, Object> convert(Long awardId) {
        CompAward award = awardMapper.selectById(awardId);
        if (award == null) {
            throw new BizException(ErrorCode.COMPETITION_AWARD_NOT_FOUND);
        }
        if (!"APPROVED".equals(award.getStatus())) {
            throw new BizException(ErrorCode.AWARD_STATUS_INVALID, "只有审核通过的获奖可以折算学分");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("awardId", awardId);
        Map<String, Object> competition = queryCompetition(award.getCompetitionId());
        if (competition == null) {
            throw new BizException(ErrorCode.COMPETITION_NOT_FOUND);
        }
        int year = award.getAwardDate() == null ? LocalDate.now().getYear() : award.getAwardDate().getYear();
        Map<String, Object> rule = findRule(
                support.str(competition.get("competition_type")),
                support.str(competition.get("level")),
                award.getAwardLevel(), year);
        if (rule == null) {
            result.put("creditGenerated", false);
            result.put("message", "未匹配到折算规则，获奖保留但不生成认定学分");
            return result;
        }
        List<Long> existing = jdbc.queryForList(
                "SELECT id FROM stu_credit_recognition WHERE deleted=0 AND source_type='COMPETITION' " +
                        "AND source_ref_type='COMP_AWARD' AND source_ref_id=? LIMIT 1",
                Long.class, awardId);
        if (!existing.isEmpty()) {
            result.put("creditGenerated", true);
            result.put("recognitionId", existing.get(0));
            result.put("idempotent", true);
            return result;
        }
        Long ruleId = support.asLong(rule.get("id"));
        Long categoryId = support.asLong(rule.get("category_id"));
        BigDecimal credit = rule.get("credit") instanceof BigDecimal b ? b : new BigDecimal(rule.get("credit").toString());
        Long termId = support.currentTermId();
        String title = competition.get("competition_name") + " - " +
                (award.getAwardName() == null || award.getAwardName().isBlank()
                        ? awardLevelLabel(award.getAwardLevel()) : award.getAwardName());
        String remark = "竞赛获奖自动认定，RULE#" + ruleId;
        jdbc.update("INSERT INTO stu_credit_recognition(student_id,source_type,source_ref_type,source_ref_id," +
                        "course_id,category_id,credits,title,recognition_term_id,status,wf_instance_id,remark," +
                        "create_time,update_time,deleted) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,NOW(),NOW(),0)",
                award.getStudentId(), "COMPETITION", "COMP_AWARD", awardId, null,
                categoryId, credit, title, termId, "APPROVED", null, remark);
        Long recognitionId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        result.put("creditGenerated", true);
        result.put("recognitionId", recognitionId);
        result.put("credit", credit);
        result.put("categoryId", categoryId);
        result.put("ruleId", ruleId);
        return result;
    }

    public Map<String, Object> calculate(String competitionType, String competitionLevel,
                                         String awardLevel, Integer year) {
        int effectiveYear = year == null ? LocalDate.now().getYear() : year;
        Map<String, Object> rule = findRule(competitionType, competitionLevel, awardLevel, effectiveYear);
        Map<String, Object> result = new LinkedHashMap<>();
        if (rule == null) {
            result.put("matched", false);
            result.put("message", "未匹配到折算规则");
            return result;
        }
        result.put("matched", true);
        result.put("ruleId", rule.get("id"));
        result.put("categoryId", rule.get("category_id"));
        result.put("categoryName", rule.get("category_name"));
        result.put("credit", rule.get("credit"));
        result.put("effectiveYear", rule.get("effective_year"));
        return result;
    }

    public PageResult<Map<String, Object>> pageRules(String competitionType, Integer status,
                                                      long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE r.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (competitionType != null && !competitionType.isBlank()) {
            where.append(" AND r.competition_type=? ");
            args.add(competitionType);
        }
        if (status != null) {
            where.append(" AND r.status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(*) FROM comp_credit_rule r" + where;
        String data = "SELECT r.*, c.category_name FROM comp_credit_rule r " +
                "LEFT JOIN base_course_category c ON c.id=r.category_id" + where +
                " ORDER BY r.effective_year DESC, r.id DESC";
        PageResult<Map<String, Object>> result = support.page(count, data, args, pageNum, pageSize);
        result.setRecords(result.getRecords().stream().map(support::camel).toList());
        return result;
    }

    @Transactional
    public Long createRule(CompetitionDtos.RuleSaveDTO dto) {
        validateRule(dto);
        Long duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_credit_rule WHERE deleted=0 AND competition_type=? " +
                        "AND competition_level=? AND award_level=? AND effective_year=?",
                Long.class, dto.getCompetitionType(), dto.getCompetitionLevel(),
                dto.getAwardLevel(), dto.getEffectiveYear());
        if (duplicate != null && duplicate > 0) {
            throw new BizException(ErrorCode.CREDIT_RULE_DUPLICATE);
        }
        CompCreditRule entity = new CompCreditRule();
        copyRule(dto, entity);
        ruleMapper.insert(entity);
        return entity.getId();
    }

    @Transactional
    public void updateRule(Long id, CompetitionDtos.RuleSaveDTO dto) {
        CompCreditRule entity = ruleMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_RULE_NOT_FOUND);
        }
        validateRule(dto);
        Long duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM comp_credit_rule WHERE deleted=0 AND competition_type=? " +
                        "AND competition_level=? AND award_level=? AND effective_year=? AND id<>?",
                Long.class, dto.getCompetitionType(), dto.getCompetitionLevel(),
                dto.getAwardLevel(), dto.getEffectiveYear(), id);
        if (duplicate != null && duplicate > 0) {
            throw new BizException(ErrorCode.CREDIT_RULE_DUPLICATE);
        }
        copyRule(dto, entity);
        ruleMapper.updateById(entity);
    }

    @Transactional
    public void deleteRule(Long id) {
        CompCreditRule entity = ruleMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.COMPETITION_RULE_NOT_FOUND);
        }
        Long referenced = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stu_credit_recognition WHERE deleted=0 AND source_type='COMPETITION' " +
                        "AND remark LIKE ?", Long.class, "%RULE#" + id + "%");
        if (referenced != null && referenced > 0) {
            throw new BizException(ErrorCode.CREDIT_RULE_REFERENCED);
        }
        ruleMapper.deleteById(id);
    }

    public Map<String, Object> ruleOptions() {
        List<Map<String, Object>> categories = jdbc.queryForList(
                "SELECT id, category_code AS categoryCode, category_name AS categoryName " +
                        "FROM base_course_category WHERE deleted=0 AND status=1 ORDER BY sort_no, id");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("categories", categories);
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
        return result;
    }

    private Map<String, Object> queryCompetition(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM comp_competition WHERE deleted=0 AND id=?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Map<String, Object> findRule(String type, String level, String awardLevel, int year) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT r.*, c.category_name FROM comp_credit_rule r " +
                        "LEFT JOIN base_course_category c ON c.id=r.category_id " +
                        "WHERE r.deleted=0 AND r.status=1 AND r.competition_type=? " +
                        "AND r.competition_level=? AND r.award_level=? AND r.effective_year<=? " +
                        "ORDER BY r.effective_year DESC, r.id DESC LIMIT 1",
                type, level, awardLevel, year);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Map<String, Object> awardCredit(Long awardId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, credits, category_id, title, status FROM stu_credit_recognition " +
                        "WHERE deleted=0 AND source_type='COMPETITION' AND source_ref_type='COMP_AWARD' " +
                        "AND source_ref_id=? LIMIT 1", awardId);
        return rows.isEmpty() ? null : support.camel(rows.get(0));
    }

    private void validateRule(CompetitionDtos.RuleSaveDTO dto) {
        if (dto.getCredit() == null || dto.getCredit().compareTo(new BigDecimal("0.5")) < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "折算学分不能小于0.5");
        }
        if (dto.getCredit().remainder(new BigDecimal("0.5")).compareTo(BigDecimal.ZERO) != 0) {
            throw new BizException(ErrorCode.CREDIT_STEP);
        }
    }

    private void copyRule(CompetitionDtos.RuleSaveDTO dto, CompCreditRule entity) {
        entity.setCompetitionType(dto.getCompetitionType());
        entity.setCompetitionLevel(dto.getCompetitionLevel());
        entity.setAwardLevel(dto.getAwardLevel());
        entity.setCategoryId(dto.getCategoryId());
        entity.setCredit(dto.getCredit());
        entity.setEffectiveYear(dto.getEffectiveYear());
        entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        entity.setRemark(dto.getRemark());
    }

    private String awardLevelLabel(String level) {
        return switch (level == null ? "" : level) {
            case "FIRST" -> "一等奖";
            case "SECOND" -> "二等奖";
            case "THIRD" -> "三等奖";
            case "EXCELLENT" -> "优秀奖";
            default -> level;
        };
    }
}