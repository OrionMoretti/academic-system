package com.fdzcxy.jwc.academic.rag.support;

import com.fdzcxy.jwc.academic.rag.config.RagProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文本切块器。
 *
 * <p>策略：先按中文句末标点切句，再按目标长度聚合；相邻块保留少量重叠，
 * 避免“一句话被切断”导致语义丢失。对超长句子做硬切，保证单块不超过
 * 全文索引可接受的长度。</p>
 *
 * <p>为什么不用固定窗口？教务制度里“第几条”“但是”“除外”等跨句逻辑很多，
 * 句子优先能保留完整规则；重叠则用于弥补检索命中位置落在块边界的情况。</p>
 */
@Component
@RequiredArgsConstructor
public class RagChunker {

    private static final Pattern SENTENCE = Pattern.compile("[^。！？；\\n]+[。！？；\\n]?");

    private final RagProperties properties;

    public List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim();
        List<String> sentences = new ArrayList<>();
        Matcher matcher = SENTENCE.matcher(normalized);
        while (matcher.find()) {
            String sentence = matcher.group().trim();
            if (!sentence.isEmpty()) {
                sentences.add(sentence);
            }
        }

        int size = Math.max(200, properties.getChunkSize());
        int overlap = Math.max(0, Math.min(properties.getChunkOverlap(), size / 2));
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String sentence : sentences) {
            if (sentence.length() > size) {
                if (!current.isEmpty()) {
                    chunks.add(current.toString());
                    current = new StringBuilder(tail(current.toString(), overlap));
                }
                int from = 0;
                while (from < sentence.length()) {
                    int to = Math.min(from + size, sentence.length());
                    String piece = sentence.substring(from, to);
                    if (!piece.isBlank()) {
                        chunks.add(piece);
                    }
                    if (to >= sentence.length()) {
                        break;
                    }
                    // 下一块回退 overlap 个字符，保证跨块语义连续；from 至少前进 1，防止死循环。
                    from = Math.max(to - overlap, from + 1);
                }
                continue;
            }
            if (current.length() > 0 && current.length() + sentence.length() > size) {
                chunks.add(current.toString());
                current = new StringBuilder(tail(current.toString(), overlap));
            }
            current.append(sentence);
        }
        if (!current.isEmpty()) {
            chunks.add(current.toString());
        }
        return chunks;
    }

    /** 取尾部 n 个字符作为下一块的前缀；不足 n 时全部返回。 */
    private String tail(String text, int n) {
        if (n <= 0 || text.length() <= n) {
            return n <= 0 ? "" : text;
        }
        return text.substring(text.length() - n);
    }

    /** SHA-256，用于判断切片内容是否变化。 */
    public String hash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("计算切片摘要失败", e);
        }
    }
}