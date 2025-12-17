package com.erp.ajwt;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.erp.auth.PrincipalDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtTokenService {

    private final Algorithm algorithm;
    private final long expirationMs;

    public JwtTokenService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms:3600000}") long expirationMs
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET이 비어 있습니다. 환경변수 JWT_SECRET을 설정해주세요.");
        }
        this.algorithm = Algorithm.HMAC512(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /** 로그인 성공 시 JWT 생성 */
    public String createToken(PrincipalDetails pd) {
        String managerId = pd.getUsername();
        String role = pd.getManager().getRole();

        return JWT.create()
                .withSubject(managerId)
                .withExpiresAt(new Date(System.currentTimeMillis() + expirationMs))
                .withClaim("managerId", managerId)
                .withClaim("role", role)
                .sign(algorithm);
    }

    /** JWT 검증 후 managerId 꺼내기 */
    public String verifyAndGetManagerId(String rawToken) {
        return JWT.require(algorithm)
                .build()
                .verify(rawToken)
                .getClaim("managerId")
                .asString();
    }
}
