package com.tickflow.order.controller;

import com.tickflow.common.constant.HeaderConstant;
import com.tickflow.common.result.Result;
import com.tickflow.order.rag.RagAskReqDTO;
import com.tickflow.order.rag.RagAskRespDTO;
import com.tickflow.order.rag.RagCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * TickFlow 智能退改签 RAG 客服接口（经由 Gateway /api/orders/** 路由并自动透传当前登录用户身份）
 */
@RestController
@RequestMapping("/api/orders/rag")
@RequiredArgsConstructor
public class RagCustomerController {

    private final RagCustomerService ragCustomerService;

    @PostMapping("/ask")
    public Result<RagAskRespDTO> ask(
            @RequestHeader(HeaderConstant.USER_ID) Long userId,
            @RequestBody RagAskReqDTO req) {
        return Result.success(ragCustomerService.ask(userId, req == null ? null : req.getQuestion()));
    }
}
