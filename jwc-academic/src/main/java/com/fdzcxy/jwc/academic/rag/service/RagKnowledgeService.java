package com.fdzcxy.jwc.academic.rag.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fdzcxy.jwc.academic.rag.config.LlmProperties;
import com.fdzcxy.jwc.academic.rag.config.RagProperties;
import com.fdzcxy.jwc.academic.rag.dto.RagDtos;
import com.fdzcxy.jwc.academic.rag.entity.RagChunk;
import com.fdzcxy.jwc.academic.rag.entity.RagDocument;
import com.fdzcxy.jwc.academic.rag.mapper.RagChunkMapper;
import com.fdzcxy.jwc.academic.rag.mapper.RagDocumentMapper;
import com.fdzcxy.jwc.academic.rag.support.RagChunker;
import com.fdzcxy.jwc.academic.rag.support.RagSupport;
import com.fdzcxy.jwc.academic.rag.vo.RagVos;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 知识库管理服务。
 *
 * <p>核心职责：文档 CRUD、文件上传解析、切片重建、CMS 内容同步。
 * 切片与文档在同一个事务中更新，保证“文档已发布但检索不到”不会发生。</p>
 */
@Service
@RequiredArgsConstructor
public class RagKnowledgeService {

    private final RagDocumentMapper documentMapper;
    private final RagChunkMapper chunkMapper;
    private final RagChunker chunker;
    private final RagSupport support;
    private final RagProperties properties;
    private final LlmProperties llmProperties;
    private final JdbcTemplate jdbc;

