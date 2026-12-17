# 智能会议系统（Smart Meeting System）

武汉商学院 2024 级《面向对象程序设计》期末综合实训项目

- 项目名称：智能会议系统
- 项目小组：组长 姚世雄（角色A）、研发工程师 闫泽韬（角色B）、测试工程师 向标（角色C）
- 项目周期：2026-12-11 ~ 2026-12-18
- GitHub 仓库：<https://github.com/2927889968y-lgtm/smart-meeting>
- 默认分支：`main`

## 项目成员与分工

| 角色 | 姓名 | GitHub 账号 | 主要职责 |
| ---- | ---- | ---- | ---- |
| 组长（角色A） | 姚世雄 | `2927889968y-lgtm` | 需求分析与项目计划，总体架构与设计图，注册/登录/充值/主工作台/纪要查询等核心业务，Git/GitHub 仓库管理，周例会组织，报告/PPT/答辩统筹 |
| 研发工程师（角色B） | 闫泽韬 | `sensei11451` | 开发环境与数据库配置，FFmpeg 录制与屏幕共享、摄像头开关与实时预览、Whisper 转写封装、DAO 持久化与联调，BUG-001～004 修复与回归测试 |
| 测试工程师（角色C） | 向标 | `arisa41` | 测试策略与 25 条测试用例设计，自动化测试与界面验收执行，缺陷记录与跟踪，回归测试与测试日志汇总 |

## 一、功能模块

| 序号 | 模块 | 说明 |
| ---- | ---- | ---- |
| 1 | 会议注册 | 会员名称、联系方式、用户类型、密码提交到 MySQL；会员开始时间=注册时刻、结束时间=注册时刻+7天体验期、创建时间一并入库 |
| 2 | 登录 | 会员名称或手机号 + 密码登录后端会议系统主界面，密码 SHA-256 加密存储 |
| 3 | 会议模块 | FFmpeg DirectShow 采集摄像头+麦克风录制 MP4；支持“开启 / 关闭摄像头”独立开关与同一路摄像头实时预览；屏幕共享由 FFmpeg gdigrab 录制并叠加 JavaFX Robot 实时预览；JavaFX 实现会议倒计时；会议结束后自动保存视频/屏幕录制文件，分段视频自动无损拼接 |
| 4 | 会员功能 | 会员充值：月会员 30 天（¥30）、季度会员 90 天（¥88）、年会员 120 天（¥128）；模拟在线支付（微信/支付宝），生成充值订单并顺延会员到期时间 |
| 5 | 会议纪要 | 会议结束后 FFmpeg 提取 16kHz 单声道 WAV，Whisper（whisper.cpp + ggml-small-q5_1 模型）转写为简体中文纪要，写入 MySQL `minutes` 表并保存 TXT 文本 |
| 6 | 纪要查询 | 按关键字模糊查询纪要标题/正文，LIKE 通配符已转义；支持查看纪要详情；支持导入录音/视频离线生成纪要 |

## 二、技术栈

- 开发语言：Java 17（Temurin）
- 界面：JavaFX 17.0.13（纯 Java 代码构建界面 + CSS 主题）
- 构建：Maven 3.9.5
- 数据库：MySQL 8.0.46（项目独立实例，端口 3307，库名 `smart_meeting`）
- 音视频：FFmpeg 9.0.2 essentials（DirectShow 采集、gdigrab 屏幕采集、H.264/AAC 编码、WAV 提取）
- AI 转写：Whisper OpenAI 开源模型（whisper.cpp v1.8.2 运行时，ggml-small-q5_1 模型，OpenCC 繁转简 + 领域热词纠错）
- 源码管理：Git 2.56.1 + GitHub 远程仓库（原 SVN r1~r6 历史已按原时间/说明/作者迁移为 Git 提交）
- 测试：JUnit 5 自动化测试（16 项）+ JavaFX 演示/验收脚本（`DemoDriver`，`--demo=xxx`）截图

## 三、目录结构

