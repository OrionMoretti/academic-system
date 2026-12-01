package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.BankAccountChangeDTO;
import com.fdzcxy.jwc.academic.application.entity.AppBankAccountChange;
import com.fdzcxy.jwc.academic.application.mapper.AppBankAccountChangeMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/** 银行账号变动申请：新账号加密存储，审批通过后写回学生档案。 */
@Component
public class BankAccountChangeHandler extends AbstractApplicationHandler<AppBankAccountChange> {

    private final AppBankAccountChangeMapper mapper;

    public BankAccountChangeHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                    BankCrypto bankCrypto, AppBankAccountChangeMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "BANK_ACCOUNT_CHANGE";
    }

    @Override
    public String displayName() {
        return "银行账号变动申请";
    }

    @Override
    public String tableName() {
        return "app_bank_account_change";
    }

    @Override
    public Class<?> dtoClass() {
        return BankAccountChangeDTO.class;
    }

    @Override
    public AppBankAccountChange newForm() {
        return new AppBankAccountChange();
    }

    @Override
    protected BaseMapper<AppBankAccountChange> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppBankAccountChange form, Object dto, Map<String, Object> student) {
        BankAccountChangeDTO input = (BankAccountChangeDTO) dto;
        if (input.getNewBankName() == null || input.getNewBankName().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新开户行不能为空");
        }
        if (input.getNewAccountNo() == null || !input.getNewAccountNo().matches("\\d{12,32}")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新银行账号必须为 12–32 位数字");
        }
        Map<String, Object> current = jdbc.queryForList(
                "SELECT bank_name,bank_account FROM base_student WHERE id=?",
                WorkflowSupport.asLong(student.get("id"))).get(0);
        form.setOldBankName(WorkflowSupport.str(current.get("bank_name")));
        form.setOldAccountNo(bankCrypto.encrypt(WorkflowSupport.str(current.get("bank_account"))));
        form.setNewBankName(input.getNewBankName());
        form.setNewAccountNo(bankCrypto.encrypt(input.getNewAccountNo()));
        form.setReason(input.getReason());
        form.setAttachmentFileId(input.getAttachmentFileId());
    }

    @Override
    public void enrich(Map<String, Object> row) {
        String account = WorkflowSupport.str(row.get("newAccountNo"));
        if (account != null) {
            row.put("newAccountNo", support.mask(bankCrypto.decrypt(account)));
        }
    }

    @Override
    public void onApproved(AppBankAccountChange form) {
        jdbc.update("UPDATE base_student SET bank_name=?,bank_account=? WHERE id=?",
                form.getNewBankName(), form.getNewAccountNo(), form.getStudentId());
        jdbc.update("UPDATE app_bank_account_change SET remark=?,finish_time=? WHERE id=?",
                "银行卡号已更新", LocalDateTime.now(), form.getId());
    }
}