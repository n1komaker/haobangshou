package com.haobangshou;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@SpringBootApplication
@MapperScan("com.haobangshou.mapper")
public class HaoBangShouApplication {
  public static void main(String[] args) { SpringApplication.run(HaoBangShouApplication.class, args); }
}
