package com.erp.jwt;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.oopsw.ejwt.auth.PrincipalDetails;
import com.oopsw.ejwt.vo.UserVO;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Date;
import java.util.Map;

@RequiredArgsConstructor
public class JwtAuthenticationFilter
        extends UsernamePasswordAuthenticationFilter {
    private final AuthenticationManager authenticationManager;

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request,
                        HttpServletResponse response) throws AuthenticationException {
        System.out.println("login 시도 필터");

        ObjectMapper mapper = new ObjectMapper();
        try {//1 로그인할 준비
            UserVO inputData=mapper.readValue(request.getInputStream(), UserVO.class);
            //System.out.println("inputData:"+inputData);
            //로그인 시도 formLogin X 계정 토큰으로 변경
            UsernamePasswordAuthenticationToken authRequest =
                    new UsernamePasswordAuthenticationToken(inputData.getUsername(), inputData.getPassword());
            //2. 실제 로그인
            Authentication auth = authenticationManager.authenticate(authRequest);
            PrincipalDetails principalDetails = (PrincipalDetails) auth.getPrincipal();
//            System.out.println(principalDetails.getUser());
            //System.out.println(principalDetails.getUser().getEmail());
            return auth;
        }catch(IOException e){
            e.printStackTrace();
        }
         return null;
//        return super.attemptAuthentication(request, response);
    }
    @Override
    protected void successfulAuthentication(HttpServletRequest request,
                   HttpServletResponse response, FilterChain chain,
                   Authentication authResult) throws IOException, ServletException {
//        super.successfulAuthentication(request, response, chain, authResult);
        //3. 성공적으로 로그인 - JWT 생성

        System.out.println("login ok~~~");
        PrincipalDetails resultDetails = (PrincipalDetails) authResult.getPrincipal();
        String jwtToken = JWT.create()
                .withSubject(resultDetails.getUsername())
                .withExpiresAt(new Date(System.currentTimeMillis()+JwtProperties.EXPIRATION_TIME))
                .withClaim("id", resultDetails.getUser().getId())
                .withClaim("username", resultDetails.getUser().getUsername())
//                .sign(Algorithm.HMAC512(JwtProperties.SECRET));
              .sign(Algorithm.HMAC512(JwtProperties.SECRET.getBytes()));
                ;
         System.out.println(jwtToken);
        //4. 웹 브라우저에 전달
        response.addHeader(JwtProperties.HEADER_STRING,
                JwtProperties.TOKEN_PREFIX+jwtToken);
        response.getWriter().println(Map.of("message", "loginOK"));
    }
}