```
smart-meeting/
├─ pom.xml
├─ db/schema.sql                数据库建库建表脚本
├─ scripts/
│  ├─ start-mysql.ps1           启动项目 MySQL 实例（3307）
│  └─ run.ps1                   一键启动系统（可选 -Demo 参数）
├─ src/main/java/com/smartmeeting/
│  ├─ App.java                  程序入口与场景切换
│  ├─ config/                   配置加载（支持 SM_RUNTIME 环境变量）
│  ├─ entity/                   实体类与套餐枚举
│  ├─ dao/                      数据访问层（JDBC）
│  ├─ service/                  业务层（会员/会议/纪要/FFmpeg/Whisper）
│  └─ ui/                       JavaFX 界面（登录/注册/主界面/会议室/会员中心/纪要/验收脚本）
├─ src/main/resources/          app.properties、app.css、db/schema.sql
├─ src/test/java/               JUnit 5 测试用例
├─ docs/                        实训报告、项目管理与测试文档、周例会记录、答辩 PPT、测试与 Git 日志
├─ figures/                     6 张设计图（架构/类图/用例/时序/网络图/甘特图）
├─ screenshots/                 12 张真实运行截图
└─ runtime/                     运行环境（不入库，按下方说明准备或通过 SM_RUNTIME 指向）
```

## 四、环境要求与复现步骤

### 4.1 软件版本

| 组件 | 版本 | 说明 |
| ---- | ---- | ---- |
| JDK | 17（Temurin） | `java -version` 应为 17 |
| Maven | 3.9.5 | `mvn -version` |
| MySQL | 8.0.46 | 需要 `mysqld.exe` / `mysqladmin.exe`；默认未加入 PATH 时设置 `SM_MYSQL_BIN` |
| FFmpeg | 9.0.2 essentials | 放入 `runtime/ffmpeg/ffmpeg.exe` |
| whisper.cpp | 1.8.2 | `whisper-cli.exe` 及 DLL 放入 `runtime/whisper/Release/` |
| Whisper 模型 | ggml-small-q5_1 | `runtime/whisper/models/ggml-small-q5_1.bin`（约 181MB）；可选备用 `ggml-base.bin` |
| Git | 2.56.1 | 仅获取源码时需要 |

### 4.2 runtime 目录布局

Git 仓库不包含大体积二进制文件（FFmpeg、Whisper 模型、MySQL 数据），请准备如下目录，或直接使用原项目 `D:\doubaowork\面向对象\2026-12-11_智能会议系统\runtime`：

```
runtime/
├─ ffmpeg/ffmpeg.exe
├─ whisper/
│  ├─ Release/whisper-cli.exe + *.dll
│  └─ models/ggml-small-q5_1.bin、ggml-base.bin
├─ media/{recordings,audio,minutes}/
└─ mysql/{my.ini,data}/
```

获取方式（网络受限时可用镜像）：

- **GitHub Release 离线运行包（推荐）**：<https://github.com/2927889968y-lgtm/smart-meeting/releases/tag/v1.0.0>
  - 直接下载：`smart-meeting-runtime-win-x64.zip`（约 369 MB）
  - SHA-256：`A21D06DFCAE21A83215ECA6BEAA24FC1B9EE5660F78DE2A15F0E78BCABE97199`
  - 包内包含：`runtime/ffmpeg`、`runtime/whisper`（含 `ggml-small-q5_1.bin` 模型）、`runtime/media`（含样例录音 `test/meeting_sample.wav`）、`runtime/mysql/data`（干净停库后打包的 `smart_meeting` 演示数据）以及 `runtime/mysql/my.ini.example`。
  - 说明：Release 仅提供 runtime 离线资源，不包含 JDK、Maven、MySQL 服务端程序；目标机仍需安装 JDK 17、Maven 3.9.5、MySQL 8.0；建议把仓库放在纯英文路径（如 `D:\smart-meeting`），避免 MySQL 在中文路径下启动失败。
  - 使用步骤：

