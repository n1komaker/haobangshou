package com.haobangshou.controller;

import com.haobangshou.common.*;
import com.haobangshou.entity.*;
import com.haobangshou.mapper.*;
import org.springframework.web.bind.annotation.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.*;

/** 用户信息：查看自己/他人详情，仅改电话/简介/密码 */
@RestController
@RequestMapping("/api/users")
public class UserController {
  private final SysUserMapper userMapper;
  private final HelpRequestMapper requestMapper;
  private final SuccessDetailMapper successDetailMapper;
  private final ResponseRatingMapper ratingMapper;
  public UserController(SysUserMapper userMapper, HelpRequestMapper requestMapper, SuccessDetailMapper successDetailMapper, ResponseRatingMapper ratingMapper) {
    this.userMapper = userMapper; this.requestMapper = requestMapper; this.successDetailMapper = successDetailMapper; this.ratingMapper = ratingMapper;
  }

  /** 个人中心统计：已发布需求数、已完成响应数（我作为响应者被接受） */
  @GetMapping("/me/stats")
  public Result<?> stats() {
    Long uid = AuthContext.userId();
    long published = requestMapper.selectCount(new LambdaQueryWrapper<HelpRequest>().eq(HelpRequest::getUserId, uid));
    long completed = successDetailMapper.selectCount(new LambdaQueryWrapper<SuccessDetail>().eq(SuccessDetail::getResponderId, uid));
    Map<String, Object> m = new HashMap<>();
    m.put("published", published);   // 已发布
    m.put("completed", completed);   // 已完成响应
    // 信誉分：作为响应者收到的平均分 + 评价数
    List<ResponseRating> mine = ratingMapper.selectList(new LambdaQueryWrapper<ResponseRating>()
      .eq(ResponseRating::getRateeId, uid).eq(ResponseRating::getDirection, 0));
    m.put("ratingCount", mine.size());
    m.put("avgScore", mine.isEmpty() ? null : Math.round(mine.stream().mapToInt(ResponseRating::getScore).average().orElse(0) * 10) / 10.0);
    return Result.ok(m);
  }

  /** 我的资料 */
  @GetMapping("/me")
  public Result<?> me() {
    SysUser u = userMapper.selectById(AuthContext.userId());
    if (u != null) u.setPassword(null);
    return Result.ok(u);
  }

  /** 修改：只允许 phone/intro（密码走专属接口） */
  @PutMapping("/me")
  public Result<?> updateMe(@RequestBody Map<String, String> body) {
    SysUser u = userMapper.selectById(AuthContext.userId());
    if (u == null) return Result.fail("用户不存在");
    if (body.containsKey("phone")) {
      String ph = body.get("phone");
      if (ph != null && !ph.isBlank() && !ph.matches("^1\\d{10}$")) return Result.fail("手机号须为11位数字");
      u.setPhone(ph);
    }
    if (body.containsKey("intro")) u.setIntro(body.get("intro"));
    u.setUpdateTime(LocalDateTime.now());
    userMapper.updateById(u);
    return Result.ok("已更新");
  }

  /** 修改密码：校验原密码 + 新密码规则（个人中心账号安全弹窗用） */
  @PostMapping("/me/password")
  public Result<?> changePassword(@RequestBody Map<String, String> body) {
    SysUser u = userMapper.selectById(AuthContext.userId());
    if (u == null) return Result.fail("用户不存在");
    String oldPwd = body.get("oldPassword");
    String newPwd = body.get("newPassword");
    if (oldPwd == null || newPwd == null || oldPwd.isBlank() || newPwd.isBlank()) return Result.fail("参数缺失");
    if (!PasswordUtil.matches(oldPwd, u.getPassword())) return Result.fail("原密码不正确");
    if (!PasswordUtil.isValid(newPwd)) return Result.fail("新密码须≥6位、含至少2个数字、且含大小写字母（如Abc123）");
    u.setPassword(PasswordUtil.encode(newPwd));
    u.setUpdateTime(LocalDateTime.now());
    userMapper.updateById(u);
    return Result.ok("已更新");
  }

  /** 他人详情：用于查看响应者介绍；放最后避免/{id}吞掉/me/password */
  @GetMapping("/{id}")
  public Result<?> detail(@PathVariable Long id) {
    SysUser u = userMapper.selectById(id);
    if (u != null) u.setPassword(null);
    return Result.ok(u);
  }
}
