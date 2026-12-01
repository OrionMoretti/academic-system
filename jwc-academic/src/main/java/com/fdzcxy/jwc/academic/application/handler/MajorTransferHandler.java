package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.MajorTransferDTO;
import com.fdzcxy.jwc.academic.application.entity.AppMajorTransfer;
import com.fdzcxy.jwc.academic.application.mapper.AppMajorTransferMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/** 转专业申请。 */
@Component
public class MajorTransferHandler extends AbstractApplicationHandler<AppMajorTransfer> {

    private final AppMajorTransferMapper mapper;

    public MajorTransferHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                BankCrypto bankCrypto, AppMajorTransferMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "MAJOR_TRANSFER";
    }

    @Override
    public String displayName() {
        return "转专业申请";
    }

    @Override
    public String tableName() {
        return "app_major_transfer";
    }

    @Override
    public Class<?> dtoClass() {
        return MajorTransferDTO.class;
    }

    @Override
    public AppMajorTransfer newForm() {
        return new AppMajorTransfer();
    }

    @Override
    protected BaseMapper<AppMajorTransfer> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppMajorTransfer form, Object dto, Map<String, Object> student) {
        MajorTransferDTO input = (MajorTransferDTO) dto;
        if (input.getToMajorId() == null || input.getToClassId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "转入专业和班级不能为空");
        }
        Long majorOk = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_major WHERE id=? AND deleted=0 AND status=1", Long.class, input.getToMajorId());
        Long classOk = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_class WHERE id=? AND deleted=0 AND status=1 AND major_id=?",
                Long.class, input.getToClassId(), input.getToMajorId());
        if (majorOk == null || majorOk == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "转入专业不存在或已停用");
        }
        if (classOk == null || classOk == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "转入班级不存在或不属于目标专业");
        }
        form.setFromMajorId(WorkflowSupport.asLong(student.get("majorId")));
        form.setToMajorId(input.getToMajorId());
        form.setFromClassId(WorkflowSupport.asLong(student.get("classId")));
        form.setToClassId(input.getToClassId());
        form.setEffectiveTermId(input.getEffectiveTermId() == null ? support.currentTermId() : input.getEffectiveTermId());
        form.setReason(input.getReason());
        form.setGpaSnapshot(support.gpa(WorkflowSupport.asLong(student.get("id"))));
    }

    @Override
    public void enrich(Map<String, Object> row) {
        Long toMajor = WorkflowSupport.asLong(row.get("toMajorId"));
        Long toClass = WorkflowSupport.asLong(row.get("toClassId"));
        if (toMajor != null) {
            var rows = jdbc.queryForList("SELECT major_name FROM base_major WHERE id=?", toMajor);
            if (!rows.isEmpty()) {
                row.put("toMajorName", rows.get(0).get("major_name"));
            }
        }
        if (toClass != null) {
            var rows = jdbc.queryForList("SELECT class_name FROM base_class WHERE id=?", toClass);
            if (!rows.isEmpty()) {
                row.put("toClassName", rows.get(0).get("class_name"));
            }
        }
    }

    @Override
    public void onApproved(AppMajorTransfer form) {
        jdbc.update("UPDATE base_student SET major_id=?,direction_id=NULL,class_id=?,max_study_end_date=DATE_ADD(max_study_end_date, INTERVAL 0 DAY) WHERE id=?",
                form.getToMajorId(), form.getToClassId(), form.getStudentId());
        recordMajorHistory(form.getStudentId(), form.getToMajorId(), null, form.getToClassId(),
                form.getEffectiveTermId(), "TRANSFER", form.getId(), "转专业：" + form.getApplyNo());
        jdbc.update("UPDATE app_major_transfer SET remark=?,finish_time=? WHERE id=?",
                "已转入专业 " + form.getToMajorId(), LocalDateTime.now(), form.getId());
    }
}