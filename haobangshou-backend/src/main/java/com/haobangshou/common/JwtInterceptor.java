package com.haobangshou.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import java.nio.charset.StandardCharsets;

/** JWT拦截器：白名单放行注册登录，其余需Authorization: Bearer token */
@Component
public class JwtInterceptor implements HandlerInterceptor {
  @Value("${app.jwt-secret}")
  private String secret;

  @Override
  public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
    String uri = req.getRequestURI();
    // 注册登录无需token
    if (uri.startsWith("/api/auth/")) return true;
    String header = req.getHeader("Authorization");
    if (header == null || !header.startsWith("Bearer ")) {
      res.setStatus(401); res.getWriter().write("缺少token");
      return false;
    }
    try {
      String token = header.substring(7);
      Claims c = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
        .build().parseSignedClaims(token).getPayload();
      String[] parts = c.getSubject().split(":");
      AuthContext.set(Long.valueOf(parts[0]), parts[1]); // 存入上下文
      return true;
    } catch (Exception e) {
      res.setStatus(401); res.getWriter().write("token无效");
      return false;
    }
  }

  @Override
  public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object h, Exception e) {
    AuthContext.clear(); // 请求结束清理
  }
}
