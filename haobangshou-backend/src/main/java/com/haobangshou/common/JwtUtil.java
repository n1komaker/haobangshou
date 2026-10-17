package com.haobangshou.common;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;

/** JWT工具：签发与解析token */
@Component
public class JwtUtil {
  /** 签名密钥（需32字符以上） */
  @Value("${app.jwt-secret}")
  private String secret;
  /** 过期毫秒数 */
  @Value("${app.jwt-expire-ms}")
  private long expireMs;

  private SecretKey key() { return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); }

  /** 为用户签发token */
  public String generate(Long userId, String userType) {
    return Jwts.builder().subject(userId + ":" + userType)
      .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + expireMs))
      .signWith(key()).compact();
  }

  /** 解析token返回 userId */
  public Long parseUserId(String token) {
    String sub = Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload().getSubject();
    return Long.valueOf(sub.split(":")[0]);
  }
}
