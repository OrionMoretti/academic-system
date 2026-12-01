package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.DirectionSplitDTO;
import com.fdzcxy.jwc.academic.application.entity.AppDirectionSplit;
import com.fdzcxy.jwc.academic.application.mapper.AppDirectionSplitMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/** 专业方向分流申请。 */
@Component
public class DirectionSplitHandler extends AbstractApplicationHandler<AppDirectionSplit> {

    private final AppDirectionSplitMapper mapper;

    public DirectionSplitHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                 BankCrypto bankCrypto, AppDirectionSplitMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "DIRECTION_SPLIT";
    }

    @Override
    public String displayName() {
        return "专业方向分流申请";
    }

    @Override
    public String tableName() {
        return "app_direction_split";
    }

    @Override
    public Class<?> dtoClass() {
        return DirectionSplitDTO.class;
    }

    @Override
    public AppDirectionSplit newForm() {
        return new AppDirectionSplit();
    }

    @Override
    protected BaseMapper<AppDirectionSplit> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppDirectionSplit form, Object dto, Map<String, Object> student) {
        DirectionSplitDTO input = (DirectionSplitDTO) dto;
        if (input.getTargetDirectionId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "目标方向不能为空");
        }
        Long targetExists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_major_direction WHERE id=? AND deleted=0 AND status=1",
                Long.class, input.getTargetDirectionId());
        if (targetExists == null || targetExists == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "目标方向不存在或已停用");
        }
        form.setMajorId(WorkflowSupport.asLong(student.get("majorId")));
        form.setCurrentDirectionId(WorkflowSupport.asLong(student.get("directionId")));
        form.setTargetDirectionId(input.getTargetDirectionId());
        form.setStudyTermId(input.getStudyTermId() == null ? support.currentTermId() : input.getStudyTermId());
        form.setReason(input.getReason());
        form.setGpaSnapshot(support.gpa(WorkflowSupport.asLong(student.get("id"))));
    }

    @Override
    public void enrich(Map<String, Object> row) {
        Long targetId = WorkflowSupport.asLong(row.get("targetDirectionId"));
        if (targetId != null) {
            var rows = jdbc.queryForList("SELECT direction_name FROM base_major_direction WHERE id=?", targetId);
            if (!rows.isEmpty()) {
                row.put("targetDirectionName", rows.get(0).get("direction_name"));
            }
        }
    }

    @Override
    public void onApproved(AppDirectionSplit form) {
        Long studentId = form.getStudentId();
        Map<String, Object> student = jdbc.queryForList(
                "SELECT major_id,class_id FROM base_student WHERE id=?", studentId).get(0);
        jdbc.update("UPDATE base_student SET direction_id=? WHERE id=?", form.getTargetDirectionId(), studentId);
        recordMajorHistory(studentId, form.getMajorId(), form.getTargetDirectionId(),
                WorkflowSupport.asLong(student.get("class_id")), form.getStudyTermId(),
                "SPLIT", form.getId(), "方向分流：" + form.getApplyNo());
        // 分流后同步更新申请单备注，便于审计
        jdbc.update("UPDATE app_direction_split SET remark=?,finish_time=? WHERE id=?",
                "已分流至方向 " + form.getTargetDirectionId(), LocalDateTime.now(), form.getId());
    }
}