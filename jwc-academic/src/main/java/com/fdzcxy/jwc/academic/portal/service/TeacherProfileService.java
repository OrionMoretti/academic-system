package com.fdzcxy.jwc.academic.portal.service;

import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ScheduleVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.TeacherProfileVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.TeacherVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.TeachingClassVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 教师端“我的任课”。当前学期取 base_term.is_current=1；
 * 任课关系 = 主讲 main_teacher_id 或 teach_class_teacher 中的教师关系。
 */
@Service
@RequiredArgsConstructor
public class TeacherProfileService {

    private final PortalQueryMapper portalQueryMapper;

    public TeacherProfileVO getByUserId(Long userId) {
        Map<String, Object> teacherRow = portalQueryMapper.selectTeacherByUserId(userId);
        if (teacherRow == null) {
            throw new com.fdzcxy.jwc.common.exception.BizException(
                    com.fdzcxy.jwc.common.api.ErrorCode.TEACHER_NOT_FOUND);
        }
        Long teacherId = PortalValueUtils.longVal(teacherRow, "teacherId");
        Map<String, Object> currentTerm = portalQueryMapper.selectCurrentTerm();

        TeacherProfileVO vo = new TeacherProfileVO();
        vo.setTeacher(toTeacherVO(teacherRow));
        vo.setTeachingClasses(new ArrayList<>());
        vo.setTotalClasses(0);
        vo.setTotalStudents(0);
        vo.setTotalHours(0);

        if (currentTerm == null) {
            return vo;
        }
        Long termId = PortalValueUtils.longVal(currentTerm, "termId");
        vo.setCurrentTermId(termId);
        vo.setCurrentTermName(PortalValueUtils.str(currentTerm, "termName"));

        List<Map<String, Object>> classes = portalQueryMapper.selectTeacherClasses(teacherId, termId);
        List<Map<String, Object>> schedules = portalQueryMapper.selectTeacherSchedules(teacherId, termId);
        Map<Long, List<ScheduleVO>> scheduleByClass = new HashMap<>();
        for (Map<String, Object> row : schedules) {
            Long classId = PortalValueUtils.longVal(row, "classId");
            ScheduleVO schedule = new ScheduleVO();
            schedule.setDayOfWeek(PortalValueUtils.intVal(row, "dayOfWeek"));
            schedule.setSectionStart(PortalValueUtils.intVal(row, "sectionStart"));
            schedule.setSectionEnd(PortalValueUtils.intVal(row, "sectionEnd"));
            schedule.setWeekStart(PortalValueUtils.intVal(row, "weekStart"));
            schedule.setWeekEnd(PortalValueUtils.intVal(row, "weekEnd"));
            schedule.setWeekPattern(PortalValueUtils.str(row, "weekPattern"));
            schedule.setClassroomName(PortalValueUtils.str(row, "classroomName"));
            schedule.setBuildingName(PortalValueUtils.str(row, "buildingName"));
            scheduleByClass.computeIfAbsent(classId, key -> new ArrayList<>()).add(schedule);
        }

        int totalStudents = 0;
        int totalHours = 0;
        for (Map<String, Object> row : classes) {
            Long classId = PortalValueUtils.longVal(row, "classId");
            TeachingClassVO classVo = new TeachingClassVO();
            classVo.setClassId(classId);
            classVo.setClassCode(PortalValueUtils.str(row, "classCode"));
            classVo.setClassName(PortalValueUtils.str(row, "className"));
            classVo.setCourseId(PortalValueUtils.longVal(row, "courseId"));
            classVo.setCourseCode(PortalValueUtils.str(row, "courseCode"));
            classVo.setCourseName(PortalValueUtils.str(row, "courseName"));
            classVo.setTermId(PortalValueUtils.longVal(row, "termId"));
            classVo.setTermName(PortalValueUtils.str(row, "termName"));
            classVo.setClassType(PortalValueUtils.str(row, "classType"));
            classVo.setCredit(PortalValueUtils.scale(PortalValueUtils.dec(row, "credit"), 2));
            classVo.setTotalHours(PortalValueUtils.intVal(row, "totalHours"));
            classVo.setCapacity(PortalValueUtils.intVal(row, "capacity"));
            classVo.setSelectedCount(PortalValueUtils.intVal(row, "selectedCount"));
            classVo.setTeacherRole(PortalValueUtils.str(row, "teacherRole"));
            classVo.setSchedules(scheduleByClass.getOrDefault(classId, List.of()));
            vo.getTeachingClasses().add(classVo);

            totalStudents += classVo.getSelectedCount() == null ? 0 : classVo.getSelectedCount();
            Integer hours = PortalValueUtils.intVal(row, "teachHours");
            totalHours += hours == null ? 0 : hours;
        }
        vo.setTotalClasses(classes.size());
        vo.setTotalStudents(totalStudents);
        vo.setTotalHours(totalHours);
        return vo;
    }

    private TeacherVO toTeacherVO(Map<String, Object> row) {
        TeacherVO vo = new TeacherVO();
        vo.setTeacherNo(PortalValueUtils.str(row, "teacherNo"));
        vo.setDeptId(PortalValueUtils.longVal(row, "deptId"));
        vo.setDeptName(PortalValueUtils.str(row, "deptName"));
        vo.setTeacherName(PortalValueUtils.str(row, "teacherName"));
        vo.setTitle(PortalValueUtils.str(row, "title"));
        vo.setDegree(PortalValueUtils.str(row, "degree"));
        vo.setTeacherType(PortalValueUtils.str(row, "teacherType"));
        vo.setHireDate(PortalValueUtils.str(row, "hireDate"));
        vo.setPhone(PortalValueUtils.str(row, "phone"));
        vo.setEmail(PortalValueUtils.str(row, "email"));
        return vo;
    }
}