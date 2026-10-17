package com.haobangshou.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.haobangshou.common.AuthContext;
import com.haobangshou.common.Result;
import com.haobangshou.entity.*;
import com.haobangshou.mapper.*;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 统计分析（升级后）：批量聚合 + 按类型/地域分组 + 成功率 + 合计
 * 口径：发布数按 help_request.create_time；成功数按 success_detail.accept_date
 * 优先读 monthly_stat 汇总表（accept/发布时写入），表空则现算现卖回退
 */
@RestController
@RequestMapping("/api/stats")
public class StatController {
  private final HelpRequestMapper requestMapper;
  private final SuccessDetailMapper successDetailMapper;
  private final RegionMapper regionMapper;
  private final MonthlyStatMapper monthlyStatMapper;
  public StatController(HelpRequestMapper r, SuccessDetailMapper s, RegionMapper g, MonthlyStatMapper m) {
    this.requestMapper = r; this.successDetailMapper = s; this.regionMapper = g; this.monthlyStatMapper = m;
  }

  private YearMonth parseYM(String v, String name) {
    try { return YearMonth.parse(v.trim(), DateTimeFormatter.ofPattern("yyyyMM")); }
    catch (Exception e) { throw new IllegalArgumentException(name + "格式应为YYYYMM，如202601"); }
  }

  @GetMapping("/monthly")
  public Result<?> monthly(String startMonth, String endMonth, Long regionId, String helpType,
      @RequestParam(defaultValue = "type") String groupBy, String sort) {
    // 该统计页归属管理员能力，仅管理员可查
    if (!AuthContext.isAdmin()) return Result.forbidden();
    YearMonth end;
    YearMonth start;
    try {
      end = (endMonth == null || endMonth.isBlank()) ? YearMonth.now() : parseYM(endMonth, "终止年月");
      start = (startMonth == null || startMonth.isBlank()) ? end.minusMonths(5) : parseYM(startMonth, "起始年月");
    } catch (IllegalArgumentException e) { return Result.fail(e.getMessage()); }
    if (start.isAfter(end)) return Result.fail("起始年月不能晚于终止年月");
    boolean byRegion = "region".equalsIgnoreCase(groupBy);

    // 月份轴
    List<String> months = new ArrayList<>();
    for (YearMonth m = start; !m.isAfter(end); m = m.plusMonths(1))
      months.add(m.format(DateTimeFormatter.ofPattern("yyyyMM")));

    // 优先读汇总表；表内无本窗数据则现算
    List<int[]> cells = readSummary(months, regionId, helpType, byRegion); // [monthIdx, group] -> {pub, suc}
    Map<String, Map<String, long[]>> grid;
    List<String> groups;
    if (cells != null) {
      var r = aggregateSummary(cells, months);
      grid = r.grid; groups = r.groups;
    } else {
      var r = aggregateLive(months, regionId, helpType, byRegion);
      grid = r.grid; groups = r.groups;
    }

    // 分组排序：按发布总数降序（图例稳定）
    groups.sort((a, b) -> Long.compare(totalPub(grid, b, months), totalPub(grid, a, months)));

    // 表格行：按月份分组罗列（月份时间序，组内按排序键降序）；合计行
    List<Map<String, Object>> rows = new ArrayList<>();
    long tPub = 0, tSuc = 0;
    for (String mo : months) {
      List<String> gs = new ArrayList<>(groups);
      if ("success".equals(sort)) gs.sort((a, b) -> Long.compare(
        grid.getOrDefault(mo, Map.of()).getOrDefault(b, new long[2])[1],
        grid.getOrDefault(mo, Map.of()).getOrDefault(a, new long[2])[1]));
      else gs.sort((a, b) -> Long.compare(
        grid.getOrDefault(mo, Map.of()).getOrDefault(b, new long[2])[0],
        grid.getOrDefault(mo, Map.of()).getOrDefault(a, new long[2])[0]));
      for (String g : gs) {
        long[] c = grid.getOrDefault(mo, Map.of()).getOrDefault(g, new long[2]);
        tPub += c[0]; tSuc += c[1];
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("month", mo); row.put("group", g);
        row.put("publishCount", c[0]); row.put("successCount", c[1]);
        row.put("rate", c[0] == 0 ? null : Math.round(c[1] * 1000.0 / c[0]) / 10.0);
        rows.add(row);
      }
    }
    Map<String, Object> total = new LinkedHashMap<>();
    total.put("publishCount", tPub); total.put("successCount", tSuc);
    total.put("rate", tPub == 0 ? null : Math.round(tSuc * 1000.0 / tPub) / 10.0);

    // 图表序列：时间序（不随表格排序）
    List<Map<String, Object>> series = new ArrayList<>();
    List<Long> mPub = new ArrayList<>(), mSuc = new ArrayList<>();
    for (String mo : months) {
      long p = 0, s = 0;
      for (String g : groups) {
        long[] c = grid.getOrDefault(mo, Map.of()).getOrDefault(g, new long[2]);
        p += c[0]; s += c[1];
      }
      mPub.add(p); mSuc.add(s);
    }
    for (String g : groups) {
      Map<String, Object> se = new LinkedHashMap<>();
      se.put("name", g);
      se.put("publish", months.stream().map(mo -> grid.getOrDefault(mo, Map.of()).getOrDefault(g, new long[2])[0]).toList());
      se.put("success", months.stream().map(mo -> grid.getOrDefault(mo, Map.of()).getOrDefault(g, new long[2])[1]).toList());
      series.add(se);
    }

    Map<String, Object> data = new LinkedHashMap<>();
    data.put("rows", rows); data.put("list", rows); // list 兼容旧前端
    data.put("total", total); data.put("months", months);
    data.put("groups", groups); data.put("series", series);
    data.put("publish", mPub); data.put("success", mSuc); // 兼容旧前端
    return Result.ok(data);
  }

