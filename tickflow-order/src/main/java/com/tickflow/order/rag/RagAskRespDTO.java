package com.tickflow.order.rag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagAskRespDTO {

    private String question;
    private String answer;

    /**
     * 检索命中的知识库条款标题列表（可解释引用溯源）
     */
    private List<String> references;

    /**
     * 自动关联的当前登录用户订单条数
     */
    private Integer matchedOrdersCount;

    private Long costMs;
}
