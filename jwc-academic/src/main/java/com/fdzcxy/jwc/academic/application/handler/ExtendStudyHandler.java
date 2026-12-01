package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.ExtendStudyDTO;
import com.fdzcxy.jwc.academic.application.entity.AppExtendStudy;
import com.fdzcxy.jwc.academic.application.mapper.AppExtendStudyApplyMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 延长修读申请，通过后写回 base_student.max_study_end_date。 */
@Component
public class ExtendStudyHandler extends AbstractApplicationHandler<AppExtendStudy> {

    private final AppExtendStudyApplyMapper mapper;

    public ExtendStudyHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                              BankCrypto bankCrypto, AppExtendStudyApplyMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "EXTEND_STUDY";
    }

    @Override
    public String displayName() {
        return "延长修读申请";
    }

    @Override
    public String tableName() {
        return "app_extend_study";
    }

    @Override
    public Class<?> dtoClass() {
        return ExtendStudyDTO.class;
    }

    @Override
    public AppExtendStudy newForm() {
        return new AppExtendStudy();
    }

    @Override
    protected BaseMapper<AppExtendStudy> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppExtendStudy form, Object dto, Map<String, Object> student) {
        ExtendStudyDTO input = (ExtendStudyDTO) dto;
        if (input.getRequestedEndDate() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "申请延长截止日期不能为空");
        }
        String extendType = input.getExtendType() == null ? "MAIN" : input.getExtendType().toUpperCase();
        if (!List.of("MAIN", "MINOR").contains(extendType)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "延长类型必须为 MAIN/MINOR");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT max_study_end_date FROM base_student WHERE id=? AND deleted=0",
                WorkflowSupport.asLong(student.get("id")));
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        LocalDate current = WorkflowSupport.localDate(rows.get(0).get("max_study_end_date"));
        if (current == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "学生档案缺少最长学习年限截止日");
        }
        if (!input.getRequestedEndDate().isAfter(current)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "申请截止日期必须晚于当前最长年限截止日");
        }
        int maxYears = support.configInt("extend.study.max_years", 1);
        if (input.getRequestedEndDate().isAfter(current.plusYears(maxYears))) {
            throw new BizException(ErrorCode.APPLICATION_NOT_ELIGIBLE,
                    "延长修读累计不得超过 " + maxYears + " 年");
        }
        form.setExtendType(extendType);
        form.setCurrentMaxEndDate(current);
        form.setRequestedEndDate(input.getRequestedEndDate());
        form.setReason(input.getReason());
    }

    @Override
    public void onApproved(AppExtendStudy form) {
        jdbc.update("UPDATE base_student SET max_study_end_date=? WHERE id=?",
                form.getRequestedEndDate(), form.getStudentId());
        jdbc.update("UPDATE app_extend_study SET remark=?,finish_time=? WHERE id=?",
                "最长学习年限延至 " + form.getRequestedEndDate(), LocalDateTime.now(), form.getId());
    }
}