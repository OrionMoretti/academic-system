package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.AttendanceExemptionDTO;
import com.fdzcxy.jwc.academic.application.entity.AppAttendanceExemption;
import com.fdzcxy.jwc.academic.application.mapper.AppAttendanceExemptionMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 免听/间听/免修申请。 */
@Component
public class AttendanceExemptionHandler extends AbstractApplicationHandler<AppAttendanceExemption> {

    private final AppAttendanceExemptionMapper mapper;

    public AttendanceExemptionHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                      BankCrypto bankCrypto, AppAttendanceExemptionMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "ATTENDANCE_EXEMPTION";
    }

    @Override
    public String displayName() {
        return "免听/间听/免修申请";
    }

    @Override
    public String tableName() {
        return "app_attendance_exemption";
    }

    @Override
    public Class<?> dtoClass() {
        return AttendanceExemptionDTO.class;
    }

    @Override
    public AppAttendanceExemption newForm() {
        return new AppAttendanceExemption();
    }

    @Override
    protected BaseMapper<AppAttendanceExemption> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppAttendanceExemption form, Object dto, Map<String, Object> student) {
        AttendanceExemptionDTO input = (AttendanceExemptionDTO) dto;
        if (input.getClassId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "教学班不能为空");
        }
        List<String> types = List.of("LISTEN_EXEMPT", "PARTIAL_LISTEN", "COURSE_EXEMPT");
        String applyType = input.getApplyType() == null ? "" : input.getApplyType().toUpperCase();
        if (!types.contains(applyType)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "申请类型必须为 LISTEN_EXEMPT/PARTIAL_LISTEN/COURSE_EXEMPT");
        }
        Long classOk = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_class WHERE id=? AND deleted=0", Long.class, input.getClassId());
        if (classOk == null || classOk == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "教学班不存在");
        }
        Long studentId = WorkflowSupport.asLong(student.get("id"));
        BigDecimal gpa = support.gpa(studentId);
        if (gpa.compareTo(new BigDecimal(support.config("attendance.exempt.gpa_threshold", "2.5"))) < 0) {
            throw new BizException(ErrorCode.ATTENDANCE_EXEMPT_NOT_ELIGIBLE,
                    "GPA 低于免听/间听申请要求（" + gpa + "）");
        }
        if (input.getConflictDesc() == null || input.getConflictDesc().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写选课冲突说明");
        }
        form.setTermId(input.getTermId() == null ? support.currentTermId() : input.getTermId());
        form.setClassId(input.getClassId());
        form.setApplyType(applyType);
        form.setReason(input.getReason());
        form.setConflictDesc(input.getConflictDesc());
        form.setAttachmentFileId(input.getAttachmentFileId());
        form.setGpaSnapshot(gpa);
    }

    @Override
    public void enrich(Map<String, Object> row) {
        Long classId = WorkflowSupport.asLong(row.get("classId"));
        if (classId != null) {
            var rows = jdbc.queryForList("SELECT class_name FROM teach_class WHERE id=?", classId);
            if (!rows.isEmpty()) {
                row.put("className", rows.get(0).get("class_name"));
            }
        }
    }
}