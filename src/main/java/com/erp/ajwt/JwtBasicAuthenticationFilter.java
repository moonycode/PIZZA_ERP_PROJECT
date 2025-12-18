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

    private final String headerName;
    private final String prefix;

    public JwtBasicAuthenticationFilter(AuthenticationManager authenticationManager,
                                        JwtTokenService tokenService,
                                        PrincipalDetailsService principalDetailsService,
                                        String headerName,
                                        String prefix) {
        super(authenticationManager);
        this.tokenService = tokenService;
        this.principalDetailsService = principalDetailsService;
        this.headerName = headerName;
        this.prefix = prefix;
        log.info("JWT 인가 필터 등록");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws IOException, ServletException {

        String header = request.getHeader(headerName);

        if (header == null || !header.startsWith(prefix)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            String rawToken = header.substring(prefix.length());
            String managerId = tokenService.verifyAndGetManagerId(rawToken);

            if (managerId != null) {
                PrincipalDetails details =
                        (PrincipalDetails) principalDetailsService.loadUserByUsername(managerId);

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
