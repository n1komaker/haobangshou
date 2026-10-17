package com.haobangshou.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

/** Web配置：注册拦截器 + 本地上传目录映射 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
  private final JwtInterceptor jwtInterceptor;
  @org.springframework.beans.factory.annotation.Value("${app.upload-dir}")
  private String uploadDir;
  public WebConfig(JwtInterceptor jwtInterceptor) { this.jwtInterceptor = jwtInterceptor; }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(jwtInterceptor).addPathPatterns("/api/**"); // 拦截全部API
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    // 允许5173开发服跨域直连8080；生产走vite代理则不受影响
    registry.addMapping("/api/**")
      .allowedOriginPatterns("*")
      .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
      .allowedHeaders("*")
      .allowCredentials(false)
      .maxAge(3600);
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    // /uploads/** 映射到上传目录的绝对路径，避免相对路径解析歧义
    String abs = new java.io.File(uploadDir).getAbsoluteFile().toURI().toString();
    registry.addResourceHandler("/uploads/**").addResourceLocations(abs);
  }
}
