package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.CreditOverrideDTO;
import com.fdzcxy.jwc.academic.application.entity.AppCreditOverride;
import com.fdzcxy.jwc.academic.application.mapper.AppCreditOverrideMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/** 超学分/低学分审批申请。 */
@Component
public class CreditOverrideHandler extends AbstractApplicationHandler<AppCreditOverride> {

    private final AppCreditOverrideMapper mapper;

    public CreditOverrideHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                 BankCrypto bankCrypto, AppCreditOverrideMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "CREDIT_OVERRIDE";
    }

    @Override
    public String displayName() {
        return "超/低学分审批申请";
    }

    @Override
    public String tableName() {
        return "app_credit_override";
    }

    @Override
    public Class<?> dtoClass() {
        return CreditOverrideDTO.class;
    }

    @Override
    public AppCreditOverride newForm() {
        return new AppCreditOverride();
    }

    @Override
    protected BaseMapper<AppCreditOverride> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppCreditOverride form, Object dto, Map<String, Object> student) {
        CreditOverrideDTO input = (CreditOverrideDTO) dto;
        if (input.getRequestedCredits() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "申请学分不能为空");
        }
        BigDecimal min = support.configDecimal("selection.credits.min", "15");
        BigDecimal max = support.configDecimal("selection.credits.max", "30");
        String type = input.getRequestedCredits().compareTo(max) > 0 ? "OVERLOAD"
                : input.getRequestedCredits().compareTo(min) < 0 ? "UNDERLOAD" : null;
        if (type == null) {
            throw new BizException(ErrorCode.CREDIT_OVERRIDE_NOT_ELIGIBLE, "申请学分在正常区间内，无需审批");
        }
        if (input.getOverrideType() != null && !input.getOverrideType().equalsIgnoreCase(type)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审批类型与申请学分不一致");
        }
        form.setTermId(input.getTermId() == null ? support.currentTermId() : input.getTermId());
        form.setCurrentCredits(input.getCurrentCredits() == null ? BigDecimal.ZERO : input.getCurrentCredits());
        form.setRequestedCredits(input.getRequestedCredits());
        form.setOverrideType(type);
        form.setReason(input.getReason());
    }
}