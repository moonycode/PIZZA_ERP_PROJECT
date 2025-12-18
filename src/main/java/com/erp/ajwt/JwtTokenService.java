package com.erp.ajwt;

import com.auth0.jwt.JWT;
import com.auth0.jwt.interfaces.DecodedJWT;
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

    /**
     * 토큰 검증 후 managerId 추출.
     * - claim("managerId") 우선
     * - 없으면 subject로 fallback (구버전 토큰 호환)
     */
    public String verifyAndGetManagerId(String rawToken) {
        DecodedJWT jwt = JWT.require(algorithm)
                .build()
                .verify(rawToken);

        String id = jwt.getClaim("managerId").asString();
        if (id == null || id.isBlank()) {
            id = jwt.getSubject();
        }
        return id;
    }
}
