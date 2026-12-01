package com.fdzcxy.jwc.academic.rag.controller;

import com.fdzcxy.jwc.academic.rag.dto.RagDtos;
import com.fdzcxy.jwc.academic.rag.service.RagChatService;
import com.fdzcxy.jwc.academic.rag.service.RagKnowledgeService;
import com.fdzcxy.jwc.academic.rag.vo.RagVos;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模块 15 师生端智能问答接口。
 *
 * <p>所有请求都按 JWT 当前用户隔离会话，不接收 userId 入参；越权访问会返回 42398。</p>
 */
@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagPortalController {

    private final RagChatService chatService;
    private final RagKnowledgeService knowledgeService;

    /** 提问；conversationId 为空时新建会话。 */
    @PostMapping("/chat")
    public Result<RagVos.ChatVO> chat(@Valid @RequestBody RagDtos.ChatDTO dto) {
        return Result.ok(chatService.chat(dto));
    }

    /** 我的会话列表。 */
    @GetMapping("/conversations")
    public Result<List<RagVos.ConversationVO>> conversations() {
        return Result.ok(chatService.conversations());
    }

    /** 会话消息，含引用卡片。 */
    @GetMapping("/conversations/{id}/messages")
    public Result<List<RagVos.MessageVO>> messages(@PathVariable Long id) {
        return Result.ok(chatService.messages(id));
    }

    /** 对某条助手回答点赞/点踩。 */
    @PostMapping("/messages/{messageId}/feedback")
    public Result<Void> feedback(@PathVariable Long messageId,
                                 @Valid @RequestBody RagDtos.FeedbackDTO dto) {
        chatService.feedback(messageId, dto);
        return Result.ok();
    }

    /** 删除本人会话（逻辑删除，消息一并不可见）。 */
    @DeleteMapping("/conversations/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        chatService.deleteConversation(id);
        return Result.ok();
    }

    /** 当前环境是否启用 RAG / 大模型，以及知识库规模。 */
    @GetMapping("/status")
    public Result<RagVos.StatusVO> status() {
        return Result.ok(knowledgeService.status());
    }
}