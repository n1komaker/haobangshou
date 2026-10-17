package com.haobangshou.controller;

import com.haobangshou.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.util.*;

/** 文件上传：防穿越 + 白名单后缀 + 50MB上限 */
@RestController
@RequestMapping("/api/files")
public class FileController {
  /** 上传根目录 */
  @Value("${app.upload-dir}")
  private String uploadDir;
  /** 允许后缀白名单，拒绝jsp/exe等可执行 */
  private static final Set<String> ALLOW = Set.of("jpg", "jpeg", "png", "gif", "mp4", "mov",
    "pdf", "doc", "docx", "xls", "xlsx", "txt", "zip");

  @PostMapping("/upload")
  public Result<?> upload(@RequestParam("file") MultipartFile file) throws Exception {
    if (file.isEmpty()) return Result.fail("空文件");
    if (file.getSize() > 50 * 1024 * 1024) return Result.fail("文件超过50MB");
    String clean = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
    if (clean.contains("..")) return Result.fail("非法文件名"); // 防../穿越
    String ext = clean.contains(".") ? clean.substring(clean.lastIndexOf('.') + 1).toLowerCase() : "";
    if (!ALLOW.contains(ext)) return Result.fail("仅允许jpg/png/gif/mp4/mov");
    // 必须用绝对路径：相对路径会被MultipartFile解析到Tomcat临时work目录（FileNotFoundException）
    File dir = new File(uploadDir).getAbsoluteFile();
    if (!dir.exists()) dir.mkdirs();
    String name = UUID.randomUUID() + "." + ext;
    File dest = new File(dir, name);
    file.transferTo(dest.toPath());
    return Result.ok(Map.of("url", "/uploads/" + name));
  }
}
