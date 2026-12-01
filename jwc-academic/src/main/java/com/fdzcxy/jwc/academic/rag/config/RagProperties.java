package com.fdzcxy.jwc.academic.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 检索与 RAG 运行参数。
 *
 * <p>所有参数都放配置，不硬编码：切片长度、召回数量、上下文上限都可在
 * application.yml 或环境变量中调整，避免换知识库时改代码。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwc.rag")
public class RagProperties {

    /** 是否启用 RAG。 */
    private boolean enabled = true;

    /** 召回切片数。 */
    private int topK = 6;

    /** 最低相关度；0 表示只要有命中就返回。 */
    private double minScore = 0D;

    /** 拼接进提示词的最大字符数，防止长文档撑爆上下文。 */
    private int maxContextChars = 4000;

    /** 切片目标长度（字符）。 */
    private int chunkSize = 450;

    /** 相邻切片重叠字符数。 */
    private int chunkOverlap = 80;
}