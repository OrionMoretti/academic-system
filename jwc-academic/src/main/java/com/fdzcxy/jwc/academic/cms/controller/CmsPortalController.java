package com.fdzcxy.jwc.academic.cms.controller;

import com.fdzcxy.jwc.academic.cms.dto.CmsDtos;
import com.fdzcxy.jwc.academic.cms.service.CmsService;
import com.fdzcxy.jwc.academic.cms.vo.CmsVos;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 模块 12 师生端公共信息接口。
 * 所有数据按当前登录用户可见范围返回；通知详情打开即写已读。
 */
@RestController
@RequestMapping("/api/portal")
@RequiredArgsConstructor
public class CmsPortalController {

    private final CmsService cmsService;

    // ---------- 通知 ----------

    @GetMapping("/notices")
    public Result<PageResult<CmsVos.NoticeVO>> notices(
            @RequestParam(required = false) String noticeType,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(cmsService.portalNotices(noticeType, pageNum, pageSize));
    }

    @GetMapping("/notices/important")
    public Result<List<CmsVos.NoticeVO>> important() {
        return Result.ok(cmsService.importantNotices());
    }

    @GetMapping("/notices/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(cmsService.unreadCount());
    }

    @GetMapping("/notices/{id}")
    public Result<CmsVos.NoticeVO> notice(@PathVariable Long id) {
        return Result.ok(cmsService.portalNotice(id));
    }

    // ---------- 办事指南 ----------

    @GetMapping("/guides")
    public Result<List<CmsVos.GuideVO>> guides(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword) {
        return Result.ok(cmsService.portalGuides(category, keyword));
    }

    @GetMapping("/guides/{id}")
    public Result<CmsVos.GuideVO> guide(@PathVariable Long id) {
        return Result.ok(cmsService.portalGuide(id));
    }

    // ---------- 联系方式 ----------

    @GetMapping("/contacts")
    public Result<List<CmsVos.ContactVO>> contacts(@RequestParam(required = false) Long deptId) {
        return Result.ok(cmsService.portalContacts(deptId));
    }

    // ---------- 我的留言 ----------

    @GetMapping("/messages/responders")
    public Result<List<CmsVos.ResponderVO>> responders() {
        return Result.ok(cmsService.responders());
    }

    @GetMapping("/messages")
    public Result<PageResult<Map<String, Object>>> messages(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(cmsService.myMessages(status, pageNum, pageSize));
    }

    @GetMapping("/messages/{rootId}/thread")
    public Result<CmsVos.MessageThreadVO> thread(@PathVariable Long rootId) {
        return Result.ok(cmsService.thread(rootId, false));
    }

    @PostMapping("/messages")
    public Result<Long> create(@Valid @RequestBody CmsDtos.MessageCreateDTO dto) {
        return Result.ok(cmsService.createMessage(dto));
    }

    @PostMapping("/messages/{rootId}/reply")
    public Result<Long> reply(@PathVariable Long rootId, @Valid @RequestBody CmsDtos.MessageReplyDTO dto) {
        return Result.ok(cmsService.replyMessage(rootId, dto));
    }

    @PutMapping("/messages/{rootId}/close")
    public Result<Void> close(@PathVariable Long rootId) {
        cmsService.closeMessage(rootId);
        return Result.ok();
    }
}