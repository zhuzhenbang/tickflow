package com.tickflow.order.rag;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 票务退改签规则 RAG 内存检索引擎（Markdown 标题感知切片 + BM25 相关性检索 Top-K）
 */
@Slf4j
@Component
public class RagKnowledgeIndex {

    private static final String KNOWLEDGE_PATH = "knowledge/ticket_refund_rules.md";
    private static final double BM25_K1 = 1.5;
    private static final double BM25_B = 0.75;
    /**
     * 最低相关性得分阈值：低于该分数的切片视为无关噪音直接丢弃，避免误导大模型
     */
    private static final double MIN_SCORE_THRESHOLD = 1.8;

    private List<KnowledgeChunk> chunks = Collections.emptyList();
    private final Map<String, Integer> docFreqMap = new HashMap<>();
    private double avgDocLength = 1.0;

    @PostConstruct
    public void init() {
        String markdown = loadMarkdownFromClasspath();
        List<KnowledgeChunk> parsed = splitMarkdownIntoChunks(markdown);
        this.chunks = parsed != null ? parsed : Collections.emptyList();

        docFreqMap.clear();
        long totalLen = 0L;
        for (KnowledgeChunk chunk : this.chunks) {
            totalLen += chunk.getTokenLength();
            if (chunk.getTermFreq() != null) {
                for (String term : chunk.getTermFreq().keySet()) {
                    docFreqMap.merge(term, 1, Integer::sum);
                }
            }
        }
        this.avgDocLength = this.chunks.isEmpty() ? 1.0 : Math.max(1.0, (double) totalLen / this.chunks.size());
        log.info("【RAG 知识库索引构建完成】切片总数={}, 词典规模={}, 平均切片词元长度={}",
                this.chunks.size(), docFreqMap.size(), String.format("%.1f", avgDocLength));
    }

    /**
     * Markdown 二级标题感知切片（Header-Aware Chunking）
     */
    public List<KnowledgeChunk> splitMarkdownIntoChunks(String markdown) {
        List<KnowledgeChunk> knowledgeChunks = new ArrayList<>();
        if (markdown == null || markdown.isBlank()) {
            return knowledgeChunks;
        }
        int chunkId = 1;
        StringBuilder contentBuilder = new StringBuilder();
        KnowledgeChunk knowledgeChunk = null;
        for (String line : markdown.lines().toList()) {
            if (line.startsWith("## ")) {
                if (contentBuilder.length() != 0 && knowledgeChunk != null) {
                    String content = contentBuilder.toString();
                    knowledgeChunk.setContent(content);
                    List<String> tokens = ChineseTokenizer.tokenize(content);
                    Map<String, Integer> termFreq = new HashMap<>();
                    for (String t : tokens) {
                        termFreq.put(t, termFreq.getOrDefault(t, 0) + 1);
                    }
                    int tokenLength = tokens.size();
                    knowledgeChunk.setTermFreq(termFreq);
                    knowledgeChunk.setTokenLength(tokenLength);
                    contentBuilder.setLength(0);
                    knowledgeChunks.add(knowledgeChunk);
                }
                knowledgeChunk = new KnowledgeChunk();
                knowledgeChunk.setChunkId(chunkId++);
                String title = line.substring("## ".length()).trim();
                knowledgeChunk.setTitle(title);
                contentBuilder.append(title);
                contentBuilder.append('\n');
            } else if (line.startsWith("# ")) {
            } else if (knowledgeChunk != null) {
                contentBuilder.append(line.trim());
                contentBuilder.append('\n');
            }
        }
        if (contentBuilder.length() != 0 && knowledgeChunk != null) {
            String content = contentBuilder.toString();
            knowledgeChunk.setContent(content);
            List<String> tokens = ChineseTokenizer.tokenize(content);
            Map<String, Integer> termFreq = new HashMap<>();
            for (String t : tokens) {
                termFreq.put(t, termFreq.getOrDefault(t, 0) + 1);
            }
            int tokenLength = tokens.size();
            knowledgeChunk.setTermFreq(termFreq);
            knowledgeChunk.setTokenLength(tokenLength);
            contentBuilder.setLength(0);
            knowledgeChunks.add(knowledgeChunk);
        }
        return knowledgeChunks;
    }

    /**
     * 基于 BM25 算法的 Top-K 相关性检索与最低相关性阈值过滤
     */
    public List<KnowledgeChunk> retrieveTopK(String query, int topK) {
        List<String> queryTerms = ChineseTokenizer.tokenize(query).stream().distinct().collect(Collectors.toList());
        if (queryTerms == null || queryTerms.size() == 0 || chunks == null || chunks.size() == 0) {
            return new ArrayList<>();
        }
        Map<KnowledgeChunk, Double> scoreChunks = new HashMap<>();
        for (KnowledgeChunk chunk : chunks) {
            int docLen = chunk.getTokenLength();
            int N = chunks.size();
            double score = 0.0;
            Map<String, Integer> termFreq = chunk.getTermFreq();
            for (String t : queryTerms) {
                int tf = termFreq.getOrDefault(t, 0);
                if (tf <= 0)
                    continue;
                int df = docFreqMap.getOrDefault(t, 0);
                double idf = Math.log(1.0 + (N - df + 0.5) / (df + 0.5));
                double tfNorm = (tf * (BM25_K1 + 1.0))
                        / (tf + BM25_K1 * (1.0 - BM25_B + BM25_B * (docLen / avgDocLength)));
                score += idf * tfNorm;
            }
            if (score >= MIN_SCORE_THRESHOLD) {
                scoreChunks.put(chunk, score);
            }
        }
        return scoreChunks.entrySet().stream()
                .sorted(Map.Entry.<KnowledgeChunk, Double>comparingByValue().reversed())
                .limit(topK).map(Map.Entry::getKey).collect(Collectors.toList());
    }

    private String loadMarkdownFromClasspath() {
        ClassPathResource resource = new ClassPathResource(KNOWLEDGE_PATH);
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("加载 RAG 退改签知识库失败：" + KNOWLEDGE_PATH, e);
        }
    }
}
