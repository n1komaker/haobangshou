# 好帮手 · 项目接手文档（HANDOVER）

面向接手本项目的开发者。本文以「先跑起来，再读懂，再改动」为顺序，覆盖环境搭建、架构、数据模型、接口清单、业务规则、约定与已知限制。

> 快速上手见 [`README.md`](./README.md)。项目使用 Cursor Skill「ponytail」（`.cursor/rules/ponytail.mdc`）约束改动风格：最小可用代码、优先复用、不加多余依赖。

---

## 1. 一句话理解这个项目

用户 A 在「需求大厅」**发布需求**（请帮忙），用户 B **响应**（我来也，可带报价/可服务时间/图片视频）。A 接受某个响应后，需求置为「已成功」，其余响应被拒；随后双方**双向确认完成**并**互相 1–5 星评价**，评价累计为「信誉分」。后端按「月 ×（类型/地域）」统计发布数与成功数，供管理员查看。

---

## 2. 环境与启动

| 项 | 版本/值 |
| --- | --- |
| JDK | 17 |
| Maven | 3.8+（用 `mvnw` 或本机 maven 均可） |
| Node.js | 18+ |
| MySQL | 8.x，库 `haobangshou`，账号 `root / root` |

### 2.1 数据库初始化（按顺序）

```bash
# 1) 建库建表
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/schema.sql
# 2) 地域字典（发布表单/大厅筛选依赖，务必导入）
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/region_seed.sql
# 3) （可选）全场景演示数据，覆盖各种状态分支
mysql -uroot -proot --default-character-set=utf8mb4 -e "USE haobangshou; SOURCE haobangshou-backend/src/main/resources/test_full_seed.sql;"
```

> `schema.sql` 已 `CREATE DATABASE IF NOT EXISTS haobangshou`，可放心先跑它。
> `region_seed.sql` 是一次性导入（无去重逻辑），重复跑会插入重复地域。

### 2.2 启动

```bash
# 后端（8080）
cd haobangshou-backend && mvn spring-boot:run

# 前端（5173，代理 /api、/uploads 到 8080）
cd haobangshou-frontend && npm install && npm run dev
```

### 2.3 默认账号

- 管理员：`admin / admin`
- 由 `common/AdminSeed.java`（`CommandLineRunner`）在启动时保证存在：不存在则创建；已存在但密码不是合法 BCrypt（如占位哈希）则重置为 `admin`。
- 其余账号自行注册，或复用 `test_full_seed.sql` 里的演示用户（密码同为 `admin`）。

### 2.4 上传目录与资源映射

- 上传文件写入 `app.upload-dir`（默认 `uploads/`，运行时解析为**绝对路径**）。
- 通过 `WebConfig` 将 `/uploads/**` 映射到该目录，前端用相对地址 `/uploads/xxx` 直接访问。
- 文件上传接口对后缀做白名单校验，拒绝 `jsp/exe` 等可执行文件，并做 `..` 穿越防护。

---

## 3. 架构总览

```
浏览器 (Vue3 SPA, 5173)
  │  axios(baseURL=/api, 自动带 Bearer token)
  ▼
Vite 代理 ──► Spring Boot (8080)
  ├─ JwtInterceptor  ：拦截 /api/**（放行 /api/auth/**），校验 token → 写入 AuthContext
  ├─ Controller      ：业务逻辑 + 归属校验 + 状态机
  ├─ Mapper (MyBatis-Plus)：单表 CRUD + 分页 + 乐观锁
  └─ MySQL (haobangshou)
```

**鉴权流**：登录签发 JWT（subject = `userId:userType`）→ 前端存 `localStorage.token` → 请求头 `Authorization: Bearer <token>` → `JwtInterceptor` 解析后写入线程级 `AuthContext` → Controller 用 `AuthContext.userId()` / `AuthContext.isAdmin()` 做归属与权限判断。

**统一响应体**（`common/Result`）：`{ code, msg, data, total }`。`200` 成功、`403` 无权限、`500` 业务失败。前端 `api.js` 拦截器对非 200 统一 `throw`，`401` 跳登录、`403` 回大厅。

---

## 4. 数据模型

库名 `haobangshou`，共 8 张表（`src/main/resources/schema.sql`）。

