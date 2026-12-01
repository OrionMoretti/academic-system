package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.entity.SysRuleConfig;
import com.fdzcxy.jwc.system.entity.SysRuleConfigLog;
import com.fdzcxy.jwc.system.mapper.SysRuleConfigLogMapper;
import com.fdzcxy.jwc.system.mapper.SysRuleConfigMapper;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 规则参数管理。
 *
 * <p>参数只允许在线改值，不允许改 key/类型；修改前按 value_type 校验，
 * 写入历史表并 version+1。这样论文可说明“改制度不改代码”。</p>
 */
@Service
@RequiredArgsConstructor
public class SysRuleConfigAdminService {

    private final SysRuleConfigMapper configMapper;
    private final SysRuleConfigLogMapper logMapper;
    private final ObjectMapper objectMapper;

    public List<String> groups() {
        return configMapper.selectGroups();
    }

    public PageResult<SystemVos.RuleConfigVO> page(int pageNum, int pageSize, String group, String keyword) {
        Page<SysRuleConfig> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysRuleConfig> wrapper = new LambdaQueryWrapper<SysRuleConfig>()
                .eq(StringUtils.hasText(group), SysRuleConfig::getRuleGroup, group)
                .and(StringUtils.hasText(keyword), w -> w.like(SysRuleConfig::getConfigKey, keyword)
                        .or().like(SysRuleConfig::getConfigName, keyword))
                .orderByAsc(SysRuleConfig::getRuleGroup).orderByAsc(SysRuleConfig::getConfigKey);
        Page<SysRuleConfig> result = configMapper.selectPage(page, wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toVO).toList(),
                result.getTotal(), pageNum, pageSize);
    }

    @Transactional
    public void update(Long id, SystemDtos.RuleConfigUpdateDTO dto) {
        SysRuleConfig config = configMapper.selectById(id);
        if (config == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "规则参数不存在");
        }
        if (!Integer.valueOf(1).equals(config.getEditable())) {
            throw new BizException(ErrorCode.BIZ_RULE, "该参数不允许在线修改");
        }
        validateValue(config.getValueType(), dto.getConfigValue());
        String oldValue = config.getConfigValue();

        SysRuleConfigLog log = new SysRuleConfigLog();
        log.setConfigId(config.getId());
        log.setConfigKey(config.getConfigKey());
        log.setOldValue(oldValue);
        log.setNewValue(dto.getConfigValue());
        log.setChangeReason(dto.getChangeReason());
        log.setEffectiveTermId(config.getEffectiveTermId());
        log.setOperatorId(SecurityUtils.getUserId());
        log.setOperateTime(LocalDateTime.now());
        logMapper.insert(log);

        config.setConfigValue(dto.getConfigValue());
        config.setVersion((config.getVersion() == null ? 1 : config.getVersion()) + 1);
        configMapper.updateById(config);
    }

    public List<SystemVos.RuleConfigLogVO> history(Long id) {
        if (configMapper.selectById(id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "规则参数不存在");
        }
        return logMapper.selectList(new LambdaQueryWrapper<SysRuleConfigLog>()
                        .eq(SysRuleConfigLog::getConfigId, id)
                        .orderByDesc(SysRuleConfigLog::getOperateTime))
                .stream().map(this::toLogVO).toList();
    }

    private void validateValue(String valueType, String value) {
        try {
            switch (valueType == null ? "" : valueType.toUpperCase()) {
                case "INT" -> Integer.parseInt(value.trim());
                case "DECIMAL" -> new BigDecimal(value.trim());
                case "BOOLEAN" -> {
                    String v = value.trim().toLowerCase();
                    if (!"true".equals(v) && !"false".equals(v)) {
                        throw new IllegalArgumentException();
                    }
                }
                case "JSON" -> objectMapper.readTree(value);
                case "STRING" -> {
                    // 字符串不限制内容
                }
                default -> throw new IllegalArgumentException();
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数值不符合 " + valueType + " 类型");
        }
    }

    private SystemVos.RuleConfigVO toVO(SysRuleConfig config) {
        SystemVos.RuleConfigVO vo = new SystemVos.RuleConfigVO();
        vo.setId(config.getId());
        vo.setRuleGroup(config.getRuleGroup());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigName(config.getConfigName());
        vo.setConfigValue(config.getConfigValue());
        vo.setValueType(config.getValueType());
        vo.setUnit(config.getUnit());
        vo.setEffectiveTermId(config.getEffectiveTermId());
        vo.setEffectiveDate(config.getEffectiveDate());
        vo.setVersion(config.getVersion());
        vo.setEditable(config.getEditable());
        vo.setStatus(config.getStatus());
        vo.setRemark(config.getRemark());
        vo.setUpdateTime(config.getUpdateTime());
        return vo;
    }

    private SystemVos.RuleConfigLogVO toLogVO(SysRuleConfigLog log) {
        SystemVos.RuleConfigLogVO vo = new SystemVos.RuleConfigLogVO();
        vo.setId(log.getId());
        vo.setConfigId(log.getConfigId());
        vo.setConfigKey(log.getConfigKey());
        vo.setOldValue(log.getOldValue());
        vo.setNewValue(log.getNewValue());
        vo.setChangeReason(log.getChangeReason());
        vo.setOperatorId(log.getOperatorId());
        vo.setOperateTime(log.getOperateTime());
        return vo;
    }
}
