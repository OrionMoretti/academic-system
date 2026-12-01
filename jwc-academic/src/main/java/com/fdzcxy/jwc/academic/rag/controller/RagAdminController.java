package com.fdzcxy.jwc.academic.rag.controller;

import com.fdzcxy.jwc.academic.rag.dto.RagDtos;
import com.fdzcxy.jwc.academic.rag.service.RagKnowledgeService;
import com.fdzcxy.jwc.academic.rag.vo.RagVos;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 模块 15 知识库管理接口。
 *
 * <p>只有教务管理员可以维护知识库；文档发布时自动重建切片，
 * 因此“保存成功”和“可被检索”是同一个事务结果。</p>
 */
@RestController
@RequestMapping("/api/rag/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','ACADEMIC_ADMIN')")
public class RagAdminController {

    private final RagKnowledgeService knowledgeService;

    /** 文档分页。 */
    @GetMapping("/documents")
    public Result<PageResult<RagVos.DocumentVO>> documents(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String docType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(knowledgeService.page(keyword, docType, status, pageNum, pageSize));
    }

    /** 文档详情（含正文）。 */
    @GetMapping("/documents/{id}")
    public Result<RagVos.DocumentDetailVO> detail(@PathVariable Long id) {
        return Result.ok(knowledgeService.detail(id));
    }

    /** 手工新增纯文本文档。 */
    @PostMapping("/documents")
    public Result<Long> create(@Valid @RequestBody RagDtos.DocumentSaveDTO dto) {
        return Result.ok(knowledgeService.create(dto));
    }

    /** 编辑文档并重建切片。 */
    @PutMapping("/documents/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody RagDtos.DocumentSaveDTO dto) {
        knowledgeService.update(id, dto);
        return Result.ok();
    }

    /** 删除文档（逻辑删除 + 物理删除切片）。 */
    @DeleteMapping("/documents/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        knowledgeService.delete(id);
        return Result.ok();
    }

    /** 上传 txt/md/pdf 文件。 */
    @PostMapping("/documents/upload")
    public Result<Long> upload(@RequestPart("file") MultipartFile file,
                               @RequestParam(required = false) String title,
                               @RequestParam(required = false) String docType,
                               @RequestParam(required = false) String visibility,
                               @RequestParam(required = false) Long deptId,
                               @RequestParam(required = false) String summary) {
        return Result.ok(knowledgeService.upload(file, title, docType, visibility, deptId, summary));
    }

    /** 发布文档。 */
    @PostMapping("/documents/{id}/publish")
    public Result<Void> publish(@PathVariable Long id) {
        knowledgeService.publish(id);
        return Result.ok();
    }

    /** 下架文档，下架后不再参与检索。 */
    @PostMapping("/documents/{id}/offline")
    public Result<Void> offline(@PathVariable Long id) {
        knowledgeService.offline(id);
        return Result.ok();
    }

    /** 查看文档切片，便于答辩演示“知识是怎么被切开的”。 */
    @GetMapping("/documents/{id}/chunks")
    public Result<List<RagVos.ChunkVO>> chunks(@PathVariable Long id) {
        return Result.ok(knowledgeService.chunks(id));
    }

    /** 全量重建切片。初始化演示数据或修复索引时使用。 */
    @PostMapping("/reindex-all")
    public Result<Integer> reindexAll() {
        return Result.ok(knowledgeService.reindexAll());
    }

    /** 把现有办事指南/通知同步进知识库，重复执行不会重复入库。 */
    @PostMapping("/sync-cms")
    public Result<Integer> syncCms() {
        return Result.ok(knowledgeService.syncCms());
    }

    /** 管理端状态。 */
    @GetMapping("/status")
    public Result<RagVos.StatusVO> status() {
        return Result.ok(knowledgeService.status());
    }
}