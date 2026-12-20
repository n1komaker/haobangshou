# 好帮手（Good Helper）— 城市互助全栈平台

一个基于 **Spring Boot 3 + MyBatis-Plus + Vue 3 + MySQL** 的前后端分离城市互助平台。围绕 **「发布需求 → 响应帮助 → 双向确认完成 → 互评信誉 → 月度统计」** 打造完整业务闭环，采用类似「BOSS 直聘 / 闲鱼」的高效信息流交互范式。

> 详细接口定义、数据模型与二次开发约定请参阅 [`HANDOVER.md`](./HANDOVER.md)。

---

## ✨ 核心功能模块

| 模块 | 核心能力 |
| :--- | :--- |
| **身份认证与安全** | 注册 / 登录、JWT 无状态鉴权、BCrypt 密码加密与强密码策略校验、路由与管理员权限守卫 |
| **需求大厅** | 多维度筛选（服务类型 / 全国地域字典 / 预算区间 / 期望时间）+ 关键字模糊检索 + 伪随机分页「换一批」 |
| **需求发布（请帮忙）** | 发布 / 编辑 / 取消（软删）/ 删除需求，支持图片、视频、文档多类型附件上传（单文件上限 50MB） |
| **响应与履约（我来也）** | 提交响应报价与服务时间、到期自动下架与一键续期、双方在线留言协商、双向确认完成机制 |
| **信誉与个人中心** | 履约完成后双向 1–5 星评价与信誉分实时计算、个人发布/响应全生命周期管理 |
| **RBAC 后台与数据看板** | 管理员多条件检索用户/需求/响应；基于 ECharts 5 按月 ×（类型/地域）可视化分析成功率并支持 CSV 导出 |

---

## 🛠️ 技术栈

- **后端**：`Java 17` · `Spring Boot 3.2.5` · `MyBatis-Plus 3.5.9` · `MySQL` · `JJWT 0.12.6` · `Spring Security Crypto (BCrypt)` · `Lombok`
- **前端**：`Vue 3` · `Vite 4` · `Element Plus` · `Vue Router 4` · `Pinia` · `Axios` · `ECharts 5`

---

## 🏗️ 目录结构

```text
haobangshou/
├─ haobangshou-backend/          # Spring Boot 3 后端工程
│  ├─ src/main/java/com/haobangshou/
│  │  ├─ controller/             # Auth / Help / User / Stat / File 控制器
│  │  ├─ entity/                 # SysUser / HelpRequest / HelpResponse / Region 等实体
│  │  ├─ mapper/                 # MyBatis-Plus Mapper
│  │  └─ common/                 # JwtUtil / JwtInterceptor / AuthContext / 全局异常处理 / AdminSeed
│  └─ src/main/resources/        # application.yml + schema.sql + region_seed.sql + 演示种子数据
└─ haobangshou-frontend/         # Vue 3 + Vite 前端工程
   └─ src/
      ├─ views/                  # Login / Hall / RequestDetail / MyRequests / Profile / Admin / Stat
      ├─ router/                 # 路由配置与登录/管理员守卫
      └─ api.js                  # Axios 封装（自动注入 JWT Token 与统一响应拦截）
```

---

## 🚀 快速开始

### 1. 初始化 MySQL 数据库

```bash
# 创建数据库并建表
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/schema.sql

# 导入全国地域字典（需求大厅与发布页依赖）
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/region_seed.sql
```

> 可选：导入演示数据 `haobangshou-backend/src/main/resources/test_full_seed.sql` 快速体验各业务状态。

### 2. 启动后端服务

```bash
cd haobangshou-backend
mvn spring-boot:run
# 默认监听 http://localhost:8080，首次启动自动初始化管理员账号 admin / admin
```

### 3. 启动前端服务

```bash
cd haobangshou-frontend
npm install
npm run dev
# 默认监听 http://localhost:5173（Vite 自动代理 /api 与 /uploads 至 8080）
```

---

## ⚙️ 状态机口径速查

- **需求状态 (`help_request.status`)**：`0` 已发布 · `1` 已成功 · `-1` 已取消
- **响应状态 (`help_response.status`)**：`0` 待接受 · `1` 服务中 · `2` 已拒绝 · `3` 已取消 · `4` 已完成
- **双向确认机制**：仅当发布者确认（`pub_confirm = 1`）与响应者确认（`resp_confirm = 1`）均满足时，订单流转至已完成（`status = 4`）。
