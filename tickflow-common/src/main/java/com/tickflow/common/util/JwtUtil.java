package com.tickflow.common.util;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.signers.JWTSigner;
import cn.hutool.jwt.signers.JWTSignerUtil;
import com.tickflow.common.dto.JwtUserInfo;

import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与验签工具类（基于 Hutool HS256，自带 jti 用于网关黑名单主动失效）
 */
public final class JwtUtil {

    private JwtUtil() {
    }

    /**
     * 演示用 HMAC-SHA256 密钥（生产环境应从配置中心读取）
     */
    private static final byte[] SECRET = "TickFlow-2026-Microservice-Secret-Key!".getBytes(StandardCharsets.UTF_8);

    /**
     * Token 默认有效期：2 小时（7200 秒）
     */
    public static final long EXPIRE_SECONDS = 7200L;

    /**
     * 签发带 jti 唯一标识的 JWT Token
     */
    public static String generateToken(Long userId, String username) {
        // TODO (Day 1 - 请你亲手实现) 1. 生成 JWT Token：
        // - 生成唯一 jti：String jti = IdUtil.fastSimpleUUID();
        // - 计算过期时间：Date expireAt = new Date(System.currentTimeMillis() + EXPIRE_SECONDS
        // * 1000L);
        // - 使用 Hutool JWT 链式构建并签名返回：
        // return JWT.create()
        // .setPayload("userId", userId)
        // .setPayload("username", username)
        // .setPayload("jti", jti)
        // .setExpiresAt(expireAt)
        // .setSigner(JWTSignerUtil.hs256(SECRET))
        // .sign();
        String jti = IdUtil.fastSimpleUUID();
        Date expireAt = new Date(System.currentTimeMillis() + EXPIRE_SECONDS * 1000L);
        return JWT.create()
                .setPayload("userId", userId)
                .setPayload("username", username)
                .setPayload("jti", jti)
                .setExpiresAt(expireAt)
                .setSigner(JWTSignerUtil.hs256(SECRET))
                .sign();
    }

    /**
     * 校验 JWT 签名及是否过期，合法则返回 JwtUserInfo，任何异常/过期/非法均返回 null
     */
    public static JwtUserInfo parseAndVerify(String token) {
        // TODO (Day 1 - 请你亲手实现) 2. 验签 + 校验过期时间 + 解析载荷：
        // - 若 StrUtil.isBlank(token) 直接返回 null
        // - 用 try-catch 包裹以下逻辑（任意异常直接返回 null）：
        // 1) JWT jwt = JWTUtil.parseToken(token);
        // 2) 验签：if (!jwt.setSigner(JWTSignerUtil.hs256(SECRET)).verify()) { return
        // null; }
        // 3) 校验是否过期：jwt.validate(0);（过期会自动抛 ValidateException）
        // 4) 读取载荷构造 JwtUserInfo 返回：
        // - userId: Long.valueOf(jwt.getPayload("userId").toString())
        // - username: String.valueOf(jwt.getPayload("username"))
        // - jti: String.valueOf(jwt.getPayload("jti"))
        // - expireAtSeconds: Long.parseLong(jwt.getPayload("exp").toString())
        if (StrUtil.isBlank(token)) {
            return null;
        }
        try {
            JWT jwt = JWTUtil.parseToken(token);
            if (!jwt.setSigner(JWTSignerUtil.hs256(SECRET)).verify()) {
                return null;
            }
            jwt.validate(0);
            Long userId = Long.valueOf(jwt.getPayload("userId").toString());
            String username = String.valueOf(jwt.getPayload("username"));
            String jti = String.valueOf(jwt.getPayload("jti"));
            long expireAtSeconds = Long.parseLong(jwt.getPayload("exp").toString());
            return JwtUserInfo.builder()
                    .expireAtSeconds(expireAtSeconds)
                    .jti(jti)
                    .userId(userId)
                    .username(username)
                    .build();
        } catch (Exception e) {
            return null;
        }
    }
}
