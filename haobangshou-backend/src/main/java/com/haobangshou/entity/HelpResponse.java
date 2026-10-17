package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 我来也响应表：0待接受 1同意 2拒绝 3取消 */
@Data
@TableName("help_response")
public class HelpResponse {
  @TableId(type = IdType.AUTO)
  private Long id;
  /** 需求标识 */
  private Long requestId;
  /** 响应用户标识 */
  private Long userId;
  /** 响应描述 */
  private String description;
  /** 介绍图片 */
  private String images;
  /** 介绍视频 */
  private String video;
  /** 报价（如 200元 / 面议） */
  private String price;
  /** 可服务时间说明 */
  private String eta;
  /** 发布者确认完成 */
  private Integer pubConfirm;
  /** 响应者确认完成 */
  private Integer respConfirm;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;
  /** 状态 */
  private Integer status;
}
