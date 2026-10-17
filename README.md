# 好帮手（Good Helper）

一个基于 **Spring Boot 3 + Vue 3** 的城市互助平台（前后端分离）。核心链路是「发布需求 → 响应帮助 → 双向确认完成 → 互相评价 → 月度统计」，采用类似「BOSS 直聘 / 闲鱼」的交互范式。

> 新人/接手开发者请先读 [`HANDOVER.md`](./HANDOVER.md)（接手文档），本 README 只做快速上手。

---

## 功能概览

| 模块 | 说明 |
| --- | --- |
| 认证 | 注册 / 登录，JWT 鉴权，密码 BCrypt 加密，规则：≥6 位、≥2 个数字、含大小写字母 |
| 需求大厅 | 多维度筛选（类型 / 地域 / 预算 / 期望时间）+ 关键字模糊搜索，伪随机分页「换一批」 |
| 请帮忙（发布） | 发布 / 修改 / 取消（软删）/ 删除需求，支持图片、视频、文档附件 |
| 我来也（响应） | 提交响应（描述 / 报价 / 可服务时间 / 图片视频），修改、取消、确认完成 |
| 到期与续期 | 期望时间过期后不再进大厅、不可接取；发布者可续期重新开放 |
| 协商与评价 | 双方就该响应留言沟通；服务完成后双向 1–5 星评价，计算信誉分 |
| 个人中心 | 我的发布、我的响应、资料与密码修改、数据概览与信誉分 |
| 后台管理 | 用户 / 需求 / 响应三张条件列表（仅管理员） |
| 统计分析 | 按月 ×（类型 / 地域）统计发布数、成功数、成功率，趋势图 / 占比图，CSV 导出（仅管理员） |

---

## 技术栈

- **后端**：Java 17、Spring Boot 3.2.5、MyBatis-Plus 3.5.9、MySQL、JJWT 0.12.6、spring-security-crypto（仅 BCrypt）、Lombok
- **前端**：Vue 3、Vite 4、Element Plus、Vue Router 4、Pinia、Axios、ECharts 5
- **数据库**：MySQL（库名 `haobangshou`）

---

## 目录结构

```
Good Helper/
├─ haobangshou-backend/          # Spring Boot 后端
│  ├─ src/main/java/com/haobangshou/
│  │  ├─ controller/             # AuthController / HelpController / UserController / StatController / FileController
│  │  ├─ entity/                 # SysUser / HelpRequest / HelpResponse / Region / ...
│  │  ├─ mapper/                 # MyBatis-Plus Mapper
│  │  ├─ common/                 # JwtUtil / JwtInterceptor / AuthContext / Result / WebConfig / 密码与异常处理 / AdminSeed
│  │  └─ HaoBangShouApplication.java
│  ├─ src/main/resources/        # application.yml + schema.sql + region_seed.sql + 测试种子
│  └─ uploads/                   # 上传文件存放目录（/uploads/** 静态映射）
└─ haobangshou-frontend/         # Vue 3 前端
   ├─ src/views/                 # Login / Hall / RequestDetail / MyRequests / Profile / Admin / Stat / Error
   ├─ src/api.js                 # axios 实例（自动带 token、统一判 code）
   ├─ src/router/index.js        # 路由 + 登录/管理员守卫
   ├─ src/dict.js                # 服务类型字典
   └─ src/tokens.css             # 设计系统（颜色 / 间距 / 组件样式）
```

---

## 快速开始

### 1. 准备数据库

```bash
# 创建库 + 建表（schema.sql 已含 CREATE DATABASE）
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/schema.sql
# 导入全国地域字典（大厅/发布的地域下拉依赖它）
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/region_seed.sql
```

> 可选：导入演示数据 `test_full_seed.sql`（覆盖各种状态与分支，详见文件末尾注释）。

### 2. 启动后端

```bash
cd haobangshou-backend
mvn spring-boot:run
# 默认端口 8080；启动后会自动创建/修复管理员账号 admin / admin
```

### 3. 启动前端

```bash
cd haobangshou-frontend
npm install
npm run dev
# 开发端口 5173，/api 与 /uploads 由 Vite 代理到 http://localhost:8080
```

浏览器打开 `http://localhost:5173`，用 `admin / admin` 登录体验管理员功能。

---

## 关键配置（`haobangshou-backend/src/main/resources/application.yml`）

```yaml
server.port: 8080
spring.datasource.url: jdbc:mysql://localhost:3306/haobangshou   # 账号 root / 密码 root
app.jwt-secret: 请在生产环境替换（须 ≥32 字符）
app.jwt-expire-ms: 86400000        # token 有效期 24h
app.upload-dir: uploads            # 上传目录（运行时解析为绝对路径）
spring.servlet.multipart: max-file-size 50MB / max-request-size 60MB
```

---

## 状态口径速查

- `help_request.status`：`0` 已发布 · `1` 已成功 · `-1` 已取消
- `help_response.status`：`0` 待接受 · `1` 服务中 · `2` 已拒绝 · `3` 已取消 · `4` 已完成
- 完成需双方确认：`pub_confirm` 与 `resp_confirm` 都为 1 时响应置 `4`

完整接口、数据模型、约定与已知限制见 [`HANDOVER.md`](./HANDOVER.md)。
