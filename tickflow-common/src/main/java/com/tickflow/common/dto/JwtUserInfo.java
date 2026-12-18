package com.tickflow.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * JWT 解析后的用户信息载荷
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JwtUserInfo {

    private Long userId;
    private String username;
    private String jti;
    private long expireAtSeconds;
}