    public PageResult<RagVos.DocumentVO> page(String keyword, String docType, String status,
                                             int pageNum, int pageSize) {
        LambdaQueryWrapper<RagDocument> wrapper = new LambdaQueryWrapper<RagDocument>()
                .orderByDesc(RagDocument::getUpdateTime);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(RagDocument::getTitle, keyword.trim())
                    .or().like(RagDocument::getSummary, keyword.trim()));
        }
        if (docType != null && !docType.isBlank()) {
            wrapper.eq(RagDocument::getDocType, docType);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(RagDocument::getStatus, status);
        }
        Page<RagDocument> page = new Page<>(Math.max(1, pageNum), Math.max(1, pageSize));
        documentMapper.selectPage(page, wrapper);
        List<RagVos.DocumentVO> records = new ArrayList<>();
        for (RagDocument document : page.getRecords()) {
            records.add(toVO(document));
        }
        return PageResult.of(records, page.getTotal(), pageNum, pageSize);
    }

    public RagVos.DocumentDetailVO detail(Long id) {
        RagDocument document = requireDocument(id);
        RagVos.DocumentDetailVO vo = new RagVos.DocumentDetailVO();
        fill(vo, document);
        vo.setContent(document.getContent());
        return vo;
    }

    @Transactional
    public Long create(RagDtos.DocumentSaveDTO dto) {
        if (dto.getContent() == null || dto.getContent().isBlank()) {
            throw new BizException(ErrorCode.RAG_DOCUMENT_EMPTY);
        }
        RagDocument document = new RagDocument();
        apply(document, dto);
        document.setSourceType("MANUAL");
        document.setVersion(0);
        document.setChunkCount(0);
        documentMapper.insert(document);
        reindex(document);
        return document.getId();
    }

    @Transactional
    public void update(Long id, RagDtos.DocumentSaveDTO dto) {
        RagDocument document = requireDocument(id);
        apply(document, dto);
        document.setVersion(document.getVersion() == null ? 1 : document.getVersion() + 1);
        documentMapper.updateById(document);
        reindex(document);
    }

    @Transactional
    public void delete(Long id) {
        RagDocument document = requireDocument(id);
        chunkMapper.physicalDeleteByDocumentId(document.getId());
        documentMapper.deleteById(id);
    }

    /**
     * 上传 txt/md/pdf。PDF 用 PDFBox 抽取文本；扫描版 PDF 没有文本层，会返回空正文并报错。
     */
    @Transactional
    public Long upload(MultipartFile file, String title, String docType, String visibility,
                       Long deptId, String summary) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.RAG_FILE_INVALID, "上传文件为空");
        }
        if (file.getSize() > 10 * 1024 * 1024L) {
            throw new BizException(ErrorCode.RAG_FILE_INVALID, "文件不能超过 10MB");
        }
        String filename = file.getOriginalFilename() == null ? "knowledge" : file.getOriginalFilename();
        String lower = filename.toLowerCase();
        String content;
        try {
            if (lower.endsWith(".pdf")) {
                try (PDDocument pdf = Loader.loadPDF(file.getBytes())) {
                    content = new PDFTextStripper().getText(pdf);
                }
            } else if (lower.endsWith(".txt") || lower.endsWith(".md")) {
                content = new String(file.getBytes(), StandardCharsets.UTF_8);
            } else {
                throw new BizException(ErrorCode.RAG_FILE_INVALID, "只支持 txt、md、pdf 文件");
            }
        } catch (IOException e) {
            throw new BizException(ErrorCode.RAG_FILE_INVALID, "读取文件失败：" + e.getMessage());
        }
        if (content == null || content.isBlank()) {
            throw new BizException(ErrorCode.RAG_DOCUMENT_EMPTY);
        }
        RagDtos.DocumentSaveDTO dto = new RagDtos.DocumentSaveDTO();
        dto.setTitle(title == null || title.isBlank() ? filename : title);
        dto.setDocType(docType == null || docType.isBlank() ? "OTHER" : docType);
        dto.setVisibility(visibility == null || visibility.isBlank() ? "PUBLIC" : visibility);
        dto.setDeptId(deptId);
        dto.setSummary(summary);
        dto.setContent(content);
        dto.setStatus("PUBLISHED");
        return create(dto);
    }

    @Transactional
    public void publish(Long id) {
        RagDocument document = requireDocument(id);
        document.setStatus("PUBLISHED");
        documentMapper.updateById(document);
        reindex(document);
    }

    @Transactional
    public void offline(Long id) {
        RagDocument document = requireDocument(id);
        document.setStatus("OFFLINE");
        documentMapper.updateById(document);
    }

    public List<RagVos.ChunkVO> chunks(Long documentId) {
        requireDocument(documentId);
        List<RagChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<RagChunk>()
                .eq(RagChunk::getDocumentId, documentId)
                .orderByAsc(RagChunk::getChunkNo));
        List<RagVos.ChunkVO> result = new ArrayList<>();
        for (RagChunk chunk : chunks) {
            RagVos.ChunkVO vo = new RagVos.ChunkVO();
            vo.setId(chunk.getId());
            vo.setChunkNo(chunk.getChunkNo());
            vo.setContent(chunk.getContent());
            vo.setCharCount(chunk.getCharCount());
            result.add(vo);
        }
        return result;
    }

    /**
     * 全量重建切片。编辑/发布时会自动重建，本方法用于初始化数据或修复索引。
     */
    @Transactional
    public int reindexAll() {
        List<RagDocument> documents = documentMapper.selectList(null);
        for (RagDocument document : documents) {
            reindex(document);
        }
        return documents.size();
    }

    /**
     * 同步现有办事指南/通知到知识库。以 source_type + source_id 幂等更新，
     * 重复点击不会生成重复文档。
     */
    @Transactional
    public int syncCms() {
        int count = 0;
        List<Map<String, Object>> guides = jdbc.queryForList(
                "SELECT id, title, content FROM cms_guide WHERE deleted = 0 AND status = 1");
        for (Map<String, Object> row : guides) {
            upsertCmsDocument("CMS_GUIDE", asLong(row.get("id")), "GUIDE",
                    String.valueOf(row.get("title")), String.valueOf(row.get("content")));
            count++;
        }
        List<Map<String, Object>> notices = jdbc.queryForList(
                "SELECT id, title, summary, content FROM cms_notice "
                        + "WHERE deleted = 0 AND status = 'PUBLISHED'");
        for (Map<String, Object> row : notices) {
            String content = String.valueOf(row.get("summary") == null ? "" : row.get("summary"))
                    + "\n" + String.valueOf(row.get("content"));
            upsertCmsDocument("CMS_NOTICE", asLong(row.get("id")), "NOTICE",
                    String.valueOf(row.get("title")), content);
            count++;
        }
        return count;
    }

    public RagVos.StatusVO status() {
        RagVos.StatusVO vo = new RagVos.StatusVO();
        vo.setRagEnabled(properties.isEnabled());
        vo.setLlmEnabled(llmProperties.available());
        vo.setModel(llmProperties.getModel());
        vo.setDocumentCount(documentMapper.selectCount(null));
        vo.setChunkCount(chunkMapper.selectCount(null));
        vo.setTopK(properties.getTopK());
        return vo;
    }

    private void upsertCmsDocument(String sourceType, Long sourceId, String docType,
                                   String title, String rawContent) {
        String plain = stripHtml(rawContent);
        if (plain.isBlank()) {
            return;
        }
        RagDocument document = documentMapper.selectOne(new LambdaQueryWrapper<RagDocument>()
                .eq(RagDocument::getSourceType, sourceType)
                .eq(RagDocument::getSourceId, sourceId)
                .last("LIMIT 1"));
        boolean insert = document == null;
        if (insert) {
            document = new RagDocument();
            document.setSourceType(sourceType);
            document.setSourceId(sourceId);
            document.setVisibility("PUBLIC");
            document.setVersion(0);
            document.setChunkCount(0);
        } else {
            document.setVersion(document.getVersion() == null ? 1 : document.getVersion() + 1);
        }
        document.setTitle(title);
        document.setDocType(docType);
        document.setSummary(plain.length() > 200 ? plain.substring(0, 200) : plain);
        document.setContent(plain);
        document.setStatus("PUBLISHED");
        if (insert) {
            documentMapper.insert(document);
        } else {
            documentMapper.updateById(document);
        }
        reindex(document);
    }

    private void reindex(RagDocument document) {
        chunkMapper.physicalDeleteByDocumentId(document.getId());
        List<String> contents = chunker.split(document.getContent());
        int no = 1;
        for (String content : contents) {
            RagChunk chunk = new RagChunk();
            chunk.setDocumentId(document.getId());
            chunk.setChunkNo(no++);
            chunk.setContent(content);
            chunk.setContentHash(chunker.hash(content));
            chunk.setCharCount(content.length());
            chunkMapper.insert(chunk);
        }
        document.setChunkCount(contents.size());
        documentMapper.updateById(document);
    }

    private RagDocument requireDocument(Long id) {
        RagDocument document = documentMapper.selectById(id);
        if (document == null) {
            throw new BizException(ErrorCode.RAG_DOCUMENT_NOT_FOUND);
        }
        return document;
    }

    private void apply(RagDocument document, RagDtos.DocumentSaveDTO dto) {
        document.setTitle(dto.getTitle().trim());
        document.setDocType(dto.getDocType());
        document.setVisibility(dto.getVisibility());
        document.setDeptId(dto.getDeptId());
        document.setSummary(dto.getSummary());
        document.setContent(dto.getContent().trim());
        document.setStatus(dto.getStatus() == null || dto.getStatus().isBlank()
                ? "PUBLISHED" : dto.getStatus());
    }

    private RagVos.DocumentVO toVO(RagDocument document) {
        RagVos.DocumentVO vo = new RagVos.DocumentVO();
        fill(vo, document);
        return vo;
    }

    private void fill(RagVos.DocumentVO vo, RagDocument document) {
        vo.setId(document.getId());
        vo.setTitle(document.getTitle());
        vo.setDocType(document.getDocType());
        vo.setSourceType(document.getSourceType());
        vo.setSourceId(document.getSourceId());
        vo.setVisibility(document.getVisibility());
        vo.setDeptId(document.getDeptId());
        vo.setSummary(document.getSummary());
        vo.setStatus(document.getStatus());
        vo.setChunkCount(document.getChunkCount());
        vo.setVersion(document.getVersion());
        vo.setUpdateTime(document.getUpdateTime());
    }

    private String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        String text = html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ");
        text = text.replaceAll("(?s)<[^>]+>", " ");
        return HtmlUtils.htmlUnescape(text).replaceAll("\\s+", " ").trim();
    }

    private Long asLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}