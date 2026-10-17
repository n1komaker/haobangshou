-- ============================================================
-- 好帮手 · 全场景测试数据（一键覆盖所有分支）
-- 用法（PowerShell）：
--   mysql -uroot -proot --default-character-set=utf8mb4 -e "USE haobangshou; SOURCE E:/Good Helper/haobangshou-backend/src/main/resources/test_full_seed.sql;"
-- 说明：
--   1. 密码口径：新增用户直接复用 admin 的 BCrypt 哈希，即密码都是 admin
--   2. 可重复执行：每次执行新增一批（标题带批次时间戳比较请勿重复跑）
--   3. 覆盖矩阵见文件末尾注释
-- ============================================================
USE haobangshou;

-- ---------- 0. 补充用户（复用admin密码哈希 => 密码均为 admin） ----------
INSERT INTO sys_user(username,password,user_type,real_name,phone,intro,register_time,update_time)
SELECT 'li_helper', password, 'normal', '帮手小李', '13800001111', '靠谱帮手，接单迅速，好评率高', NOW(), NOW() FROM sys_user WHERE id = 2
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'li_helper');
SET @li := (SELECT id FROM sys_user WHERE username = 'li_helper');

INSERT INTO sys_user(username,password,user_type,real_name,phone,intro,register_time,update_time)
SELECT 'wang_pub', password, 'normal', '需求王姐', '13800002222', '经常发布需求，回复及时', NOW(), NOW() FROM sys_user WHERE id = 2
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'wang_pub');
SET @wang := (SELECT id FROM sys_user WHERE username = 'wang_pub');

-- ---------- 1. 需求（11条：3态 × 多类型 × 多地域 × 多附件组合） ----------
-- 附件说明：用库中真实存在的文件，保证图片可显示；
-- R1多图(现有两张真实png) / R2文档(真实txt) / R4视频+单图(mp4无真实文件，覆盖“缺文件容错”分支)
-- R1：已发布·导游·杭州·多图·200-500·期望3天内（2条待接受响应）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(3,88,'导游','西湖断桥求摄影跟拍半天','带父母游西湖，需要熟悉机位的跟拍半天， raw+精修都要', '/uploads/304ad7af-dbd6-44c5-8043-4c393299f2d3.png,/uploads/30e3fcec-0920-4a84-aa11-20d29ee916a4.png', NULL, '2026-10-18 09:00:00','200-500元','13800000001', NULL,'2026-10-02 10:00:00','2026-10-02 10:00:00',0,0);
SET @r1 := LAST_INSERT_ID();

-- R2：已发布·代购·北京·文档附件·50-200·期望7天内（1条待接受响应）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(4,1,'代购','求代购北京稻香村点心礼盒','清单见附件，走顺丰到付', NULL, NULL, '2026-10-22 18:00:00','50-200元','13800000002','/uploads/seed_list.txt','2026-10-05 14:00:00','2026-10-05 14:00:00',0,0);
SET @r2 := LAST_INSERT_ID();

-- R3：已发布·宠物代管·成都·无图无预算无期望时间（1条待接受响应，报价/时间均NULL）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(@wang,235,'宠物代管','出差三天求上门喂猫','两只英短，胆小，只需喂食换水铲屎', NULL, NULL, NULL, NULL,'13800002222', NULL,'2026-09-10 09:00:00','2026-09-10 09:00:00',0,0);
SET @r3 := LAST_INSERT_ID();

-- R4：已发布·家电维修·深圳·视频(缺文件容错)+单图·500以上·期望30天外（0响应：空响应列表分支）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(@li,198,'家电维修','空调不制冷求上门检修','挂机，用了5年，视频文件暂未上传', '/uploads/30e3fcec-0920-4a84-aa11-20d29ee916a4.png', '/uploads/seed_missing_video.mp4', '2026-11-10 14:00:00','500元以上','13800001111', NULL,'2026-10-10 11:00:00','2026-10-10 11:00:00',0,0);
SET @r4 := LAST_INSERT_ID();

-- R5：已发布·住院陪护·上海·期望时间已过期·面议（0响应：过期需求分支）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(3,3,'住院陪护','九月初住院陪护（已过期示例）','用于验证过期期望时间的展示', NULL, NULL, '2026-09-01 20:00:00','面议','13800000001', NULL,'2026-08-20 08:00:00','2026-08-20 08:00:00',0,0);
SET @r5 := LAST_INSERT_ID();

