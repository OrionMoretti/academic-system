package com.fdzcxy.jwc.academic.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fdzcxy.jwc.academic.application.dto.WorkflowDtos;
import com.fdzcxy.jwc.academic.application.entity.WfDefinition;
import com.fdzcxy.jwc.academic.application.entity.WfNodeDefinition;
import com.fdzcxy.jwc.academic.application.mapper.WfDefinitionMapper;
import com.fdzcxy.jwc.academic.application.mapper.WfNodeDefinitionMapper;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程定义维护服务。
 *
 * <p>模块 9 不引入可视化流程设计器，教务管理员维护内置流程的名称、节点顺序和
 * 审批角色；发布时把同 flowCode 的旧版本停用，保证同一业务类型只有一个生效版本。</p>
 */
@Service
public class WorkflowDefinitionService {

    private final WfDefinitionMapper definitionMapper;
    private final WfNodeDefinitionMapper nodeMapper;

    public WorkflowDefinitionService(WfDefinitionMapper definitionMapper,
                                     WfNodeDefinitionMapper nodeMapper) {
        this.definitionMapper = definitionMapper;
        this.nodeMapper = nodeMapper;
    }

    /** 分页查询流程定义。 */
    public PageResult<WfDefinition> page(String keyword, String businessType, Integer status,
                                         Integer pageNum, Integer pageSize) {
        QueryWrapper<WfDefinition> wrapper = new QueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like("flow_name", keyword).or().like("flow_code", keyword));
        }
        if (businessType != null && !businessType.isBlank()) {
            wrapper.eq("business_type", businessType);
        }
        if (status != null) {
            wrapper.eq("status", status);
        }
        wrapper.orderByDesc("id");
        Page<WfDefinition> page = definitionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    /** 详情：定义 + 节点。 */
    public Map<String, Object> detail(Long id) {
        WfDefinition definition = require(id);
        List<WfNodeDefinition> nodes = nodeMapper.selectList(new QueryWrapper<WfNodeDefinition>()
                .eq("definition_id", id).orderByAsc("node_order"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("definition", definition);
        result.put("nodes", nodes);
        return result;
    }

    /**
     * 新增或修改草稿。
     *
     * <p>发布后的定义只允许改名称/描述，不允许改节点；需要改节点先复制新版本。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(Long id, WorkflowDtos.DefinitionSaveDTO dto) {
        if (dto.getFlowCode() == null || dto.getFlowCode().isBlank()
                || dto.getBusinessType() == null || dto.getBusinessType().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "流程编码和业务类型不能为空");
        }
        WfDefinition definition = id == null ? new WfDefinition() : require(id);
        if (definition.getStatus() != null && definition.getStatus() == 1 && id != null) {
            throw new BizException(ErrorCode.WORKFLOW_DEFINITION_STATUS, "已发布流程不可编辑，请新建版本");
        }
        definition.setFlowCode(dto.getFlowCode());
        definition.setFlowName(dto.getFlowName());
        definition.setBusinessType(dto.getBusinessType());
        definition.setVersionNo(dto.getVersionNo() == null ? 1 : dto.getVersionNo());
        definition.setDescription(dto.getDescription());
        definition.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        if (id == null) {
            definitionMapper.insert(definition);
        } else {
            definitionMapper.updateById(definition);
            nodeMapper.delete(new QueryWrapper<WfNodeDefinition>().eq("definition_id", id));
        }
        if (dto.getNodes() != null && !dto.getNodes().isEmpty()) {
            for (WorkflowDtos.NodeDTO nodeDto : dto.getNodes()) {
                WfNodeDefinition node = new WfNodeDefinition();
                node.setDefinitionId(definition.getId());
                node.setNodeCode(nodeDto.getNodeCode());
                node.setNodeName(nodeDto.getNodeName());
                node.setNodeOrder(nodeDto.getNodeOrder());
                node.setNodeType(nodeDto.getNodeType());
                node.setApproverType(nodeDto.getApproverType());
                node.setApproverValue(nodeDto.getApproverValue());
                node.setAllowWithdraw(nodeDto.getAllowWithdraw() == null ? 1 : nodeDto.getAllowWithdraw());
                node.setTimeoutHours(nodeDto.getTimeoutHours() == null ? 48 : nodeDto.getTimeoutHours());
                nodeMapper.insert(node);
            }
        }
        return definition.getId();
    }

    /** 发布：校验节点、停用同 flowCode 旧版本。 */
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        WfDefinition definition = require(id);
        List<WfNodeDefinition> nodes = nodeMapper.selectList(new QueryWrapper<WfNodeDefinition>()
                .eq("definition_id", id).orderByAsc("node_order"));
        if (nodes.isEmpty()) {
            throw new BizException(ErrorCode.WORKFLOW_NODE_NOT_FOUND);
        }
        long approveCount = nodes.stream().filter(n -> "APPROVE".equals(n.getNodeType())).count();
        if (approveCount == 0) {
            throw new BizException(ErrorCode.WORKFLOW_NODE_NOT_FOUND, "至少需要一个审批节点");
        }
        definitionMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<WfDefinition>()
                .eq("flow_code", definition.getFlowCode()).eq("status", 1)
                .set("status", 0).set("update_time", LocalDateTime.now()));
        definition.setStatus(1);
        definition.setUpdateTime(LocalDateTime.now());
        definitionMapper.updateById(definition);
    }

    private WfDefinition require(Long id) {
        WfDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException(ErrorCode.WORKFLOW_DEFINITION_NOT_FOUND);
        }
        return definition;
    }
}