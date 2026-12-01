package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.log.OperLog;
import com.fdzcxy.jwc.system.service.SysDictService;
import com.fdzcxy.jwc.system.vo.SystemVos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据字典接口。类型与数据项分开管理；按编码取启用项给前端下拉框。
 */
@RestController
@RequestMapping("/api/system/dicts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class SysDictController {

    private final SysDictService dictService;

    @GetMapping("/types/page")
    public Result<PageResult<SystemVos.DictTypeVO>> typePage(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return Result.ok(dictService.typePage(pageNum, Math.min(pageSize, 100), keyword, status));
    }

    @GetMapping("/types")
    public Result<List<SystemVos.DictTypeVO>> typeList() {
        return Result.ok(dictService.typeList());
    }

    @PostMapping("/types")
    @OperLog(title = "新增字典类型", businessType = "INSERT")
    public Result<Long> createType(@Valid @RequestBody SystemDtos.DictTypeDTO dto) {
        return Result.ok(dictService.createType(dto));
    }

    @PutMapping("/types/{id}")
    @OperLog(title = "编辑字典类型", businessType = "UPDATE")
    public Result<Void> updateType(@PathVariable Long id, @Valid @RequestBody SystemDtos.DictTypeDTO dto) {
        dictService.updateType(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/types/{id}")
    @OperLog(title = "删除字典类型", businessType = "DELETE")
    public Result<Void> deleteType(@PathVariable Long id) {
        dictService.deleteType(id);
        return Result.ok();
    }

    @GetMapping("/data/page")
    public Result<PageResult<SystemVos.DictDataVO>> dataPage(
            @RequestParam Long typeId,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) Integer status) {
        return Result.ok(dictService.dataPage(typeId, pageNum, Math.min(pageSize, 100), status));
    }

    @PostMapping("/data")
    @OperLog(title = "新增字典数据", businessType = "INSERT")
    public Result<Long> createData(@Valid @RequestBody SystemDtos.DictDataDTO dto) {
        return Result.ok(dictService.createData(dto));
    }

    @PutMapping("/data/{id}")
    @OperLog(title = "编辑字典数据", businessType = "UPDATE")
    public Result<Void> updateData(@PathVariable Long id, @Valid @RequestBody SystemDtos.DictDataDTO dto) {
        dictService.updateData(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/data/{id}")
    @OperLog(title = "删除字典数据", businessType = "DELETE")
    public Result<Void> deleteData(@PathVariable Long id) {
        dictService.deleteData(id);
        return Result.ok();
    }

    @GetMapping("/data/by-code/{dictCode}")
    public Result<List<SystemVos.DictDataVO>> byCode(@PathVariable String dictCode) {
        return Result.ok(dictService.byCode(dictCode));
    }
}
