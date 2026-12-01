package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.InnovationCreditDTO;
import com.fdzcxy.jwc.academic.application.entity.AppInnovationCredit;
import com.fdzcxy.jwc.academic.application.mapper.AppInnovationCreditMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/** 创新创业学分认定申请。 */
@Component
public class InnovationCreditHandler extends AbstractApplicationHandler<AppInnovationCredit> {

    private final AppInnovationCreditMapper mapper;

    public InnovationCreditHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                   BankCrypto bankCrypto, AppInnovationCreditMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "INNOVATION_CREDIT";
    }

    @Override
    public String displayName() {
        return "创新创业学分认定申请";
    }

    @Override
    public String tableName() {
        return "app_innovation_credit";
    }

    @Override
    public Class<?> dtoClass() {
        return InnovationCreditDTO.class;
    }

    @Override
    public AppInnovationCredit newForm() {
        return new AppInnovationCredit();
    }

    @Override
    protected BaseMapper<AppInnovationCredit> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppInnovationCredit form, Object dto, Map<String, Object> student) {
        InnovationCreditDTO input = (InnovationCreditDTO) dto;
        if (input.getTitle() == null || input.getTitle().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "成果名称不能为空");
        }
        if (input.getCredits() == null || input.getCredits().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "认定学分必须大于 0");
        }
        if (input.getCategoryId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "认定课程类别不能为空");
        }
        Long categoryOk = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_course_category WHERE id=? AND deleted=0 AND status=1",
                Long.class, input.getCategoryId());
        if (categoryOk == null || categoryOk == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "认定课程类别不存在或已停用");
        }
        form.setSourceType(input.getSourceType() == null ? "INNOVATION" : input.getSourceType());
        form.setSourceRefId(input.getSourceRefId());
        form.setTitle(input.getTitle());
        form.setCredits(input.getCredits());
        form.setCategoryId(input.getCategoryId());
        form.setAttachmentFileId(input.getAttachmentFileId());
        form.setRemark(input.getRemark());
    }

    @Override
    public void onApproved(AppInnovationCredit form) {
        Long exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stu_credit_recognition WHERE deleted=0 AND student_id=? "
                        + "AND source_ref_type='INNOVATION_CREDIT' AND source_ref_id=?",
                Long.class, form.getStudentId(), form.getId());
        if (exists != null && exists > 0) {
            return;
        }
        jdbc.update("INSERT INTO stu_credit_recognition(student_id,source_type,source_ref_type,source_ref_id,"
                        + "category_id,credits,title,recognition_term_id,status,wf_instance_id,remark) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                form.getStudentId(), "INNOVATION", "INNOVATION_CREDIT", form.getId(),
                form.getCategoryId(), form.getCredits(), form.getTitle(),
                support.currentTermId(), "APPROVED", form.getWfInstanceId(),
                "创新创业学分认定：" + form.getApplyNo());
    }
}