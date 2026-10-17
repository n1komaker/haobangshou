package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDate;

/** 响应成功明细：接受时事务生成 */
@Data
@TableName("success_detail")
public class SuccessDetail {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long requestId;
  private Long publisherId;
  private Long responseId;
  private Long responderId;
  /** 接受日期（统计口径） */
  private LocalDate acceptDate;
}
