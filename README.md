# 好帮手（Good Helper）

一个基于 Spring Boot 3 和 Vue 3 的前后端分离城市互助平台，包含需求发布、响应服务、双方确认、互评以及月度数据统计等流程。

详细接口约定、数据模型与二次开发说明见 [`HANDOVER.md`](./HANDOVER.md)。

## 主要功能

- **认证与权限**：注册、登录、JWT 鉴权、BCrypt 密码加密、普通用户与管理员路由守卫
- **需求大厅**：按服务类型、地域、预算、期望时间筛选，支持关键字搜索与随机分页
- **需求管理**：发布、编辑、取消（软删）、删除需求，支持图片、视频和文档附件上传
- **响应与履约**：提交报价与服务时间、过期下架与续期、双方留言协商、双向确认完成
- **评价与信誉**：服务完成后双向 1–5 星评分并更新信誉分
- **后台与统计**：管理员用户/需求/响应检索；按月和类型/地域统计成功率，支持图表展示与 CSV 导出

## 技术栈

- **后端**：Java 17、Spring Boot 3.2.5、MyBatis-Plus 3.5.9、MySQL、JJWT 0.12.6、Spring Security Crypto
- **前端**：Vue 3、Vite 4、Element Plus、Vue Router 4、Pinia、Axios、ECharts 5

## 目录结构

```text
haobangshou/
├─ haobangshou-backend/          # Spring Boot 后端
│  ├─ src/main/java/com/haobangshou/
│  │  ├─ controller/             # 控制器（Auth / Help / User / Stat / File）
│  │  ├─ entity/                 # 数据实体
│  │  ├─ mapper/                 # MyBatis-Plus Mapper
│  │  └─ common/                 # JWT 拦截器、异常处理、工具类与管理员初始化
│  └─ src/main/resources/        # 配置文件与 SQL 初始化脚本
└─ haobangshou-frontend/         # Vue 3 前端
   └─ src/
      ├─ views/                  # 页面组件
      ├─ router/                 # 路由与守卫
      └─ api.js                  # Axios 请求封装
```

## 本地运行

### 1. 初始化数据库

```bash
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/schema.sql
mysql -uroot -proot --default-character-set=utf8mb4 < haobangshou-backend/src/main/resources/region_seed.sql
```

如需演示数据，可继续导入 `haobangshou-backend/src/main/resources/test_full_seed.sql`。

### 2. 启动后端

```bash
cd haobangshou-backend
mvn spring-boot:run
```

默认监听 `http://localhost:8080`，首次启动会自动初始化管理员账号 `admin / admin`。

### 3. 启动前端

```bash
cd haobangshou-frontend
npm install
npm run dev
```

默认监听 `http://localhost:5173`，`/api` 与 `/uploads` 通过 Vite 代理到后端。

## 状态口径

- `help_request.status`：`0` 已发布 · `1` 已成功 · `-1` 已取消
- `help_response.status`：`0` 待接受 · `1` 服务中 · `2` 已拒绝 · `3` 已取消 · `4` 已完成
- 完成需发布者与响应者双方确认（`pub_confirm = 1` 且 `resp_confirm = 1`）
