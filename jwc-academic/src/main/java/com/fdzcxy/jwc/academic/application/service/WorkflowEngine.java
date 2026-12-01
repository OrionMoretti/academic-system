package com.fdzcxy.jwc.academic.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fdzcxy.jwc.academic.application.entity.ApplicationForm;
import com.fdzcxy.jwc.academic.application.entity.WfDefinition;
import com.fdzcxy.jwc.academic.application.entity.WfInstance;
import com.fdzcxy.jwc.academic.application.entity.WfNodeDefinition;
import com.fdzcxy.jwc.academic.application.entity.WfRecord;
import com.fdzcxy.jwc.academic.application.entity.WfTask;
import com.fdzcxy.jwc.academic.application.entity.WfUrge;
import com.fdzcxy.jwc.academic.application.handler.ApplicationHandler;
import com.fdzcxy.jwc.academic.application.handler.ApplicationHandlerRegistry;
import com.fdzcxy.jwc.academic.application.mapper.WfDefinitionMapper;
import com.fdzcxy.jwc.academic.application.mapper.WfInstanceMapper;
import com.fdzcxy.jwc.academic.application.mapper.WfNodeDefinitionMapper;
import com.fdzcxy.jwc.academic.application.mapper.WfRecordMapper;
import com.fdzcxy.jwc.academic.application.mapper.WfTaskMapper;
import com.fdzcxy.jwc.academic.application.mapper.WfUrgeMapper;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一审批流引擎。
 *
 * <p>流程固定为“系部初审 → 教务复审 → 办结”，但节点配置存放在 wf_node_definition，
 * 后续可扩展更多节点。引擎只负责实例/任务/记录状态流转和回调业务 handler，
 * 不依赖具体申请类型。</p>
 *
 * <p>并发控制：所有任务处理都使用 status='PENDING' 的 CAS update，两个人同时点击审批
 * 只有一个人能成功；业务回调与工作流状态在同一个事务中提交。</p>
 */
@Service
public class WorkflowEngine {

    /** 节点类型：审批节点。 */
    public static final String NODE_APPROVE = "APPROVE";
    /** 节点类型：结束节点。 */
    public static final String NODE_END = "END";

    private final WfDefinitionMapper definitionMapper;
    private final WfNodeDefinitionMapper nodeMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final WfRecordMapper recordMapper;
    private final WfUrgeMapper urgeMapper;
    private final ApplicationHandlerRegistry handlerRegistry;
    private final WorkflowSupport support;
    private final JdbcTemplate jdbc;

    public WorkflowEngine(WfDefinitionMapper definitionMapper,
                          WfNodeDefinitionMapper nodeMapper,
                          WfInstanceMapper instanceMapper,
                          WfTaskMapper taskMapper,
                          WfRecordMapper recordMapper,
                          WfUrgeMapper urgeMapper,
                          ApplicationHandlerRegistry handlerRegistry,
                          WorkflowSupport support,
                          JdbcTemplate jdbc) {
        this.definitionMapper = definitionMapper;
        this.nodeMapper = nodeMapper;
        this.instanceMapper = instanceMapper;
        this.taskMapper = taskMapper;
        this.recordMapper = recordMapper;
        this.urgeMapper = urgeMapper;
        this.handlerRegistry = handlerRegistry;
        this.support = support;
        this.jdbc = jdbc;
    }

