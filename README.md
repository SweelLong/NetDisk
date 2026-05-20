<p align="center">
  <img src="https://img.shields.io/badge/Language-Java%208%2B-brightgreen?logo=openjdk" alt="Java">
  <img src="https://img.shields.io/badge/Database-SQLite-blue?logo=sqlite" alt="SQLite">
  <img src="https://img.shields.io/badge/Server-Embedded%20HTTP-orange?logo=java" alt="Embedded HTTP">
  <img src="https://img.shields.io/badge/JSON-Gson%202.8-lightgrey?logo=google" alt="Gson">
  <img src="https://img.shields.io/badge/Arch-B%2FS%20Monolith-red" alt="B/S">
</p>

# NetDisk — 在线网盘系统

基于 Java SE 的轻量级在线网盘管理系统。以 `HttpServer` 自建 HTTP 服务、SQLite 嵌入式数据库、原生前端三件套构建，零外部容器依赖，开箱即用。

**内嵌式 HTTP · SQLite 持久化 · 前后端分离 · 文件分享与同步传输**

## 项目信息

| 项目 | 详情 |
|---|---|
| 项目名称 | 在线网盘系统（NetDisk） |
| 项目类型 | 面向对象程序设计（Java）期末小组作品 |
| 开发团队 | 三人小组协作开发 |
| 完成日期 | 2026年1月5日 |

## 项目背景

传统国内主流网盘服务普遍存在限速和存储空间限制问题，用户对数据自主可控的需求日益增长。本系统旨在提供一套完整的在线网盘解决方案：

- 用户端：注册登录 → 文件上传下载 → 文件夹管理 → 分享操作（公开/私密） → 同步传输
- 管理员端：用户管控 → 角色权限配置 → 存储配额管理 → 商品订单管理 → 系统配置

采用 B/S 架构，遵循软件工程规范，完成了从需求分析、架构设计到模块化编码的全流程开发。

## 核心架构

```
浏览器（用户端 / 管理员端）
        │
   HTTP │ JSON
        │
┌───────┴──────────────┐
│  HttpServer (JDK)    │  ← 自建 HTTP 服务（NetDiskServer.java）
│  Token AuthZ         │
│  RESTful Router      │
│  静态资源服务          │
│  直链下载服务          │
└───────┬──────────────┘
        │ JDBC
┌───────┴──────────────┐
│     SQLite           │  ← 嵌入式数据库（netdisk.db）
└──────────────────────┘
```

四层逻辑划分：

| 层 | 组件 | 职责 |
|---|---|---|
| 表示层 | `webapp/`（HTML + CSS + JS） | 用户交互界面，AJAX 异步通信 |
| 控制层 | `controller/`（Auth、File、Share、Admin 等） | HTTP 路由分发、请求处理、响应封装 |
| 业务逻辑层 | `util/`（Quota、Share、DB 等工具类） | 配额计算、分享校验、数据初始化 |
| 数据访问层 | `dao/` + JDBC + SQLite | 数据持久化、SQL 执行、连接管理 |

## 核心特性

- **零容器部署**：`com.sun.net.httpserver.HttpServer` 实现 HTTP 服务，无需 Tomcat / Spring / Servlet
- **SQLite 内嵌数据库**：无需安装配置外部数据库，`netdisk.db` 自包含，复制即迁移
- **双角色系统**：普通用户 + 管理员，独立前端页面，Token 鉴权 + 密码 MD5 盐值加密
- **文件分享体系**：支持公开分享（资源广场可搜索）与私密分享（密码保护），支持过期时间设置
- **同步传输**：传输码机制实现无需登录的一对一文件传输，30 分钟有效期
- **存储配额管理**：用户组默认配额 + 购买扩容配额，真实配额动态计算
- **资源广场**：公开分享文件集中展示，支持搜索与浏览
- **直链下载**：配置文件指定下载 URL，支持高性能高并发下载
- **一键启动**：`run.bat` 自动编译源码、启动服务
- **跨平台兼容**：macOS / Linux / Windows 通用，JDK 8+ 即可运行，编码统一 UTF-8
- **前后端分离**：RESTful JSON API + 静态资源自托管，CORS 全开放，可独立部署前端
- **自动建库**：首次启动自动初始化数据库表结构（DBCheck + ConfigInitializer）

## 功能矩阵

### 用户端

