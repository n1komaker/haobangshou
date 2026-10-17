package com.haobangshou.common;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
@Data @NoArgsConstructor @AllArgsConstructor
public class Result<T> {
  private int code; private String msg; private T data; private Long total;
  public static <T> Result<T> ok(T data){ return new Result<>(200,"ok",data,null); }
  public static <T> Result<T> ok(T data, Long total){ return new Result<>(200,"ok",data,total); }
  public static <T> Result<T> fail(String msg){ return new Result<>(500,msg,null,null); }
  public static <T> Result<T> forbidden(){ return new Result<>(403,"无权限",null,null); }
}
