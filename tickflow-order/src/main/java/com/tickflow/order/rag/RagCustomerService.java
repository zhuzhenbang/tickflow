package com.tickflow.order.rag;

import cn.hutool.core.util.StrUtil;
import com.tickflow.order.entity.TicketOrderDO;
import com.tickflow.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * TickFlow 智能退改签 RAG 客服服务（规则检索 Top-K + 实时订单上下文融合 + 防幻觉边界约束）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagCustomerService {

    private static final int DEFAULT_TOP_K = 3;

    private static final String SYSTEM_PROMPT = """
            你是 TickFlow 演出票务平台的官方智能退改签客服助手。
            你必须严格遵守以下铁律（防范幻觉）：
            1. 只能依据用户消息中提供的【检索命中的官方规则条款】和【当前用户实时订单状态】作答，严禁使用外部常识编造任何退票比例、时间节点或补偿承诺。
            2. 若【检索命中的官方规则条款】中没有包含用户所问问题的明确规定，必须直接回答：“抱歉，当前平台退改签规则未对此作出说明，请您联系人工客服核实。”
            3. 回答应清晰简洁，并在结尾注明你依据的条款名称（例如：依据《条款2：...》）。
            """;

    private final RagKnowledgeIndex ragKnowledgeIndex;
    private final OrderService orderService;
    private final DeepSeekChatClient deepSeekChatClient;

    /**
     * RAG 检索增强问答全流程编排（BM25 Top-K 检索 + 零命中短路拒答 + 实时订单融合 + 防幻觉生成）
     */
    public RagAskRespDTO ask(Long userId, String question) {
        if (StrUtil.isBlank(question)) {
            throw new IllegalArgumentException("提问内容不能为空");
        }
        long startMs = System.currentTimeMillis();
        if (!deepSeekChatClient.isConfigured()) {
            return new RagAskRespDTO(question, "去 application-local.yml 配置 tickflow.ai.api-key", null, null, null);
        }
        List<KnowledgeChunk> topK = ragKnowledgeIndex.retrieveTopK(question, DEFAULT_TOP_K);
        if (topK == null || topK.isEmpty()) {
            return new RagAskRespDTO(question, "抱歉，当前票务退改签规则库中未找到与您问题相关的条款，建议转接人工客服核实。", new ArrayList<>(), null, null);
        }
        List<TicketOrderDO> listMyOrders = new ArrayList<>();
        if (userId != null) {
            listMyOrders = orderService.listMyOrders(userId);
        }
        String formatOrdersString = formatUserOrders(listMyOrders.subList(0, Math.min(3, listMyOrders.size())));
        StringBuilder userPromptBuilder = new StringBuilder();
        userPromptBuilder.append("【检索命中的官方规则条款如下】: \n");
        List<String> titleList = new ArrayList<>();
        for (KnowledgeChunk chunk : topK) {
            userPromptBuilder.append(chunk.getContent()).append("\n\n");
            titleList.add(chunk.getTitle());
        }
        userPromptBuilder.append("【当前用户实时订单状态如下】: \n");
        userPromptBuilder.append(formatOrdersString);
        userPromptBuilder.append("【用户问题如下】: \n");
        userPromptBuilder.append(question);
        String userPrompt = userPromptBuilder.toString();
        String answer = deepSeekChatClient.chat(SYSTEM_PROMPT, userPrompt);
        return new RagAskRespDTO(question, answer, titleList, Math.min(3, listMyOrders.size()),
                System.currentTimeMillis() - startMs);
    }

    /**
     * 辅助方法：将用户最近的订单列表格式化为大模型易读的上下文摘要
     */
    protected String formatUserOrders(List<TicketOrderDO> orders) {
        if (orders == null || orders.isEmpty()) {
            return "当前用户暂无任何抢票订单。";
        }
        StringBuilder sb = new StringBuilder();
        for (TicketOrderDO o : orders) {
            String statusDesc = switch (o.getStatus() == null ? -1 : o.getStatus()) {
                case TicketOrderDO.STATUS_UNPAID -> "待支付(0)";
                case TicketOrderDO.STATUS_PAID -> "已支付(1)";
                case TicketOrderDO.STATUS_CLOSED_TIMEOUT -> "超时已关闭(2)";
                default -> "未知状态";
            };
            sb.append("- 订单号=").append(o.getOrderNo())
                    .append(", 票务ID=").append(o.getTicketId())
                    .append(o.getTicketId() != null && o.getTicketId() == 1L ? "(周杰伦嘉年华巡回演唱会)" : "(跨年狂欢音乐节)")
                    .append(", 金额=").append(o.getPayAmount()).append("元")
                    .append(", 状态=").append(statusDesc)
                    .append("\n");
        }
        return sb.toString();
    }
}