| 模块 | 功能 | 说明 |
|---|---|---|
| 账号 | 注册、登录、个人信息修改 | 密码 MD5 盐值加密存储，支持角色区分 |
| 文件 | 上传、下载、删除、重命名、移动 | 支持单文件与文件夹上传，配额实时校验 |
| 文件夹 | 创建文件夹、目录浏览 | 支持多级目录结构 |
| 分享 | 创建分享链接、密码保护、过期设置 | 支持 1天/7天/30天/自定义/永久，资源广场可见控制 |
| 资源广场 | 浏览公开分享、搜索资源 | 查看文件信息与分享者，一键转存 |
| 传输 | 同步传输码生成、文件接收 | 点对点直传，30 分钟有效期 |
| 配额 | 存储空间查询、套餐购买 | 支持多种容量套餐，订单管理 |

### 管理员端

| 模块 | 功能 | 说明 |
|---|---|---|
| 仪表盘 | 系统概览统计 | 用户数、文件数、存储使用量等 |
| 用户管理 | 用户 CRUD、角色分配 | 支持按用户名搜索 |
| 用户组管理 | 组 CRUD、配额设置、速度限制 | 支持默认组与管理员组 |
| 商品管理 | 存储套餐 CRUD | 设置配额大小与价格 |
| 订单管理 | 订单查看与状态管理 | 关联用户与商品 |
| 文件管理 | 全站文件查看与管理 | 支持按用户筛选 |
| 分享管理 | 全站分享查看与删除 | 监控分享状态 |
| 系统配置 | 运行参数动态配置 | 支持配置项增删改查 |

## 技术栈

| 层次 | 技术 | 版本 |
|---|---|---|
| 开发语言 | Java SE | 8+ |
| 数据库 | SQLite | 3.x（通过 JDBC 连接） |
| 数据库驱动 | sqlite-jdbc | 3.36.0 |
| JSON 序列化 | Gson | 2.8.9 |
| HTTP 服务 | `com.sun.net.httpserver.HttpServer` | JDK 内置 |
| 前端 | HTML5 + CSS3 + JavaScript (ES6) | 原生，零框架 |
| 字符编码 | UTF-8 | 全局统一 |

## 快速开始

### 环境要求

- **JDK 8** 或更高版本（需 `javac` 编译器）
- 端口 `1270` 未被占用（可在 `config.json` 中修改）

### 启动方式

```bash
# Windows
run.bat

# Linux
run.sh

# macOS
run.command
```

脚本自动完成：编译源码 → 启动服务

### 访问入口

| 入口 | 地址 |
|---|---|
| 首页 | `http://localhost:1270` |
| 登录页 | `http://localhost:1270/login.html` |
| 注册页 | `http://localhost:1270/register.html` |
| 文件管理 | `http://localhost:1270/file-manager.html` |
| 管理员端 | `http://localhost:1270/admin.html` |
| 分享页 | `http://localhost:1270/share.html` |
| 资源广场 | `http://localhost:1270/search.html` |
| 同步传输 | `http://localhost:1270/sync-transfer.html` |

默认管理员账号：启动时控制台输出。

## 系统配置

`config.json` 参数说明：

| 配置项 | 说明 | 示例值 |
|---|---|---|
| `server.port` | 监听端口 | `1270` |
| `db.url` | SQLite 路径 | `jdbc:sqlite:netdisk.db` |
| `upload.dir` | 文件上传目录 | `uploads/` |
| `download.url` | 直链下载基础 URL | `http://localhost:1270/uploads/` |

## API 概览

### 认证 API（/api/auth）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | 用户登录 |
| POST | `/api/auth/register` | 用户注册 |

### 文件 API（/api/files）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/files/list` | 文件列表 |
| GET | `/api/files/detail` | 文件详情 |
| POST | `/api/files/upload` | 文件上传 |
| POST | `/api/files/folder` | 创建文件夹 |
| DELETE | `/api/files/delete` | 删除文件 |
| PUT | `/api/files/rename` | 文件重命名 |
| PUT | `/api/files/move` | 文件移动 |
| GET | `/api/files/download` | 获取下载链接 |

### 分享 API（/api/share）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/share/create` | 创建分享 |
| GET | `/api/share/info` | 获取分享信息 |
| POST | `/api/share/verify` | 验证分享密码 |
| GET | `/api/share/download` | 通过分享码下载 |
| DELETE | `/api/share/cancel` | 取消分享 |
| GET | `/api/share/my` | 我的分享列表 |
| GET | `/api/share/public` | 资源广场列表 |
| GET | `/api/share/search` | 搜索公开分享 |