```powershell
# 1) 将仓库克隆到纯英文路径，并把 smart-meeting-runtime-win-x64.zip 解压到仓库根目录
#    解压后应存在：runtime\ffmpeg\ffmpeg.exe、runtime\whisper\Release\whisper-cli.exe
cd D:\smart-meeting

# 2) 按本机实际路径生成 runtime\mysql\my.ini（把 MYSQL_HOME 改为本机 MySQL 8.0 安装目录）
$mysqlHome = "C:\Program Files\MySQL\MySQL Server 8.0"
$rt = (Join-Path (Get-Location) "runtime").Replace('\', '/')
$tpl = Get-Content runtime\mysql\my.ini.example -Raw
$tpl = $tpl.Replace('<MYSQL_HOME>', $mysqlHome.Replace('\', '/')).Replace('<RUNTIME_ASCII>', $rt)
$tpl | Set-Content runtime\mysql\my.ini -Encoding ascii

# 3) 启动项目 MySQL 与系统（如 MySQL 不在默认目录，先设置 SM_MYSQL_BIN）
$env:SM_RUNTIME = Join-Path (Get-Location) "runtime"
powershell -ExecutionPolicy Bypass -File scripts\start-mysql.ps1
powershell -ExecutionPolicy Bypass -File scripts\run.ps1
```

- FFmpeg Windows essentials：<https://www.gyan.dev/ffmpeg/builds/>；备选：`python -m pip download imageio-ffmpeg` 后从 wheel 中提取 `ffmpeg.exe`。
- whisper.cpp Windows 预编译包：<https://github.com/ggml-org/whisper.cpp/releases>（v1.8.2）。
- Whisper 模型：<https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin>（原始地址 huggingface.co 直连可能超时）。
- MySQL 8.0：<https://dev.mysql.com/downloads/mysql/>。项目 MySQL 使用独立数据目录与 3307 端口，`root` 为空密码仅用于本机演示。

首次在新机器部署 MySQL 实例（若已有可用实例可跳过）：

```powershell
# 将 runtime 放在 ASCII 路径（示例 D:\doubaowork\runtime\sm_runtime），避免中文路径导致 mysqld 启动失败
$env:SM_RUNTIME = "D:\doubaowork\runtime\sm_runtime"
$mysqlHome = "C:\Program Files\MySQL\MySQL Server 8.0"   # 按实际安装位置修改
$mysqlBin  = Join-Path $mysqlHome "bin"
$rt = $env:SM_RUNTIME -replace '\\','/'
New-Item -ItemType Directory -Force "$env:SM_RUNTIME\mysql\data","$env:SM_RUNTIME\mysql" | Out-Null
@"
[mysqld]
basedir=$mysqlHome
datadir=$rt/mysql/data
port=3307
character-set-server=utf8mb4
authentication_policy=mysql_native_password
[client]
port=3307
default-character-set=utf8mb4
"@ | Set-Content -Encoding ascii "$env:SM_RUNTIME\mysql\my.ini"
& "$mysqlBin\mysqld.exe" --initialize-insecure --console "--basedir=$mysqlHome" "--datadir=$env:SM_RUNTIME\mysql\data"
```

模板同时保存在仓库 `db/my.ini.example`。初始化（`--initialize-insecure`）只需执行一次；之后 `scripts\start-mysql.ps1` 会按 `my.ini` 启动 3307 实例，首次运行程序自动创建 `smart_meeting` 库与四张表。

### 4.3 配置 runtime 路径

程序按以下优先级定位 runtime，无需修改 `app.properties`：

1. JVM 参数 `-Dsm.runtime=<runtime 绝对路径>`
2. 环境变量 `SM_RUNTIME`
3. 当前仓库目录下 `./runtime` 或上级目录 `../runtime`
4. 原项目固定路径 `D:\doubaowork\面向对象\2026-12-11_智能会议系统\runtime`

PowerShell 示例：

