package com.haobangshou.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.haobangshou.common.*;
import com.haobangshou.entity.SysUser;
import com.haobangshou.mapper.SysUserMapper;
import lombok.Data;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;

/** 认证接口：注册 + 登录 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final SysUserMapper userMapper;
  private final JwtUtil jwtUtil;
  public AuthController(SysUserMapper userMapper, JwtUtil jwtUtil) { this.userMapper = userMapper; this.jwtUtil = jwtUtil; }

  /** 注册：校验密码规则 + 用户名唯一 */
  @PostMapping("/register")
  public Result<?> register(@RequestBody Req req) {
    if (!PasswordUtil.isValid(req.getPassword())) return Result.fail("密码须≥6位、含至少2个数字、且含大小写字母（如Abc123）");
    if (req.getPhone() != null && !req.getPhone().isBlank() && !req.getPhone().matches("^1\\d{10}$"))
      return Result.fail("手机号须为11位数字");
    if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername())) > 0)
      return Result.fail("用户名已存在");
    SysUser u = new SysUser();
    u.setUsername(req.getUsername());
    u.setPassword(PasswordUtil.encode(req.getPassword())); // 入库只存密文
    u.setUserType("normal");
    u.setRealName(req.getRealName());
    u.setPhone(req.getPhone());
    u.setIntro(req.getIntro());
    u.setRegisterTime(LocalDateTime.now());
    u.setUpdateTime(LocalDateTime.now());
    userMapper.insert(u);
    return Result.ok("注册成功");
  }

  /** 登录：验密后签发JWT */
  @PostMapping("/login")
  public Result<?> login(@RequestBody Req req) {
    SysUser u = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername()));
    if (u == null || !PasswordUtil.matches(req.getPassword(), u.getPassword())) return Result.fail("用户名或密码错误");
    String token = jwtUtil.generate(u.getId(), u.getUserType());
    u.setPassword(null); // 不回传密码
    return Result.ok(new LoginVo(token, u));
  }

  @Data static class Req { private String username; private String password; private String realName; private String phone; private String intro; }
  @Data static class LoginVo { private final String token; private final SysUser user; }
}