| 表 | 作用 | 关键字段 |
| --- | --- | --- |
| `sys_user` | 用户 | `username`(唯一)、`password`(BCrypt)、`user_type`(admin/normal)、`real_name`、`phone`、`intro` |
| `region` | 地域字典 | `name` / `city` / `province` |
| `help_request` | 请帮忙·需求 | `user_id`、`region_id`、`help_type`、`title`、`description`、`images`(逗号分隔)、`video`、`expected_time`、`budget`、`contact_phone`、`attachments`、`status`、`version`(乐观锁) |
| `help_response` | 我来也·响应 | `request_id`、`user_id`、`description`、`images`、`video`、`price`(报价)、`eta`(可服务时间)、`status`、`pub_confirm`(发布者确认)、`resp_confirm`(响应者确认) |
| `response_message` | 响应留言 | `response_id`、`user_id`、`content` |
| `response_rating` | 双向评价 | `response_id`、`request_id`、`rater_id`、`ratee_id`、`direction`(0 发布者评响应者 / 1 反向)、`score`，唯一键 `(response_id, rater_id)` |
| `success_detail` | 成功明细（统计口径来源） | `request_id`、`publisher_id`、`response_id`、`responder_id`、`accept_date` |
| `monthly_stat` | 月汇总缓存 | 主键 `(month, region, help_type)`，`month_publish_count` / `month_success_count` |

**状态口径**

- `help_request.status`：`0` 已发布 · `1` 已成功 · `-1` 已取消（软删）
- `help_response.status`：`0` 待接受 · `1` 服务中 · `2` 已拒绝 · `3` 已取消 · `4` 已完成
- 统计口径：发布数按 `help_request.create_time`（月份 YYYYMM）；成功数按 `success_detail.accept_date`；地域标签「省-市」（直辖市只写一次），无地域记「未分区」，类型空记「其他」。

---

## 5. 后端接口清单

统一前缀 `/api`；除认证接口外均需 `Authorization: Bearer`。

### 5.1 认证 `AuthController` — `/api/auth`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/register` | 注册：校验密码规则、手机号、用户名唯一 |
| POST | `/login` | 登录：返回 `{ token, user }` |

### 5.2 核心业务 `HelpController` — `/api`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/regions` | 地域字典 |
| GET | `/requests` | 需求列表/大厅。参数：`helpType`、`keyword`、`mine`、`regionId`、`regionKeyword`、`budget`、`withinDays`、`mineStatus`、`seed`、`mineFirst`、`page`、`size` |
| GET | `/requests/{id}` | 需求详情（含地域名、发布者、我的响应、过期标记） |
| POST | `/requests` | 发布需求 |
| PUT | `/requests/{id}` | 修改需求（归属 + 仅已发布 + 无响应） |
| DELETE | `/requests/{id}` | 删除需求（归属 + 状态0/-1 + 无响应） |
| POST | `/requests/{id}/cancel` | 取消需求（软删，置 -1） |
| POST | `/requests/{id}/renew` | 续期：仅改期望时间，过期也可 |
| POST | `/requests/{id}/accept?responseId=` | 接受响应（事务：胜出 0→1、其余 0→2、写 `success_detail`、需求 →1、月汇总 +1） |
| POST | `/requests/{id}/reject?responseId=` | 拒绝响应（0→2） |
| GET | `/requests/{id}/responses` | 某需求的响应列表（含响应者账号、信誉分、超时标记） |
| POST | `/responses` | 提交响应（防自响应、防重复、过期拦截） |
| GET | `/responses` | 我的响应列表（支持状态筛选、超时/过期标记） |
| PUT | `/responses/{id}` | 修改响应（本人 + 状态0） |
| DELETE | `/responses/{id}` | 删除响应（本人 + 状态0） |
| POST | `/responses/{id}/cancel` | 响应者取消（0→3，可重新响应） |
| POST | `/responses/{id}/complete` | 确认完成（双方都确认后 1→4） |
| GET/POST | `/responses/{id}/messages` | 响应留言（仅双方可见/可写） |
| GET/POST | `/responses/{id}/ratings` | 双向评价（每人对每响应限一次，1–5 分） |
| GET | `/admin/users` | 管理员·用户列表 |
| GET | `/admin/requests` | 管理员·需求列表 |
| GET | `/admin/responses` | 管理员·响应列表 |

### 5.3 用户 `UserController` — `/api/users`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/me` | 我的资料 |
| PUT | `/me` | 修改电话/简介（白名单） |
| POST | `/me/password` | 修改密码（校验原密码 + 新密码规则） |
| GET | `/me/stats` | 概览：已发布数、已完成响应数、信誉分与评价数 |
| GET | `/{id}` | 他人资料（放最后，避免吞掉 `/me/*`） |