    /** 提交申请并启动流程。 */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(String businessType, Long businessId, String title) {
        ApplicationHandler<?> handler = handlerRegistry.require(businessType);
        Long exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM wf_instance WHERE deleted=0 AND business_type=? AND business_id=? "
                        + "AND status='PENDING'", Long.class, businessType, businessId);
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.APPLICATION_PENDING_EXISTS);
        }
        WfDefinition definition = definitionMapper.selectOne(new QueryWrapper<WfDefinition>()
                .eq("flow_code", businessType).eq("status", 1)
                .orderByDesc("version_no").last("LIMIT 1"));
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_DEFINITION_NOT_FOUND);
        }
        List<WfNodeDefinition> nodes = nodeMapper.selectList(new QueryWrapper<WfNodeDefinition>()
                .eq("definition_id", definition.getId()).orderByAsc("node_order"));
        if (nodes.isEmpty()) {
            throw new BizException(ErrorCode.WORKFLOW_NODE_NOT_FOUND);
        }
        Map<String, Object> student = safeStudent(handler.getForm(businessId).getStudentId());
        WfInstance instance = new WfInstance();
        instance.setInstanceNo(support.instanceNo());
        instance.setDefinitionId(definition.getId());
        instance.setBusinessType(businessType);
        instance.setBusinessId(businessId);
        instance.setTitle(title == null || title.isBlank() ? handler.displayName() : title);
        instance.setApplicantId(support.userId());
        instance.setApplicantDeptId(WorkflowSupport.asLong(student.get("deptId")));
        instance.setStatus("PENDING");
        instance.setSubmitTime(LocalDateTime.now());
        instanceMapper.insert(instance);

        // 绑定业务单与流程实例
        jdbc.update("UPDATE " + handler.tableName()
                + " SET wf_instance_id=?, status='PENDING' WHERE id=?", instance.getId(), businessId);
        record(instance.getId(), null, "SUBMIT", "提交申请", support.userId(), null);
        WfNodeDefinition first = firstApproveNode(nodes);
        createTasks(instance, definition.getId(), first, nodes);
        return instance.getId();
    }

    /** 审批通过当前任务；同一节点全部通过后流转到下一节点。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> approve(Long taskId, String comment) {
        WfTask task = requirePendingTask(taskId);
        Long userId = support.userId();
        casCompleteTask(taskId, "APPROVED", comment, userId);
        WfInstance instance = instanceMapper.selectById(task.getInstanceId());
        record(instance.getId(), taskId, "APPROVE", comment, userId, null);

        Long remain = taskMapper.selectCount(new QueryWrapper<WfTask>()
                .eq("instance_id", instance.getId())
                .eq("node_code", task.getNodeCode())
                .eq("status", "PENDING"));
        if (remain != null && remain > 0) {
            return result(instance.getId(), "PENDING", task.getNodeCode());
        }
        WfNodeDefinition current = nodeMapper.selectOne(new QueryWrapper<WfNodeDefinition>()
                .eq("definition_id", instance.getDefinitionId())
                .eq("node_code", task.getNodeCode()).last("LIMIT 1"));
        List<WfNodeDefinition> nodes = nodeMapper.selectList(new QueryWrapper<WfNodeDefinition>()
                .eq("definition_id", instance.getDefinitionId()).orderByAsc("node_order"));
        WfNodeDefinition next = nextNode(nodes, current == null ? 0 : current.getNodeOrder());
        if (next == null || NODE_END.equals(next.getNodeType())) {
            instance.setStatus("APPROVED");
            instance.setCurrentNodeCode(next == null ? "END" : next.getNodeCode());
            instance.setFinishTime(LocalDateTime.now());
            instanceMapper.updateById(instance);
            finishBusiness(instance, "APPROVED");
            return result(instance.getId(), "APPROVED", "END");
        }
        instance.setCurrentNodeCode(next.getNodeCode());
        instanceMapper.updateById(instance);
        createTasks(instance, instance.getDefinitionId(), next, nodes);
        return result(instance.getId(), "PENDING", next.getNodeCode());
    }

    /** 驳回：当前任务驳回后整个流程终止，其余待办任务取消。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reject(Long taskId, String comment) {
        WfTask task = requirePendingTask(taskId);
        Long userId = support.userId();
        casCompleteTask(taskId, "REJECTED", comment, userId);
        cancelOtherTasks(task.getInstanceId(), taskId, userId);
        WfInstance instance = instanceMapper.selectById(task.getInstanceId());
        instance.setStatus("REJECTED");
        instance.setFinishTime(LocalDateTime.now());
        instanceMapper.updateById(instance);
        record(instance.getId(), taskId, "REJECT", comment, userId, null);
        finishBusiness(instance, "REJECTED");
        return result(instance.getId(), "REJECTED", task.getNodeCode());
    }

    /** 申请人撤回：仅首节点未审批且允许撤回时可用。 */
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long instanceId, String reason) {
        WfInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null || !"PENDING".equals(instance.getStatus())) {
            throw new BizException(ErrorCode.WORKFLOW_INSTANCE_STATUS);
        }
        if (!support.userId().equals(instance.getApplicantId()) && !support.isAdmin()) {
            throw new BizException(ErrorCode.WORKFLOW_WITHDRAW_FORBIDDEN);
        }
        WfTask approved = taskMapper.selectOne(new QueryWrapper<WfTask>()
                .eq("instance_id", instanceId).eq("status", "APPROVED").last("LIMIT 1"));
        if (approved != null) {
            throw new BizException(ErrorCode.WORKFLOW_WITHDRAW_FORBIDDEN);
        }
        WfNodeDefinition node = nodeMapper.selectOne(new QueryWrapper<WfNodeDefinition>()
                .eq("definition_id", instance.getDefinitionId())
                .eq("node_code", instance.getCurrentNodeCode()).last("LIMIT 1"));
        if (node != null && Integer.valueOf(0).equals(node.getAllowWithdraw())) {
            throw new BizException(ErrorCode.WORKFLOW_WITHDRAW_FORBIDDEN);
        }
        instance.setStatus("WITHDRAWN");
        instance.setFinishTime(LocalDateTime.now());
        instanceMapper.updateById(instance);
        cancelAllPendingTasks(instanceId);
        record(instanceId, null, "WITHDRAW", reason, support.userId(), null);
        finishBusiness(instance, "WITHDRAWN");
    }

    /** 催办：同一实例 1 小时内只允许一次。 */
    @Transactional(rollbackFor = Exception.class)
    public void urge(Long instanceId, String content) {
        WfInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null || !"PENDING".equals(instance.getStatus())) {
            throw new BizException(ErrorCode.WORKFLOW_INSTANCE_STATUS);
        }
        LocalDateTime now = LocalDateTime.now();
        if (instance.getLastUrgeTime() != null && instance.getLastUrgeTime().plusHours(1).isAfter(now)) {
            throw new BizException(ErrorCode.WORKFLOW_URGE_TOO_FREQUENT);
        }
        instance.setLastUrgeTime(now);
        instanceMapper.updateById(instance);
        WfTask task = taskMapper.selectOne(new QueryWrapper<WfTask>()
                .eq("instance_id", instanceId).eq("status", "PENDING").last("LIMIT 1"));
        WfUrge urge = new WfUrge();
        urge.setInstanceId(instanceId);
        urge.setTaskId(task == null ? null : task.getId());
        urge.setUrgerId(support.userId());
        urge.setTargetUserId(task == null ? null : task.getAssigneeId());
        urge.setContent(content);
        urge.setUrgeTime(now);
        urgeMapper.insert(urge);
        record(instanceId, task == null ? null : task.getId(), "URGE", content, support.userId(), null);
    }

    /** 转办：当前处理人把任务转给同角色另一人。 */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long taskId, Long targetUserId, String comment) {
        WfTask task = requirePendingTask(taskId);
        Long target = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE id=? AND deleted=0 AND status=1",
                Long.class, targetUserId);
        if (target == null || target == 0) {
            throw new BizException(ErrorCode.WORKFLOW_TRANSFER_INVALID);
        }
        Long userId = support.userId();
        casCompleteTask(taskId, "TRANSFERRED", comment, userId);
        WfTask next = new WfTask();
        next.setInstanceId(task.getInstanceId());
        next.setNodeCode(task.getNodeCode());
        next.setNodeOrder(task.getNodeOrder());
        next.setAssigneeId(targetUserId);
        next.setAssigneeRole(task.getAssigneeRole());
        next.setAssigneeDeptId(task.getAssigneeDeptId());
        next.setStatus("PENDING");
        next.setDeadlineTime(task.getDeadlineTime());
        taskMapper.insert(next);
        record(task.getInstanceId(), taskId, "TRANSFER", comment, userId, null);
    }

    /** 当前用户待办。 */
    public List<Map<String, Object>> todo(int limit) {
        return mapRows(jdbc.queryForList(
                "SELECT t.id AS taskId,t.instance_id AS instanceId,t.node_code AS nodeCode,t.node_order AS nodeOrder,"
                        + "t.deadline_time AS deadlineTime,i.instance_no AS instanceNo,i.title,i.business_type AS businessType,"
                        + "i.applicant_id AS applicantId,i.status AS instanceStatus,i.submit_time AS submitTime "
                        + "FROM wf_task t JOIN wf_instance i ON i.id=t.instance_id "
                        + "WHERE t.deleted=0 AND i.deleted=0 AND t.status='PENDING' AND t.assignee_id=? "
                        + "ORDER BY t.deadline_time ASC,t.id ASC LIMIT " + Math.max(1, Math.min(limit, 200)),
                support.userId()));
    }

    /** 当前用户已办。 */
    public List<Map<String, Object>> done(int limit) {
        return mapRows(jdbc.queryForList(
                "SELECT t.id AS taskId,t.instance_id AS instanceId,t.node_code AS nodeCode,t.status AS taskStatus,"
                        + "t.comment,t.handle_time AS handleTime,i.instance_no AS instanceNo,i.title,"
                        + "i.business_type AS businessType,i.status AS instanceStatus "
                        + "FROM wf_task t JOIN wf_instance i ON i.id=t.instance_id "
                        + "WHERE t.deleted=0 AND i.deleted=0 AND t.assignee_id=? AND t.status IN ('APPROVED','REJECTED','TRANSFERRED') "
                        + "ORDER BY t.handle_time DESC,t.id DESC LIMIT " + Math.max(1, Math.min(limit, 200)),
                support.userId()));
    }

    /** 我发起的实例。 */
    public Map<String, Object> myInstances(String status, Integer pageNum, Integer pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE i.deleted=0 AND i.applicant_id=? ");
        args.add(support.userId());
        if (status != null && !status.isBlank()) {
            where.append(" AND i.status=? ");
            args.add(status);
        }
        String countSql = "SELECT COUNT(*) FROM wf_instance i" + where;
        String dataSql = "SELECT i.*,d.flow_name AS flowName FROM wf_instance i "
                + "LEFT JOIN wf_definition d ON d.id=i.definition_id" + where
                + " ORDER BY i.submit_time DESC,i.id DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    /** 实例详情：实例 + 节点任务 + 操作记录。 */
    public Map<String, Object> instanceDetail(Long instanceId) {
        Map<String, Object> instance = jdbc.queryForMap("SELECT i.*,d.flow_name AS flowName "
                + "FROM wf_instance i LEFT JOIN wf_definition d ON d.id=i.definition_id WHERE i.id=?", instanceId);
        Map<String, Object> mapped = WorkflowSupport.camel(instance);
        List<Map<String, Object>> tasks = mapRows(jdbc.queryForList(
                "SELECT t.*,u.real_name AS assigneeName FROM wf_task t LEFT JOIN sys_user u ON u.id=t.assignee_id "
                        + "WHERE t.deleted=0 AND t.instance_id=? ORDER BY t.node_order,t.id", instanceId));
        List<Map<String, Object>> records = mapRows(jdbc.queryForList(
                "SELECT r.*,u.real_name AS operatorName FROM wf_record r LEFT JOIN sys_user u ON u.id=r.operator_id "
                        + "WHERE r.deleted=0 AND r.instance_id=? ORDER BY r.operate_time,r.id", instanceId));
        mapped.put("tasks", tasks);
        mapped.put("records", records);
        return mapped;
    }

    /** 全量流程台账，供教务导出。 */
    public List<Map<String, Object>> adminInstances() {
        return mapRows(jdbc.queryForList(
                "SELECT i.instance_no AS instanceNo,i.title,i.business_type AS businessType,"
                        + "i.status,i.submit_time AS submitTime,i.finish_time AS finishTime,"
                        + "u.real_name AS applicantName "
                        + "FROM wf_instance i LEFT JOIN sys_user u ON u.id=i.applicant_id "
                        + "WHERE i.deleted=0 ORDER BY i.submit_time DESC,i.id DESC"));
    }

    private WfNodeDefinition firstApproveNode(List<WfNodeDefinition> nodes) {
        for (WfNodeDefinition node : nodes) {
            if (NODE_APPROVE.equals(node.getNodeType())) {
                return node;
            }
        }
        throw new BizException(ErrorCode.WORKFLOW_NODE_NOT_FOUND);
    }

    private WfNodeDefinition nextNode(List<WfNodeDefinition> nodes, int currentOrder) {
        for (WfNodeDefinition node : nodes) {
            if (node.getNodeOrder() != null && node.getNodeOrder() > currentOrder) {
                return node;
            }
        }
        return null;
    }

    private void createTasks(WfInstance instance, Long definitionId, WfNodeDefinition node,
                             List<WfNodeDefinition> nodes) {
        List<Long> approvers = resolveApprovers(node, instance.getApplicantDeptId());
        if (approvers.isEmpty()) {
            throw new BizException(ErrorCode.WORKFLOW_APPROVER_NOT_FOUND);
        }
        instance.setCurrentNodeCode(node.getNodeCode());
        instanceMapper.updateById(instance);
        for (Long approver : approvers) {
            WfTask task = new WfTask();
            task.setInstanceId(instance.getId());
            task.setNodeCode(node.getNodeCode());
            task.setNodeOrder(node.getNodeOrder());
            task.setAssigneeId(approver);
            task.setAssigneeRole(node.getApproverValue());
            task.setAssigneeDeptId(node.getApproverType() != null && node.getApproverType().contains("DEPT")
                    ? instance.getApplicantDeptId() : null);
            task.setStatus("PENDING");
            task.setDeadlineTime(LocalDateTime.now().plusHours(node.getTimeoutHours() == null ? 48 : node.getTimeoutHours()));
            taskMapper.insert(task);
        }
    }

    /** 按节点配置解析审批人。DEPT_ROLE 限定申请人部门，ROLE 为全校角色池。 */
    private List<Long> resolveApprovers(WfNodeDefinition node, Long applicantDeptId) {
        if ("USER".equalsIgnoreCase(node.getApproverType())) {
            try {
                return List.of(Long.parseLong(node.getApproverValue()));
            } catch (NumberFormatException e) {
                return List.of();
            }
        }
        String roleCode = node.getApproverValue();
        if (roleCode == null || roleCode.isBlank()) {
            return List.of();
        }
        boolean deptLimited = "DEPT_ROLE".equalsIgnoreCase(node.getApproverType());
        String sql = "SELECT DISTINCT u.id FROM sys_user u "
                + "JOIN sys_user_role ur ON ur.user_id=u.id AND ur.deleted=0 "
                + "JOIN sys_role r ON r.id=ur.role_id AND r.deleted=0 "
                + "WHERE u.deleted=0 AND u.status=1 AND r.role_code=? "
                + (deptLimited ? "AND u.dept_id=? " : "") + "ORDER BY u.id";
        if (deptLimited) {
            return jdbc.queryForList(sql, Long.class, roleCode, applicantDeptId);
        }
        return jdbc.queryForList(sql, Long.class, roleCode);
    }

    private WfTask requirePendingTask(Long taskId) {
        WfTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.WORKFLOW_TASK_NOT_FOUND);
        }
        if (!"PENDING".equals(task.getStatus())) {
            throw new BizException(ErrorCode.WORKFLOW_TASK_HANDLED);
        }
        if (!support.userId().equals(task.getAssigneeId())) {
            throw new BizException(ErrorCode.WORKFLOW_NOT_ASSIGNEE);
        }
        return task;
    }

    private void casCompleteTask(Long taskId, String status, String comment, Long userId) {
        int rows = taskMapper.update(null, new UpdateWrapper<WfTask>()
                .eq("id", taskId).eq("status", "PENDING")
                .set("status", status).set("comment", comment)
                .set("handle_time", LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.WORKFLOW_TASK_HANDLED);
        }
    }

    private void cancelOtherTasks(Long instanceId, Long keepTaskId, Long userId) {
        taskMapper.update(null, new UpdateWrapper<WfTask>()
                .eq("instance_id", instanceId).eq("status", "PENDING").ne("id", keepTaskId)
                .set("status", "CANCELED").set("handle_time", LocalDateTime.now()));
    }

    private void cancelAllPendingTasks(Long instanceId) {
        taskMapper.update(null, new UpdateWrapper<WfTask>()
                .eq("instance_id", instanceId).eq("status", "PENDING")
                .set("status", "CANCELED").set("handle_time", LocalDateTime.now()));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void finishBusiness(WfInstance instance, String status) {
        ApplicationHandler handler = handlerRegistry.require(instance.getBusinessType());
        String table = handler.tableName();
        jdbc.update("UPDATE " + table + " SET status=?, finish_time=? WHERE id=?",
                status, LocalDateTime.now(), instance.getBusinessId());
        ApplicationForm form = (ApplicationForm) handler.getForm(instance.getBusinessId());
        if ("APPROVED".equals(status)) {
            handler.onApproved(form);
        } else if ("REJECTED".equals(status)) {
            handler.onRejected(form);
        } else {
            handler.onWithdrawn(form);
        }
    }

    private void record(Long instanceId, Long taskId, String action, String comment,
                        Long operatorId, String snapshot) {
        WfRecord record = new WfRecord();
        record.setInstanceId(instanceId);
        record.setTaskId(taskId);
        record.setNodeCode(instanceId == null ? null : null);
        record.setOperatorId(operatorId);
        record.setAction(action);
        record.setComment(comment);
        record.setSnapshotJson(snapshot);
        record.setOperateTime(LocalDateTime.now());
        recordMapper.insert(record);
    }

    private Map<String, Object> result(Long instanceId, String status, String nodeCode) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instanceId", instanceId);
        result.put("status", status);
        result.put("currentNodeCode", nodeCode);
        return result;
    }

    private List<Map<String, Object>> mapRows(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            result.add(WorkflowSupport.camel(row));
        }
        return result;
    }

    private Map<String, Object> safeStudent(Long studentId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id,s.dept_id AS deptId FROM base_student s WHERE s.id=? AND s.deleted=0", studentId);
        return rows.isEmpty() ? new LinkedHashMap<>() : rows.get(0);
    }
}