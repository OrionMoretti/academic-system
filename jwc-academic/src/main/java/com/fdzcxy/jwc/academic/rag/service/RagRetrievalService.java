package com.fdzcxy.jwc.academic.rag.service;

import com.fdzcxy.jwc.academic.rag.config.RagProperties;
import com.fdzcxy.jwc.academic.rag.support.RagSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 权限感知的知识检索。
 *
 * <p>检索分两步：先用 MySQL ngram 全文索引按相关度召回，命中为空时再用
 * LIKE 兜底。全文索引的优点是能利用 BM25 思想的相关度排序；LIKE 兜底
 * 则保证短问题、生僻表述不会直接“无结果”。</p>
 *
 * <p>所有可见性、院系条件都加在 SQL 层，而不是先查出结果再在 Java 过滤，
 * 防止越权文档进入上下文或日志。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagRetrievalService {

    private final JdbcTemplate jdbc;
    private final RagSupport support;
    private final RagProperties properties;

    public List<RetrievedChunk> retrieve(String question) {
        if (question == null || question.isBlank() || !properties.isEnabled()) {
            return List.of();
        }
        List<String> visibility = support.visibility();
        if (visibility.isEmpty()) {
            return List.of();
        }
        List<RetrievedChunk> chunks = fullTextSearch(question, visibility);
        log.info("RAG检索 question={}, visibility={}, 命中={}", question, visibility, chunks.size());
        if (chunks.isEmpty()) {
            chunks = likeSearch(question, visibility);
            log.info("RAG LIKE兜底 命中={}", chunks.size());
        }
        return chunks;
    }

    private List<RetrievedChunk> fullTextSearch(String question, List<String> visibility) {
        String placeholders = String.join(",", Collections.nCopies(visibility.size(), "?"));
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                SELECT c.id AS chunk_id, c.document_id, c.chunk_no, c.content,
                       d.title,
                       MATCH(c.content) AGAINST (? IN NATURAL LANGUAGE MODE) AS score
                FROM rag_chunk c
                JOIN rag_document d ON d.id = c.document_id
                WHERE c.deleted = 0 AND d.deleted = 0 AND d.status = 'PUBLISHED'
                  AND d.visibility IN (""");
        args.add(question);
        sql.append(placeholders).append(")");
        args.addAll(visibility);
        appendDeptScope(sql, args);
        sql.append(" AND MATCH(c.content) AGAINST (? IN NATURAL LANGUAGE MODE) > 0");
        args.add(question);
        sql.append(" ORDER BY score DESC, c.id ASC LIMIT ?");
        args.add(Math.max(1, properties.getTopK()));
        return mapRows(jdbc.queryForList(sql.toString(), args.toArray()));
    }

    private List<RetrievedChunk> likeSearch(String question, List<String> visibility) {
        String keyword = question.length() > 40 ? question.substring(0, 40) : question;
        String placeholders = String.join(",", Collections.nCopies(visibility.size(), "?"));
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                SELECT c.id AS chunk_id, c.document_id, c.chunk_no, c.content, d.title, 0 AS score
                FROM rag_chunk c
                JOIN rag_document d ON d.id = c.document_id
                WHERE c.deleted = 0 AND d.deleted = 0 AND d.status = 'PUBLISHED'
                  AND d.visibility IN (""");
        sql.append(placeholders).append(")");
        args.addAll(visibility);
        appendDeptScope(sql, args);
        sql.append(" AND (c.content LIKE ? OR d.title LIKE ?)");
        args.add("%" + keyword + "%");
        args.add("%" + keyword + "%");
        sql.append(" ORDER BY c.document_id DESC, c.chunk_no ASC LIMIT ?");
        args.add(Math.max(1, properties.getTopK()));
        return mapRows(jdbc.queryForList(sql.toString(), args.toArray()));
    }

    /**
     * 院系过滤：管理员看全部；普通用户看“全院公开 + 本院系”的文档。
     * 必须在 SQL 层完成，防止越权文档进入检索结果。
     */
    private void appendDeptScope(StringBuilder sql, List<Object> args) {
        if (support.isAdmin()) {
            return;
        }
        Long deptId = support.deptId();
        if (deptId != null) {
            sql.append(" AND (d.dept_id IS NULL OR d.dept_id = ?)");
            args.add(deptId);
        } else {
            sql.append(" AND d.dept_id IS NULL");
        }
    }

    private List<RetrievedChunk> mapRows(List<Map<String, Object>> rows) {
        List<RetrievedChunk> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            double score = row.get("score") == null ? 0D : ((Number) row.get("score")).doubleValue();
            if (score < properties.getMinScore()) {
                continue;
            }
            result.add(new RetrievedChunk(
                    asLong(row.get("chunk_id")),
                    asLong(row.get("document_id")),
                    asInt(row.get("chunk_no")),
                    String.valueOf(row.get("title")),
                    String.valueOf(row.get("content")),
                    BigDecimal.valueOf(score).setScale(4, RoundingMode.HALF_UP)));
        }
        return result;
    }

    private Long asLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private Integer asInt(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    /**
     * 检索结果。content 只用于拼提示词和截取引用片段，不直接完整返回前端。
     */
    public record RetrievedChunk(Long chunkId, Long documentId, Integer chunkNo,
                                 String title, String content, BigDecimal score) {
    }
}