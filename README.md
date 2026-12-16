# 智能会议系统（Smart Meeting System）

武汉商学院 2024 级《面向对象程序设计》期末综合实训项目
- 项目名称：智能会议系统
- 项目小组：组长 姚世雄（角色A）、研发工程师 闫泽韬（角色B）、测试工程师 向标（角色C）
- 项目周期：2026-12-11 ~ 2026-12-18

## 一、功能模块

| 序号 | 模块 | 说明 |
| ---- | ---- | ---- |
| 1 | 会议注册 | 会员名称、联系方式、用户类型、密码提交到 MySQL；会员开始时间=注册时刻、结束时间=注册时刻+7天体验期、创建时间一并入库 |
| 2 | 登录 | 会员名称或手机号 + 密码登录后端会议系统主界面，密码 SHA-256 加密存储 |
| 3 | 会议模块 | FFmpeg DirectShow 采集摄像头+麦克风录制 MP4；屏幕共享由 FFmpeg gdigrab 录制并叠加 JavaFX Robot 实时预览；JavaFX 实现会议倒计时；会议结束后自动保存视频/屏幕录制文件 |
| 4 | 会员功能 | 会员充值：月会员 30 天（¥30）、季度会员 90 天（¥88）、年会员 120 天（¥128）；模拟在线支付（微信/支付宝/银行卡），生成充值订单并顺延会员到期时间 |
| 5 | 会议纪要 | 会议结束后 FFmpeg 提取 16kHz 单声道 WAV，Whisper（whisper.cpp + ggml-small-q5_1 模型）转写为简体中文纪要，写入 MySQL `minutes` 表并保存 TXT 文本 |
| 6 | 纪要查询 | 按关键字模糊查询纪要标题/正文，LIKE 通配符已转义；支持查看纪要详情；支持导入录音/视频离线生成纪要 |

## 二、技术栈

- 开发语言：Java 17（面向对象语言）
- 界面：JavaFX 17.0.13（纯 Java 代码构建界面 + CSS 主题）
- 构建：Maven 3.9.5
- 数据库：MySQL 8.0.46（项目独立实例，端口 3307，数据目录映射至 `runtime/mysql`）
- 音视频：FFmpeg 9.0.2 essentials（摄像头/麦克风 DirectShow 采集、gdigrab 屏幕采集、H.264/AAC 编码、WAV 提取）
- AI 转写：Whisper OpenAI 开源模型（whisper.cpp v1.8.2 运行时，ggml-small-q5_1 模型，OpenCC 繁转简 + 领域热词纠错）
- 源码管理：Apache Subversion（SlikSVN 1.14.2 客户端，本地仓库 `svn-repo`，工作副本 `smart-meeting`）
- 测试：JUnit 5 自动化测试（16 项）+ JavaFX 演示/验收脚本（`DemoDriver`，`--demo=xxx`）截图

## 三、目录结构

```
2026-12-11_智能会议系统/
├─ smart-meeting/            SVN 工作副本（trunk）
│  ├─ pom.xml
│  ├─ db/schema.sql          数据库建库建表脚本
│  ├─ src/main/java/com/smartmeeting/
│  │  ├─ App.java            程序入口与场景切换
│  │  ├─ config/             配置加载
│  │  ├─ entity/             实体类与套餐枚举
│  │  ├─ dao/                数据访问层（JDBC）
│  │  ├─ service/            业务层（会员/会议/纪要/FFmpeg/Whisper）
│  │  └─ ui/                 JavaFX 界面（登录/注册/主界面/会议室/会员中心/纪要/验收脚本）
│  ├─ src/main/resources/    app.properties、app.css、db/schema.sql
│  └─ src/test/java/          JUnit 5 测试用例
├─ runtime/                  运行环境（FFmpeg、Whisper 及模型、MySQL 数据、录制产物）
├─ svn-repo/                 本地 SVN 仓库
├─ screenshots/              系统运行截图
├─ figures/                  设计图（架构图、类图、用例图、时序图、网络图、甘特图）
└─ docs/                     实训报告、设计说明、测试用例、会议纪要等
```

## 四、运行说明

1. 启动项目 MySQL 实例（端口 3307）：
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\start-mysql.ps1
   ```
2. 启动系统（首次运行会自动建库建表）：
   ```powershell
   cd smart-meeting
   mvn javafx:run
   ```
   或直接执行 `scripts\run.ps1`。
3. 演示/验收自动截图（可选）：
   ```powershell
   mvn javafx:run "-Djavafx.args=--demo=login"
   ```
   可选值：`seed / login / login_error / register / main / start_dialog / meeting / minutes_import / minutes_search / minutes_search_empty / recharge_pay / recharge_done`。

### 测试账号（初始化脚本 `--demo=seed` 创建）

| 会员名称 | 手机号 | 密码 | 用户类型 | 会员状态 |
| -------- | ------ | ---- | -------- | -------- |
| 姚世雄 | 13800000001 | 123456 | 企业用户 | 体验7天 + 年会员120天 |
| 闫泽韬 | 13800000002 | 123456 | 个人用户 | 体验会员7天 |
| 向标 | 13800000003 | 123456 | 个人用户 | 体验会员7天 |

## 五、测试

```powershell
cd smart-meeting
mvn test
```
当前版本 16 项测试全部通过（会员 8 项、会议/纪要 6 项、转写后处理 2 项）。

## 六、环境路径（`src/main/resources/app.properties`）

配置中已写入本机绝对路径；若迁移目录，只需修改 `app.properties` 中 `ffmpeg`、`whisper.dir`、`whisper.model`、`media.dir` 与 `db.url` 即可。