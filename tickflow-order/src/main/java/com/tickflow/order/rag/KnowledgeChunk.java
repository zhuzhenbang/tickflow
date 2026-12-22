package com.tickflow.order.rag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * RAG 知识切片模型（对应知识库中的一个独立条款片段）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeChunk {

    private int chunkId;

    /**
     * 条款标题（例如“条款2：周杰伦嘉年华巡回演唱会（上海体育场）阶梯退票规则”），用于引用溯源
     */
    private String title;

    /**
     * 该切片完整原文（含标题与正文）
     */
    private String content;

    /**
     * 该切片的词频统计表：term -> 在本切片中的出现次数 tf
     */
    private Map<String, Integer> termFreq;

    /**
     * 该切片的总词元长度 |D|
     */
    private int tokenLength;
}
