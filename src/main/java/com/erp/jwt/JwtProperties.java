package com.erp.jwt;

public interface JwtProperties {
    String SECRET = "oopsw"; // 우리 서버에서만 알고있는 비밀값
    int EXPIRATION_TIME = 1000 * 60 *60 ; //
    String TOKEN_PREFIX = "Bearer ";
    String HEADER_STRING = "Authorization";
}
