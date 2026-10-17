package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 地域信息表：前端只展示中文名 */
@Data
@TableName("region")
public class Region {
  /** 地域标识 */
  @TableId(type = IdType.AUTO)
  private Long id;
  /** 地域名 */
  private String name;
  /** 所属市 */
  private String city;
  /** 所属省 */
  private String province;
}