  // ---------- 汇总表路径 ----------

  private static class Agg { Map<String, Map<String, long[]>> grid = new HashMap<>(); List<String> groups = new ArrayList<>(); }

  /** 读 monthly_stat：返回 null 表示表内无本窗数据（回退现算） */
  private List<int[]> readSummary(List<String> months, Long regionId, String helpType, boolean byRegion) {
    List<MonthlyStat> all = monthlyStatMapper.selectList(new LambdaQueryWrapper<MonthlyStat>()
      .ge(MonthlyStat::getMonth, months.get(0)).le(MonthlyStat::getMonth, months.get(months.size() - 1)));
    if (all.isEmpty()) return null;
    String regionLabel = regionId == null ? null : regionStatLabel(regionId);
    List<int[]> out = new ArrayList<>(); // 复用 int[] 传下标：[monthIdx, pub, suc] + group 字符串表另附
    // 用并行列表承载 group
    summaryGroups.clear();
    for (MonthlyStat ms : all) {
      if (regionLabel != null && !regionLabel.equals(ms.getRegion())) continue;
      if (helpType != null && !helpType.isBlank() && !helpType.equals(ms.getHelpType())) continue;
      int mi = months.indexOf(ms.getMonth());
      if (mi < 0) continue;
      String g = byRegion ? ms.getRegion() : ms.getHelpType();
      if (g == null) g = byRegion ? "未分区" : "其他";
      summaryGroups.add(g);
      out.add(new int[]{ mi, ms.getMonthPublishCount() == null ? 0 : ms.getMonthPublishCount(),
        ms.getMonthSuccessCount() == null ? 0 : ms.getMonthSuccessCount() });
    }
    if (out.isEmpty()) return null;
    return out;
  }

  private final List<String> summaryGroups = new ArrayList<>();

  private Agg aggregateSummary(List<int[]> cells, List<String> months) {
    Agg a = new Agg();
    Set<String> gs = new LinkedHashSet<>(summaryGroups);
    a.groups.addAll(gs);
    // cells 与 summaryGroups 一一对应
    for (int i = 0; i < cells.size(); i++) {
      int[] c = cells.get(i);
      String mo = months.get(c[0]);
      String g = summaryGroups.get(i);
      long[] slot = a.grid.computeIfAbsent(mo, k -> new HashMap<>()).computeIfAbsent(g, k -> new long[2]);
      slot[0] += c[1]; slot[1] += c[2];
    }
    return a;
  }

  // ---------- 现算现卖路径（两次批量，无 N+1） ----------

