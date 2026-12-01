# EduMaster

面向教师的 AI 备课工作台。**前后端分离**：

- 本仓库 = 后端（Spring Boot 3 + Spring Security，纯 API，DeepSeek OpenAI 兼容接口），Demo 阶段不依赖数据库，教师账号保存在内存中。
- 前端 = 独立仓库 **[`edumaster-web`](https://github.com/NGHXBXX/edumaster-web)**（React + Vite + TypeScript）。

## 功能

- 教师登录校验，服务端 Session 保持登录状态
- 选择学科、教材版本、年级
- 输入知识点和教学目标
- 生成教学设计、试卷、随堂题
- 试卷和随堂题要求模型输出答案、解析和评分标准
- **结果可就地编辑**：生成后直接在页面改，再导出/复制，不用先下载
- **图形支持**：模型按需输出 SVG 代码块，前端渲染成矢量图（函数图像、几何图等）
- **课堂模式**：一键投大屏，支持黑/红/蓝/绿/黄五色笔迹批注、粗细、橡皮、撤销、清空，可打印/另存 PDF 留存板书
- DeepSeek API Key 只在服务端读取，不下发到浏览器

## 前端与启动

前端是独立仓库 [`edumaster-web`](https://github.com/NGHXBXX/edumaster-web)（React/Vite）。本后端只提供 `/api/**`，并在 `src/main/resources/static/` 同源托管前端的**构建产物**（该目录内容由脚本生成，不入库跟踪）。

两种跑法：

**方式一（推荐，最简单）：** 本仓库已带后端能力，前端构建产物需先同步进来再打包：

```bash
# 把前端仓库克隆到 web/ 并构建（或已有 web/dist 则跳过）
git clone https://github.com/NGHXBXX/edumaster-web.git web && (cd web && pnpm install && pnpm build)

./scripts/sync-frontend.sh --build   # 构建前端并同步到 static/
mvn -DskipTests package && java -jar target/edumaster-1.0-SNAPSHOT.jar
# 或者直接：./run-demo.sh（会自动同步 web/dist 并打包）
```

**方式二（前端开发热更新）：** 前后端分开跑，前端走 Vite 代理（同源，无需 CORS）：

```bash
# 终端 A：后端
mvn spring-boot:run
# 终端 B：前端（edumaster-web 仓库内）
pnpm dev   # http://localhost:5173，/api 代理到 127.0.0.1:8080
```

要临时换成自己的 Key，只需在启动前设置环境变量（运行时覆盖，不改任何文件、也不会落盘）：

```bash
export DEEPSEEK_API_KEY="你的 DeepSeek API Key"
```

> 仓库是**私有仓库**，内置的是演示专用 Key（额度独立，可随时在 DeepSeek 控制台吊销）。若将来要把仓库转为公开或分享给别人，请先把 Key 从 `application.yml` 中移除并吊销旧 Key。

打开 `http://localhost:8080`，演示账号为 `teacher / 123456`。

## 演示

最快方式：

```bash
./run-demo.sh                    # 默认 8080 端口，PORT=9090 ./run-demo.sh 可改端口
```

Key 已内置，无需额外配置。`run-demo.sh` 会自检 JDK 17、API Key、端口占用，jar 不存在时自动打包。完整的演示路线、话术、兜底预案见 [DEMO.md](DEMO.md)；已导出的样例成品放在 `demo-assets/`。

## Windows 免安装版（发给非技术用户）

对方电脑**不需要安装 Java**：安装包内置 JRE 17、Windows 启动器 exe 和中文字体。

```bash
./build-windows-package.sh      # 产物：dist/EduMaster-Windows.zip
```

对方只需：解压 → 双击 `EduMaster.exe` → 浏览器自动打开 <http://127.0.0.1:8080>。包内附 `使用说明.txt`（面向完全不懂电脑的用户，含防火墙/杀毒软件提示）。

构建依赖（脚本会提示缺什么）：

| 依赖 | 说明 |
|---|---|
| `target/edumaster-1.0-SNAPSHOT.jar` | `mvn -DskipTests package` 生成 |
| `dist/cache/jre-win-x64.zip` | Windows JRE 17 x64（Adoptium/Temurin） |
| `dist/cache/NotoSansSC.ttf` | PDF 中文字体（Noto Sans SC，OFL 授权），缺失时脚本自动下载 |
| `.toolchain/goroot` | Go 工具链，用于交叉编译启动器 exe |

> ⚠ 安装包内置了演示专用 Key（写在 jar 内的 `application.yml`，全项目唯一位置）。只发给可信的人；Key 可随时在 DeepSeek 控制台吊销。

启动器源码在 `launcher/`（Go，约 160 行）：自动挑选空闲端口、只监听 127.0.0.1（避免 Windows 防火墙弹窗）、等待服务就绪后再打开浏览器、自动指定 PDF 中文字体。


## 关于模型账号登录

DeepSeek 网页账号密码不能作为业务系统的登录凭证直接提交，也不应由本项目代存。DeepSeek 模型调用使用 API Key。当前实现采用标准的两层认证：

1. 教师通过 EduMaster 自己的账号登录系统。
2. EduMaster 服务端使用管理员配置的 `DEEPSEEK_API_KEY` 调用 DeepSeek 模型。

这样浏览器拿不到 API Key，也不会收集 DeepSeek 账号密码。当前代码保留的是 EduMaster 自己的教师登录，不是 DeepSeek 网页账号登录。
