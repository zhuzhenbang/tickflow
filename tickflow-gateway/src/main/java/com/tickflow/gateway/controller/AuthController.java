package com.tickflow.gateway.controller;

import cn.hutool.core.util.StrUtil;
import com.tickflow.common.constant.RedisKeyConstant;
import com.tickflow.common.dto.JwtUserInfo;
import com.tickflow.common.result.Result;
import com.tickflow.common.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 统一认证控制器（签发 JWT + 注销时写入 Redis 黑名单实现主动失效）
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;

    /**
     * 演示登录接口：直接签发带有唯一 jti 的 JWT Token
     */
    @PostMapping("/login")
    public Mono<Result<Map<String, Object>>> login(@RequestParam Long userId,
                                                   @RequestParam String username) {
        if (userId == null || StrUtil.isBlank(username)) {
            return Mono.just(Result.fail(400, "userId 和 username 不能为空"));
        }
        String token = JwtUtil.generateToken(userId, username.trim());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", userId);
        data.put("username", username.trim());
        data.put("token", token);
        data.put("expireSeconds", JwtUtil.EXPIRE_SECONDS);
        return Mono.just(Result.success(data));
    }

    /**
     * 主动注销接口：将当前 Token 的 jti 写入 Redis 黑名单，TTL 为该 Token 剩余有效秒数
     */
    @PostMapping("/logout")
    public Mono<Result<String>> logout(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst("Authorization");
        if (StrUtil.isBlank(authHeader) || !authHeader.startsWith("Bearer ")) {
            return Mono.just(Result.fail(401, "缺少有效的 Bearer Token"));
        }
        String token = authHeader.substring("Bearer ".length()).trim();
        JwtUserInfo userInfo = JwtUtil.parseAndVerify(token);
        if (userInfo == null) {
            return Mono.just(Result.fail(401, "Token 无效或已过期"));
        }
        long nowSeconds = System.currentTimeMillis() / 1000L;
        long remainSeconds = userInfo.getExpireAtSeconds() - nowSeconds;
        if (remainSeconds <= 0) {
            return Mono.just(Result.success("Token 已自然过期"));
        }
        String blacklistKey = String.format(RedisKeyConstant.JWT_BLACKLIST_KEY, userInfo.getJti());
        return reactiveStringRedisTemplate.opsForValue()
                .set(blacklistKey, "1", Duration.ofSeconds(remainSeconds))
                .map(ok -> Result.success("注销成功，Token 已加入 Redis 黑名单（剩余 TTL=" + remainSeconds + "s）"));
    }
}
