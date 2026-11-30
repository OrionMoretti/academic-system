package com.fdzcxy.jwc.academic.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.entity.ExamArrangement;
import com.fdzcxy.jwc.academic.exam.entity.ExamInvigilator;
import com.fdzcxy.jwc.academic.exam.entity.ExamRoom;
import com.fdzcxy.jwc.academic.exam.entity.ExamStudent;
import com.fdzcxy.jwc.academic.exam.mapper.ExamArrangementMapper;
import com.fdzcxy.jwc.academic.exam.mapper.ExamInvigilatorMapper;
import com.fdzcxy.jwc.academic.exam.mapper.ExamRoomMapper;
import com.fdzcxy.jwc.academic.exam.mapper.ExamStudentMapper;
import com.fdzcxy.jwc.academic.exam.support.ExamSupport;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 考试安排服务。
 *
 * <p>关键规则：</p>
 * <ol>
 *   <li>考试时间必须合法，结束晚于开始；</li>
 *   <li>发布前必须设置考场与监考，并通过学生/教室/监考/教师授课四维冲突检测；</li>
 *   <li>发布时按教学班选课名单生成考试学生名单；</li>
 *   <li>自动排座按学号稳定排序，保证同一学生每次看到相同座位。</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class ExamService {

    private static final Set<String> EXAM_TYPES = Set.of("FINAL", "MAKEUP", "DELAYED", "UNIFIED");

    private final ExamSupport support;
    private final GradeSupport gradeSupport;
    private final ExamConflictDetector conflictDetector;
    private final ExamArrangementMapper examMapper;
    private final ExamRoomMapper roomMapper;
    private final ExamInvigilatorMapper invigilatorMapper;
    private final ExamStudentMapper examStudentMapper;
    private final JdbcTemplate jdbc;

    public Map<String, Object> detect(ExamDtos.ConflictQueryDTO dto) {
        return conflictDetector.detect(dto);
    }

    public PageResult<Map<String, Object>> page(Long termId, String examType, String status, String keyword,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE e.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND e.term_id=? ");
            args.add(termId);
        }
        if (examType != null && !examType.isBlank()) {
            where.append(" AND e.exam_type=? ");
            args.add(examType);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND e.status=? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (e.exam_no LIKE ? OR e.exam_name LIKE ? OR co.course_name LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        String from = " FROM exam_arrangement e LEFT JOIN teach_class tc ON tc.id=e.class_id "
                + "LEFT JOIN base_course co ON co.id=e.course_id ";
        String countSql = "SELECT COUNT(*) " + from + where;
        String dataSql = "SELECT e.id,e.exam_no AS examNo,e.term_id AS termId,e.class_id AS classId,"
                + "e.course_id AS courseId,e.exam_type AS examType,e.exam_name AS examName,"
                + "DATE_FORMAT(e.exam_date,'%Y-%m-%d') examDate,DATE_FORMAT(e.start_time,'%H:%i') startTime,"
                + "DATE_FORMAT(e.end_time,'%H:%i') endTime,e.duration_minutes AS durationMinutes,"
                + "e.seat_count AS seatCount,e.status,DATE_FORMAT(e.publish_time,'%Y-%m-%d %H:%i:%s') publishTime,"
                + "e.remark,tc.class_code AS classCode,co.course_name AS courseName,co.course_code AS courseCode,"
                + "(SELECT COUNT(*) FROM exam_student s WHERE s.deleted=0 AND s.exam_id=e.id) AS studentCount,"
                + "(SELECT COUNT(*) FROM exam_room r WHERE r.deleted=0 AND r.exam_id=e.id) AS roomCount,"
                + "(SELECT COUNT(*) FROM exam_invigilator i WHERE i.deleted=0 AND i.exam_id=e.id) AS invigilatorCount "
                + from + where + " ORDER BY e.exam_date DESC,e.start_time DESC,e.id DESC";
        return gradeSupport.page(countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> exam = examRow(id);
        exam.put("rooms", rooms(id));
        exam.put("invigilators", invigilators(id));
        exam.put("studentCount", support.count(
                "SELECT COUNT(*) FROM exam_student WHERE deleted=0 AND exam_id=?", id));
        return exam;
    }

    private Map<String, Object> examRow(Long id) {
        Map<String, Object> row = support.first(
                "SELECT e.id,e.exam_no AS examNo,e.term_id AS termId,e.class_id AS classId,e.course_id AS courseId,"
                        + "e.exam_type AS examType,e.exam_name AS examName,DATE_FORMAT(e.exam_date,'%Y-%m-%d') examDate,"
                        + "DATE_FORMAT(e.start_time,'%H:%i') startTime,DATE_FORMAT(e.end_time,'%H:%i') endTime,"
                        + "e.duration_minutes AS durationMinutes,e.seat_count AS seatCount,e.status,"
                        + "DATE_FORMAT(e.publish_time,'%Y-%m-%d %H:%i:%s') publishTime,e.remark,"
                        + "tc.class_code AS classCode,tc.class_name AS className,co.course_name AS courseName,"
                        + "co.course_code AS courseCode,t.term_code AS termCode "
                        + "FROM exam_arrangement e LEFT JOIN teach_class tc ON tc.id=e.class_id "
                        + "LEFT JOIN base_course co ON co.id=e.course_id LEFT JOIN base_term t ON t.id=e.term_id "
                        + "WHERE e.deleted=0 AND e.id=?", id);
        if (row == null) {
            throw new BizException(ErrorCode.EXAM_NOT_FOUND);
        }
        return row;
    }

    @Transactional
    public Long save(ExamDtos.ExamSaveDTO dto) {
        validateType(dto.getExamType());
        LocalDate date = support.date(dto.getExamDate());
        LocalTime start = support.time(dto.getStartTime());
        LocalTime end = support.time(dto.getEndTime());
        if (!start.isBefore(end)) {
            throw new BizException(ErrorCode.EXAM_TIME_INVALID, "结束时间必须晚于开始时间");
        }
        Integer duration = dto.getDurationMinutes();
        if (duration == null || duration <= 0) {
            duration = (int) java.time.Duration.between(start, end).toMinutes();
        }
        Long classId = dto.getClassId();
        Long courseId = dto.getCourseId();
        if (classId != null) {
            Map<String, Object> cls = support.classInfo(classId);
            if (courseId == null) {
                courseId = support.asLong(cls.get("course_id"), 0L);
            }
        }
        ExamArrangement exam;
        if (dto.getId() == null) {
            exam = new ExamArrangement();
            exam.setExamNo(support.genNo(noPrefix(dto.getExamType())));
            exam.setStatus("DRAFT");
            exam.setSeatCount(0);
        } else {
            exam = examMapper.selectById(dto.getId());
            if (exam == null) {
                throw new BizException(ErrorCode.EXAM_NOT_FOUND);
            }
            if (!"DRAFT".equals(exam.getStatus())) {
                throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "只有草稿考试可以修改");
            }
        }
        exam.setTermId(dto.getTermId());
        exam.setClassId(classId);
        exam.setCourseId(courseId);
        exam.setExamType(dto.getExamType());
        exam.setExamName(dto.getExamName());
        exam.setExamDate(date);
        exam.setStartTime(start);
        exam.setEndTime(end);
        exam.setDurationMinutes(duration);
        exam.setRemark(dto.getRemark());
        if (dto.getId() == null) {
            examMapper.insert(exam);
            dto.setId(exam.getId());
        } else {
            examMapper.updateById(exam);
        }
        if (dto.getRooms() != null) {
            saveRooms(exam.getId(), dto.getRooms());
        }
        if (dto.getInvigilators() != null) {
            saveInvigilators(exam.getId(), dto.getInvigilators());
        }
        return exam.getId();
    }

    @Transactional
    public void remove(Long id) {
        Map<String, Object> exam = examRow(id);
        if (!"DRAFT".equals(support.str(exam.get("status")))) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "只有草稿考试可以删除");
        }
        examMapper.deleteById(id);
        jdbc.update("UPDATE exam_room SET deleted=1 WHERE deleted=0 AND exam_id=?", id);
        jdbc.update("UPDATE exam_invigilator SET deleted=1 WHERE deleted=0 AND exam_id=?", id);
    }

    public List<Map<String, Object>> rooms(Long examId) {
        return support.list(
                "SELECT r.id,r.exam_id AS examId,r.classroom_id AS classroomId,r.seat_count AS seatCount,"
                        + "r.room_order AS roomOrder,r.remark,cr.room_no AS roomNo,cr.capacity,"
                        + "b.building_name AS buildingName "
                        + "FROM exam_room r LEFT JOIN base_classroom cr ON cr.id=r.classroom_id "
                        + "LEFT JOIN base_building b ON b.id=cr.building_id "
                        + "WHERE r.deleted=0 AND r.exam_id=? ORDER BY r.room_order,r.id", examId);
    }

    @Transactional
    public void saveRooms(Long examId, List<ExamDtos.ExamRoomDTO> list) {
        Map<String, Object> exam = examRow(examId);
        if (!"DRAFT".equals(support.str(exam.get("status")))) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "只有草稿考试可以修改考场");
        }
        if (list == null || list.isEmpty()) {
            throw new BizException(ErrorCode.EXAM_ROOMS_REQUIRED);
        }
        int order = 1;
        for (ExamDtos.ExamRoomDTO item : list) {
            Map<String, Object> room = support.first(
                    "SELECT id,capacity FROM base_classroom WHERE deleted=0 AND id=?", item.getClassroomId());
            if (room == null) {
                throw new BizException(ErrorCode.EXAM_ROOM_NOT_FOUND, "教室不存在");
            }
            int capacity = support.asInt(room.get("capacity"), 0);
            int seats = item.getSeatCount() == null ? capacity : item.getSeatCount();
            if (seats <= 0 || seats > capacity) {
                throw new BizException(ErrorCode.EXAM_CAPACITY_INVALID, "考场座位数超过教室容量");
            }
            item.setSeatCount(seats);
            item.setRoomOrder(item.getRoomOrder() == null ? order : item.getRoomOrder());
            order++;
        }
        jdbc.update("UPDATE exam_room SET deleted=1 WHERE deleted=0 AND exam_id=?", examId);
        for (ExamDtos.ExamRoomDTO item : list) {
            ExamRoom room = new ExamRoom();
            room.setExamId(examId);
            room.setClassroomId(item.getClassroomId());
            room.setSeatCount(item.getSeatCount());
            room.setRoomOrder(item.getRoomOrder());
            room.setRemark(item.getRemark());
            roomMapper.insert(room);
        }
        jdbc.update("UPDATE exam_arrangement SET seat_count=? WHERE id=?", support.seatTotal(examId), examId);
    }

    public List<Map<String, Object>> invigilators(Long examId) {
        return support.list(
                "SELECT i.id,i.exam_id AS examId,i.room_id AS roomId,i.teacher_id AS teacherId,i.role,i.remark,"
                        + "t.teacher_no AS teacherNo,t.teacher_name AS teacherName,cr.room_no AS roomNo "
                        + "FROM exam_invigilator i LEFT JOIN base_teacher t ON t.id=i.teacher_id "
                        + "LEFT JOIN exam_room er ON er.id=i.room_id "
                        + "LEFT JOIN base_classroom cr ON cr.id=er.classroom_id "
                        + "WHERE i.deleted=0 AND i.exam_id=? ORDER BY i.room_id,i.role DESC,i.id", examId);
    }

    @Transactional
    public void saveInvigilators(Long examId, List<ExamDtos.ExamInvigilatorDTO> list) {
        Map<String, Object> exam = examRow(examId);
        if (!"DRAFT".equals(support.str(exam.get("status")))) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "只有草稿考试可以修改监考");
        }
        List<Map<String, Object>> rooms = rooms(examId);
        if (rooms.isEmpty()) {
            throw new BizException(ErrorCode.EXAM_ROOMS_REQUIRED);
        }
        Set<Long> roomIds = new java.util.HashSet<>();
        for (Map<String, Object> room : rooms) {
            roomIds.add(support.asLong(room.get("id"), 0L));
        }
        long chiefByRoom = 0;
        for (ExamDtos.ExamInvigilatorDTO item : list) {
            if (!roomIds.contains(item.getRoomId())) {
                throw new BizException(ErrorCode.EXAM_ROOM_NOT_FOUND, "监考考场不属于本考试");
            }
            Map<String, Object> teacher = support.first(
                    "SELECT id FROM base_teacher WHERE deleted=0 AND id=?", item.getTeacherId());
            if (teacher == null) {
                throw new BizException(ErrorCode.EXAM_INVIGILATOR_NOT_FOUND, "监考教师不存在");
            }
            if ("CHIEF".equalsIgnoreCase(item.getRole())) {
                chiefByRoom++;
            }
        }
        if (chiefByRoom == 0) {
            throw new BizException(ErrorCode.EXAM_INVIGILATOR_REQUIRED, "至少设置一名主监考");
        }
        // 保存前做四维冲突检测
        ExamDtos.ConflictQueryDTO q = new ExamDtos.ConflictQueryDTO();
        q.setExamId(examId);
        q.setClassId(exam.get("classId") == null ? null : support.asLong(exam.get("classId"), 0L));
        q.setExamDate(support.str(exam.get("examDate")));
        q.setStartTime(support.str(exam.get("startTime")));
        q.setEndTime(support.str(exam.get("endTime")));
        q.setClassroomIds(rooms.stream().map(r -> support.asLong(r.get("classroomId"), 0L)).toList());
        q.setInvigilatorIds(list.stream().map(ExamDtos.ExamInvigilatorDTO::getTeacherId).distinct().toList());
        Map<String, Object> conflicts = conflictDetector.detect(q);
        if (Boolean.TRUE.equals(conflicts.get("conflict"))) {
            throw new BizException(ErrorCode.EXAM_ROOM_CONFLICT, "存在考试冲突，请先处理冲突");
        }
        jdbc.update("UPDATE exam_invigilator SET deleted=1 WHERE deleted=0 AND exam_id=?", examId);
        for (ExamDtos.ExamInvigilatorDTO item : list) {
            ExamInvigilator invigilator = new ExamInvigilator();
            invigilator.setExamId(examId);
            invigilator.setRoomId(item.getRoomId());
            invigilator.setTeacherId(item.getTeacherId());
            invigilator.setRole(item.getRole() == null ? "INVIGILATOR" : item.getRole());
            invigilator.setRemark(item.getRemark());
            invigilatorMapper.insert(invigilator);
        }
    }

    @Transactional
    public void publish(Long id) {
        Map<String, Object> exam = examRow(id);
        if (!"DRAFT".equals(support.str(exam.get("status")))) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "只有草稿考试可以发布");
        }
        List<Map<String, Object>> rooms = rooms(id);
        if (rooms.isEmpty()) {
            throw new BizException(ErrorCode.EXAM_ROOMS_REQUIRED);
        }
        List<Map<String, Object>> invigilators = invigilators(id);
        if (invigilators.isEmpty()) {
            throw new BizException(ErrorCode.EXAM_INVIGILATOR_REQUIRED);
        }
        // 先同步学生名单，再校验容量
        syncStudents(id);
        long students = support.count("SELECT COUNT(*) FROM exam_student WHERE deleted=0 AND exam_id=?", id);
        int seats = rooms.stream().mapToInt(r -> support.asInt(r.get("seatCount"), 0)).sum();
        if (students > seats) {
            throw new BizException(ErrorCode.EXAM_CAPACITY_INVALID,
                    "考生人数 " + students + " 超过考场座位数 " + seats);
        }
        ExamDtos.ConflictQueryDTO q = new ExamDtos.ConflictQueryDTO();
        q.setExamId(id);
        q.setClassId(exam.get("classId") == null ? null : support.asLong(exam.get("classId"), 0L));
        q.setExamDate(support.str(exam.get("examDate")));
        q.setStartTime(support.str(exam.get("startTime")));
        q.setEndTime(support.str(exam.get("endTime")));
        q.setClassroomIds(rooms.stream().map(r -> support.asLong(r.get("classroomId"), 0L)).toList());
        q.setInvigilatorIds(invigilators.stream().map(i -> support.asLong(i.get("teacherId"), 0L)).toList());
        Map<String, Object> conflicts = conflictDetector.detect(q);
        if (Boolean.TRUE.equals(conflicts.get("conflict"))) {
            throw new BizException(ErrorCode.EXAM_ROOM_CONFLICT, "存在考试冲突，禁止发布");
        }
        examMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ExamArrangement>()
                .eq(ExamArrangement::getId, id)
                .eq(ExamArrangement::getStatus, "DRAFT")
                .set(ExamArrangement::getStatus, "PUBLISHED")
                .set(ExamArrangement::getPublishTime, LocalDateTime.now()));
    }

    @Transactional
    public void cancel(Long id) {
        Map<String, Object> exam = examRow(id);
        String status = support.str(exam.get("status"));
        if (!Set.of("DRAFT", "PUBLISHED").contains(status)) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "当前状态不能取消");
        }
        jdbc.update("UPDATE exam_arrangement SET status='CANCELED' WHERE id=?", id);
    }

    /** 按教学班选课名单生成考生名单；已存在的学生不重复插入。 */
    @Transactional
    public int syncStudents(Long examId) {
        Map<String, Object> exam = examRow(examId);
        Long classId = exam.get("classId") == null ? null : support.asLong(exam.get("classId"), 0L);
        if (classId == null) {
            return 0;
        }
        List<Map<String, Object>> students = support.list(
                "SELECT DISTINCT s.student_id FROM enroll_selection s "
                        + "WHERE s.deleted=0 AND s.class_id=? AND s.status='SELECTED' AND s.student_id IS NOT NULL",
                classId);
        int inserted = 0;
        for (Map<String, Object> row : students) {
            Long studentId = support.asLong(row.get("student_id"), 0L);
            if (studentId <= 0) {
                continue;
            }
            long exists = support.count(
                    "SELECT COUNT(*) FROM exam_student WHERE deleted=0 AND exam_id=? AND student_id=?",
                    examId, studentId);
            if (exists > 0) {
                continue;
            }
            ExamStudent student = new ExamStudent();
            student.setExamId(examId);
            student.setStudentId(studentId);
            student.setExamStatus("NORMAL");
            examStudentMapper.insert(student);
            inserted++;
        }
        return inserted;
    }

    public PageResult<Map<String, Object>> students(Long examId, Long roomId, String keyword,
                                                    long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE s.deleted=0 AND s.exam_id=? ");
        List<Object> args = new ArrayList<>();
        args.add(examId);
        if (roomId != null) {
            where.append(" AND s.room_id=? ");
            args.add(roomId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (st.student_no LIKE ? OR st.student_name LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        String from = " FROM exam_student s JOIN base_student st ON st.id=s.student_id "
                + "LEFT JOIN exam_room er ON er.id=s.room_id "
                + "LEFT JOIN base_classroom cr ON cr.id=er.classroom_id ";
        String countSql = "SELECT COUNT(*) " + from + where;
        String dataSql = "SELECT s.id,s.exam_id AS examId,s.room_id AS roomId,s.student_id AS studentId,"
                + "s.seat_no AS seatNo,s.admission_no AS admissionNo,s.exam_status AS examStatus,s.score,"
                + "st.student_no AS studentNo,st.student_name AS studentName,cr.room_no AS roomNo " + from + where
                + " ORDER BY st.student_no,s.id";
        return gradeSupport.page(countSql, dataSql, args, pageNum, pageSize);
    }

    /** 自动排座：按教室顺序和教室内座位顺序，学号升序稳定分配。 */
    @Transactional
    public Map<String, Object> seating(Long examId, ExamDtos.SeatingDTO dto) {
        Map<String, Object> exam = examRow(examId);
        if ("CANCELED".equals(support.str(exam.get("status")))) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID);
        }
        List<Map<String, Object>> rooms = rooms(examId);
        if (rooms.isEmpty()) {
            throw new BizException(ErrorCode.EXAM_ROOMS_REQUIRED);
        }
        List<Map<String, Object>> students = support.list(
                "SELECT s.id,s.student_id AS studentId,st.student_no AS studentNo "
                        + "FROM exam_student s JOIN base_student st ON st.id=s.student_id "
                        + "WHERE s.deleted=0 AND s.exam_id=? ORDER BY st.student_no", examId);
        if (students.isEmpty()) {
            syncStudents(examId);
            students = support.list(
                    "SELECT s.id,s.student_id AS studentId,st.student_no AS studentNo "
                            + "FROM exam_student s JOIN base_student st ON st.id=s.student_id "
                            + "WHERE s.deleted=0 AND s.exam_id=? ORDER BY st.student_no", examId);
        }
        if ("RANDOM".equalsIgnoreCase(dto.getStrategy())) {
            students = new ArrayList<>(students);
            java.util.Collections.shuffle(students);
        }
        int index = 0;
        for (Map<String, Object> room : rooms) {
            Long roomId = support.asLong(room.get("id"), 0L);
            int seats = support.asInt(room.get("seatCount"), 0);
            for (int i = 1; i <= seats && index < students.size(); i++, index++) {
                Map<String, Object> student = students.get(index);
                String seatNo = support.str(room.get("roomOrder")) + "-" + String.format("%02d", i);
                jdbc.update("UPDATE exam_student SET room_id=?,seat_no=? WHERE id=?",
                        roomId, seatNo, support.asLong(student.get("id"), 0L));
            }
            if (index >= students.size()) {
                break;
            }
        }
        if (index < students.size()) {
            throw new BizException(ErrorCode.EXAM_CAPACITY_INVALID, "考场座位不足，仍有学生未排座");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("examId", examId);
        result.put("seated", index);
        result.put("rooms", rooms.size());
        return result;
    }

    public List<Map<String, Object>> myExams(Long studentId) {
        return support.list(
                "SELECT e.id,e.exam_no AS examNo,e.exam_name AS examName,e.exam_type AS examType,"
                        + "DATE_FORMAT(e.exam_date,'%Y-%m-%d') examDate,DATE_FORMAT(e.start_time,'%H:%i') startTime,"
                        + "DATE_FORMAT(e.end_time,'%H:%i') endTime,e.status,s.seat_no AS seatNo,"
                        + "s.admission_no AS admissionNo,s.exam_status AS examStatus,s.score,"
                        + "cr.room_no AS roomNo,b.building_name AS buildingName,co.course_name AS courseName "
                        + "FROM exam_student s JOIN exam_arrangement e ON e.id=s.exam_id "
                        + "LEFT JOIN exam_room er ON er.id=s.room_id LEFT JOIN base_classroom cr ON cr.id=er.classroom_id "
                        + "LEFT JOIN base_building b ON b.id=cr.building_id LEFT JOIN base_course co ON co.id=e.course_id "
                        + "WHERE s.deleted=0 AND e.deleted=0 AND s.student_id=? AND e.status IN ('PUBLISHED','FINISHED') "
                        + "ORDER BY e.exam_date,e.start_time", studentId);
    }

    public List<Map<String, Object>> myInvigilation(Long teacherId) {
        return support.list(
                "SELECT e.id,e.exam_no AS examNo,e.exam_name AS examName,e.exam_type AS examType,"
                        + "DATE_FORMAT(e.exam_date,'%Y-%m-%d') examDate,DATE_FORMAT(e.start_time,'%H:%i') startTime,"
                        + "DATE_FORMAT(e.end_time,'%H:%i') endTime,e.status,i.role,cr.room_no AS roomNo,"
                        + "b.building_name AS buildingName,co.course_name AS courseName "
                        + "FROM exam_invigilator i JOIN exam_arrangement e ON e.id=i.exam_id "
                        + "LEFT JOIN exam_room er ON er.id=i.room_id LEFT JOIN base_classroom cr ON cr.id=er.classroom_id "
                        + "LEFT JOIN base_building b ON b.id=cr.building_id LEFT JOIN base_course co ON co.id=e.course_id "
                        + "WHERE i.deleted=0 AND e.deleted=0 AND i.teacher_id=? AND e.status IN ('PUBLISHED','FINISHED') "
                        + "ORDER BY e.exam_date,e.start_time", teacherId);
    }

    public Map<String, Object> statistics(Long termId) {
        Long t = termId == null ? support.currentTermId() : termId;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("termId", t);
        result.put("total", support.count(
                "SELECT COUNT(*) FROM exam_arrangement WHERE deleted=0 AND term_id=?", t));
        result.put("published", support.count(
                "SELECT COUNT(*) FROM exam_arrangement WHERE deleted=0 AND term_id=? AND status='PUBLISHED'", t));
        result.put("draft", support.count(
                "SELECT COUNT(*) FROM exam_arrangement WHERE deleted=0 AND term_id=? AND status='DRAFT'", t));
        result.put("roomCount", support.count(
                "SELECT COUNT(*) FROM exam_room r JOIN exam_arrangement e ON e.id=r.exam_id "
                        + "WHERE r.deleted=0 AND e.deleted=0 AND e.term_id=?", t));
        return result;
    }

    public List<Map<String, Object>> classOptions() {
        return support.list(
                "SELECT c.id,c.class_code AS classCode,c.class_name AS className,co.course_name AS courseName "
                        + "FROM teach_class c LEFT JOIN base_course co ON co.id=c.course_id "
                        + "WHERE c.deleted=0 AND c.term_id=? AND c.status='OPEN' ORDER BY c.class_code",
                support.currentTermId());
    }

    public List<Map<String, Object>> classroomOptions() {
        return support.list(
                "SELECT cr.id,cr.room_no AS roomNo,cr.capacity,b.building_name AS buildingName "
                        + "FROM base_classroom cr LEFT JOIN base_building b ON b.id=cr.building_id "
                        + "WHERE cr.deleted=0 AND cr.status=1 ORDER BY b.building_name,cr.room_no");
    }

    public List<Map<String, Object>> teacherOptions() {
        return support.list(
                "SELECT id,teacher_no AS teacherNo,teacher_name AS teacherName FROM base_teacher "
                        + "WHERE deleted=0 AND status=1 ORDER BY teacher_no");
    }

    public String exportCsv(Long termId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT e.exam_no,e.exam_name,e.exam_type,DATE_FORMAT(e.exam_date,'%Y-%m-%d') exam_date,"
                        + "DATE_FORMAT(e.start_time,'%H:%i') start_time,DATE_FORMAT(e.end_time,'%H:%i') end_time,"
                        + "e.status,tc.class_code,co.course_name FROM exam_arrangement e "
                        + "LEFT JOIN teach_class tc ON tc.id=e.class_id LEFT JOIN base_course co ON co.id=e.course_id "
                        + "WHERE e.deleted=0 AND e.term_id=? ORDER BY e.exam_date,e.start_time", termId);
        StringBuilder sb = new StringBuilder("\uFEFF考试编号,考试名称,类型,日期,开始,结束,状态,教学班,课程\n");
        for (Map<String, Object> r : rows) {
            sb.append(csv(r.get("exam_no"))).append(',').append(csv(r.get("exam_name"))).append(',')
                    .append(csv(r.get("exam_type"))).append(',').append(csv(r.get("exam_date"))).append(',')
                    .append(csv(r.get("start_time"))).append(',').append(csv(r.get("end_time"))).append(',')
                    .append(csv(r.get("status"))).append(',').append(csv(r.get("class_code"))).append(',')
                    .append(csv(r.get("course_name"))).append('\n');
        }
        return sb.toString();
    }

    private String csv(Object v) {
        String s = support.str(v);
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    private String noPrefix(String type) {
        return switch (type) {
            case "MAKEUP" -> "MK";
            case "DELAYED" -> "DY";
            case "UNIFIED" -> "UT";
            default -> "EX";
        };
    }

    private void validateType(String type) {
        if (!EXAM_TYPES.contains(type)) {
            throw new BizException(ErrorCode.EXAM_STATUS_INVALID, "未知考试类型");
        }
    }
}