-- R6：已成功·陪诊·广州（响应已完成 status=4，双方确认+双向评价）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(3,196,'陪诊','陪老人中山医院复诊半天','帮忙挂号排队、取报告，约2小时', NULL, NULL, '2026-09-12 08:30:00','200-500元','13800000001', NULL,'2026-09-08 10:00:00','2026-09-12 12:00:00',1,0);
SET @r6 := LAST_INSERT_ID();

-- R7：已发布·课业辅导·杭州·期望今天（1拒绝+1待接受：混合响应分支）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(@wang,88,'课业辅导','初二数学一对一今晚试讲','孩子初二，今晚先试讲一小时合适再定长期', NULL, NULL, '2026-10-16 19:00:00','200-500元','13800002222', NULL,'2026-10-12 15:00:00','2026-10-12 15:00:00',0,0);
SET @r7 := LAST_INSERT_ID();

-- R8：已发布·绿植代培·成都（1条已取消响应：可重新响应分支）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(@li,235,'绿植代培','出差两周求浇花','十几盆多肉，隔三天浇一次', NULL, NULL, '2026-10-20 08:00:00','50元以下','13800001111', NULL,'2026-10-06 09:00:00','2026-10-06 09:00:00',0,0);
SET @r8 := LAST_INSERT_ID();

-- R9：已取消·代驾·北京·50元以下（需求终态-1分支）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(3,1,'代驾','聚餐代驾回朝阳（已取消示例）','计划有变取消', NULL, NULL, '2026-10-17 22:00:00','50元以下','13800000001', NULL,'2026-08-05 12:00:00','2026-08-06 09:00:00',-1,0);
SET @r9 := LAST_INSERT_ID();

-- R10：已成功·接送机/站·深圳（响应服务中 status=1，响应者已确认/发布者未确认：半确认分支）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(@wang,198,'接送机/站','凌晨送站去宝安机场','凌晨4点出发，需要轿车', NULL, NULL, '2026-10-23 03:30:00','50-200元','13800002222', NULL,'2026-10-09 21:00:00','2026-10-14 10:00:00',1,0);
SET @r10 := LAST_INSERT_ID();

-- R11：已发布·家政保洁·地域NULL·期望超30天（地域缺失分支：列表应显示"—"）
INSERT INTO help_request(user_id,region_id,help_type,title,description,images,video,expected_time,budget,contact_phone,attachments,create_time,update_time,status,version) VALUES
(@li,NULL,'家政保洁','年底大扫除求保洁','两居室深度保洁，时间可约', NULL, NULL, '2026-12-01 09:00:00','50-200元','13800001111', NULL,'2026-10-15 16:00:00','2026-10-15 16:00:00',0,0);
SET @r11 := LAST_INSERT_ID();

-- ---------- 2. 响应（9条：待接受×4 / 服务中×1 / 已拒绝×1 / 已取消×1 / 已完成×1 + 多待接受） ----------
-- R1 ← Test2 待接受
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r1,4,'本地摄影师，周末可拍，带全画幅','/uploads/30e3fcec-0920-4a84-aa11-20d29ee916a4.png',NULL,'300元','周末全天',0,0,'2026-10-03 12:00:00','2026-10-03 12:00:00',0);
-- R1 ← 小李 待接受（同需求多响应）
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r1,@li,'西湖常客，熟悉机位，可接工作日','/uploads/304ad7af-dbd6-44c5-8043-4c393299f2d3.png',NULL,'面议','工作日晚上',0,0,'2026-10-04 09:00:00','2026-10-04 09:00:00',0);
-- R2 ← Test 待接受
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r2,3,'下周去北京出差可顺路代购','/uploads/304ad7af-dbd6-44c5-8043-4c393299f2d3.png',NULL,'实报实销+20跑腿','10月20日前后',0,0,'2026-10-06 18:00:00','2026-10-06 18:00:00',0);
-- R3 ← 小李 待接受（报价/时间NULL分支）
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r3,@li,'住附近，可每天上门','',NULL,NULL,NULL,0,0,'2026-09-11 10:00:00','2026-09-11 10:00:00',0);
SET @resp_r3 := LAST_INSERT_ID();
-- R6 ← 小李 已完成（双确认）
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r6,@li,'有陪诊经验，熟悉中山医院流程','',NULL,'300元','工作日上午',1,1,'2026-09-09 09:00:00','2026-09-12 12:00:00',4);
SET @resp_r6 := LAST_INSERT_ID();
-- R7 ← Test2 已拒绝
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r7,4,'数学系毕业，可试讲','',NULL,'200元/小时','今晚可',0,0,'2026-10-12 16:00:00','2026-10-13 10:00:00',2);
-- R7 ← 小李 待接受
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r7,@li,'带过初二学生，可先试讲','',NULL,'面议','今晚/周末',0,0,'2026-10-13 11:00:00','2026-10-13 11:00:00',0);
SET @resp_r7li := LAST_INSERT_ID();
-- R8 ← Test2 已取消
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r8,4,'时间冲突先取消','',NULL,NULL,NULL,0,0,'2026-10-07 10:00:00','2026-10-08 09:00:00',3);
-- R10 ← Test 服务中（响应者已确认，发布者未确认）
INSERT INTO help_response(request_id,user_id,description,images,video,price,eta,pub_confirm,resp_confirm,create_time,update_time,status) VALUES
(@r10,3,'凌晨可出车，轿车，熟悉机场路','',NULL,'150元','凌晨随叫',0,1,'2026-10-10 08:00:00','2026-10-14 11:00:00',1);
SET @resp_r10 := LAST_INSERT_ID();

