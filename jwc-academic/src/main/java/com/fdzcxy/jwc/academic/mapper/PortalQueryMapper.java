package com.fdzcxy.jwc.academic.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * 模块 1 只读查询。复杂联表统一用显式列名与 camelCase 别名，避免 SELECT *。
 */
@Mapper
public interface PortalQueryMapper {

    @Select("""
            SELECT s.id AS studentId, s.student_no AS studentNo, s.student_name AS studentName,
                   s.gender, DATE_FORMAT(s.birth_date, '%Y-%m-%d') AS birthDate,
                   s.id_card_no AS idCardNo, s.phone, s.email,
                   s.dept_id AS deptId, d.dept_name AS deptName,
                   s.major_id AS majorId, m.major_name AS majorName,
                   s.direction_id AS directionId, md.direction_name AS directionName,
                   s.class_id AS classId, c.class_name AS className,
                   s.grade_year AS gradeYear, s.study_form AS studyForm,
                   DATE_FORMAT(s.enrollment_date, '%Y-%m-%d') AS enrollmentDate,
                   DATE_FORMAT(s.expected_graduation_date, '%Y-%m-%d') AS expectedGraduationDate,
                   DATE_FORMAT(s.max_study_end_date, '%Y-%m-%d') AS maxStudyEndDate,
                   s.study_status AS studyStatus, s.political_status AS politicalStatus,
                   s.nationality, s.native_place AS nativePlace, s.address,
                   s.guardian_name AS guardianName, s.guardian_phone AS guardianPhone,
                   s.bank_name AS bankName, s.bank_account AS bankAccount,
                   m.graduation_credits AS graduationCredits, m.standard_duration AS standardDuration,
                   m.annual_tuition AS annualTuition
            FROM base_student s
            JOIN sys_dept d ON d.id = s.dept_id AND d.deleted = 0
            JOIN base_major m ON m.id = s.major_id AND m.deleted = 0
            LEFT JOIN base_major_direction md ON md.id = s.direction_id AND md.deleted = 0
            JOIN base_class c ON c.id = s.class_id AND c.deleted = 0
            WHERE s.user_id = #{userId} AND s.deleted = 0
            LIMIT 1
            """)
    Map<String, Object> selectStudentByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT t.id AS teacherId, t.teacher_no AS teacherNo, t.teacher_name AS teacherName,
                   t.dept_id AS deptId, d.dept_name AS deptName, t.title, t.degree,
                   t.teacher_type AS teacherType, DATE_FORMAT(t.hire_date, '%Y-%m-%d') AS hireDate,
                   t.phone, t.email
            FROM base_teacher t
            JOIN sys_dept d ON d.id = t.dept_id AND d.deleted = 0
            WHERE t.user_id = #{userId} AND t.deleted = 0
            LIMIT 1
            """)
    Map<String, Object> selectTeacherByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT id AS termId, term_code AS termName, term_no AS termNo,
                   academic_year AS academicYear
            FROM base_term
            WHERE is_current = 1 AND deleted = 0
            ORDER BY id DESC LIMIT 1
            """)
    Map<String, Object> selectCurrentTerm();

    @Select("""
            SELECT p.id AS programId, p.program_code AS programCode, p.program_name AS programName,
                   p.version_no AS versionNo, p.grade_year AS gradeYear,
                   p.duration_years AS durationYears, p.total_credits AS totalCredits,
                   m.major_name AS majorName, md.direction_name AS directionName
            FROM plan_program p
            JOIN base_major m ON m.id = p.major_id AND m.deleted = 0
            LEFT JOIN base_major_direction md ON md.id = p.direction_id AND md.deleted = 0
            WHERE p.deleted = 0 AND p.status = 'PUBLISHED'
              AND p.major_id = #{majorId} AND p.grade_year = #{gradeYear}
              AND p.study_form = #{studyForm}
              AND (p.direction_id IS NULL OR p.direction_id = #{directionId})
              AND (p.effective_term_id IS NULL OR p.effective_term_id <= #{currentTermId})
            ORDER BY CASE WHEN p.direction_id = #{directionId} THEN 0 ELSE 1 END,
                     p.version_no DESC, p.id DESC
            LIMIT 1
            """)
    Map<String, Object> selectProgram(@Param("majorId") Long majorId,
                                      @Param("directionId") Long directionId,
                                      @Param("gradeYear") Integer gradeYear,
                                      @Param("studyForm") String studyForm,
                                      @Param("currentTermId") Long currentTermId);

    @Select("""
            SELECT pc.id AS programCourseId, pc.course_id AS courseId,
                   c.course_code AS courseCode, c.course_name AS courseName,
                   pc.category_id AS categoryId, cat.category_name AS categoryName,
                   pc.credit, pc.total_hours AS totalHours, pc.assess_type AS assessType,
                   pc.course_attr AS courseAttr, pc.term_no AS termNo, pc.sort_no AS sortNo
            FROM plan_program_course pc
            JOIN base_course c ON c.id = pc.course_id AND c.deleted = 0
            JOIN base_course_category cat ON cat.id = pc.category_id AND cat.deleted = 0
            WHERE pc.program_id = #{programId} AND pc.deleted = 0
            ORDER BY pc.term_no, pc.sort_no, pc.id
            """)
    List<Map<String, Object>> selectProgramCourses(@Param("programId") Long programId);

    @Select("""
            SELECT r.id, r.category_id AS categoryId, r.required_credits AS requiredCredits,
                   r.elective_credits AS electiveCredits,
                   cat.parent_id AS parentId, cat.category_code AS categoryCode,
                   cat.category_name AS categoryName, cat.category_type AS categoryType,
                   cat.level, cat.is_public_elective AS isPublicElective, cat.sort_no AS sortNo
            FROM plan_credit_requirement r
            JOIN base_course_category cat ON cat.id = r.category_id AND cat.deleted = 0
            WHERE r.program_id = #{programId} AND r.deleted = 0
            ORDER BY cat.sort_no, cat.id
            """)
    List<Map<String, Object>> selectRequirements(@Param("programId") Long programId);

    @Select("""
            SELECT g.course_id AS courseId, c.course_code AS courseCode, c.course_name AS courseName,
                   c.category_id AS categoryId, cat.category_name AS categoryName, c.credit,
                   g.total_score AS totalScore, g.level_result AS levelResult,
                   g.grade_point AS gradePoint, g.is_pass AS isPass, g.term_id AS termId,
                   t.term_code AS termName, g.score_mode AS scoreMode,
                   g.attempt_no AS attemptNo, g.archive_score AS archiveScore
            FROM grade_record g
            JOIN base_course c ON c.id = g.course_id AND c.deleted = 0
            JOIN base_course_category cat ON cat.id = c.category_id AND cat.deleted = 0
            JOIN base_term t ON t.id = g.term_id AND t.deleted = 0
            WHERE g.student_id = #{studentId} AND g.deleted = 0
              AND g.status = 'PUBLISHED' AND g.is_effective = 1
            ORDER BY g.course_id, g.attempt_no DESC
            """)
    List<Map<String, Object>> selectEffectiveGrades(@Param("studentId") Long studentId);

    @Select("""
            SELECT e.course_id AS courseId, c.course_code AS courseCode, c.course_name AS courseName,
                   COALESCE(pc.category_id, c.category_id) AS categoryId,
                   COALESCE(pcat.category_name, cat.category_name) AS categoryName,
                   COALESCE(tc.credit, c.credit) AS credit, e.term_id AS termId
            FROM enroll_selection e
            JOIN teach_class tc ON tc.id = e.class_id AND tc.deleted = 0
            JOIN base_course c ON c.id = e.course_id AND c.deleted = 0
            LEFT JOIN plan_program_course pc ON pc.program_id = #{programId}
                 AND pc.course_id = e.course_id AND pc.deleted = 0
            LEFT JOIN base_course_category pcat ON pcat.id = pc.category_id AND pcat.deleted = 0
            JOIN base_course_category cat ON cat.id = c.category_id AND cat.deleted = 0
            WHERE e.student_id = #{studentId} AND e.term_id = #{termId}
              AND e.status = 'SELECTED' AND e.deleted = 0
            ORDER BY e.course_id
            """)
    List<Map<String, Object>> selectCurrentSelections(@Param("studentId") Long studentId,
                                                     @Param("programId") Long programId,
                                                     @Param("termId") Long termId);

    @Select("""
            SELECT g.grade_point AS gradePoint, g.credit, g.term_id AS termId,
                   g.score_mode AS scoreMode, g.total_score AS totalScore,
                   t.term_code AS termName, t.academic_year AS academicYear
            FROM grade_record g
            JOIN base_term t ON t.id = g.term_id AND t.deleted = 0
            WHERE g.student_id = #{studentId} AND g.deleted = 0
              AND g.status = 'PUBLISHED' AND g.is_effective = 1
            """)
    List<Map<String, Object>> selectGpaGrades(@Param("studentId") Long studentId);

    @Select("""
            SELECT id, warn_type AS warnType, level, term_id AS termId,
                   academic_year AS academicYear, gpa, failed_credits AS failedCredits,
                   total_credits AS totalCredits, ratio, status,
                   CAST(threshold_snapshot AS CHAR) AS thresholdSnapshot
            FROM warn_record
            WHERE student_id = #{studentId} AND deleted = 0 AND status = 'ACTIVE'
            ORDER BY id DESC LIMIT 1
            """)
    Map<String, Object> selectWarning(@Param("studentId") Long studentId);

    @Select("""
            SELECT s.term_id AS termId, t.term_code AS termName, s.academic_year AS academicYear,
                   s.gpa, s.total_credits AS totalCredits,
                   DATE_FORMAT(s.calc_time, '%Y-%m-%d %H:%i:%s') AS calcTime
            FROM stu_gpa_snapshot s
            JOIN base_term t ON t.id = s.term_id AND t.deleted = 0
            WHERE s.student_id = #{studentId} AND s.deleted = 0 AND s.stat_type = 'TERM'
            ORDER BY s.term_id DESC LIMIT 8
            """)
    List<Map<String, Object>> selectTermHistory(@Param("studentId") Long studentId);

    @Select("""
            SELECT tc.id AS classId, tc.class_code AS classCode, tc.class_name AS className,
                   tc.course_id AS courseId, c.course_code AS courseCode, c.course_name AS courseName,
                   tc.term_id AS termId, t.term_code AS termName, tc.class_type AS classType,
                   tc.credit, tc.total_hours AS totalHours, tc.capacity,
                   tc.selected_count AS selectedCount,
                   COALESCE(tct.teach_hours, tc.total_hours) AS teachHours,
                   COALESCE(tct.teacher_role, 'MAIN') AS teacherRole
            FROM teach_class tc
            JOIN base_course c ON c.id = tc.course_id AND c.deleted = 0
            JOIN base_term t ON t.id = tc.term_id AND t.deleted = 0
            LEFT JOIN teach_class_teacher tct ON tct.class_id = tc.id
                 AND tct.teacher_id = #{teacherId} AND tct.deleted = 0
            WHERE tc.term_id = #{termId} AND tc.deleted = 0 AND tc.status <> 'CANCELED'
              AND (tc.main_teacher_id = #{teacherId} OR tct.id IS NOT NULL)
            ORDER BY tc.class_code
            """)
    List<Map<String, Object>> selectTeacherClasses(@Param("teacherId") Long teacherId,
                                                  @Param("termId") Long termId);

    @Select("""
            SELECT sc.class_id AS classId, ts.day_of_week AS dayOfWeek,
                   ts.section_start AS sectionStart, ts.section_end AS sectionEnd,
                   sc.week_start AS weekStart, sc.week_end AS weekEnd,
                   sc.week_pattern AS weekPattern, r.room_name AS classroomName,
                   b.building_name AS buildingName
            FROM teach_schedule sc
            JOIN teach_class tc ON tc.id = sc.class_id AND tc.deleted = 0
            JOIN base_time_slot ts ON ts.id = sc.time_slot_id AND ts.deleted = 0
            LEFT JOIN base_classroom r ON r.id = sc.classroom_id AND r.deleted = 0
            LEFT JOIN base_building b ON b.id = r.building_id AND b.deleted = 0
            LEFT JOIN teach_class_teacher tct ON tct.class_id = tc.id
                 AND tct.teacher_id = #{teacherId} AND tct.deleted = 0
            WHERE sc.term_id = #{termId} AND sc.deleted = 0 AND sc.status = 1
              AND (tc.main_teacher_id = #{teacherId} OR tct.id IS NOT NULL)
            ORDER BY sc.class_id, ts.day_of_week, ts.section_start
            """)
    List<Map<String, Object>> selectTeacherSchedules(@Param("teacherId") Long teacherId,
                                                    @Param("termId") Long termId);

    @Select("""
            SELECT r.id AS recognitionId, r.course_id AS courseId, r.category_id AS categoryId,
                   r.credits, r.source_type AS sourceType, r.title,
                   c.course_code AS courseCode, c.course_name AS courseName,
                   cat.category_name AS categoryName
            FROM stu_credit_recognition r
            LEFT JOIN base_course c ON c.id = r.course_id AND c.deleted = 0
            LEFT JOIN base_course_category cat ON cat.id = r.category_id AND cat.deleted = 0
            WHERE r.student_id = #{studentId} AND r.status = 'APPROVED' AND r.deleted = 0
            """)
    List<Map<String, Object>> selectRecognitions(@Param("studentId") Long studentId);

    @Select("""
            SELECT COALESCE(SUM(ps.max_credits), 0) AS substitutionCap
            FROM plan_credit_substitution ps
            JOIN base_course_category target ON target.id = ps.target_category_id AND target.deleted = 0
            WHERE ps.program_id = #{programId} AND ps.deleted = 0 AND ps.status = 1
              AND target.is_public_elective = 1
            """)
    Map<String, Object> selectSubstitutionCap(@Param("programId") Long programId);

    @Update("""
            <script>
            UPDATE base_student
            <set>
              <if test="phone != null">phone = #{phone},</if>
              <if test="email != null">email = #{email},</if>
              <if test="address != null">address = #{address},</if>
              update_time = NOW(),
              update_by = #{userId}
            </set>
            WHERE user_id = #{userId} AND deleted = 0
            </script>
            """)
    int updateStudentContact(@Param("userId") Long userId,
                             @Param("phone") String phone,
                             @Param("email") String email,
                             @Param("address") String address);
}