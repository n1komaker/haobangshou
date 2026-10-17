package com.haobangshou.common;

/** 当前登录用户上下文：拦截器写入，Controller读取 */
public class AuthContext {
  private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
  private static final ThreadLocal<String> USER_TYPE = new ThreadLocal<>();

  public static void set(Long userId, String userType) { USER_ID.set(userId); USER_TYPE.set(userType); }
  /** 当前用户id */
  public static Long userId() { return USER_ID.get(); }
  /** 当前用户类型 */
  public static String userType() { return USER_TYPE.get(); }
  /** 是否管理员 */
  public static boolean isAdmin() { return "admin".equals(userType()); }
  /** 清理，防止内存泄漏 */
  public static void clear() { USER_ID.remove(); USER_TYPE.remove(); }
}
