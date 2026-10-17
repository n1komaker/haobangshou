package com.haobangshou.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.haobangshou.common.AuthContext;
import com.haobangshou.common.Result;
import com.haobangshou.entity.*;
import com.haobangshou.mapper.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 核心业务接口（整改后）：统一AuthContext鉴权 + 归属校验 + accept落库
 * P0-1: accept事务内写success_detail + 冻结其他响应 + 需求置已成功(1)
 * P0-2: 删除X-User-Id，全部走AuthContext
 * P0-3: 增删改查归属 + 白名单更新 + admin校验
 */
@Slf4j
@RestController
@RequestMapping("/api")
public class HelpController {
  private final HelpRequestMapper requestMapper;
  private final HelpResponseMapper responseMapper;
  private final SysUserMapper userMapper;
  private final SuccessDetailMapper successDetailMapper;
  private final RegionMapper regionMapper;
  private final ResponseMessageMapper messageMapper;
  private final ResponseRatingMapper ratingMapper;
  private final MonthlyStatMapper monthlyStatMapper;
  public HelpController(HelpRequestMapper r, HelpResponseMapper rs, SysUserMapper u, SuccessDetailMapper s, RegionMapper g,
      ResponseMessageMapper m, ResponseRatingMapper rt, MonthlyStatMapper ms) {
    this.requestMapper = r; this.responseMapper = rs; this.userMapper = u; this.successDetailMapper = s;
    this.regionMapper = g; this.messageMapper = m; this.ratingMapper = rt; this.monthlyStatMapper = ms;
  }

  /** 汇总口径：月份YYYYMM / 地域省-市 / 类型（空=其他），与 StatController 一致 */
  private void bumpPublish(LocalDateTime createTime, Long regionId, String helpType) {
    try {
      monthlyStatMapper.bumpPublish(createTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM")),
        statRegion(regionId), statType(helpType));
    } catch (Exception e) { log.warn("monthly_stat汇总失败(发布): {}", e.getMessage()); }
  }

  private String statRegion(Long regionId) {
    if (regionId == null) return "未分区";
    Region g = regionMapper.selectById(regionId);
    if (g == null) return "未知";
    String prov = g.getProvince() == null ? "" : g.getProvince();
    String city = g.getCity() == null ? "" : g.getCity();
    if (prov.isEmpty() && city.isEmpty()) return "未分区";
    return prov.equals(city) ? prov : prov + "-" + city;
  }

  private String statType(String helpType) {
    return (helpType == null || helpType.isBlank()) ? "其他" : helpType;
  }

  /** 地域中文名：直辖市省市同名只显示一次；市级行name与city相同不重复后缀 */
  private String regionLabel(Long regionId) {
    if (regionId == null) return "—";
    Region g = regionMapper.selectById(regionId);
    if (g == null) return "—";
    String prov = g.getProvince() == null ? "" : g.getProvince();
    String city = g.getCity() == null ? "" : g.getCity();
    if (prov.equals(city)) return prov;
    String pre = prov + city;
    return (g.getName() == null || g.getName().equals(city)) ? pre : pre + g.getName();
  }

  /** 地域字典：发布表单下拉用（只读中文名） */
  @GetMapping("/regions")
  public Result<?> regions() {
    return Result.ok(regionMapper.selectList(new LambdaQueryWrapper<Region>().orderByAsc(Region::getProvince).orderByAsc(Region::getCity)), null);
  }

