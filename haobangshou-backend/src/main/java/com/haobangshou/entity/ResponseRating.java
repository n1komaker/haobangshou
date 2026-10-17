package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 双向评价：完成后互评；direction 0=发布者评响应者，1=响应者评发布者 */
@Data
@TableName("response_rating")
public class ResponseRating {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long responseId;
  private Long requestId;
  private Long raterId;
  private Long rateeId;
  private Integer direction;
  private Integer score;
  private String comment;
  private LocalDateTime createTime;
}