```powershell
git clone https://github.com/2927889968y-lgtm/smart-meeting.git
cd smart-meeting
$env:SM_RUNTIME = "D:\doubaowork\面向对象\2026-12-11_智能会议系统\runtime"   # 或把 runtime 放到当前目录则无需设置
```

如果 MySQL 不在 `D:\MySQL\MySQL Server 8.0\bin` 或 PATH 中：

```powershell
$env:SM_MYSQL_BIN = "C:\Program Files\MySQL\MySQL Server 8.0\bin"
```

### 4.4 启动数据库、测试与运行

```powershell
# 1) 启动项目 MySQL 实例（端口 3307，幂等）
powershell -ExecutionPolicy Bypass -File scripts\start-mysql.ps1

# 2) 运行 JUnit 5 自动化测试（期望 Tests run: 16, Failures: 0, Errors: 0, BUILD SUCCESS）
mvn test

# 3) 启动 JavaFX 桌面系统（首次启动自动建库建表）
powershell -ExecutionPolicy Bypass -File scripts\run.ps1

# 4) 验收脚本模式（自动填写界面并输出截图到 ../screenshots）
powershell -ExecutionPolicy Bypass -File scripts\run.ps1 -Demo login
```

`-Demo` 可选值：`seed / login / login_error / register / main / start_dialog / meeting / camera_toggle / minutes_import / minutes_search / minutes_search_empty / recharge_pay / recharge_done`。

### 4.5 测试账号（初始化脚本 `--demo=seed` 创建）

| 会员名称 | 手机号 | 密码 | 用户类型 | 会员状态 |
| -------- | ------ | ---- | -------- | -------- |
| 姚世雄 | 13800000001 | 123456 | 企业用户 | 体验7天 + 年会员120天 |
| 闫泽韬 | 13037162324 | 123456 | 个人用户 | 体验会员7天 |
| 向标 | 13800000003 | 123456 | 个人用户 | 体验会员7天 |

## 五、复现验收清单

1. `mvn test`：16 项 JUnit 全部通过。
2. `--demo=login`：生成登录截图，主界面显示会员信息。
3. `--demo=register`：新会员写入 `member` 表（7 天体验期）。
4. `--demo=recharge_pay` / `recharge_done`：生成充值订单并顺延到期时间。
5. `--demo=minutes_import`：用样例录音跑通 Whisper 转写并写入 `minutes` 表。
6. `--demo=minutes_search`：关键字“会员”命中 2 条纪要。
7. FFmpeg 实机录制需本机有摄像头/麦克风；若麦克风采集为数字静音，系统会提示改用“导入录音生成纪要”。

## 六、Git 版本管理

- 远程仓库：<https://github.com/2927889968y-lgtm/smart-meeting>（公开）
- 提交历史保留原 SVN r1~r6 的提交时间、说明与作者标识，之后为 Git 切换与文档更新提交。
- 常用命令：

```powershell
git log --oneline --decorate --graph
git log --stat
git status
git pull
```

提交说明约定：`feat:` 功能、`fix:` 缺陷修复、`docs:` 文档图表、`chore:` 工程配置。

## 七、文档与设计图

- 实训报告：`docs/智能会议系统-期末实训报告.docx`
- 项目管理与测试文档：`docs/项目管理计划与测试文档.docx`
- 周例会记录（两次）：`docs/小组周例会会议记录*.docx`
- 答辩汇报 PPT：`docs/智能会议系统-答辩汇报.pptx`
- 设计图：`figures/`；运行截图：`screenshots/`

## 八、已知限制

- 本机麦克风硬件采集为数字静音，纪要演示使用“导入录音生成纪要”入口验证真实 Whisper 链路。
- 会员支付为模拟支付，不接入真实支付 API。
- 屏幕共享为单机 gdigrab 录制 + JavaFX Robot 预览，未实现 WebRTC 多端实时。
- 语音转写使用本地 whisper.cpp 运行 OpenAI Whisper 模型，未调用云端 OpenAI API。