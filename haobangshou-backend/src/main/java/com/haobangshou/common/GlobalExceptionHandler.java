package com.haobangshou.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

/** 全局异常：统一Result返回；仅业务可读信息外露，其余记日志并返回通用文案，避免SQL/堆栈泄露 */
@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(IllegalArgumentException.class)
  public Result<?> handleBadRequest(IllegalArgumentException e) { return Result.fail(e.getMessage()); }

  @ExceptionHandler(Exception.class)
  public Result<?> handle(Exception e) {
    log.error("服务器内部错误", e); // 详情只进日志，不返回前端
    return Result.fail("服务器繁忙，请稍后重试");
  }
}