  /** 大厅查询：多字段筛选（类型/地域/预算/期望时间窗），字段支持模糊输入，关键字全局模糊 */
  @GetMapping("/requests")
  public Result<?> pageRequests(String helpType, String keyword, Boolean mine, Long regionId, String regionKeyword,
      String budget, Integer withinDays, Integer mineStatus, Long seed, Boolean mineFirst,
      @RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "10") long size) {
    LambdaQueryWrapper<HelpRequest> w = new LambdaQueryWrapper<>();
    // 类型：模糊匹配（输“代”命中 代购/代驾）
    if (helpType != null && !helpType.isBlank()) w.like(HelpRequest::getHelpType, helpType);
    // 地域：按id精确 或 按名称/城市/省份模糊（解析匹配的regionId集合）
    if (regionId != null) {
      w.eq(HelpRequest::getRegionId, regionId);
    } else if (regionKeyword != null && !regionKeyword.isBlank()) {
      List<Long> ids = regionMapper.selectList(new LambdaQueryWrapper<Region>()
        .like(Region::getName, regionKeyword).or().like(Region::getCity, regionKeyword).or().like(Region::getProvince, regionKeyword))
        .stream().map(Region::getId).toList();
      if (ids.isEmpty()) return Result.ok(List.of(), 0L); // 无匹配地域
      w.in(HelpRequest::getRegionId, ids);
    }
    // 预算：模糊匹配
    if (budget != null && !budget.isBlank()) w.like(HelpRequest::getBudget, budget);
    // 期望时间窗：未来withinDays天内（含今天）
    if (withinDays != null && withinDays > 0) {
      LocalDateTime now = LocalDateTime.now();
      w.isNotNull(HelpRequest::getExpectedTime)
        .ge(HelpRequest::getExpectedTime, LocalDate.now().atStartOfDay())
        .le(HelpRequest::getExpectedTime, now.plusDays(withinDays));
    }
    // 关键字：全局模糊（标题或类型）
    if (keyword != null && !keyword.isBlank()) w.and(x -> x.like(HelpRequest::getTitle, keyword).or().like(HelpRequest::getHelpType, keyword));
    // 过期机制：大厅硬过滤（仅 mine=false 即大厅分支生效，见下方）
    if (!Boolean.TRUE.equals(mine)) {
      w.and(x -> x.isNull(HelpRequest::getExpectedTime).or().ge(HelpRequest::getExpectedTime, LocalDateTime.now()));
    }
    if (Boolean.TRUE.equals(mine)) {
      // 我的发布：看全部状态；支持状态筛选 + 标题/类型关键字
      w.eq(HelpRequest::getUserId, AuthContext.userId());
      if (mineStatus != null) w.eq(HelpRequest::getStatus, mineStatus);
      w.orderByDesc(HelpRequest::getCreateTime);
      Page<HelpRequest> p = requestMapper.selectPage(new Page<>(page, size), w);
      List<Map<String, Object>> list = new ArrayList<>();
      for (HelpRequest r : p.getRecords()) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", r.getId()); m.put("title", r.getTitle()); m.put("helpType", r.getHelpType());
        m.put("budget", r.getBudget()); m.put("expectedTime", r.getExpectedTime());
        m.put("contactPhone", r.getContactPhone()); m.put("description", r.getDescription());
        m.put("images", r.getImages()); m.put("video", r.getVideo()); m.put("attachments", r.getAttachments());
        m.put("updateTime", r.getUpdateTime());
        // 过期标记：期望时间已过 → 已过期
        m.put("expired", r.getStatus() != null && r.getStatus() == 0
          && r.getExpectedTime() != null && r.getExpectedTime().isBefore(LocalDateTime.now()));
        m.put("regionId", r.getRegionId()); m.put("status", r.getStatus()); m.put("createTime", r.getCreateTime());
        m.put("regionName", regionLabel(r.getRegionId()));
        // 响应数：用于前端判断“暂未响应”可否改/取消/删
        m.put("responseCount", responseMapper.selectCount(new LambdaQueryWrapper<HelpResponse>().eq(HelpResponse::getRequestId, r.getId())));
        list.add(m);
      }
      return Result.ok(list, p.getTotal());
    }
    // 需求大厅：仅已发布，已成功(1)/已取消(-1)不出现（过期过滤已在前置统一处理）
    w.eq(HelpRequest::getStatus, 0);
    long total = requestMapper.selectCount(w);
    // 后端分页 + 排序：我参与响应的需求优先；同组内按 seed 伪随机（同 seed 翻页稳定、不重不漏）
    StringBuilder ob = new StringBuilder(" ORDER BY ");
    if (!Boolean.FALSE.equals(mineFirst) && AuthContext.userId() != null) {
      List<Long> myIds = responseMapper.selectList(new LambdaQueryWrapper<HelpResponse>()
        .eq(HelpResponse::getUserId, AuthContext.userId()).select(HelpResponse::getRequestId))
        .stream().map(HelpResponse::getRequestId).filter(java.util.Objects::nonNull).distinct().toList();
      if (!myIds.isEmpty()) {
        String ids = myIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        ob.append("CASE WHEN id IN (").append(ids).append(") THEN 0 ELSE 1 END, ");
      }
    }
    ob.append(seed == null ? "RAND()" : "RAND(" + seed + ")");
    ob.append(" LIMIT ").append(Math.max(0, (page - 1) * size)).append(" , ").append(Math.max(1, size));
    List<HelpRequest> records = requestMapper.selectList(w.last(ob.toString()));
    return Result.ok(records, total);
  }

  /** 需求详情：附带地域中文名与发布者名（详情页展示用） */
  @GetMapping("/requests/{id}")
  public Result<?> requestDetail(@PathVariable Long id) {
    HelpRequest r = requestMapper.selectById(id);
    if (r == null) return Result.fail("需求不存在");
    Map<String, Object> data = new HashMap<>();
    data.put("request", r);
    Region g = r.getRegionId() == null ? null : regionMapper.selectById(r.getRegionId());
    data.put("regionName", g == null ? "—" : (g.getProvince() == null || g.getProvince().equals(g.getCity()) ? g.getCity() : g.getProvince() + g.getCity()));
    SysUser u = userMapper.selectById(r.getUserId());
    if (u != null) u.setPassword(null);
    data.put("publisher", u);
    // 过期标记：已发布且期望时间已过（详情页展示横幅并禁用接取）
    data.put("expired", r.getStatus() != null && r.getStatus() == 0
      && r.getExpectedTime() != null && r.getExpectedTime().isBefore(LocalDateTime.now()));
    // 附当前用户对该需求的响应（有则回显，便于详情页展示“我已响应”）
    if (AuthContext.userId() != null) {
      List<HelpResponse> mine = responseMapper.selectList(new LambdaQueryWrapper<HelpResponse>()
        .eq(HelpResponse::getRequestId, id).eq(HelpResponse::getUserId, AuthContext.userId())
        .orderByDesc(HelpResponse::getCreateTime).last("limit 1"));
      data.put("myResponse", mine.isEmpty() ? null : mine.get(0));
    }
    return Result.ok(data);
  }

  /** 发布需求：userId/status/时间由服务端定；联系电话必填11位 */
  @PostMapping("/requests")
  public Result<?> createRequest(@RequestBody HelpRequest r) {
    if (r.getTitle() == null || r.getTitle().isBlank()) return Result.fail("请填写需求标题");
    if (r.getRegionId() == null) return Result.fail("请选择所在地域");
    if (r.getHelpType() == null || r.getHelpType().isBlank()) return Result.fail("请选择服务类型");
    if (r.getContactPhone() == null || !r.getContactPhone().matches("^1\\d{10}$")) return Result.fail("联系电话须为11位数字");
    r.setId(null); r.setUserId(AuthContext.userId()); r.setStatus(0);
    r.setCreateTime(LocalDateTime.now()); r.setUpdateTime(LocalDateTime.now());
    requestMapper.insert(r);
    // 汇总表：发布计数+1（月份=创建时间YYYYMM，地域=省-市，类型原样）
    bumpPublish(r.getCreateTime(), r.getRegionId(), r.getHelpType());
    return Result.ok("发布成功");
  }

  /** 修改：归属校验 + 白名单字段 + 有响应禁改 */
  @PutMapping("/requests/{id}")
  public Result<?> updateRequest(@PathVariable Long id, @RequestBody HelpRequest r) {
    HelpRequest db = requestMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId()) && !AuthContext.isAdmin()) return Result.fail("无权限");
    if (db.getStatus() == null || db.getStatus() != 0) return Result.fail("仅已发布的需求可修改");
    if (responseMapper.selectCount(new LambdaQueryWrapper<HelpResponse>().eq(HelpResponse::getRequestId, id)) > 0)
      return Result.fail("已有响应，不能修改");
    // 白名单：禁止客户端改userId/status/createTime
    db.setTitle(r.getTitle()); db.setDescription(r.getDescription());
    db.setHelpType(r.getHelpType()); db.setRegionId(r.getRegionId());
    db.setImages(r.getImages()); db.setVideo(r.getVideo());
    db.setExpectedTime(r.getExpectedTime()); db.setBudget(r.getBudget());
    db.setContactPhone(r.getContactPhone()); db.setAttachments(r.getAttachments());
    db.setUpdateTime(LocalDateTime.now());
    requestMapper.updateById(db);
    return Result.ok("修改成功");
  }

  /** 删除：归属校验 + 有响应禁删 */
  @DeleteMapping("/requests/{id}")
  public Result<?> deleteRequest(@PathVariable Long id) {
    HelpRequest db = requestMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId()) && !AuthContext.isAdmin()) return Result.fail("无权限");
    if (db.getStatus() == null || (db.getStatus() != 0 && db.getStatus() != -1)) return Result.fail("已成功或进行中的需求不可删除");
    if (responseMapper.selectCount(new LambdaQueryWrapper<HelpResponse>().eq(HelpResponse::getRequestId, id)) > 0)
      return Result.fail("已有响应，不能删除");
    requestMapper.deleteById(id);
    return Result.ok("删除成功");
  }

  /** 取消需求（软删除）：归属人 + 仅已发布(0) 可取消，置 -1，记录保留可追溯 */
  @PostMapping("/requests/{id}/cancel")
  public Result<?> cancelRequest(@PathVariable Long id) {
    HelpRequest db = requestMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId()) && !AuthContext.isAdmin()) return Result.fail("无权限");
    if (db.getStatus() == null || db.getStatus() != 0) return Result.fail("仅已发布的需求可取消");
    db.setStatus(-1); db.setUpdateTime(LocalDateTime.now());
    requestMapper.updateById(db);
    return Result.ok("已取消");
  }

  /** 续期：只改期望时间。过期需求即使已有响应也可续期（绕过“有响应禁改”，其余字段不动） */
  @PostMapping("/requests/{id}/renew")
  public Result<?> renewRequest(@PathVariable Long id, @RequestBody Map<String, String> body) {
    HelpRequest db = requestMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId()) && !AuthContext.isAdmin()) return Result.fail("无权限");
    if (db.getStatus() == null || db.getStatus() != 0) return Result.fail("仅已发布的需求可续期");
    String s = body == null ? null : body.get("expectedTime");
    if (s == null || s.isBlank()) return Result.fail("请选择新的期望时间");
    LocalDateTime t;
    try { t = LocalDateTime.parse(s.length() > 19 ? s.substring(0, 19) : s); }
    catch (Exception e) { return Result.fail("时间格式错误"); }
    if (!t.isAfter(LocalDateTime.now())) return Result.fail("新的期望时间须晚于当前时间");
    db.setExpectedTime(t); db.setUpdateTime(LocalDateTime.now());
    requestMapper.updateById(db);
    return Result.ok("已续期，需求重新进入大厅");
  }

  /** 提交我来也响应：同一需求同一用户防重复（未取消前） */
  @PostMapping("/responses")
  public Result<?> createResponse(@RequestBody HelpResponse r) {
    if (r.getRequestId() == null) return Result.fail("缺少需求标识");
    HelpRequest req = requestMapper.selectById(r.getRequestId());
    if (req == null || req.getStatus() != 0) return Result.fail("需求不存在或已结束");
    // 过期拦截：期望时间已过的需求不再接受新响应
    if (req.getExpectedTime() != null && req.getExpectedTime().isBefore(LocalDateTime.now()))
      return Result.fail("该需求已过期望时间，暂不可响应");
    if (req.getUserId().equals(AuthContext.userId())) return Result.fail("不能响应自己发布的需求");
    long dup = responseMapper.selectCount(new LambdaQueryWrapper<HelpResponse>()
      .eq(HelpResponse::getRequestId, r.getRequestId()).eq(HelpResponse::getUserId, AuthContext.userId())
      .ne(HelpResponse::getStatus, 3));
    if (dup > 0) return Result.fail("你已响应过该需求");
    r.setId(null); r.setUserId(AuthContext.userId()); r.setStatus(0);
    r.setCreateTime(LocalDateTime.now()); r.setUpdateTime(LocalDateTime.now());
    responseMapper.insert(r);
    return Result.ok("响应提交成功");
  }

  /** 我的响应列表：可按状态筛选，附带需求标题便于展示 */
  @GetMapping("/responses")
  public Result<?> myResponses(Integer status, @RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "10") long size) {
    LambdaQueryWrapper<HelpResponse> w = new LambdaQueryWrapper<HelpResponse>()
      .eq(HelpResponse::getUserId, AuthContext.userId()).orderByDesc(HelpResponse::getCreateTime);
    if (status != null) w.eq(HelpResponse::getStatus, status);
    Page<HelpResponse> p = responseMapper.selectPage(new Page<>(page, size), w);
    List<Map<String, Object>> list = new ArrayList<>();
    for (HelpResponse r : p.getRecords()) {
      Map<String, Object> m = new HashMap<>();
      m.put("id", r.getId()); m.put("requestId", r.getRequestId()); m.put("description", r.getDescription());
      m.put("images", r.getImages()); m.put("video", r.getVideo()); m.put("status", r.getStatus());
      m.put("price", r.getPrice()); m.put("eta", r.getEta());
      m.put("pubConfirm", r.getPubConfirm()); m.put("respConfirm", r.getRespConfirm());
      m.put("createTime", r.getCreateTime()); m.put("updateTime", r.getUpdateTime());
      HelpRequest hq = requestMapper.selectById(r.getRequestId());
      m.put("requestTitle", hq == null ? "需求已删除" : hq.getTitle());
      m.put("requestType", hq == null ? null : hq.getHelpType());
      // 关联需求的期望时间 + 过期标记（超时响应提醒用）
      m.put("requestExpectedTime", hq == null ? null : hq.getExpectedTime());
      m.put("requestExpired", hq != null && hq.getStatus() != null && hq.getStatus() == 0
        && hq.getExpectedTime() != null && hq.getExpectedTime().isBefore(LocalDateTime.now()));
      // 响应超时：待接受(0)/服务中(1) 且需求已过期 → 催办提醒
      // 0=待接受：需求过期后不再被接受，提示联系发布者或等待处理
      // 1=服务中：已超期未完成/未确认，提示尽快确认完成
      m.put("overdue", (r.getStatus() != null && (r.getStatus() == 0 || r.getStatus() == 1))
        && Boolean.TRUE.equals(m.get("requestExpired")));
      list.add(m);
    }
    return Result.ok(list, p.getTotal());
  }

  /** 改/删响应：仅status==0且本人 */
  @PutMapping("/responses/{id}")
  public Result<?> updateResponse(@PathVariable Long id, @RequestBody HelpResponse r) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId())) return Result.fail("无权限");
    if (db.getStatus() != 0) return Result.fail("已处理，不可修改");
    db.setDescription(r.getDescription()); db.setImages(r.getImages()); db.setVideo(r.getVideo());
    db.setPrice(r.getPrice()); db.setEta(r.getEta());
    db.setUpdateTime(LocalDateTime.now());
    responseMapper.updateById(db);
    return Result.ok("修改成功");
  }

  @DeleteMapping("/responses/{id}")
  public Result<?> deleteResponse(@PathVariable Long id) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId())) return Result.fail("无权限");
    if (db.getStatus() != 0) return Result.fail("已处理，不可删除");
    responseMapper.deleteById(id);
    return Result.ok("删除成功");
  }

  /** 某需求的响应列表：附带响应者账号名与信誉分（发布者对比选择用） */
  @GetMapping("/requests/{id}/responses")
  public Result<?> responsesOf(@PathVariable Long id) {
    List<Map<String, Object>> list = new ArrayList<>();
    for (HelpResponse r : responseMapper.selectList(
        new LambdaQueryWrapper<HelpResponse>().eq(HelpResponse::getRequestId, id).orderByDesc(HelpResponse::getCreateTime))) {
      Map<String, Object> m = new HashMap<>();
      m.put("id", r.getId()); m.put("requestId", r.getRequestId()); m.put("userId", r.getUserId());
      m.put("description", r.getDescription()); m.put("images", r.getImages()); m.put("video", r.getVideo());
      m.put("price", r.getPrice()); m.put("eta", r.getEta()); m.put("status", r.getStatus());
      m.put("pubConfirm", r.getPubConfirm()); m.put("respConfirm", r.getRespConfirm());
      m.put("createTime", r.getCreateTime());
      SysUser u = userMapper.selectById(r.getUserId());
      m.put("username", u == null ? "已注销" : u.getUsername());
      m.put("score", avgScore(u == null ? -1L : u.getId()));
      // 关联需求的期望时间 + 过期标记（超时响应提醒用）
      HelpRequest hq = requestMapper.selectById(r.getRequestId());
      m.put("requestExpectedTime", hq == null ? null : hq.getExpectedTime());
      m.put("requestExpired", hq != null && hq.getStatus() != null && hq.getStatus() == 0
        && hq.getExpectedTime() != null && hq.getExpectedTime().isBefore(LocalDateTime.now()));
      // 响应超时：待接受(0)/服务中(1) 且需求已过期 → 发布者侧催办（续期/取消/尽快确认完成）
      m.put("overdue", (r.getStatus() != null && (r.getStatus() == 0 || r.getStatus() == 1))
        && Boolean.TRUE.equals(m.get("requestExpired")));
      list.add(m);
    }
    return Result.ok(list, (long) list.size());
  }

  /** 响应者主动取消：仅status==0且本人，取消后可重新响应 */
  @PostMapping("/responses/{id}/cancel")
  public Result<?> cancelResponse(@PathVariable Long id) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    if (!db.getUserId().equals(AuthContext.userId())) return Result.fail("无权限");
    if (db.getStatus() != 0) return Result.fail("已处理，不可取消");
    db.setStatus(3); db.setUpdateTime(LocalDateTime.now());
    responseMapper.updateById(db);
    return Result.ok("已取消");
  }

  /** 确认完成：服务中(status==1)的双方任一方确认；双方都确认后响应置4已完成 */
  @PostMapping("/responses/{id}/complete")
  public Result<?> completeResponse(@PathVariable Long id) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    HelpRequest req = requestMapper.selectById(db.getRequestId());
    if (req == null) return Result.fail("需求不存在");
    Long me = AuthContext.userId();
    boolean isPub = req.getUserId().equals(me);
    boolean isResp = db.getUserId().equals(me);
    if (!isPub && !isResp) return Result.fail("无权限");
    if (db.getStatus() != 1) return Result.fail("仅服务中的响应可确认完成");
    if (isPub) db.setPubConfirm(1);
    if (isResp) db.setRespConfirm(1);
    if (db.getPubConfirm() == 1 && db.getRespConfirm() == 1) db.setStatus(4);
    db.setUpdateTime(LocalDateTime.now());
    responseMapper.updateById(db);
    return Result.ok(db.getStatus() == 4 ? "双方已确认，服务完成" : "已确认，等待对方确认");
  }

  /** 留言：发布者与响应者就该响应沟通；仅双方可见可写 */
  @PostMapping("/responses/{id}/messages")
  public Result<?> addMessage(@PathVariable Long id, @RequestBody Map<String, String> body) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    HelpRequest req = requestMapper.selectById(db.getRequestId());
    Long me = AuthContext.userId();
    if (req == null || (!req.getUserId().equals(me) && !db.getUserId().equals(me))) return Result.fail("无权限");
    String c = body.get("content");
    if (c == null || c.isBlank() || c.length() > 500) return Result.fail("内容须1-500字");
    ResponseMessage msg = new ResponseMessage();
    msg.setResponseId(id); msg.setUserId(me); msg.setContent(c.trim());
    msg.setCreateTime(LocalDateTime.now());
    messageMapper.insert(msg);
    return Result.ok("已发送");
  }

  @GetMapping("/responses/{id}/messages")
  public Result<?> listMessages(@PathVariable Long id) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    HelpRequest req = requestMapper.selectById(db.getRequestId());
    Long me = AuthContext.userId();
    if (req == null || (!req.getUserId().equals(me) && !db.getUserId().equals(me))) return Result.fail("无权限");
    List<Map<String, Object>> list = new ArrayList<>();
    for (ResponseMessage msg : messageMapper.selectList(new LambdaQueryWrapper<ResponseMessage>()
        .eq(ResponseMessage::getResponseId, id).orderByAsc(ResponseMessage::getCreateTime))) {
      SysUser u = userMapper.selectById(msg.getUserId());
      Map<String, Object> m = new HashMap<>();
      m.put("id", msg.getId()); m.put("content", msg.getContent()); m.put("createTime", msg.getCreateTime());
      m.put("mine", msg.getUserId().equals(me));
      m.put("username", u == null ? "已注销" : u.getUsername());
      list.add(m);
    }
    return Result.ok(list, (long) list.size());
  }

  /** 评价：完成后双方互评，每人每响应限一次，1-5分 */
  @PostMapping("/responses/{id}/ratings")
  public Result<?> addRating(@PathVariable Long id, @RequestBody Map<String, Object> body) {
    HelpResponse db = responseMapper.selectById(id);
    if (db == null) return Result.fail("不存在");
    HelpRequest req = requestMapper.selectById(db.getRequestId());
    if (req == null) return Result.fail("需求不存在");
    if (db.getStatus() != 4 && db.getStatus() != 1) return Result.fail("仅服务中/已完成的响应可评价");
    Long me = AuthContext.userId();
    boolean isPub = req.getUserId().equals(me);
    boolean isResp = db.getUserId().equals(me);
    if (!isPub && !isResp) return Result.fail("无权限");
    if (ratingMapper.selectCount(new LambdaQueryWrapper<ResponseRating>()
        .eq(ResponseRating::getResponseId, id).eq(ResponseRating::getRaterId, me)) > 0) return Result.fail("你已评价过");
    Integer score = body.get("score") == null ? null : Integer.valueOf(String.valueOf(body.get("score")));
    if (score == null || score < 1 || score > 5) return Result.fail("评分须1-5分");
    String comment = body.get("comment") == null ? null : String.valueOf(body.get("comment"));
    ResponseRating rt = new ResponseRating();
    rt.setResponseId(id); rt.setRequestId(db.getRequestId()); rt.setRaterId(me);
    rt.setRateeId(isPub ? db.getUserId() : req.getUserId());
    rt.setDirection(isPub ? 0 : 1); rt.setScore(score); rt.setComment(comment);
    rt.setCreateTime(LocalDateTime.now());
    ratingMapper.insert(rt);
    return Result.ok("评价成功");
  }

  @GetMapping("/responses/{id}/ratings")
  public Result<?> listRatings(@PathVariable Long id) {
    List<Map<String, Object>> list = new ArrayList<>();
    for (ResponseRating rt : ratingMapper.selectList(new LambdaQueryWrapper<ResponseRating>()
        .eq(ResponseRating::getResponseId, id).orderByAsc(ResponseRating::getCreateTime))) {
      SysUser u = userMapper.selectById(rt.getRaterId());
      Map<String, Object> m = new HashMap<>();
      m.put("score", rt.getScore()); m.put("comment", rt.getComment()); m.put("direction", rt.getDirection());
      m.put("rater", u == null ? "已注销" : u.getUsername());
      list.add(m);
    }
    return Result.ok(list, (long) list.size());
  }

  /** 信誉分：某用户作为响应者收到的平均分（publish时展示） */
  private Double avgScore(Long userId) {
    List<ResponseRating> all = ratingMapper.selectList(new LambdaQueryWrapper<ResponseRating>()
      .eq(ResponseRating::getRateeId, userId).eq(ResponseRating::getDirection, 0));
    if (all.isEmpty()) return null;
    return Math.round(all.stream().mapToInt(ResponseRating::getScore).average().orElse(0) * 10) / 10.0;
  }

  /**
   * 接受响应（P0-1）：同一事务三件事
   * 1.胜出者0->1，其余同需求0->2；2.插success_detail；3.需求status->1(已成功)
   */
  @PostMapping("/requests/{id}/accept")
  @Transactional
  public Result<?> accept(@PathVariable Long id, @RequestParam Long responseId) {
    HelpRequest req = requestMapper.selectById(id);
    if (req == null) return Result.fail("需求不存在");
    if (!req.getUserId().equals(AuthContext.userId())) return Result.fail("无权限");
    if (req.getStatus() == null || req.getStatus() != 0) return Result.fail("需求已结束，不可接受");
    // 过期拦截：期望时间已过则拒绝接受，提示先续期或取消
    if (req.getExpectedTime() != null && req.getExpectedTime().isBefore(LocalDateTime.now()))
      return Result.fail("需求已过期望时间，请先修改期望时间或重新发布");
    HelpResponse win = responseMapper.selectById(responseId);
    if (win == null || !win.getRequestId().equals(id) || win.getStatus() != 0) return Result.fail("响应状态不可接受");
    win.setStatus(1); win.setUpdateTime(LocalDateTime.now()); responseMapper.updateById(win);
    for (HelpResponse o : responseMapper.selectList(new LambdaQueryWrapper<HelpResponse>()
        .eq(HelpResponse::getRequestId, id).eq(HelpResponse::getStatus, 0))) {
      if (!o.getId().equals(responseId)) { o.setStatus(2); responseMapper.updateById(o); }
    }
    SuccessDetail sd = new SuccessDetail();
    sd.setRequestId(id); sd.setPublisherId(req.getUserId());
    sd.setResponseId(responseId); sd.setResponderId(win.getUserId());
    sd.setAcceptDate(LocalDate.now()); // 统计口径
    successDetailMapper.insert(sd);
    // 汇总表：成功计数+1（月份=接受日期YYYYMM）
    monthlyStatMapper.bumpSuccess(sd.getAcceptDate().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM")),
      statRegion(req.getRegionId()), statType(req.getHelpType()));
    req.setStatus(1); req.setUpdateTime(LocalDateTime.now());
    requestMapper.updateById(req);
    return Result.ok("已接受");
  }

  /** 拒绝响应：0->2（P1-4） */
  @PostMapping("/requests/{id}/reject")
  public Result<?> reject(@PathVariable Long id, @RequestParam Long responseId) {
    HelpRequest req = requestMapper.selectById(id);
    if (req == null) return Result.fail("需求不存在");
    if (!req.getUserId().equals(AuthContext.userId())) return Result.fail("无权限");
    HelpResponse r = responseMapper.selectById(responseId);
    if (r == null || r.getStatus() != 0) return Result.fail("状态不可拒绝");
    r.setStatus(2); responseMapper.updateById(r);
    return Result.ok("已拒绝");
  }

  /** 管理员用户列表：isAdmin校验，支持用户名/电话条件（P0-3） */
  @GetMapping("/admin/users")
  public Result<?> adminUsers(String keyword, @RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "10") long size) {
    if (!AuthContext.isAdmin()) return Result.forbidden();
    LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
    if (keyword != null && !keyword.isBlank())
      w.and(x -> x.like(SysUser::getUsername, keyword).or().like(SysUser::getRealName, keyword).or().like(SysUser::getPhone, keyword));
    w.orderByDesc(SysUser::getRegisterTime);
    Page<SysUser> p = userMapper.selectPage(new Page<>(page, size), w);
    p.getRecords().forEach(u -> u.setPassword(null)); // 脱敏
    return Result.ok(p.getRecords(), p.getTotal());
  }

  /** 管理员：请帮忙需求条件列表（状态/类型/标题），点标识可看发布者 */
  @GetMapping("/admin/requests")
  public Result<?> adminRequests(Integer status, String helpType, String keyword,
      @RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "10") long size) {
    if (!AuthContext.isAdmin()) return Result.forbidden();
    LambdaQueryWrapper<HelpRequest> w = new LambdaQueryWrapper<>();
    if (status != null) w.eq(HelpRequest::getStatus, status);
    if (helpType != null && !helpType.isBlank()) w.like(HelpRequest::getHelpType, helpType);
    if (keyword != null && !keyword.isBlank()) w.like(HelpRequest::getTitle, keyword);
    w.orderByDesc(HelpRequest::getCreateTime);
    Page<HelpRequest> p = requestMapper.selectPage(new Page<>(page, size), w);
    List<Map<String, Object>> rows = new ArrayList<>();
    for (HelpRequest r : p.getRecords()) {
      SysUser pub = userMapper.selectById(r.getUserId());
      if (pub != null) pub.setPassword(null);
      Map<String, Object> m = new HashMap<>();
      m.put("id", r.getId()); m.put("title", r.getTitle()); m.put("helpType", r.getHelpType());
      m.put("status", r.getStatus()); m.put("createTime", r.getCreateTime());
      m.put("publisherId", r.getUserId()); m.put("publisher", pub);
      rows.add(m);
    }
    return Result.ok(rows, p.getTotal());
  }

  /** 管理员：我来也响应条件列表（状态/描述），点标识可看响应者 */
  @GetMapping("/admin/responses")
  public Result<?> adminResponses(Integer status, String keyword,
      @RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "10") long size) {
    if (!AuthContext.isAdmin()) return Result.forbidden();
    LambdaQueryWrapper<HelpResponse> w = new LambdaQueryWrapper<>();
    if (status != null) w.eq(HelpResponse::getStatus, status);
    if (keyword != null && !keyword.isBlank()) w.like(HelpResponse::getDescription, keyword);
    w.orderByDesc(HelpResponse::getCreateTime);
    Page<HelpResponse> p = responseMapper.selectPage(new Page<>(page, size), w);
    List<Map<String, Object>> rows = new ArrayList<>();
    for (HelpResponse r : p.getRecords()) {
      SysUser resp = userMapper.selectById(r.getUserId());
      if (resp != null) resp.setPassword(null);
      HelpRequest hq = requestMapper.selectById(r.getRequestId());
      Map<String, Object> m = new HashMap<>();
      m.put("id", r.getId()); m.put("requestId", r.getRequestId());
      m.put("requestTitle", hq == null ? "（需求已删除）" : hq.getTitle());
      m.put("description", r.getDescription()); m.put("status", r.getStatus());
      m.put("createTime", r.getCreateTime());
      m.put("responderId", r.getUserId()); m.put("responder", resp);
      rows.add(m);
    }
    return Result.ok(rows, p.getTotal());
  }
}
