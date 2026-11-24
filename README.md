# EduMaster

面向教师的 AI 备课工作台，使用 Spring Boot 3、Spring Security 和 DeepSeek OpenAI 兼容接口。Demo 阶段不依赖数据库，教师账号保存在内存中。

## 功能

- 教师登录校验，服务端 Session 保持登录状态
- 选择学科、教材版本、年级
- 输入知识点和教学目标
- 生成教案、试卷、随堂题
- 试卷和随堂题要求模型输出答案、解析和评分标准
- DeepSeek API Key 只在服务端读取，不下发到浏览器

## 启动

需要 JDK 17 和 Maven。**演示专用 Key 已内置为默认值**，克隆后直接能跑；要换成自己的 Key，用下面任一方式覆盖（优先级高于内置默认值）：

```bash
# 方式一：环境变量
export DEEPSEEK_API_KEY="你的 DeepSeek API Key"

# 方式二：本地配置文件（local.yml 已被 .gitignore 忽略）
cp local.yml.example local.yml   # 然后填入真实 Key

mvn spring-boot:run
# 或者
mvn -DskipTests package && java -jar target/edumaster-1.0-SNAPSHOT.jar
```

`src/main/resources/application.yml` 通过 `optional:file:./local.yml` 引入本地配置，因此 `local.yml` 需放在项目根目录。

> 仓库是**私有仓库**，内置的是演示专用 Key（额度独立，可随时在 DeepSeek 控制台吊销）。若将来要把仓库转为公开或分享给别人，请先移除代码中的 Key 并吊销旧 Key。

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

> ⚠ 安装包内置了演示专用 Key（`application.yml` 默认值 + `local.yml`），解压后可见。只发给可信的人；Key 可随时在 DeepSeek 控制台吊销。

启动器源码在 `launcher/`（Go，约 160 行）：自动挑选空闲端口、只监听 127.0.0.1（避免 Windows 防火墙弹窗）、等待服务就绪后再打开浏览器、自动指定 PDF 中文字体。


## 关于模型账号登录

DeepSeek 网页账号密码不能作为业务系统的登录凭证直接提交，也不应由本项目代存。DeepSeek 模型调用使用 API Key。当前实现采用标准的两层认证：

1. 教师通过 EduMaster 自己的账号登录系统。
2. EduMaster 服务端使用管理员配置的 `DEEPSEEK_API_KEY` 调用 DeepSeek 模型。

这样浏览器拿不到 API Key，也不会收集 DeepSeek 账号密码。当前代码保留的是 EduMaster 自己的教师登录，不是 DeepSeek 网页账号登录。
