package com.tickflow.gateway.filter;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tickflow.common.constant.HeaderConstant;
import com.tickflow.common.constant.RedisKeyConstant;
import com.tickflow.common.dto.JwtUserInfo;
import com.tickflow.common.result.Result;
import com.tickflow.common.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 网关全局 JWT 鉴权过滤器（白名单放行 + 验签 + Redis 黑名单主动失效拦截 + 身份请求头透传）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> WHITE_LIST = List.of("/auth/login", "/api/tickets/public");

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // 1. 白名单路径直接放行
        String path = exchange.getRequest().getURI().getPath();
        if (WHITE_LIST.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }

        // 2. 提取并校验 Bearer Token
        String authHeader = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (StrUtil.isBlank(authHeader) || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "未登录或缺少 Bearer Token");
        }
        String token = authHeader.substring("Bearer ".length()).trim();

        // 3. 验签并检查过期时间
        JwtUserInfo userInfo = JwtUtil.parseAndVerify(token);
        if (userInfo == null) {
            return unauthorized(exchange, "Token 无效或已过期");
        }

        // 4. 响应式非阻塞查询 Redis 黑名单
        String blacklistKey = String.format(RedisKeyConstant.JWT_BLACKLIST_KEY, userInfo.getJti());
        return reactiveStringRedisTemplate.hasKey(blacklistKey)
                .flatMap(isBlacklisted -> {
                    if (Boolean.TRUE.equals(isBlacklisted)) {
                        return unauthorized(exchange, "Token 已注销失效，请重新登录");
                    }
                    // 5. 鉴权通过：清理同名伪造头后向请求头注入身份信息透传给下游微服务
                    ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                            .headers(h -> {
                                h.remove(HeaderConstant.USER_ID);
                                h.remove(HeaderConstant.USERNAME);
                            })
                            .header(HeaderConstant.USER_ID, String.valueOf(userInfo.getUserId()))
                            .header(HeaderConstant.USERNAME, userInfo.getUsername())
                            .build();
                    return chain.filter(exchange.mutate().request(mutatedRequest).build());
                });
    }

    @Override
    public int getOrder() {
        return -100;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(Result.fail(401, message));
        } catch (JsonProcessingException e) {
            bytes = ("{\"code\":401,\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
