package com.tickflow.common.constant;

/**
 * 网关鉴权后向下游微服务透传的内部身份请求头
 */
public final class HeaderConstant {

    private HeaderConstant() {
    }

    public static final String USER_ID = "X-User-Id";
    public static final String USERNAME = "X-Username";
}
