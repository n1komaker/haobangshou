package com.haobangshou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.haobangshou.entity.MonthlyStat;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MonthlyStatMapper extends BaseMapper<MonthlyStat> {

  /** 发布计数+1（原子 upsert：无则插入，有则累加） */
  @Insert("INSERT INTO monthly_stat(month, region, help_type, month_publish_count, month_success_count) " +
    "VALUES(#{month}, #{region}, #{helpType}, 1, 0) " +
    "ON DUPLICATE KEY UPDATE month_publish_count = month_publish_count + 1")
  void bumpPublish(@Param("month") String month, @Param("region") String region, @Param("helpType") String helpType);

  /** 成功计数+1（原子 upsert） */
  @Insert("INSERT INTO monthly_stat(month, region, help_type, month_publish_count, month_success_count) " +
    "VALUES(#{month}, #{region}, #{helpType}, 0, 1) " +
    "ON DUPLICATE KEY UPDATE month_success_count = month_success_count + 1")
  void bumpSuccess(@Param("month") String month, @Param("region") String region, @Param("helpType") String helpType);
}