### 同步传输 API（/api/sync-transfer）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/sync-transfer/initiate` | 发起传输（生成传输码） |
| POST | `/api/sync-transfer/receive` | 接收传输 |

### 用户 API（/api/user）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/user/profile` | 获取个人信息 |
| PUT | `/api/user/profile` | 修改个人信息 |
| GET | `/api/user/quota` | 查询配额信息 |
| GET | `/api/user/storage` | 查询存储统计 |

### 订单 API（/api/order）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/order/create` | 创建订单（购买配额） |
| GET | `/api/order/list` | 订单列表 |
| GET | `/api/order/products` | 可用商品列表 |

### 管理员 API（/api/admin）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/users` | 用户列表 |
| POST | `/api/admin/users` | 新增用户 |
| PUT | `/api/admin/users` | 修改用户 |
| DELETE | `/api/admin/users` | 删除用户 |
| GET | `/api/admin/groups` | 用户组列表 |
| POST | `/api/admin/groups` | 新增用户组 |
| PUT | `/api/admin/groups` | 修改用户组 |
| DELETE | `/api/admin/groups` | 删除用户组 |
| GET/POST/PUT/DELETE | `/api/admin/products` | 商品管理 |
| GET | `/api/admin/orders` | 订单管理 |
| GET | `/api/admin/files` | 全站文件查看 |
| DELETE | `/api/admin/files` | 删除文件 |
| GET | `/api/admin/shares` | 全站分享查看 |
| DELETE | `/api/admin/shares` | 删除分享 |
| GET/POST/PUT | `/api/admin/configs` | 系统配置管理 |
| GET | `/api/admin/statistics` | 系统统计数据 |

## 数据库设计

核心数据表关系：

```
t_group ──< t_user ──< t_file ──< t_share
                │
                │
          t_order ──> t_product
```

| 表名 | 说明 | 核心字段 |
|---|---|---|
| `t_user` | 用户表 | username, password, email, role, quota, used_space, group_id |
| `t_group` | 用户组表 | name, quota, is_admin, default_group, upload_speed_limit, download_speed_limit |
| `t_file` | 文件表 | user_id, file_name, file_path, file_type, file_size, is_directory, parent_path |
| `t_share` | 分享表 | file_id, share_code, password, expire_time, download_count, allow_search, is_folder |
| `t_order` | 订单表 | user_id, quota_gb, amount, status |
| `t_product` | 商品表 | name, quota_gb, price, description, is_active |
| `t_config` | 系统配置表 | name, value, description, status |

## 项目结构

