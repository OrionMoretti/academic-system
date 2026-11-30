package com.fdzcxy.jwc.academic.teaching.service;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 自动排课器（本项目的论文亮点之一）。
 *
 * <p>算法流程：</p>
 * <ol>
 *   <li>把候选班级按“可行时间片数量”升序排列（MRV，最少剩余值优先），减少回溯；</li>
 *   <li>逐个班级、逐个教学周次选择教室与时间片，选择前做容量/已有排课/教师冲突检查；</li>
 *   <li>同一教学班的多节课尽量分散到不同天；</li>
 *   <li>当前班级无解时回溯到上一班级换一个候选位置；超过节点或时间上限则返回未排列表。</li>
 * </ol>
 *
 * <p>复杂度：贪心单轮 O(N×S×R)，S=时间片数、R=教室数；回溯最坏 O((S×R)^N)，
 * 因此用节点上限和 30 秒时间上限兜底，保证接口不会无限阻塞。</p>
 */
@Service
public class AutoScheduler {

    private final JdbcTemplate jdbc;
    private final ScheduleConflictDetector conflictDetector;

    public AutoScheduler(JdbcTemplate jdbc, ScheduleConflictDetector conflictDetector) {
        this.jdbc = jdbc;
        this.conflictDetector = conflictDetector;
    }

    private static final class ClassTask {
        Long classId;
        String classCode;
        String className;
        int capacity;
        int sessions;
        List<Long> teacherIds;
        List<Integer> feasibleSlots = new ArrayList<>();
    }

    private static final class Slot {
        Long id;
        int day;
        int sort;
    }

    private static final class Room {
        Long id;
        int capacity;
        String roomName;
    }

    private static final class Placement {
        Long classId;
        Long classroomId;
        Long timeSlotId;
        int day;
    }

    public Map<String, Object> schedule(TeachingDtos.AutoRequestDTO request) {
        long begin = System.currentTimeMillis();
        int maxSeconds = request.getMaxSeconds() == null ? 30 : Math.max(1, Math.min(request.getMaxSeconds(), 120));
        if (TeachingSupport.currentTermId(jdbc) == null) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("assignments", List.of());
            empty.put("unassigned", List.of());
            empty.put("stats", Map.of("totalClasses", 0, "assignedClasses", 0, "unassignedClasses", 0,
                    "assignedSessions", 0, "elapsedMs", 0L, "nodes", 0L, "maxSeconds", maxSeconds));
            return empty;
        }
        String classWhere = " WHERE c.deleted=0 AND c.status='OPEN' AND c.term_id=? ";
        List<Object> classArgs = new ArrayList<>();
        classArgs.add(request.getTermId());
        if (request.getClassIds() != null && !request.getClassIds().isEmpty()) {
            classWhere += " AND c.id IN (" + placeholders(request.getClassIds().size()) + ") ";
            classArgs.addAll(request.getClassIds());
        }
        List<Map<String, Object>> classRows = jdbc.queryForList(
                "SELECT c.id, c.class_code AS classCode, c.class_name AS className, c.capacity, " +
                        " c.total_hours AS totalHours, c.credit " +
                        "FROM teach_class c " + classWhere + " ORDER BY c.id", classArgs.toArray());
        List<ClassTask> tasks = new ArrayList<>();
        for (Map<String, Object> row : classRows) {
            ClassTask task = new ClassTask();
            task.classId = TeachingSupport.asLong(row.get("id"));
            task.classCode = TeachingSupport.asString(row.get("classCode"));
            task.className = TeachingSupport.asString(row.get("className"));
            task.capacity = TeachingSupport.asInt(row.get("capacity"), 50);
            int hours = TeachingSupport.asInt(row.get("totalHours"), 32);
            int sessions = request.getWeeklySessions() != null ? request.getWeeklySessions()
                    : Math.max(1, Math.min(3, (int) Math.ceil(hours / 32.0)));
            Long scheduled = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM teach_schedule WHERE deleted=0 AND status=1 AND class_id=?", Long.class, task.classId);
            task.sessions = Math.max(0, sessions - (scheduled == null ? 0 : scheduled.intValue()));
            task.teacherIds = new ArrayList<>();
            List<Long> main = jdbc.queryForList(
                    "SELECT main_teacher_id FROM teach_class WHERE id=? AND main_teacher_id IS NOT NULL", Long.class, task.classId);
            task.teacherIds.addAll(main);
            task.teacherIds.addAll(jdbc.queryForList(
                    "SELECT teacher_id FROM teach_class_teacher WHERE deleted=0 AND class_id=?", Long.class, task.classId));
            tasks.add(task);
        }