### 5.4 统计 `StatController` — `/api/stats`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/monthly` | 仅管理员。参数：`startMonth`、`endMonth`、`regionId`、`helpType`、`groupBy`(type/region)、`sort`(publish/success)。优先读 `monthly_stat`，表内无本窗数据则现算回退 |

### 5.5 文件 `FileController` — `/api/files`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/upload` | 上传（`multipart/form-data`，字段 `file`），白名单后缀、≤50MB、防穿越，返回 `{ url }` |

---

## 6. 前端结构

- 路由（`src/router/index.js`，hash 模式）：
  - `/login` 登录注册
  - `/` 需求大厅 `Hall.vue`
  - `/request/:id` 需求详情 `RequestDetail.vue`
  - `/my` 我的发布 `MyRequests.vue`
  - `/stat` 月统计 `Stat.vue`（管理员）
  - `/admin` 后台管理 `Admin.vue`（管理员）
  - `/profile` 个人中心 `Profile.vue`
  - `/error` 与 `/:pathMatch(.*)*` 兜底
- 守卫：未登录（无 token）跳 `/login`；`/admin`、`/stat` 非 `admin` 拦回大厅（后端同样 403，双保险）。
- `App.vue`：登录页全屏无导航，登录后展示顶栏导航；管理员才显示「月统计 / 管理」入口；右上角账号名点开可退出登录。
- `src/api.js`：axios 实例，`baseURL=/api`，自动带 token，统一处理 `code!=200` 与 `401/403`。
- `src/dict.js`：服务类型字典（`HELP_TYPE_GROUPS` 分组 + `HELP_TYPES` 扁平），发布下拉与大厅筛选共用。
- `src/tokens.css`：设计系统（主色深靛蓝、8px 栅格、状态徽标 `.badge.ok/warn/bad/mute`、`.card`/`.kv` 等通用类）。

---

## 7. 关键业务规则（改代码前必读）

1. **归属校验**：需求的改/删/取消/续期/接受/拒绝仅发布者（或管理员）；响应的改/删/取消/确认完成仅响应者本人（确认完成双方均可）。
2. **发布者不能响应自己的需求**；同一需求的重复响应（未取消前）会被拒。
3. **有响应则需求不可改/删/取消**（`responseCount > 0`），但**续期不受此限**（只改期望时间）。
4. **过期机制**：`expected_time` 已过的需求不出现在大厅、不可被接取、不可被接受；发布者可「续期」使其重新进大厅。
5. **接受响应是事务**（`HelpController.accept`）：胜出响应 0→1、同需求其余 0→2、写 `success_detail`、需求置 1、`monthly_stat` 成功 +1，任一步失败整体回滚。
6. **双向确认**：`pub_confirm` 与 `resp_confirm` 都为 1 时响应置 4（已完成）；单方确认仅提示等待对方。
7. **评价**：服务中(1)或已完成(4)才可评，每人每响应限一次（DB 唯一键 `(response_id, rater_id)` 兜底）。
8. **信誉分** = 该用户作为响应者（`direction=0`）收到评分的平均分，保留 1 位小数。
9. **密码规则**统一在 `PasswordUtil`（后端）与 `Login.vue`（前端同构）两处：≥6 位、≥2 个数字、含大小写字母。**改动其一须同步另一处**。
10. **验证在信任边界**：所有输入校验（手机号 11 位、标题/类型/地域必填、文件后缀白名单）都在后端做，前端只是体验优化。
11. **分页与随机序**：大厅用 `seed` 保证同 seed 翻页稳定不重不漏（`RAND(seed)`），「换一批」即换 seed。

---

## 8. 开发与改动约定

- **改动风格**：项目装载 ponytail 规则（`.cursor/rules/ponytail.mdc`）——先读相关代码，复用既有 helper/组件/pattern，绝不为一小段逻辑加新依赖，不做没人要的抽象/配置。
- **后端**：Controller 只做编排 + 校验 + 权限；持久化走 MyBatis-Plus Mapper；DTO 用内联类或 `Map`（现有风格如此）。新增字段记得同步 `schema.sql`（内含存量库升级的 `ALTER` 注释）。
- **前端**：新页面放 `src/views/`，路由登记到 `src/router/index.js`；通用样式/色板复用 `tokens.css`；接口调用统一走 `src/api.js`，勿直接 `axios`。
- **数据库升级**：`schema.sql` 里对存量库保留了 `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` 注释行，升级老库时手动执行。
- **构建产物**：`haobangshou-backend/target/` 与 `haobangshou-frontend/dist/` 为构建输出，不应手改。

### 常见改动示例

