package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/** 月汇总：month=YYYYMM region=省-市 */
@Data
@TableName("monthly_stat")
public class MonthlyStat {
  private String month;
  private String region;
  private String helpType;
  /** 月累计发布数 */
  private Integer monthPublishCount;
  /** 月累计响应成功数 */
  private Integer monthSuccessCount;
}
