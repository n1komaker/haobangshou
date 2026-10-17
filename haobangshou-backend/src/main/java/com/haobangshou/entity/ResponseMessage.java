package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 响应留言：发布者与响应者就某条响应追问沟通 */
@Data
@TableName("response_message")
public class ResponseMessage {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long responseId;
  private Long userId;
  private String content;
  private LocalDateTime createTime;
}
