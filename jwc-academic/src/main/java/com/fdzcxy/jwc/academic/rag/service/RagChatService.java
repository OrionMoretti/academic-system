package com.fdzcxy.jwc.academic.rag.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.rag.config.LlmProperties;
import com.fdzcxy.jwc.academic.rag.config.RagProperties;
import com.fdzcxy.jwc.academic.rag.dto.RagDtos;
import com.fdzcxy.jwc.academic.rag.entity.RagConversation;
import com.fdzcxy.jwc.academic.rag.entity.RagFeedback;
import com.fdzcxy.jwc.academic.rag.entity.RagMessage;
import com.fdzcxy.jwc.academic.rag.mapper.RagConversationMapper;
import com.fdzcxy.jwc.academic.rag.mapper.RagFeedbackMapper;
import com.fdzcxy.jwc.academic.rag.mapper.RagMessageMapper;
import com.fdzcxy.jwc.academic.rag.service.RagRetrievalService.RetrievedChunk;
import com.fdzcxy.jwc.academic.rag.support.RagSupport;
import com.fdzcxy.jwc.academic.rag.vo.RagVos;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 智能问答编排服务。
 *
 * <p>一次问答的固定流程：</p>
 * <ol>
 *   <li>校验/创建会话，写入用户消息；</li>
 *   <li>按当前用户权限检索知识切片；</li>
 *   <li>把切片拼成带编号的资料上下文，调用大模型；</li>
 *   <li>大模型不可用时降级为“原文摘录”，保证离线也能演示；</li>
 *   <li>把答案、引用、模型、耗时写入消息表，更新会话计数。</li>
 * </ol>
 *
 * <p>为什么不用流式：毕业设计演示以稳定为主，同步返回更容易做引用落库和冒烟断言；
 * 论文里可以把流式作为后续优化。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagChatService {

    private static final int MAX_CITATIONS = 4;
    private static final int SNIPPET_LENGTH = 120;
    private static final String NO_CONTEXT_ANSWER =
            "未在教务知识库中找到明确依据，请咨询教务处或查看办事指南。";

    private final RagConversationMapper conversationMapper;
    private final RagMessageMapper messageMapper;
    private final RagFeedbackMapper feedbackMapper;
    private final RagRetrievalService retrievalService;
    private final LlmClient llmClient;
    private final RagSupport support;
    private final RagProperties ragProperties;
    private final LlmProperties llmProperties;
    private final ObjectMapper objectMapper;

    /**
     * 提问。conversationId 为空时自动新建会话。
     */
    @Transactional
    public RagVos.ChatVO chat(RagDtos.ChatDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = support.userId();
        String question = dto.getQuestion().trim();
        RagConversation conversation = dto.getConversationId() == null
                ? createConversation(userId, question)
                : requireOwnedConversation(dto.getConversationId(), userId);

        RagMessage userMessage = new RagMessage();
        userMessage.setConversationId(conversation.getId());
        userMessage.setRole("USER");
        userMessage.setContent(question);
        userMessage.setStatus("SUCCESS");
        messageMapper.insert(userMessage);

        List<RetrievedChunk> chunks = retrievalService.retrieve(question);
        RagVos.ChatVO vo = new RagVos.ChatVO();
        vo.setConversationId(conversation.getId());

        if (chunks.isEmpty()) {
            vo.setAnswer(NO_CONTEXT_ANSWER);
            vo.setStatus("NO_CONTEXT");
            vo.setFallback(true);
            vo.setLatencyMs((int) (System.currentTimeMillis() - start));
        } else {
            List<RagVos.CitationVO> citations = toCitations(chunks);
            String prompt = buildPrompt(question, chunks);
            LlmClient.LlmAnswer llm = llmClient.complete(prompt);
            if (llm.success()) {
                // 兼容模型偶尔输出 [资料1] 的情况，统一归一化成前端引用编号 [1]
                vo.setAnswer(normalizeCitationMarks(llm.content()));
                vo.setModel(llm.model());
                vo.setFallback(false);
                vo.setStatus("SUCCESS");
            } else {
                vo.setAnswer(buildFallbackAnswer(chunks));
                vo.setModel(llm.model());
                vo.setFallback(true);
                vo.setStatus("FALLBACK");
            }
            // 只保留答案中真正引用到的资料，避免把低分召回结果全部展示成“来源”
            citations = citedOnly(vo.getAnswer(), citations);
            vo.setCitations(citations);
            vo.setLatencyMs((int) (System.currentTimeMillis() - start));

            RagMessage assistant = new RagMessage();
            assistant.setConversationId(conversation.getId());
            assistant.setRole("ASSISTANT");
            assistant.setContent(vo.getAnswer());
            assistant.setCitations(writeCitations(citations));
            assistant.setModel(llm.model());
            assistant.setPromptTokens(llm.promptTokens());
            assistant.setCompletionTokens(llm.completionTokens());
            assistant.setLatencyMs(vo.getLatencyMs());
            assistant.setStatus(vo.getStatus());
            assistant.setErrorMsg(llm.error());
            messageMapper.insert(assistant);
            vo.setMessageId(assistant.getId());
        }

        if (vo.getMessageId() == null) {
            RagMessage assistant = new RagMessage();
            assistant.setConversationId(conversation.getId());
            assistant.setRole("ASSISTANT");
            assistant.setContent(vo.getAnswer());
            assistant.setCitations("[]");
            assistant.setLatencyMs(vo.getLatencyMs());
            assistant.setStatus(vo.getStatus());
            messageMapper.insert(assistant);
            vo.setMessageId(assistant.getId());
        }

        conversation.setMessageCount((conversation.getMessageCount() == null
                ? 0 : conversation.getMessageCount()) + 2);
        conversation.setLastMessageTime(LocalDateTime.now());
        conversationMapper.updateById(conversation);
        return vo;
    }

    public List<RagVos.ConversationVO> conversations() {
        List<RagConversation> rows = conversationMapper.selectList(
                new LambdaQueryWrapper<RagConversation>()
                        .eq(RagConversation::getUserId, support.userId())
                        .orderByDesc(RagConversation::getLastMessageTime)
                        .orderByDesc(RagConversation::getId));
        List<RagVos.ConversationVO> result = new ArrayList<>();
        for (RagConversation row : rows) {
            RagVos.ConversationVO vo = new RagVos.ConversationVO();
            vo.setId(row.getId());
            vo.setTitle(row.getTitle());
            vo.setMessageCount(row.getMessageCount());
            vo.setLastMessageTime(row.getLastMessageTime());
            vo.setCreateTime(row.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    public List<RagVos.MessageVO> messages(Long conversationId) {
        RagConversation conversation = requireOwnedConversation(conversationId, support.userId());
        List<RagMessage> rows = messageMapper.selectList(new LambdaQueryWrapper<RagMessage>()
                .eq(RagMessage::getConversationId, conversation.getId())
                .orderByAsc(RagMessage::getId));
        List<RagVos.MessageVO> result = new ArrayList<>();
        for (RagMessage row : rows) {
            RagVos.MessageVO vo = new RagVos.MessageVO();
            vo.setId(row.getId());
            vo.setRole(row.getRole());
            vo.setContent(row.getContent());
            vo.setCitations(readCitations(row.getCitations()));
            vo.setModel(row.getModel());
            vo.setLatencyMs(row.getLatencyMs());
            vo.setStatus(row.getStatus());
            vo.setCreateTime(row.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    @Transactional
    public void feedback(Long messageId, RagDtos.FeedbackDTO dto) {
        RagMessage message = messageMapper.selectById(messageId);
        if (message == null) {
            throw new BizException(ErrorCode.RAG_MESSAGE_NOT_FOUND);
        }
        RagConversation conversation = requireOwnedConversation(message.getConversationId(), support.userId());
        if (!"ASSISTANT".equals(message.getRole())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只能对助手回答进行评价");
        }
        RagFeedback existing = feedbackMapper.selectOne(new LambdaQueryWrapper<RagFeedback>()
                .eq(RagFeedback::getMessageId, messageId)
                .eq(RagFeedback::getUserId, support.userId())
                .last("LIMIT 1"));
        if (existing != null) {
            existing.setRating(dto.getRating());
            existing.setComment(dto.getComment());
            feedbackMapper.updateById(existing);
        } else {
            RagFeedback feedback = new RagFeedback();
            feedback.setMessageId(messageId);
            feedback.setUserId(support.userId());
            feedback.setRating(dto.getRating());
            feedback.setComment(dto.getComment());
            feedbackMapper.insert(feedback);
        }
        conversation.setLastMessageTime(LocalDateTime.now());
        conversationMapper.updateById(conversation);
    }

    @Transactional
    public void deleteConversation(Long conversationId) {
        RagConversation conversation = requireOwnedConversation(conversationId, support.userId());
        messageMapper.delete(new LambdaQueryWrapper<RagMessage>()
                .eq(RagMessage::getConversationId, conversation.getId()));
        conversationMapper.deleteById(conversation.getId());
    }

    private RagConversation createConversation(Long userId, String question) {
        RagConversation conversation = new RagConversation();
        conversation.setUserId(userId);
        conversation.setTitle(question.length() > 30 ? question.substring(0, 30) + "…" : question);
        conversation.setMessageCount(0);
        conversation.setLastMessageTime(LocalDateTime.now());
        conversation.setStatus("ACTIVE");
        conversationMapper.insert(conversation);
        return conversation;
    }

    private RagConversation requireOwnedConversation(Long conversationId, Long userId) {
        RagConversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null) {
            throw new BizException(ErrorCode.RAG_CONVERSATION_NOT_FOUND);
        }
        if (!userId.equals(conversation.getUserId())) {
            throw new BizException(ErrorCode.RAG_CONVERSATION_FORBIDDEN);
        }
        return conversation;
    }

    /**
     * 拼提示词。资料编号从 1 开始，和前端引用卡片一一对应。
     */
    private String buildPrompt(String question, List<RetrievedChunk> chunks) {
        StringBuilder prompt = new StringBuilder("【教务知识库资料】\n");
        int used = 0;
        for (int i = 0; i < chunks.size(); i++) {
            RetrievedChunk chunk = chunks.get(i);
            String block = "\n【资料" + (i + 1) + "】《" + chunk.title() + "》\n"
                    + chunk.content() + "\n";
            if (used + block.length() > ragProperties.getMaxContextChars() && used > 0) {
                break;
            }
            if (block.length() > ragProperties.getMaxContextChars()) {
                block = block.substring(0, ragProperties.getMaxContextChars()) + "…\n";
            }
            prompt.append(block);
            used += block.length();
        }
        prompt.append("\n【问题】").append(question)
                .append("\n请严格依据以上资料回答，并在结论后用 [编号] 标注来源；资料不足时直接说明。");
        return prompt.toString();
    }

    /**
     * 大模型不可用时的兜底：直接摘录最相关的两段原文，不编造。
     */
    private String buildFallbackAnswer(List<RetrievedChunk> chunks) {
        StringBuilder answer = new StringBuilder("当前智能生成服务不可用，先为你摘录知识库中的相关原文：\n");
        int count = Math.min(2, chunks.size());
        for (int i = 0; i < count; i++) {
            RetrievedChunk chunk = chunks.get(i);
            String text = chunk.content().replaceAll("\\s+", " ").trim();
            if (text.length() > 220) {
                text = text.substring(0, 220) + "…";
            }
            answer.append("\n[").append(i + 1).append("]《").append(chunk.title()).append("》：")
                    .append(text);
        }
        answer.append("\n\n（以上为知识库原文摘录，未经过大模型改写。）");
        return answer.toString();
    }

    private List<RagVos.CitationVO> toCitations(List<RetrievedChunk> chunks) {
        List<RagVos.CitationVO> citations = new ArrayList<>();
        int count = Math.min(MAX_CITATIONS, chunks.size());
        for (int i = 0; i < count; i++) {
            RetrievedChunk chunk = chunks.get(i);
            RagVos.CitationVO vo = new RagVos.CitationVO();
            vo.setDocumentId(chunk.documentId());
            vo.setTitle(chunk.title());
            vo.setChunkId(chunk.chunkId());
            vo.setChunkNo(chunk.chunkNo());
            vo.setScore(chunk.score());
            String snippet = chunk.content().replaceAll("\\s+", " ").trim();
            vo.setSnippet(snippet.length() > SNIPPET_LENGTH
                    ? snippet.substring(0, SNIPPET_LENGTH) + "…" : snippet);
            citations.add(vo);
        }
        return citations;
    }

    /**
     * 从模型答案中解析 [1][2] 这类引用标记，只返回被真正引用到的资料。
     *
     * <p>检索阶段为了保证召回率会取 TopK，里面难免有低相关文档；如果直接全部
     * 返回，前端会出现“答案只引用资料 1，来源却列了 4 条”的观感问题。这里按
     * 答案中的编号过滤，既保留可追溯性，也不虚构来源。</p>
     */
    private List<RagVos.CitationVO> citedOnly(String answer, List<RagVos.CitationVO> citations) {
        List<RagVos.CitationVO> result = new ArrayList<>();
        if (answer == null || answer.isBlank() || citations.isEmpty()) {
            return result;
        }
        Set<Integer> indexes = new TreeSet<>();
        Matcher matcher = Pattern.compile("\\[(?:资料)?(\\d{1,2})]").matcher(answer);
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            if (index >= 1 && index <= citations.size()) {
                indexes.add(index);
            }
        }
        for (Integer index : indexes) {
            result.add(citations.get(index - 1));
        }
        return result;
    }

    /**
     * 把模型偶发的 [资料1] 归一化成 [1]，保证前端引用卡片与正文编号一致。
     */
    private String normalizeCitationMarks(String answer) {
        if (answer == null || answer.isBlank()) {
            return answer;
        }
        return answer.replaceAll("\\[资料(\\d{1,2})]", "[$1]");
    }

    private String writeCitations(List<RagVos.CitationVO> citations) {
        try {
            return objectMapper.writeValueAsString(citations);
        } catch (Exception e) {
            log.warn("引用序列化失败: {}", e.getMessage());
            return "[]";
        }
    }

    private List<RagVos.CitationVO> readCitations(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<RagVos.CitationVO>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}