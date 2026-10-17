package com.haobangshou.common;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.haobangshou.entity.SysUser;
import com.haobangshou.mapper.SysUserMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

/** 启动种子：保证admin可登录。不存在则创建；存在但密码为占位/非法哈希则修复为BCrypt(admin) */
@Component
public class AdminSeed implements CommandLineRunner {
  private final SysUserMapper userMapper;
  public AdminSeed(SysUserMapper userMapper) { this.userMapper = userMapper; }

  @Override
  public void run(String... args) {
    SysUser exist = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "admin").last("limit 1"));
    if (exist == null) {
      SysUser u = new SysUser();
      u.setUsername("admin"); u.setPassword(PasswordUtil.encode("admin"));
      u.setUserType("admin"); u.setRealName("管理员");
      u.setPhone("13800000000"); u.setIntro("系统管理员");
      u.setRegisterTime(LocalDateTime.now()); u.setUpdateTime(LocalDateTime.now());
      userMapper.insert(u);
      return;
    }
    // 兼容schema.sql里的占位哈希：非标准BCrypt($2a/$2b/$2y 开头)则重置为 admin
    String pwd = exist.getPassword();
    boolean bad = pwd == null || !(pwd.startsWith("$2a$") || pwd.startsWith("$2b$") || pwd.startsWith("$2y$"));
    if (bad) {
      exist.setPassword(PasswordUtil.encode("admin"));
      exist.setUserType("admin");
      exist.setUpdateTime(LocalDateTime.now());
      userMapper.updateById(exist);
    }
  }
}
