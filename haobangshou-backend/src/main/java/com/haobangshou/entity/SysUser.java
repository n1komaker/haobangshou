package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 用户信息表：普通用户 + 管理员(admin) */
@Data
@TableName("sys_user")
public class SysUser {
  /** 主键 */
  @TableId(type = IdType.AUTO)
  private Long id;
  /** 登录用户名，唯一 */
  private String username;
  /** BCrypt加密后的密码 */
  private String password;
  /** 用户类型：admin=管理员 normal=普通用户 */
  private String userType;
  /** 真实姓名 */
  private String realName;
  /** 手机号11位 */
  private String phone;
  /** 用户简介（可修改） */
  private String intro;
  /** 注册时间 */
  private LocalDateTime registerTime;
  /** 修改时间 */
  private LocalDateTime updateTime;
}
