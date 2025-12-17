package com.erp.ajwt;

import com.erp.auth.PrincipalDetails;
import com.erp.auth.PrincipalDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import java.io.IOException;

@Log4j2
public class JwtBasicAuthenticationFilter extends BasicAuthenticationFilter {

    private final JwtTokenService tokenService;
    private final PrincipalDetailsService principalDetailsService;

    public JwtBasicAuthenticationFilter(AuthenticationManager authenticationManager,
                                        JwtTokenService tokenService,
                                        PrincipalDetailsService principalDetailsService) {
        super(authenticationManager);
        this.tokenService = tokenService;
        this.principalDetailsService = principalDetailsService;
        log.info("JWT 인가(BasicAuthenticationFilter 스타일) 필터 등록");
    }

    /**
     * doFilterInternal()
     * = “매 요청마다 Authorization 헤더의 JWT를 검사해서
     *    SecurityContext에 로그인 도장을 찍어주는 곳”
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws IOException, ServletException {

        String header = request.getHeader(JwtProperties.HEADER_STRING);

        // 토큰 없으면 -> 비로그인으로 그냥 통과
        if (header == null || !header.startsWith(JwtProperties.TOKEN_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            // "Bearer " 제거
            String rawToken = header.substring(JwtProperties.TOKEN_PREFIX.length());

            // 토큰 검증 + managerId 추출
            String managerId = tokenService.verifyAndGetManagerId(rawToken);

            if (managerId != null) {
                // ✅ DB에서 ManagerDTO/StoreDTO 다시 조회해서 PrincipalDetails 재구성
                PrincipalDetails details =
                        (PrincipalDetails) principalDetailsService.loadUserByUsername(managerId);

                // ✅ 이 요청은 로그인 된 요청이라고 “도장”
                var auth = new UsernamePasswordAuthenticationToken(
                        details, null, details.getAuthorities()
                );
                SecurityContextHolder.getContext().setAuthentication(auth);
            }

        } catch (Exception e) {
            SecurityContextHolder.clearContext();
            log.warn("JWT 검증 실패: {}", e.getMessage());
        }

        chain.doFilter(request, response);
    }
}
