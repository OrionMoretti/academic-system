package com.fdzcxy.jwc.academic.rag.support;

import com.fdzcxy.jwc.academic.rag.config.RagProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RAG 文本切片器单元测试。
 *
 * <p>重点验证三件事：空文本返回空列表、超长单句必须硬切且不超长、摘要哈希稳定。</p>
 */
class RagChunkerTest {

    private RagChunker chunker;

    @BeforeEach
    void setUp() {
        RagProperties properties = new RagProperties();
        properties.setChunkSize(200);
        properties.setChunkOverlap(20);
        chunker = new RagChunker(properties);
    }

    @Test
    void emptyTextShouldReturnEmptyList() {
        assertTrue(chunker.split(null).isEmpty());
        assertTrue(chunker.split("   \n\t").isEmpty());
    }

    @Test
    void shortSentencesShouldStayInOneChunk() {
        List<String> chunks = chunker.split("第一条 学生应当按时选课。第二条 未缴费不能选课。");

        assertEquals(1, chunks.size());
        assertTrue(chunks.get(0).contains("第一条"));
        assertTrue(chunks.get(0).contains("第二条"));
    }

    @Test
    void longSentenceShouldBeHardSplitWithoutOversizeChunk() {
        List<String> chunks = chunker.split("A".repeat(450));

        assertEquals(3, chunks.size());
        for (String chunk : chunks) {
            assertFalse(chunk.isBlank());
            assertTrue(chunk.length() <= 200, "切片长度不能超过配置上限");
        }
    }

    @Test
    void adjacentChunksShouldKeepConfiguredOverlap() {
        List<String> chunks = chunker.split("B".repeat(420));

        assertTrue(chunks.size() >= 2);
        String firstTail = chunks.get(0).substring(chunks.get(0).length() - 20);
        assertTrue(chunks.get(1).startsWith(firstTail), "下一块应保留上一块尾部字符");
    }

    @Test
    void hashShouldBeStableAndContentSensitive() {
        String first = chunker.hash("福州大学至诚学院学分制教务管理系统");
        String second = chunker.hash("福州大学至诚学院学分制教务管理系统");
        String changed = chunker.hash("福州大学至诚学院学分制教务管理系统（修订）");

        assertEquals(64, first.length());
        assertEquals(first, second);
        assertNotEquals(first, changed);
    }
}