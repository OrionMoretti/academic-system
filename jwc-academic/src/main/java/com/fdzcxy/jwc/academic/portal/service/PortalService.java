package com.fdzcxy.jwc.academic.portal.service;

import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.portal.dto.ContactUpdateDTO;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProfileVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.StudentVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.TeacherVO;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import com.fdzcxy.jwc.system.entity.SysUser;
import com.fdzcxy.jwc.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 个人中心服务。学生/教师档案只按当前 JWT 用户查询，不接受前端传 studentId/teacherId。
 */
@Service
@RequiredArgsConstructor
public class PortalService {

    private final PortalQueryMapper portalQueryMapper;
    private final SysUserMapper sysUserMapper;

    public ProfileVO getProfile() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        SysUser sysUser = sysUserMapper.selectById(loginUser.getUserId());

        ProfileVO vo = new ProfileVO();
        vo.setUserId(loginUser.getUserId());
        vo.setUsername(loginUser.getUsername());
        vo.setRealName(loginUser.getRealName());
        vo.setUserType(loginUser.getUserType());
        if (sysUser != null) {
            vo.setAvatar(sysUser.getAvatar());
            vo.setGender(sysUser.getGender());
        }

        Map<String, Object> student = portalQueryMapper.selectStudentByUserId(loginUser.getUserId());
        if (student != null) {
            vo.setStudent(toStudentVO(student));
            return vo;
        }
        Map<String, Object> teacher = portalQueryMapper.selectTeacherByUserId(loginUser.getUserId());
        if (teacher != null) {
            TeacherVO teacherVO = new TeacherVO();
            teacherVO.setTeacherNo(PortalValueUtils.str(teacher, "teacherNo"));
            teacherVO.setDeptId(PortalValueUtils.longVal(teacher, "deptId"));
            teacherVO.setDeptName(PortalValueUtils.str(teacher, "deptName"));
            teacherVO.setTeacherName(PortalValueUtils.str(teacher, "teacherName"));
            teacherVO.setTitle(PortalValueUtils.str(teacher, "title"));
            teacherVO.setDegree(PortalValueUtils.str(teacher, "degree"));
            teacherVO.setTeacherType(PortalValueUtils.str(teacher, "teacherType"));
            teacherVO.setHireDate(PortalValueUtils.str(teacher, "hireDate"));
            teacherVO.setPhone(PortalValueUtils.str(teacher, "phone"));
            teacherVO.setEmail(PortalValueUtils.str(teacher, "email"));
            vo.setTeacher(teacherVO);
            return vo;
        }
        throw new BizException(ErrorCode.NOT_FOUND);
    }

    /**
     * 学生端接口统一入口：确认当前用户有学生档案。
     */
    public Map<String, Object> requireStudent() {
        Long userId = SecurityUtils.getUserId();
        Map<String, Object> student = portalQueryMapper.selectStudentByUserId(userId);
        if (student == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        return student;
    }

    public Map<String, Object> currentTerm() {
        return portalQueryMapper.selectCurrentTerm();
    }

    public void updateContact(ContactUpdateDTO dto) {
        if (dto.getPhone() == null && dto.getEmail() == null && dto.getAddress() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "手机号、邮箱、地址至少填写一项");
        }
        Long userId = SecurityUtils.getUserId();
        Map<String, Object> student = portalQueryMapper.selectStudentByUserId(userId);
        if (student == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        int rows = portalQueryMapper.updateStudentContact(userId, dto.getPhone(), dto.getEmail(), dto.getAddress());
        if (rows == 0) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
    }

    private StudentVO toStudentVO(Map<String, Object> row) {
        StudentVO vo = new StudentVO();
        vo.setStudentNo(PortalValueUtils.str(row, "studentNo"));
        vo.setDeptId(PortalValueUtils.longVal(row, "deptId"));
        vo.setDeptName(PortalValueUtils.str(row, "deptName"));
        vo.setMajorId(PortalValueUtils.longVal(row, "majorId"));
        vo.setMajorName(PortalValueUtils.str(row, "majorName"));
        vo.setDirectionId(PortalValueUtils.longVal(row, "directionId"));
        vo.setDirectionName(PortalValueUtils.str(row, "directionName"));
        vo.setClassId(PortalValueUtils.longVal(row, "classId"));
        vo.setClassName(PortalValueUtils.str(row, "className"));
        vo.setGradeYear(PortalValueUtils.intVal(row, "gradeYear"));
        vo.setStudyForm(PortalValueUtils.str(row, "studyForm"));
        vo.setEnrollmentDate(PortalValueUtils.str(row, "enrollmentDate"));
        vo.setExpectedGraduationDate(PortalValueUtils.str(row, "expectedGraduationDate"));
        vo.setMaxStudyEndDate(PortalValueUtils.str(row, "maxStudyEndDate"));
        vo.setStudyStatus(PortalValueUtils.str(row, "studyStatus"));
        vo.setPoliticalStatus(PortalValueUtils.str(row, "politicalStatus"));
        vo.setNationality(PortalValueUtils.str(row, "nationality"));
        vo.setNativePlace(PortalValueUtils.str(row, "nativePlace"));
        vo.setIdCardMasked(PortalValueUtils.maskIdCard(PortalValueUtils.str(row, "idCardNo")));
        vo.setPhone(PortalValueUtils.str(row, "phone"));
        vo.setEmail(PortalValueUtils.str(row, "email"));
        vo.setAddress(PortalValueUtils.str(row, "address"));
        vo.setGuardianName(PortalValueUtils.str(row, "guardianName"));
        vo.setGuardianPhone(PortalValueUtils.maskPhone(PortalValueUtils.str(row, "guardianPhone")));
        vo.setBankName(PortalValueUtils.str(row, "bankName"));
        vo.setBankAccountMasked(PortalValueUtils.maskBankAccount(
                PortalValueUtils.str(row, "bankAccount")));
        return vo;
    }
}