- **加一个服务类型**：改 `src/dict.js` 的 `HELP_TYPE_GROUPS` 即可（大厅筛选、发布下拉自动生效）。
- **加一个需求字段**：`schema.sql` 加列 → `HelpRequest` 加属性 → `HelpController` 的创建/更新白名单与详情返回补上 → 前端表单与展示补上。
- **调上传大小/后缀**：`application.yml`（大小）+ `FileController.ALLOW`（后缀）。

---

## 9. 已知限制 / 注意点（接手前务必知道）

- **JWT 密钥与数据库口令为明文默认值**（`application.yml` 的 `haobangshou-secret-key-please-change-32chars!`、`root/root`）。**上线前必须替换**，并用环境变量/配置中心覆盖。
- **`app.jwt-secret` 须 ≥32 字符**，否则 JJWT 的 `hmacShaKeyFor` 会抛异常导致全部接口 401。
- **上传目录**在运行时解析为绝对路径（相对路径会被 Tomcat 临时目录劫持），部署到新机器请确认 `uploadPath` 可写。
- **`monthly_stat` 是可重建缓存**：`monthly_stat_backfill.sql` 用于历史回填（**可重复执行会重复累加**，只跑一次）。统计页在表为空时会现算回退。
- **取消是软删**：需求取消置 `-1`，记录保留；响应取消置 `3`，可重新响应。真正删除受「有响应不可删」限制。
- **管理员鉴权是「双保险」**：前端路由守卫 + 后端 `AuthContext.isAdmin()`；新增管理接口务必在后端也加 `if (!AuthContext.isAdmin()) return Result.forbidden();`。
- **未引入 spring-boot-starter-security**（只用 `spring-security-crypto` 做 BCrypt），鉴权完全由自研 `JwtInterceptor` 承担，改鉴权逻辑时注意别绕过拦截器注册。
- **前端 `main.js` 里也注册了一套全局 axios 拦截器**，与 `api.js` 的实例拦截器并存；业务请求应统一用 `api.js` 实例。
- **会话内多端登录**：JWT 无服务端状态，登出仅前端清 `localStorage`，无法服务端强制失效。
- **无自动化测试**：目前仅有 `test_full_seed.sql` 手工验证数据。改动核心状态机（接受/完成/评价）建议配合该种子数据回归。
- **`target/` 与 `dist/` 已提交在仓库中**（含旧构建产物），如做过 `.gitignore` 清理需确认部署链路不依赖它们。

---

## 10. 排查手册（常见现象 → 定位）

| 现象 | 可能原因 / 定位 |
| --- | --- |
| 所有接口 401 | token 缺失/过期；或 `app.jwt-secret` 不足 32 字符 |
| 前端 403 并弹「仅管理员可访问」 | 用了非管理员账号访问 `/admin`、`/stat` 或对应接口 |
| 图片/附件打不开 | 文件不在 `uploads/` 下（日志里迁移文件缺失）；或 `/uploads` 静态映射目录不可写 |
| 大厅详情无地域名 | 需求 `region_id` 为空，或地域字典未导入 `region_seed.sql` |
| 统计页空 | 所选时段/筛选无数据；或 `monthly_stat` 未回填且现算也为空 |
| 编辑需求报「已有响应」 | 该需求下已有响应，属预期；需续期或取消 |
| 上传失败 | 后缀不在白名单 / 超过 50MB / 未登录（缺 token） |

---

## 11. 相关文件速查

| 想知道 | 看这里 |
| --- | --- |
| 建表语句 / 字段 | `haobangshou-backend/src/main/resources/schema.sql` |
| 配置（端口/数据库/JWT/上传） | `.../resources/application.yml` |
| 鉴权与上下文 | `.../common/JwtUtil.java`、`JwtInterceptor.java`、`AuthContext.java`、`WebConfig.java` |
| 统一返回与异常 | `.../common/Result.java`、`GlobalExceptionHandler.java` |
| 密码规则 | `.../common/PasswordUtil.java` + `src/views/Login.vue` |
| 管理员种子 | `.../common/AdminSeed.java` |
| 业务主逻辑 | `.../controller/HelpController.java` |
| 统计逻辑 | `.../controller/StatController.java`、`.../mapper/MonthlyStatMapper.java` |
| 前端接口封装 | `haobangshou-frontend/src/api.js` |
| 路由与守卫 | `.../src/router/index.js` |
| 服务类型字典 | `.../src/dict.js` |
| 设计系统 | `.../src/tokens.css` |
| 演示数据 | `.../resources/test_full_seed.sql` |
