# WebChat 在线聊天系统

这是一个基于 Java (Servlet + WebSocket) 和 React (Mantine UI) 开发的现代化在线聊天系统。支持用户注册、登录、添加好友、实时单聊、实时群聊、历史消息记录以及个人信息编辑等功能。

## 🛠 技术栈

### 后端 (Backend)
- **语言**: Java 21
- **框架**: Servlet API 5.0 (Tomcat/Jetty), Java WebSocket API
- **构建工具**: Maven
- **数据库**: MySQL 8.0 (Docker 部署)
- **工具库**: Jackson (JSON处理), BCrypt (密码加密)

### 前端 (Frontend)
- **框架**: React 18 + TypeScript
- **构建工具**: Vite
- **UI 库**: Mantine UI v7
- **状态管理**: Zustand
- **路由**: React Router v6
- **网络**: Axios (HTTP), Native WebSocket API

---

## 🚀 从零部署指南

本指南将帮助你在本地环境中从零开始部署并运行该项目。

### 1. 环境准备

确保你的机器上安装了以下软件：
*   **Docker** & **Docker Compose**: 用于运行数据库和后端服务。
*   **Node.js** (v18 或更高版本) & **npm**: 用于运行前端。

### 2. 启动后端与数据库

我们使用 Docker Compose 来一键编排 MySQL 数据库和 Java 后端服务。

1.  在项目根目录下，打开终端。
2.  运行以下命令启动服务：

    ```bash
    docker-compose up -d --build
    ```

    > **注意**: 
    > *   该命令会自动构建后端的 Docker 镜像（基于 Maven 镜像，包含编译和运行环境）。
    > *   首次运行可能需要下载 Maven 依赖，时间较长，请耐心等待。
    > *   MySQL 数据文件会挂载到 docker volume `db_data` 中以实现持久化。
    > *   数据库初始化脚本 (`database/sql/init.sql`) 会在容器首次启动时自动执行。

3.  检查服务状态：

    ```bash
    docker-compose ps
    ```
    确保 `webchat_db` (MySQL) 和 `webchat_backend` (Java App) 状态均为 `Up` (或 `healthy`)。

    *   后端 API 地址: `http://localhost:8080`
    *   数据库端口: `3307` (映射到宿主机)

### 3. 启动前端

前端目前配置为开发模式运行。

1.  进入前端目录：

    ```bash
    cd frontend
    ```

2.  安装依赖：

    ```bash
    npm install
    ```

3.  启动开发服务器：

    ```bash
    npm run dev
    ```

4.  前端服务启动后，终端会显示访问地址，通常为：
    *   `http://localhost:5173` (或 5174/5175，视端口占用情况而定)

### 4. 访问与使用

1.  **打开页面**：
    *   浏览器访问前端地址 (如 `http://localhost:5173`)。

2.  **注册与登录**：
    *   点击 "Register" 创建账号（例如 `user1`, `user2`）。
    *   分别登录这两个账号（建议使用浏览器的隐身模式或两个不同的浏览器）。

3.  **添加好友**：
    *   查看左上角头像旁的 **ID**。
    *   点击 "Friends" 标签页下的 "Add Friend"，输入对方的 ID 进行搜索并发送请求。
    *   另一方在 "Requests" 标签页接受请求（无需刷新页面，实时通知）。

4.  **实时聊天**：
    *   点击好友列表中的用户，开始实时聊天。
    *   聊天记录会自动保存，刷新页面后依然可见。

5.  **群组聊天**：
    *   点击 "Groups" 标签页 -> "Create Group"。
    *   输入群名称，并**至少勾选 2 位好友**（加上自己共 3 人）进行邀请。
    *   创建成功后，所有成员会自动加入群组，可以开始群聊。

6.  **个人信息编辑**：
    *   点击左上角头像或右上角图标，进入 "Edit Profile"。
    *   可以修改昵称、性别和头像链接。

---

## 📂 项目结构

```
WebChating/
├── backend/                # Java 后端项目
│   ├── src/                # 源代码
│   │   ├── controller/     # Servlet 控制器 (API)
│   │   ├── dao/            # 数据库访问层
│   │   ├── model/          # 数据模型
│   │   └── websocket/      # WebSocket 端点
│   ├── pom.xml             # Maven 配置
│   └── Dockerfile          # 后端容器构建文件
├── frontend/               # React 前端项目
│   ├── src/                # 源代码
│   │   ├── pages/          # 页面组件 (Chat, Login, etc.)
│   │   ├── store/          # 状态管理
│   │   └── App.tsx         # 路由配置
│   ├── package.json        # NPM 配置
│   └── vite.config.ts      # Vite 配置 (包含 API 代理)
├── database/
│   └── sql/
│       └── init.sql        # 数据库初始化脚本
└── docker-compose.yml      # Docker 编排文件
```

## 🔧 常见问题 (FAQ)

**Q: 为什么前端显示 "Network Error" 或接口请求失败？**
A: 请检查后端 Docker 容器是否正常运行 (`docker-compose ps`)。确保前端 `vite.config.ts` 中的代理配置正确指向了 `http://localhost:8080`。

**Q: 修改个人资料失败？**
A: 请确保昵称不超过 50 个字符。头像链接长度限制已解除（支持超长 URL）。

**Q: 创建群组失败，提示 "Group must have at least 3 members"？**
A: 创建群组时，您必须在 "Invite Friends" 下拉框中至少勾选 2 位好友。

**Q: 数据库连接失败？**
A: 检查 `backend/src/main/resources/application.properties` 中的数据库连接字符串。在 Docker 环境中，host 应为 `db` (服务名)。

**Q: 如何查看后端日志？**
A: 运行命令 `docker logs -f webchat_backend`。