```text
NetDisk/
├── NetDiskServer.java       # 主入口：HTTP Server + 路由注册 + 启动
├── config.json              # 系统配置文件
├── run.bat                  # Windows 启动脚本
├── favicon.ico              # 网站图标
├── netdisk.db               # SQLite 数据库（自动生成）
├── webapp/
│   ├── index.html           # 首页
│   ├── login.html           # 登录页
│   ├── register.html        # 注册页
│   ├── file-manager.html    # 文件管理页（用户端核心）
│   ├── admin.html           # 管理员端
│   ├── profile.html         # 个人信息页
│   ├── share.html           # 我的分享页
│   ├── search.html          # 资源广场页
│   ├── sync-transfer.html   # 同步传输页
│   ├── share/index.html     # 分享码访问页
│   ├── css/
│   │   ├── styles.css       # 全局样式
│   │   └── share.css        # 分享页样式
│   └── js/
│       ├── utils.js         # 工具函数
│       ├── login.js         # 登录逻辑
│       ├── register.js      # 注册逻辑
│       ├── index.js         # 首页逻辑
│       ├── file-manager.js  # 文件管理逻辑
│       ├── admin.js         # 管理员 API 封装
│       ├── admin-page.js    # 管理员页面逻辑
│       ├── profile.js       # 个人信息逻辑
│       ├── share.js         # 分享 API 封装
│       ├── share-common.js  # 分享通用逻辑
│       ├── share-page.js    # 我的分享页面逻辑
│       ├── search.js        # 资源广场逻辑
│       ├── sync-transfer-page.js  # 同步传输页面逻辑
│       └── share/index.js   # 分享码访问逻辑
├── src/main/java/netdisk/
│   ├── NetDiskServer.java   # 主入口
│   ├── controller/
│   │   ├── AuthController.java      # 认证接口
│   │   ├── FileController.java      # 文件管理接口
│   │   ├── FileDownloadController.java  # 直链下载服务
│   │   ├── ShareController.java     # 分享管理接口
│   │   ├── AdminController.java     # 管理员接口
│   │   ├── UserController.java      # 用户接口
│   │   ├── OrderController.java     # 订单接口
│   │   ├── SyncTransferController.java  # 同步传输接口
│   │   ├── StaticFileHandler.java   # 静态资源服务
│   │   └── UploadsFileHandler.java  # 上传文件服务
│   ├── dao/
│   │   ├── UserDAO.java     # 用户数据访问
│   │   ├── FileDAO.java     # 文件数据访问
│   │   ├── ShareDAO.java    # 分享数据访问
│   │   ├── GroupDAO.java    # 用户组数据访问
│   │   ├── OrderDAO.java    # 订单数据访问
│   │   └── ProductDAO.java  # 商品数据访问
│   ├── model/
│   │   ├── User.java        # 用户实体
│   │   ├── File.java        # 文件实体
│   │   ├── Share.java       # 分享实体
│   │   ├── Group.java       # 用户组实体
│   │   ├── Order.java       # 订单实体
│   │   └── Product.java     # 商品实体
│   └── util/
│       ├── DBUtil.java      # 数据库连接管理
│       ├── ConfigUtil.java  # 配置读写
│       ├── JSONUtil.java    # JSON 工具
│       ├── QuotaUtil.java   # 配额计算
│       ├── ResponseUtil.java    # 响应封装
│       ├── ShareUtil.java   # 分享工具
│       ├── LogUtil.java     # 日志工具
│       ├── DBCheck.java     # 数据库初始化
│       ├── ShareCheck.java  # 分享校验
│       ├── DetailedShareCheck.java  # 分享详情校验
│       ├── ConfigInitializer.java   # 配置初始化
│       └── ZipCleanupTask.java      # 临时 ZIP 清理
├── lib/
│   ├── sqlite-jdbc-3.36.0.3.jar    # SQLite JDBC 驱动
│   └── gson-2.8.9.jar              # Gson JSON 库
├── uploads/                 # 用户文件存储目录
├── logs/                    # 日志文件目录
└── build/                   # 编译输出目录
```

## 设计要点

### HTTP 服务

基于 `com.sun.net.httpserver.HttpServer` 的 HTTP/1.1 服务实现：

1. 主线程创建 `HttpServer` 绑定端口
2. 各 Controller 通过 `server.createContext(path, handler)` 注册路由
3. `HttpServer` 内置线程池处理并发请求
4. 解析 HTTP 请求参数（Query String / Form Body / Multipart）
5. 返回 JSON 或静态文件

### Token 鉴权

- 登录成功后服务端生成 Token 存入 `t_user` 表
- 客户端在 `Authorization` 请求头中携带 Token
- 请求到达时从 Header 提取 Token → 查询数据库匹配 → 获取用户信息
- 后续业务从认证上下文获取当前用户，避免参数传递污染

### 密码安全

- 密码存储：`MD5(password + salt)` 哈希后存库，不存明文

### 存储配额模型

配额来源分两路叠加：

- **用户组配额**：用户所属 `t_group` 中设定的 `quota` 值
- **购买配额**：用户通过 `t_order` 购买的 `quota_gb`（GB 转字节后累加）
- **真实配额 = 用户组配额 + 购买配额总和**

上传文件前校验 `used_space + file_size <= real_quota`，超出则拒绝。

### 分享机制

两种分享模式：

- **公开分享**：`allow_search=1`，在资源广场（`/api/share/public`）中可见，支持关键词搜索
- **私密分享**：设置 `password` 字段，访问需密码验证

分享码生成采用随机字符串 + 唯一性校验（最多 10 次重试），支持过期时间设置（1天/7天/30天/自定义/永久）。

### 同步传输

- 发起方上传文件至服务端，生成唯一传输码
- 接收方凭传输码下载文件，无需登录
- 传输码 30 分钟有效期，不支持自传输
- 接收前校验接收方配额是否充足

### 直链下载

通过 `config.json` 中的 `download.url` 配置直链基础 URL，文件下载请求返回重定向至直链地址，将下载流量从应用服务分离，实现高性能下载。

## 未来展望

- **流量保护**：通过 CloudFlare 盾及客户端 Token 验证机制保护下载流量
- **文件预览**：支持更多文件格式的在线预览
- **断点续传**：大文件分片上传与断点续传
- **多端同步**：WebDAV 协议支持，实现多设备文件同步
- **协作功能**：多人协作编辑与文件评论
