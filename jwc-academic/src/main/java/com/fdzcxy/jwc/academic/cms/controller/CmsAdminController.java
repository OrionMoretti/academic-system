package com.fdzcxy.jwc.academic.cms.controller;

import com.fdzcxy.jwc.academic.cms.dto.CmsDtos;
import com.fdzcxy.jwc.academic.cms.service.CmsService;
import com.fdzcxy.jwc.academic.cms.vo.CmsVos;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模块 12 管理端公共信息接口。
 * 权限：超级管理员、教务管理员、系部教学秘书。
 */
@RestController
@RequestMapping("/api/cms")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')")
public class CmsAdminController {

    private final CmsService cmsService;

    // ---------- 通知 ----------

    @GetMapping("/notices")
    public Result<PageResult<CmsVos.NoticeVO>> notices(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String noticeType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(cmsService.adminNotices(keyword, noticeType, status, pageNum, pageSize));
    }

    @GetMapping("/notices/{id}")
    public Result<CmsVos.NoticeVO> notice(@PathVariable Long id) {
        return Result.ok(cmsService.adminNotice(id));
    }

    @PostMapping("/notices")
    public Result<Long> createNotice(@Valid @RequestBody CmsDtos.NoticeSaveDTO dto) {
        return Result.ok(cmsService.createNotice(dto));
    }

    @PutMapping("/notices/{id}")
    public Result<Void> updateNotice(@PathVariable Long id, @Valid @RequestBody CmsDtos.NoticeSaveDTO dto) {
        cmsService.updateNotice(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/notices/{id}")
    public Result<Void> deleteNotice(@PathVariable Long id) {
        cmsService.deleteNotice(id);
        return Result.ok();
    }

    @PostMapping("/notices/{id}/publish")
    public Result<Void> publishNotice(@PathVariable Long id) {
        cmsService.publishNotice(id);
        return Result.ok();
    }

    @PostMapping("/notices/{id}/close")
    public Result<Void> closeNotice(@PathVariable Long id) {
        cmsService.closeNotice(id);
        return Result.ok();
    }

    // ---------- 办事指南 ----------

    @GetMapping("/guides")
    public Result<PageResult<CmsVos.GuideVO>> guides(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(cmsService.adminGuides(keyword, category, pageNum, pageSize));
    }

    @GetMapping("/guides/{id}")
    public Result<CmsVos.GuideVO> guide(@PathVariable Long id) {
        return Result.ok(cmsService.adminGuide(id));
    }

    @PostMapping("/guides")
    public Result<Long> createGuide(@Valid @RequestBody CmsDtos.GuideSaveDTO dto) {
        return Result.ok(cmsService.createGuide(dto));
    }

    @PutMapping("/guides/{id}")
    public Result<Void> updateGuide(@PathVariable Long id, @Valid @RequestBody CmsDtos.GuideSaveDTO dto) {
        cmsService.updateGuide(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/guides/{id}")
    public Result<Void> deleteGuide(@PathVariable Long id) {
        cmsService.deleteGuide(id);
        return Result.ok();
    }

    // ---------- 联系方式 ----------

    @GetMapping("/contacts")
    public Result<PageResult<CmsVos.ContactVO>> contacts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(cmsService.adminContacts(keyword, deptId, pageNum, pageSize));
    }

    @PostMapping("/contacts")
    public Result<Long> createContact(@Valid @RequestBody CmsDtos.ContactSaveDTO dto) {
        return Result.ok(cmsService.createContact(dto));
    }

    @PutMapping("/contacts/{id}")
    public Result<Void> updateContact(@PathVariable Long id, @Valid @RequestBody CmsDtos.ContactSaveDTO dto) {
        cmsService.updateContact(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/contacts/{id}")
    public Result<Void> deleteContact(@PathVariable Long id) {
        cmsService.deleteContact(id);
        return Result.ok();
    }

    // ---------- 留言监管 ----------

    @GetMapping("/messages")
    public Result<PageResult<Map<String, Object>>> messages(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer isRead,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(cmsService.adminMessages(keyword, status, isRead, pageNum, pageSize));
    }

    @GetMapping("/messages/{rootId}/thread")
    public Result<CmsVos.MessageThreadVO> thread(@PathVariable Long rootId) {
        return Result.ok(cmsService.thread(rootId, true));
    }

    @PostMapping("/messages/{rootId}/reply")
    public Result<Long> reply(@PathVariable Long rootId, @Valid @RequestBody CmsDtos.MessageReplyDTO dto) {
        return Result.ok(cmsService.replyMessage(rootId, dto));
    }

    @PutMapping("/messages/{rootId}/close")
    public Result<Void> closeMessage(@PathVariable Long rootId) {
        cmsService.closeMessage(rootId);
        return Result.ok();
    }
}