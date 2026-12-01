package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.system.entity.SysLoginLog;
import com.fdzcxy.jwc.system.entity.SysOperLog;
import com.fdzcxy.jwc.system.mapper.SysLoginLogMapper;
import com.fdzcxy.jwc.system.mapper.SysOperLogMapper;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 操作日志 / 登录日志查询。
 */
@Service
@RequiredArgsConstructor
public class SysLogService {

    private final SysOperLogMapper operLogMapper;
    private final SysLoginLogMapper loginLogMapper;

    public PageResult<SystemVos.OperLogVO> operPage(int pageNum, int pageSize, String keyword,
                                                    Integer status, String startDate, String endDate) {
        Page<SysOperLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysOperLog> wrapper = new LambdaQueryWrapper<SysOperLog>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysOperLog::getTitle, keyword)
                        .or().like(SysOperLog::getOperName, keyword))
                .eq(status != null, SysOperLog::getStatus, status)
                .ge(StringUtils.hasText(startDate), SysOperLog::getOperTime, start(startDate))
                .lt(StringUtils.hasText(endDate), SysOperLog::getOperTime, endExclusive(endDate))
                .orderByDesc(SysOperLog::getOperTime).orderByDesc(SysOperLog::getId);
        Page<SysOperLog> result = operLogMapper.selectPage(page, wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toVO).toList(),
                result.getTotal(), pageNum, pageSize);
    }

    public SystemVos.OperLogVO operDetail(Long id) {
        SysOperLog log = operLogMapper.selectById(id);
        if (log == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "操作日志不存在");
        }
        return toVO(log);
    }

    public PageResult<SystemVos.LoginLogVO> loginPage(int pageNum, int pageSize, String keyword,
                                                      Integer status, String startDate, String endDate) {
        Page<SysLoginLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysLoginLog> wrapper = new LambdaQueryWrapper<SysLoginLog>()
                .like(StringUtils.hasText(keyword), SysLoginLog::getUsername, keyword)
                .eq(status != null, SysLoginLog::getStatus, status)
                .ge(StringUtils.hasText(startDate), SysLoginLog::getLoginTime, start(startDate))
                .lt(StringUtils.hasText(endDate), SysLoginLog::getLoginTime, endExclusive(endDate))
                .orderByDesc(SysLoginLog::getLoginTime).orderByDesc(SysLoginLog::getId);
        Page<SysLoginLog> result = loginLogMapper.selectPage(page, wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toVO).toList(),
                result.getTotal(), pageNum, pageSize);
    }

    private LocalDateTime start(String date) {
        if (!StringUtils.hasText(date)) {
            return null;
        }
        try {
            return LocalDate.parse(date).atStartOfDay();
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "日期格式应为 yyyy-MM-dd");
        }
    }

    private LocalDateTime endExclusive(String date) {
        LocalDateTime start = start(date);
        return start == null ? null : start.plusDays(1);
    }

    private SystemVos.OperLogVO toVO(SysOperLog log) {
        SystemVos.OperLogVO vo = new SystemVos.OperLogVO();
        vo.setId(log.getId());
        vo.setTitle(log.getTitle());
        vo.setBusinessType(log.getBusinessType());
        vo.setMethod(log.getMethod());
        vo.setRequestMethod(log.getRequestMethod());
        vo.setOperUserId(log.getOperUserId());
        vo.setOperName(log.getOperName());
        vo.setDeptName(log.getDeptName());
        vo.setOperUrl(log.getOperUrl());
        vo.setOperIp(log.getOperIp());
        vo.setOperLocation(log.getOperLocation());
        vo.setOperParam(log.getOperParam());
        vo.setJsonResult(log.getJsonResult());
        vo.setStatus(log.getStatus());
        vo.setErrorMsg(log.getErrorMsg());
        vo.setCostTime(log.getCostTime());
        vo.setOperTime(log.getOperTime());
        return vo;
    }

    private SystemVos.LoginLogVO toVO(SysLoginLog log) {
        SystemVos.LoginLogVO vo = new SystemVos.LoginLogVO();
        vo.setId(log.getId());
        vo.setUsername(log.getUsername());
        vo.setIp(log.getIp());
        vo.setLocation(log.getLocation());
        vo.setBrowser(log.getBrowser());
        vo.setOs(log.getOs());
        vo.setStatus(log.getStatus());
        vo.setMsg(log.getMsg());
        vo.setLoginTime(log.getLoginTime());
        return vo;
    }
}
