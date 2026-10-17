package com.haobangshou.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 请帮忙需求表：status 0=已发布 -1=已取消 */
@Data
@TableName("help_request")
public class HelpRequest {
  @TableId(type = IdType.AUTO)
  private Long id;
  /** 发布用户id */
  private Long userId;
  /** 地域标识 */
  private Long regionId;
  /** 需求类型：导游/代购/宠物代管/绿植代培/住院陪护等 */
  private String helpType;
  /** 需求主题 */
  private String title;
  /** 需求描述 */
  private String description;
  /** 图片路径（逗号分隔） */
  private String images;
  /** 视频路径 */
  private String video;
  /** 期望时间 */
  private LocalDateTime expectedTime;
  /** 预算范围（如 100-300元 / 面议） */
  private String budget;
  /** 联系电话 */
  private String contactPhone;
  /** 附件（文档等，逗号分隔） */
  private String attachments;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;
  /** 状态 */
  private Integer status;
  /** 乐观锁版本 */
  @Version
  private Integer version;
}
