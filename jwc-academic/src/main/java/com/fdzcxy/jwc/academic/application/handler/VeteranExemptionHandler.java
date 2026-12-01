package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.VeteranExemptionDTO;
import com.fdzcxy.jwc.academic.application.entity.AppVeteranExemption;
import com.fdzcxy.jwc.academic.application.mapper.AppVeteranExemptionMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 退伍学生课程免修申请。 */
@Component
public class VeteranExemptionHandler extends AbstractApplicationHandler<AppVeteranExemption> {

    private final AppVeteranExemptionMapper mapper;

    public VeteranExemptionHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                   BankCrypto bankCrypto, AppVeteranExemptionMapper mapper) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
    }

    @Override
    public String type() {
        return "VETERAN_EXEMPTION";
    }

    @Override
    public String displayName() {
        return "退伍学生课程免修申请";
    }

    @Override
    public String tableName() {
        return "app_veteran_exemption";
    }

    @Override
    public Class<?> dtoClass() {
        return VeteranExemptionDTO.class;
    }

    @Override
    public AppVeteranExemption newForm() {
        return new AppVeteranExemption();
    }

    @Override
    protected BaseMapper<AppVeteranExemption> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppVeteranExemption form, Object dto, Map<String, Object> student) {
        VeteranExemptionDTO input = (VeteranExemptionDTO) dto;
        if (input.getCourseId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "免修课程不能为空");
        }
        Long courseOk = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_course WHERE id=? AND deleted=0 AND status=1",
                Long.class, input.getCourseId());
        if (courseOk == null || courseOk == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "课程不存在或已停用");
        }
        if (input.getDischargeDate() == null) {
            throw new BizException(ErrorCode.VETERAN_EXEMPT_NOT_ELIGIBLE, "退伍日期不能为空");
        }
        if (input.getEnlistmentDate() != null && input.getDischargeDate().isBefore(input.getEnlistmentDate())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "退伍日期不能早于入伍日期");
        }
        form.setCourseId(input.getCourseId());
        form.setEnlistmentDate(input.getEnlistmentDate());
        form.setDischargeDate(input.getDischargeDate());
        form.setCertificateFileId(input.getCertificateFileId());
        form.setReason(input.getReason());
    }

    @Override
    public void enrich(Map<String, Object> row) {
        Long courseId = WorkflowSupport.asLong(row.get("courseId"));
        if (courseId != null) {
            var rows = jdbc.queryForList("SELECT course_code,course_name FROM base_course WHERE id=?", courseId);
            if (!rows.isEmpty()) {
                row.put("courseCode", rows.get(0).get("course_code"));
                row.put("courseName", rows.get(0).get("course_name"));
            }
        }
    }

    @Override
    public void onApproved(AppVeteranExemption form) {
        Long exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stu_credit_recognition WHERE deleted=0 AND student_id=? "
                        + "AND source_ref_type='VETERAN_EXEMPTION' AND source_ref_id=?",
                Long.class, form.getStudentId(), form.getId());
        if (exists != null && exists > 0) {
            return;
        }
        Map<String, Object> course = jdbc.queryForMap(
                "SELECT category_id,credit,course_name FROM base_course WHERE id=?", form.getCourseId());
        jdbc.update("INSERT INTO stu_credit_recognition(student_id,source_type,source_ref_type,source_ref_id,"
                        + "course_id,category_id,credits,title,recognition_term_id,status,wf_instance_id,remark) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                form.getStudentId(), "VETERAN", "VETERAN_EXEMPTION", form.getId(),
                form.getCourseId(), course.get("category_id"), course.get("credit"),
                "退伍免修：" + course.get("course_name"), support.currentTermId(),
                "APPROVED", form.getWfInstanceId(), "退伍课程免修：" + form.getApplyNo());
    }
}