  private Agg aggregateLive(List<String> months, Long regionId, String helpType, boolean byRegion) {
    Agg a = new Agg();
    LocalDateTime s = YearMonth.parse(months.get(0), DateTimeFormatter.ofPattern("yyyyMM")).atDay(1).atStartOfDay();
    LocalDateTime e = YearMonth.parse(months.get(months.size() - 1), DateTimeFormatter.ofPattern("yyyyMM"))
      .plusMonths(1).atDay(1).atStartOfDay();
    // 发布：一次查窗内全部需求
    LambdaQueryWrapper<HelpRequest> w = new LambdaQueryWrapper<HelpRequest>()
      .ge(HelpRequest::getCreateTime, s).lt(HelpRequest::getCreateTime, e);
    if (regionId != null) w.eq(HelpRequest::getRegionId, regionId);
    if (helpType != null && !helpType.isBlank()) w.eq(HelpRequest::getHelpType, helpType);
    List<HelpRequest> reqs = requestMapper.selectList(w);
    Map<Long, HelpRequest> byId = reqs.stream().collect(Collectors.toMap(HelpRequest::getId, x -> x, (x, y) -> x));
    for (HelpRequest r : reqs) {
      String mo = r.getCreateTime().format(DateTimeFormatter.ofPattern("yyyyMM"));
      if (!a.grid.containsKey(mo) && !months.contains(mo)) continue;
      String g = groupKey(r, byRegion);
      bump(a, mo, g, 0);
    }
    // 成功：一次查窗内全部明细，request 一次批量 join
    List<SuccessDetail> sds = successDetailMapper.selectList(new LambdaQueryWrapper<SuccessDetail>()
      .ge(SuccessDetail::getAcceptDate, LocalDate.of(s.getYear(), s.getMonth(), 1))
      .lt(SuccessDetail::getAcceptDate, LocalDate.of(e.getYear(), e.getMonth(), 1)));
    Set<Long> need = sds.stream().map(SuccessDetail::getRequestId).collect(Collectors.toSet());
    need.removeAll(byId.keySet());
    if (!need.isEmpty()) {
      for (HelpRequest r : requestMapper.selectBatchIds(need)) byId.putIfAbsent(r.getId(), r);
    }
    for (SuccessDetail sd : sds) {
      HelpRequest r = byId.get(sd.getRequestId());
      if (r == null) continue;
      if (regionId != null && !regionId.equals(r.getRegionId())) continue;
      if (helpType != null && !helpType.isBlank() && !helpType.equals(r.getHelpType())) continue;
      String mo = sd.getAcceptDate().format(DateTimeFormatter.ofPattern("yyyyMM"));
      if (!months.contains(mo)) continue;
      bump(a, mo, groupKey(r, byRegion), 1);
    }
    // 分组集合：来自实际数据；若某过滤下无数据则 groups 为空（前端空态）
    Set<String> gs = new LinkedHashSet<>();
    for (Map<String, long[]> m : a.grid.values()) gs.addAll(m.keySet());
    a.groups.addAll(gs);
    return a;
  }

  private void bump(Agg a, String mo, String g, int idx) {
    a.grid.computeIfAbsent(mo, k -> new HashMap<>()).computeIfAbsent(g, k -> new long[2])[idx]++;
  }

  private String groupKey(HelpRequest r, boolean byRegion) {
    if (byRegion) return regionStatLabel(r.getRegionId());
    return (r.getHelpType() == null || r.getHelpType().isBlank()) ? "其他" : r.getHelpType();
  }

  private long totalPub(Map<String, Map<String, long[]>> grid, String g, List<String> months) {
    long t = 0;
    for (String mo : months) t += grid.getOrDefault(mo, Map.of()).getOrDefault(g, new long[2])[0];
    return t;
  }

  /** 统计用地域标签“省-市”（对应数据模型），无地域=未分区 */
  private String regionStatLabel(Long id) {
    if (id == null) return "未分区";
    Region g = regionMapper.selectById(id);
    if (g == null) return "未知";
    String prov = g.getProvince() == null ? "" : g.getProvince();
    String city = g.getCity() == null ? "" : g.getCity();
    if (prov.isEmpty() && city.isEmpty()) return "未分区";
    return prov.equals(city) ? prov : prov + "-" + city;
  }

  /** 地域中文名（展示用）：直辖市省市同名只显示一次；市级行name与city相同不重复后缀 */
  private String regionNameOf(Long id) {
    Region g = regionMapper.selectById(id);
    if (g == null) return "未知";
    String prov = g.getProvince() == null ? "" : g.getProvince();
    String city = g.getCity() == null ? "" : g.getCity();
    if (prov.equals(city)) return prov;
    String pre = prov + "-" + city;
    return (g.getName() == null || g.getName().equals(city)) ? pre : pre + " " + g.getName();
  }
}
