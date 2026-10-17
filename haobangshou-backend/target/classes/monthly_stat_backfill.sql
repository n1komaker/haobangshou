-- ============================================================
-- monthly_stat 历史回填（一次性）：按现有 help_request / success_detail 生成
-- 口径与代码一致：月份=YYYYMM / 地域=省-市（直辖市只写一次）/ 类型空=其他
-- 发布数按 create_time；成功数按 success_detail.accept_date
-- 可重复执行（INSERT ... ON DUPLICATE KEY UPDATE 累加会有重复！跑过一次就别再跑）
-- 建议执行前：SELECT COUNT(*) FROM monthly_stat; 应为 0 再跑
-- ============================================================
USE haobangshou;

-- 1) 回填发布数
INSERT INTO monthly_stat(month, region, help_type, month_publish_count, month_success_count)
SELECT DATE_FORMAT(q.create_time, '%Y%m') AS month,
  CASE WHEN g.id IS NULL THEN '未分区'
       WHEN g.province = g.city THEN g.province
       ELSE CONCAT(g.province, '-', g.city) END AS region,
  IFNULL(NULLIF(q.help_type, ''), '其他') AS help_type,
  COUNT(*) AS c, 0
FROM help_request q LEFT JOIN region g ON g.id = q.region_id
GROUP BY month, region, help_type
ON DUPLICATE KEY UPDATE month_publish_count = VALUES(month_publish_count);

-- 2) 回填成功数
INSERT INTO monthly_stat(month, region, help_type, month_publish_count, month_success_count)
SELECT DATE_FORMAT(sd.accept_date, '%Y%m') AS month,
  CASE WHEN g.id IS NULL THEN '未分区'
       WHEN g.province = g.city THEN g.province
       ELSE CONCAT(g.province, '-', g.city) END AS region,
  IFNULL(NULLIF(q.help_type, ''), '其他') AS help_type,
  0, COUNT(*) AS c
FROM success_detail sd JOIN help_request q ON q.id = sd.request_id
  LEFT JOIN region g ON g.id = q.region_id
GROUP BY month, region, help_type
ON DUPLICATE KEY UPDATE month_success_count = VALUES(month_success_count);

-- 3) 自检：汇总发布总数应 = help_request 总数；汇总成功总数应 = success_detail 总数
SELECT (SELECT SUM(month_publish_count) FROM monthly_stat) AS sum_pub,
  (SELECT COUNT(*) FROM help_request) AS req_cnt,
  (SELECT SUM(month_success_count) FROM monthly_stat) AS sum_suc,
  (SELECT COUNT(*) FROM success_detail) AS sd_cnt;
