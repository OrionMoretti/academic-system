package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.EarlyGraduationDTO;
import com.fdzcxy.jwc.academic.application.entity.AppEarlyGraduation;
import com.fdzcxy.jwc.academic.application.mapper.AppEarlyGraduationMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/** 提前毕业申请：校验累计 GPA 与已修学分。 */
@Component
public class EarlyGraduationHandler extends AbstractApplicationHandler<AppEarlyGraduation> {

    private final AppEarlyGraduationMapper mapper;

    public EarlyGraduationHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                  BankCrypto bankCrypto, AppEarlyGraduationMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "EARLY_GRADUATION";
    }

    @Override
    public String displayName() {
        return "提前毕业申请";
    }

    @Override
    public String tableName() {
        return "app_early_graduation";
    }

    @Override
    public Class<?> dtoClass() {
        return EarlyGraduationDTO.class;
    }

    @Override
    public AppEarlyGraduation newForm() {
        return new AppEarlyGraduation();
    }

    @Override
    protected BaseMapper<AppEarlyGraduation> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppEarlyGraduation form, Object dto, Map<String, Object> student) {
        EarlyGraduationDTO input = (EarlyGraduationDTO) dto;
        Long studentId = WorkflowSupport.asLong(student.get("id"));
        BigDecimal gpa = support.gpa(studentId);
        BigDecimal threshold = support.configDecimal("graduation.early.gpa_threshold", "3.5");
        if (gpa.compareTo(threshold) < 0) {
            throw new BizException(ErrorCode.EARLY_GRADUATION_NOT_ELIGIBLE,
                    "累计 GPA 未达到提前毕业要求（" + gpa + " < " + threshold + "）");
        }
        Long programId = input.getProgramId();
        if (programId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "培养方案不能为空");
        }
        Map<String, Object> program = jdbc.queryForMap(
                "SELECT total_credits,status FROM plan_program WHERE id=? AND deleted=0", programId);
        if (!"PUBLISHED".equals(program.get("status"))) {
            throw new BizException(ErrorCode.EARLY_GRADUATION_NOT_ELIGIBLE, "培养方案未发布");
        }
        BigDecimal earned = jdbc.queryForObject(
                "SELECT COALESCE(SUM(credit),0) FROM grade_record WHERE deleted=0 AND student_id=? "
                        + "AND status='PUBLISHED' AND is_effective=1 AND is_pass=1", BigDecimal.class, studentId);
        BigDecimal total = WorkflowSupport.decimal(program.get("total_credits"));
        if (earned == null || earned.compareTo(total) < 0) {
            throw new BizException(ErrorCode.EARLY_GRADUATION_NOT_ELIGIBLE,
                    "已修学分不足（" + earned + "/" + total + "）");
        }
        form.setProgramId(programId);
        form.setExpectedGraduationTermId(input.getExpectedGraduationTermId());
        form.setGpaSnapshot(gpa);
        form.setEarnedCredits(earned);
        form.setReason(input.getReason());
    }
}