package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.entity.SysDictData;
import com.fdzcxy.jwc.system.entity.SysDictType;
import com.fdzcxy.jwc.system.mapper.SysDictDataMapper;
import com.fdzcxy.jwc.system.mapper.SysDictTypeMapper;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 数据字典。类型编码唯一，同一类型下字典值唯一；按编码取启用数据项给前端下拉框。
 */
@Service
@RequiredArgsConstructor
public class SysDictService {

    private final SysDictTypeMapper typeMapper;
    private final SysDictDataMapper dataMapper;

    public PageResult<SystemVos.DictTypeVO> typePage(int pageNum, int pageSize, String keyword, Integer status) {
        Page<SysDictType> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysDictType> wrapper = new LambdaQueryWrapper<SysDictType>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysDictType::getDictCode, keyword)
                        .or().like(SysDictType::getDictName, keyword))
                .eq(status != null, SysDictType::getStatus, status)
                .orderByAsc(SysDictType::getId);
        Page<SysDictType> result = typeMapper.selectPage(page, wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toTypeVO).toList(),
                result.getTotal(), pageNum, pageSize);
    }

    public List<SystemVos.DictTypeVO> typeList() {
        return typeMapper.selectList(new LambdaQueryWrapper<SysDictType>()
                        .eq(SysDictType::getStatus, 1).orderByAsc(SysDictType::getDictCode))
                .stream().map(this::toTypeVO).toList();
    }

    @Transactional
    public Long createType(SystemDtos.DictTypeDTO dto) {
        if (typeMapper.selectCount(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getDictCode, dto.getDictCode())) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "字典编码已存在");
        }
        SysDictType type = new SysDictType();
        type.setDictCode(dto.getDictCode());
        type.setDictName(dto.getDictName());
        type.setStatus(dto.getStatus());
        type.setRemark(dto.getRemark());
        typeMapper.insert(type);
        return type.getId();
    }

    @Transactional
    public void updateType(Long id, SystemDtos.DictTypeDTO dto) {
        SysDictType type = requireType(id);
        if (!type.getDictCode().equals(dto.getDictCode())
                && typeMapper.selectCount(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getDictCode, dto.getDictCode()).ne(SysDictType::getId, id)) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "字典编码已存在");
        }
        type.setDictCode(dto.getDictCode());
        type.setDictName(dto.getDictName());
        type.setStatus(dto.getStatus());
        type.setRemark(dto.getRemark());
        typeMapper.updateById(type);
    }

    @Transactional
    public void deleteType(Long id) {
        requireType(id);
        if (dataMapper.selectCount(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictTypeId, id)) > 0) {
            throw new BizException(ErrorCode.DATA_REFERENCED, "字典下存在数据项，不能删除");
        }
        typeMapper.deleteById(id);
    }

    public PageResult<SystemVos.DictDataVO> dataPage(Long typeId, int pageNum, int pageSize, Integer status) {
        if (typeId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "字典类型不能为空");
        }
        Page<SysDictData> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysDictData> wrapper = new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictTypeId, typeId)
                .eq(status != null, SysDictData::getStatus, status)
                .orderByAsc(SysDictData::getDictSort).orderByAsc(SysDictData::getId);
        Page<SysDictData> result = dataMapper.selectPage(page, wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toDataVO).toList(),
                result.getTotal(), pageNum, pageSize);
    }

    @Transactional
    public Long createData(SystemDtos.DictDataDTO dto) {
        requireType(dto.getDictTypeId());
        if (dataMapper.selectCount(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictTypeId, dto.getDictTypeId())
                .eq(SysDictData::getDictValue, dto.getDictValue())) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "该字典值已存在");
        }
        SysDictData data = new SysDictData();
        copyData(data, dto);
        dataMapper.insert(data);
        return data.getId();
    }

    @Transactional
    public void updateData(Long id, SystemDtos.DictDataDTO dto) {
        SysDictData data = dataMapper.selectById(id);
        if (data == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典数据不存在");
        }
        requireType(dto.getDictTypeId());
        if (dataMapper.selectCount(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictTypeId, dto.getDictTypeId())
                .eq(SysDictData::getDictValue, dto.getDictValue())
                .ne(SysDictData::getId, id)) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "该字典值已存在");
        }
        copyData(data, dto);
        dataMapper.updateById(data);
    }

    @Transactional
    public void deleteData(Long id) {
        if (dataMapper.selectById(id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典数据不存在");
        }
        dataMapper.deleteById(id);
    }

    public List<SystemVos.DictDataVO> byCode(String dictCode) {
        SysDictType type = typeMapper.selectOne(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getDictCode, dictCode).last("LIMIT 1"));
        if (type == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典类型不存在");
        }
        return dataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                        .eq(SysDictData::getDictTypeId, type.getId())
                        .eq(SysDictData::getStatus, 1)
                        .orderByAsc(SysDictData::getDictSort))
                .stream().map(this::toDataVO).toList();
    }

    private void copyData(SysDictData data, SystemDtos.DictDataDTO dto) {
        data.setDictTypeId(dto.getDictTypeId());
        data.setDictLabel(dto.getDictLabel());
        data.setDictValue(dto.getDictValue());
        data.setDictSort(dto.getDictSort() == null ? 0 : dto.getDictSort());
        data.setCssClass(dto.getCssClass());
        data.setIsDefault(dto.getIsDefault() == null ? 0 : dto.getIsDefault());
        data.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        data.setRemark(dto.getRemark());
    }

    private SysDictType requireType(Long id) {
        SysDictType type = typeMapper.selectById(id);
        if (type == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典类型不存在");
        }
        return type;
    }

    private SystemVos.DictTypeVO toTypeVO(SysDictType type) {
        SystemVos.DictTypeVO vo = new SystemVos.DictTypeVO();
        vo.setId(type.getId());
        vo.setDictCode(type.getDictCode());
        vo.setDictName(type.getDictName());
        vo.setStatus(type.getStatus());
        vo.setRemark(type.getRemark());
        vo.setCreateTime(type.getCreateTime());
        return vo;
    }

    private SystemVos.DictDataVO toDataVO(SysDictData data) {
        SystemVos.DictDataVO vo = new SystemVos.DictDataVO();
        vo.setId(data.getId());
        vo.setDictTypeId(data.getDictTypeId());
        vo.setDictLabel(data.getDictLabel());
        vo.setDictValue(data.getDictValue());
        vo.setDictSort(data.getDictSort());
        vo.setCssClass(data.getCssClass());
        vo.setIsDefault(data.getIsDefault());
        vo.setStatus(data.getStatus());
        vo.setRemark(data.getRemark());
        return vo;
    }
}
