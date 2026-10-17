package com.haobangshou.common;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码工具：注册/改密规则 + BCrypt加密
 * 口径（与需求字面对齐）：不少于6位、至少2个数字、字母不能都为大写或都为小写（必须大小写混合）。
 */
public class PasswordUtil {
  private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

  /** 校验明文密码是否合规 */
  public static boolean isValid(String pwd) {
    if (pwd == null || pwd.length() < 6) return false;
    long digits = pwd.chars().filter(Character::isDigit).count();
    if (digits < 2) return false;
    boolean hasLower = pwd.chars().anyMatch(Character::isLowerCase);
    boolean hasUpper = pwd.chars().anyMatch(Character::isUpperCase);
    // “不能都为大写或小写”：必须同时含小写与大写字母
    return hasLower && hasUpper;
  }

  /** 加密 */
  public static String encode(String raw) { return ENCODER.encode(raw); }

  /** 比对 */
  public static boolean matches(String raw, String encoded) { return ENCODER.matches(raw, encoded); }
}