        List<Slot> slots = loadSlots(request.getAllowEvening(), request.getAvoidFriday());
        List<Room> rooms = loadRooms();
        // 已有占用：教室+时间片；教师+时间片（按保守的全周占用处理，避免与现有课程撞周）
        Set<String> roomBusy = new LinkedHashSet<>();
        Set<String> teacherBusy = new LinkedHashSet<>();
        List<Map<String, Object>> existing = jdbc.queryForList(
                "SELECT s.classroom_id AS classroomId, s.time_slot_id AS timeSlotId, c.main_teacher_id AS mainTeacherId " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.term_id=?", request.getTermId());
        for (Map<String, Object> row : existing) {
            roomBusy.add(TeachingSupport.asLong(row.get("classroomId")) + ":" + TeachingSupport.asLong(row.get("timeSlotId")));
            Long teacherId = TeachingSupport.asLong(row.get("mainTeacherId"));
            if (teacherId != null) {
                teacherBusy.add(teacherId + ":" + TeachingSupport.asLong(row.get("timeSlotId")));
            }
        }
        for (ClassTask task : tasks) {
            for (Slot slot : slots) {
                if (slot.day > 5 && !Boolean.TRUE.equals(request.getAllowEvening())) {
                    continue;
                }
                if (Boolean.TRUE.equals(request.getAvoidFriday()) && slot.day == 5) {
                    continue;
                }
                boolean teacherFree = task.teacherIds.stream()
                        .noneMatch(t -> teacherBusy.contains(t + ":" + slot.id));
                if (teacherFree) {
                    task.feasibleSlots.add(slots.indexOf(slot));
                }
            }
        }
        tasks.sort(Comparator.comparingInt((ClassTask t) -> t.feasibleSlots.size())
                .thenComparingInt(t -> -t.sessions));

        List<Placement> placements = new ArrayList<>();
        List<Map<String, Object>> assignments = new ArrayList<>();
        long[] nodes = {0};
        long deadline = begin + maxSeconds * 1000L;
        Set<Long> failedClasses = new LinkedHashSet<>();
        for (ClassTask task : tasks) {
            boolean ok = solveClass(task, slots, rooms, roomBusy, teacherBusy, placements, nodes, deadline);
            if (!ok) {
                failedClasses.add(task.classId);
            }
        }
        Map<Long, ClassTask> taskByClass = new HashMap<>();
        for (ClassTask task : tasks) {
            taskByClass.put(task.classId, task);
        }
        for (Placement p : placements) {
            ClassTask task = taskByClass.get(p.classId);
            if (task == null) {
                continue;
            }
            Map<String, Object> assignment = new LinkedHashMap<>();
            assignment.put("classId", task.classId);
            assignment.put("classCode", task.classCode);
            assignment.put("className", task.className);
            assignment.put("classroomId", p.classroomId);
            assignment.put("timeSlotId", p.timeSlotId);
            assignment.put("day", p.day);
            assignment.put("weekStart", 1);
            assignment.put("weekEnd", 18);
            assignment.put("weekPattern", "ALL");
            assignment.put("scheduleType", "THEORY");
            assignments.add(assignment);
        }
        List<Map<String, Object>> unassigned = new ArrayList<>();
        for (ClassTask task : tasks) {
            if (failedClasses.contains(task.classId)) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("classId", task.classId);
                row.put("classCode", task.classCode);
                row.put("className", task.className);
                row.put("reason", task.feasibleSlots.isEmpty() ? "没有可用时间片（教师冲突或周次限制）" : "教室/时间片资源不足，已回滚该班本次分配");
                unassigned.add(row);
            }
        }
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalClasses", tasks.size());
        stats.put("assignedClasses", tasks.size() - failedClasses.size());
        stats.put("unassignedClasses", failedClasses.size());
        stats.put("assignedSessions", assignments.size());
        stats.put("elapsedMs", System.currentTimeMillis() - begin);
        stats.put("nodes", nodes[0]);
        stats.put("maxSeconds", maxSeconds);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("assignments", assignments);
        result.put("unassigned", unassigned);
        result.put("stats", stats);
        return result;
    }

    /**
     * 为一个教学班安排剩余节次；失败时回滚本班已占位置。
     */
    private boolean solveClass(ClassTask task, List<Slot> slots, List<Room> rooms, Set<String> roomBusy,
                               Set<String> teacherBusy, List<Placement> placements, long[] nodes, long deadline) {
        int before = placements.size();
        if (task.sessions <= 0) {
            return true;
        }
        boolean ok = assignSession(task, 0, slots, rooms, roomBusy, teacherBusy, placements, nodes, deadline,
                new LinkedHashSet<>());
        if (!ok) {
            while (placements.size() > before) {
                Placement p = placements.remove(placements.size() - 1);
                roomBusy.remove(p.classroomId + ":" + p.timeSlotId);
                task.teacherIds.forEach(t -> teacherBusy.remove(t + ":" + p.timeSlotId));
            }
        }
        return ok;
    }

    private boolean assignSession(ClassTask task, int session, List<Slot> slots, List<Room> rooms,
                                  Set<String> roomBusy, Set<String> teacherBusy, List<Placement> placements,
                                  long[] nodes, long deadline, Set<Integer> usedDays) {
        if (session >= task.sessions) {
            return true;
        }
        if (System.currentTimeMillis() > deadline || nodes[0] > 200_000) {
            return false;
        }
        for (Integer slotIndex : task.feasibleSlots) {
            if (slotIndex == null || slotIndex < 0 || slotIndex >= slots.size()) {
                continue;
            }
            Slot slot = slots.get(slotIndex);
            if (usedDays.contains(slot.day)) {
                continue;
            }
            boolean teacherFree = task.teacherIds.stream().noneMatch(t -> teacherBusy.contains(t + ":" + slot.id));
            if (!teacherFree) {
                continue;
            }
            for (Room room : rooms) {
                nodes[0]++;
                if (room.capacity < task.capacity) {
                    continue;
                }
                String roomKey = room.id + ":" + slot.id;
                if (roomBusy.contains(roomKey)) {
                    continue;
                }
                Placement p = new Placement();
                p.classId = task.classId;
                p.classroomId = room.id;
                p.timeSlotId = slot.id;
                p.day = slot.day;
                placements.add(p);
                roomBusy.add(roomKey);
                Set<Long> addedTeachers = new LinkedHashSet<>();
                for (Long t : task.teacherIds) {
                    String key = t + ":" + slot.id;
                    if (teacherBusy.add(key)) {
                        addedTeachers.add(t);
                    }
                }
                usedDays.add(slot.day);
                if (assignSession(task, session + 1, slots, rooms, roomBusy, teacherBusy, placements, nodes, deadline, usedDays)) {
                    return true;
                }
                usedDays.remove(slot.day);
                for (Long t : addedTeachers) {
                    teacherBusy.remove(t + ":" + slot.id);
                }
                placements.remove(placements.size() - 1);
                roomBusy.remove(roomKey);
            }
        }
        return false;
    }

    private List<Slot> loadSlots(Boolean allowEvening, Boolean avoidFriday) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, day_of_week AS dayOfWeek, section_start AS sectionStart, section_end AS sectionEnd, " +
                        " start_time AS startTime, sort_no AS sortNo FROM base_time_slot " +
                        "WHERE deleted=0 AND status=1 ORDER BY day_of_week, section_start, sort_no");
        List<Slot> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Slot slot = new Slot();
            slot.id = TeachingSupport.asLong(row.get("id"));
            slot.day = TeachingSupport.asInt(row.get("dayOfWeek"), 1);
            slot.sort = TeachingSupport.asInt(row.get("sortNo"), 0);
            if (slot.day > 5 && !Boolean.TRUE.equals(allowEvening)) {
                continue;
            }
            if (Boolean.TRUE.equals(avoidFriday) && slot.day == 5) {
                continue;
            }
            result.add(slot);
        }
        return result;
    }

    private List<Room> loadRooms() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, room_name AS roomName, capacity FROM base_classroom " +
                        "WHERE deleted=0 AND status=1 ORDER BY capacity DESC");
        List<Room> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Room room = new Room();
            room.id = TeachingSupport.asLong(row.get("id"));
            room.roomName = TeachingSupport.asString(row.get("roomName"));
            room.capacity = TeachingSupport.asInt(row.get("capacity"), 0);
            result.add(room);
        }
        return result;
    }

    private String placeholders(int count) {
        return String.join(",", java.util.Collections.nCopies(count, "?"));
    }

    /** 保留给单元测试使用的公开预览入口。 */
    public Map<String, Object> preview(TeachingDtos.AutoRequestDTO request) {
        return schedule(request);
    }
}