-- ---------- 3. 成功明细（2条：9月+10月，覆盖月统计多月份） ----------
INSERT INTO success_detail(request_id,publisher_id,response_id,responder_id,accept_date) VALUES
(@r6,3,@resp_r6,@li,'2026-09-12');
INSERT INTO success_detail(request_id,publisher_id,response_id,responder_id,accept_date) VALUES
(@r10,@wang,@resp_r10,3,'2026-10-14');

-- ---------- 4. 留言（已完成响应双向留言 + 待接受响应追问） ----------
INSERT INTO response_message(response_id,user_id,content,create_time) VALUES
(@resp_r6,@li,'周六上午九点医院门口见可以吗','2026-09-10 10:00:00'),
(@resp_r6,3,'可以，带好病历本和医保卡','2026-09-10 10:30:00'),
(@resp_r7li,@wang,'孩子现在初几？基础怎么样','2026-10-13 12:00:00'),
(@resp_r7li,@li,'初二，函数部分薄弱，今晚可试讲','2026-10-13 12:20:00');

-- ---------- 5. 评价（5星双向 + 3星单向：覆盖信誉分计算） ----------
INSERT INTO response_rating(response_id,request_id,rater_id,ratee_id,direction,score,comment,create_time) VALUES
(@resp_r6,@r6,3,@li,0,5,'非常靠谱，流程熟悉','2026-09-12 13:00:00'),
(@resp_r6,@r6,@li,3,1,4,'沟通顺畅，准时到达','2026-09-12 14:00:00'),
(@resp_r10,@r10,@wang,3,0,3,'准时但路线不熟','2026-10-14 12:00:00');

-- ---------- 6. 自检输出 ----------
SELECT 'users' AS t, COUNT(*) AS c FROM sys_user
UNION ALL SELECT 'requests', COUNT(*) FROM help_request
UNION ALL SELECT 'responses', COUNT(*) FROM help_response
UNION ALL SELECT 'success', COUNT(*) FROM success_detail
UNION ALL SELECT 'messages', COUNT(*) FROM response_message
UNION ALL SELECT 'ratings', COUNT(*) FROM response_rating;

-- ============================================================
-- 覆盖矩阵（需求→数据）：
-- 用户：admin(管理) / Test(发布者) / Test2(响应者) / li_helper(高信誉响应者) / wang_pub(发布者)
-- 需求状态：0已发布(R1,R2,R3,R4,R5,R7,R8,R11) / 1已成功(R6,R10) / -1已取消(R9)
-- 响应状态：0待接受(R1×2,R2,R3,R7) / 1服务中(R10) / 2已拒绝(R7) / 3已取消(R8) / 4已完成(R6)
-- 确认位：双确认(R6) / 半确认(R10) / 未确认(其余)
-- 评价：5星双向(R6) / 3星单向(R10) / 无评价(R1,R2,R3,R7,R8：“暂无评分”)
-- 附件：多图(R1) / 文档(R2) / 视频+单图(R4) / 全空(R3,R5,R7,R8,R9,R10,R11)
-- 预算：200-500(R1,R6,R7) / 50-200(R2,R10,R11) / 500以上(R4) / 面议(R5) / 50以下(R8,R9) / NULL(R3)
-- 期望时间：今天(R7) / 3天内(R1) / 7天内(R2) / 30天内(R4) / 超30天(R11) / 已过期(R5) / NULL(R3)
-- 地域：杭州/北京/成都/深圳/上海/广州 + NULL(R11：应显示"—")
-- 时间分布：8月(R5,R9) / 9月(R3,R6) / 10月(其余)；成功明细9月+10月各1条（月统计图表验证）
-- ============================================================
