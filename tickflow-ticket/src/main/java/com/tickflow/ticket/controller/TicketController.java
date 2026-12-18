package com.tickflow.ticket.controller;

import com.tickflow.common.constant.HeaderConstant;
import com.tickflow.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 票务服务控制器（Day 1 先用于验证 Gateway 路由、白名单放行与身份头透传）
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    /**
     * 公开免登测试接口（被 Gateway 白名单 /api/tickets/public 放行）
     */
    @GetMapping("/public/ping")
    public Result<String> ping() {
        return Result.success("tickflow-ticket pong");
    }

    /**
     * 受保护测试接口：读取网关验签后注入的 X-User-Id 和 X-Username 请求头
     */
    @GetMapping("/me")
    public Result<Map<String, Object>> currentUser(
            @RequestHeader(value = HeaderConstant.USER_ID, required = false) String userId,
            @RequestHeader(value = HeaderConstant.USERNAME, required = false) String username) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("userId", userId);
        info.put("username", username);
        info.put("fromService", "tickflow-ticket:8091");
        return Result.success(info);
    }
}
