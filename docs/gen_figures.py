# -*- coding: utf-8 -*-
"""生成智能会议系统全部设计图（架构图、类图、用例图、时序图、网络图、甘特图）。"""
import os
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib import font_manager
from matplotlib.patches import FancyBboxPatch, FancyArrowPatch, Ellipse, Rectangle, Polygon
from matplotlib.lines import Line2D

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "figures")
os.makedirs(OUT, exist_ok=True)

for fp in [r"C:\Windows\Fonts\msyh.ttc", r"C:\Windows\Fonts\msyhbd.ttc", r"C:\Windows\Fonts\simhei.ttf"]:
    if os.path.exists(fp):
        font_manager.fontManager.addfont(fp)
plt.rcParams["font.sans-serif"] = ["Microsoft YaHei", "SimHei"]
plt.rcParams["axes.unicode_minus"] = False

NAVY = "#0F172A"; BLUE = "#2563EB"; SKY = "#0EA5E9"; LIGHT = "#EFF6FF"
GREEN = "#16A34A"; GREEN_L = "#DCFCE7"; AMBER = "#D97706"; AMBER_L = "#FEF3C7"
RED = "#DC2626"; RED_L = "#FEE2E2"; GRAY = "#64748B"; GRAY_L = "#F1F5F9"
TEAL = "#0D9488"; TEAL_L = "#CCFBF1"; PURPLE = "#7C3AED"; PURPLE_L = "#EDE9FE"
BORDER = "#CBD5E1"


def canvas(w, h, xlim=None, ylim=None):
    fig, ax = plt.subplots(figsize=(w, h), dpi=180)
    ax.set_xlim(*(xlim or (0, 100)))
    ax.set_ylim(*(ylim or (0, 100)))
    ax.axis("off")
    fig.patch.set_facecolor("white")
    return fig, ax


def rbox(ax, x, y, w, h, fc="white", ec=BORDER, lw=1.2, r=1.2, z=2, ls="-"):
    p = FancyBboxPatch((x, y), w, h, boxstyle=f"round,pad=0,rounding_size={r}",
                       fc=fc, ec=ec, lw=lw, zorder=z, linestyle=ls)
    ax.add_patch(p)
    return p


def arrow(ax, p1, p2, color=GRAY, lw=1.4, style="-|>", ls="-", rad=0.0, z=3, ms=10):
    a = FancyArrowPatch(p1, p2, arrowstyle=style, mutation_scale=ms, color=color, lw=lw,
                        linestyle=ls, connectionstyle=f"arc3,rad={rad}", zorder=z, shrinkA=1, shrinkB=1)
    ax.add_patch(a)


def title(ax, text, sub=None, x=50, y=97):
    ax.text(x, y, text, ha="center", va="top", fontsize=21, fontweight="bold", color=NAVY)
    if sub:
        ax.text(x, y - 4.6, sub, ha="center", va="top", fontsize=10.5, color=GRAY)


# ============================================================
# 图1 系统总体架构图
# ============================================================
def fig_architecture():
    fig, ax = canvas(15, 9.4)
    title(ax, "智能会议系统总体架构图", "表现层（JavaFX 17）→ 业务逻辑层 → 数据访问层（JDBC）→ 数据与外部服务层")

    layers = [
        # y, h, name, bg, edge, text color, items [(title, sub)]
        (73.0, 17.0, "表现层\nUI", "#F8FBFF", BLUE, BLUE, [
            ("LoginView\n登录界面", "账号/密码登录"),
            ("RegisterView\n会员注册", "名称/电话/类型/时间"),
            ("MainView\n主工作台", "会议/录制/纪要/会员"),
            ("MeetingRoomView\n会议室", "摄像头/麦克风/共享/独立录制"),
            ("RecordingView\n音视频录制", "录制文件管理/播放/删除"),
            ("MemberView\n会员中心", "套餐/模拟支付/订单"),
            ("MinutesView\n会议纪要", "检索/重置/清空/导入"),
        ]),
        (49.0, 19.0, "业务逻辑层\nService", "#F5FBF8", GREEN, GREEN, [
            ("MemberService", "注册校验 · 登录认证\nSHA-256 · 会员充值顺延"),
            ("MeetingService", "开始会议 · 结束会议\n会议记录持久化"),
            ("MinutesService", "Whisper 纪要生成/查询\n纪要入库 + TXT + 清空"),
            ("RecordingService", "录制文件扫描/统计\n录制目录安全管理"),
            ("FfmpegService", "设备探测 · 音视频录制\n屏幕录制/音频提取"),
            ("WhisperService", "whisper.cpp 转写\nOpenCC 繁转简 + 热词纠错"),
        ]),
        (27.5, 16.5, "数据访问层\nDAO", "#FFFBF0", AMBER, AMBER, [
            ("MemberDao", "INSERT / findByAccount\nupdateMembership"),
            ("MeetingDao", "insert / updateEnd\nfindById / findByHost"),
            ("MinutesDao", "insert / searchByKeyword\ndeleteAll / 通配符转义"),
            ("OrderDao", "insert / findByMember\n充值订单查询"),
            ("DBUtil", "JDBC 连接管理\nschema.sql 自动建库建表"),
        ]),
        (5.5, 17.0, "数据与外部服务层\nInfrastructure", "#FAF7FF", PURPLE, PURPLE, [
            ("MySQL 8.0.46", "smart_meeting 数据库\n端口 3307 · utf8mb4"),
            ("FFmpeg 9.0.2", "dshow 摄像头/麦克风\ngdigrab 桌面 · libx264/aac"),
            ("Whisper.cpp 1.8.2", "ggml-small-q5_1 模型\n本地离线中文语音转写"),
            ("JavaFX Robot", "屏幕共享实时预览\nTimeline 倒计时"),
            ("Git / GitHub", "Git 2.56.1 版本管理\n源码/文档提交与公开托管"),
        ]),
    ]

    for y, h, name, bg, ec, tc, items in layers:
        rbox(ax, 2, y, 96, h, fc=bg, ec=ec, lw=1.5, r=1.6)
        rbox(ax, 3.2, y + 1.5, 10.5, h - 3, fc=ec, ec=ec, r=1.2)
        ax.text(8.45, y + h / 2, name, ha="center", va="center", color="white",
                fontsize=12.5 if max(len(s) for s in name.split("\n")) <= 6 else 10.0,
                fontweight="bold", linespacing=1.5)
        n = len(items)
        left, right, gap = 15.5, 97.0, 1.6
        bw = (right - left - gap * (n - 1)) / n
        title_fs = 9.8 if n <= 6 else 8.4
        sub_fs = 7.8 if n <= 6 else 6.9
        for i, (t, sub) in enumerate(items):
            x = left + i * (bw + gap)
            rbox(ax, x, y + 2.0, bw, h - 4.0, fc="white", ec=ec, lw=1.0, r=1.0)
            ax.text(x + bw / 2, y + h - 5.4, t, ha="center", va="center", fontsize=title_fs,
                    fontweight="bold", color=NAVY)
            ax.text(x + bw / 2, y + 5.6, sub, ha="center", va="center", fontsize=sub_fs, color=GRAY, linespacing=1.45)

    # 层间箭头
    for y1, y2, label in [(73.0, 68.0, "调用业务服务"), (49.0, 44.0, "DAO 数据访问"), (27.5, 22.5, "JDBC / ProcessBuilder / 文件 I/O")]:
        arrow(ax, (50, y1), (50, y2 + 0.4), color=BLUE, lw=2.2, ms=16)
        ax.text(51.2, (y1 + y2) / 2, "▼ " + label, ha="left", va="center", fontsize=9.2, color=BLUE, fontweight="bold")
    fig.savefig(os.path.join(OUT, "01_系统总体架构图.png"), bbox_inches="tight", facecolor="white")
    plt.close(fig)


# ============================================================
# 图2 UML 类图
# ============================================================
def fig_class():
    fig, ax = canvas(24, 17.2, (0, 24), (0, 17.2))
    ROW = 0.215

    def cls(x, y, w, name, stereo, attrs, methods, color=BLUE, bg="#F8FBFF"):
        lines = []
        if stereo:
            lines.append(stereo)
        head_h = 0.55 if not stereo else 0.52
        attr_h = ROW * max(len(attrs), 1) + 0.16
        meth_h = ROW * max(len(methods), 1) + 0.16
        h = 0.36 + head_h + attr_h + meth_h
        rbox(ax, x, y - h, w, h, fc="white", ec=color, lw=1.4, r=0.12)
        # 类名栏
        ax.add_patch(Rectangle((x, y - 0.36 - head_h), w, head_h, fc=bg, ec="none", zorder=3))
        cy = y - 0.36 - head_h / 2
        if stereo:
            ax.text(x + w / 2, cy + 0.11, stereo, ha="center", va="center", fontsize=7.4, color=GRAY, style="italic")
            ax.text(x + w / 2, cy - 0.11, name, ha="center", va="center", fontsize=10.2, fontweight="bold", color=NAVY)
        else:
            ax.text(x + w / 2, cy, name, ha="center", va="center", fontsize=10.5, fontweight="bold", color=NAVY)
        ax.plot([x, x + w], [y - 0.36 - head_h, y - 0.36 - head_h], color=color, lw=1.0, zorder=4)
        y2 = y - 0.36 - head_h
        ax.plot([x, x + w], [y2 - attr_h, y2 - attr_h], color=color, lw=1.0, zorder=4)
        for i, a in enumerate(attrs):
            ax.text(x + 0.12, y2 - 0.13 - i * ROW, a, ha="left", va="center", fontsize=7.2, color="#334155")
        for i, m in enumerate(methods):
            ax.text(x + 0.12, y2 - attr_h - 0.13 - i * ROW, m, ha="left", va="center", fontsize=7.2, color="#1D4ED8")
        return y - h

    # 列标题
    cols = [(0.3, 4.9, "表现层（JavaFX 视图）", BLUE, "#DBEAFE"),
            (6.0, 5.4, "业务逻辑层（Service / 外部工具封装）", GREEN, "#DCFCE7"),
            (12.2, 4.9, "数据访问层（DAO）", AMBER, "#FEF3C7"),
            (17.9, 5.8, "实体层（Entity）", PURPLE, "#EDE9FE")]
    for x, w, t, c, bg in cols:
        rbox(ax, x, 15.55, w, 0.52, fc=bg, ec=c, lw=1.2, r=0.12)
        ax.text(x + w / 2, 15.81, t, ha="center", va="center", fontsize=9.6, fontweight="bold", color=c)

    # 表现层
    cls(0.3, 15.2, 4.9, "App", None, ["- stage : Stage", "- currentMember : Member", "- pendingMinutesId : int"],
        ["+ start(Stage) : void", "+ showLogin(String) : void", "+ showMain(String) : void", "+ openMeetingRoom(Meeting,int) : void"], BLUE)
    cls(0.3, 12.32, 4.9, "LoginView / RegisterView", None, ["- accountField, passwordField : TextField", "- nameField, phoneField : TextField"],
        ["+ doLogin() : void", "+ doRegister() : void"], BLUE)
    cls(0.3, 10.10, 4.9, "MainView", None, ["- contentPane : StackPane", "- recordingView : RecordingView", "- minutesView / memberView"],
        ["+ showPage(String) : void", "+ openStartOverlay() : void", "+ doStartMeeting() : void"], BLUE)
    cls(0.3, 7.45, 4.9, "MeetingRoomView / RecordingView", None, ["- meeting : Meeting / - recording items : ObservableList", "- manualModeBox : ComboBox / - recordFile : Path", "- remaining, elapsed : int / - manualTimer : Timeline"],
        ["+ toggleCamera() / toggleMic() : void", "+ toggleManualRecording() / endMeeting() : void", "+ RecordingView: reload() / play / delete / openDir"], BLUE)
    cls(0.3, 4.80, 4.9, "MemberView / MinutesView", None, ["- selectedPlan : MembershipPlan", "- items : ObservableList<MeetingMinutes>"],
        ["+ openPayment / doPay / doSearch / doImport", "+ resetQuery() / doClearAll() : void"], BLUE)
    cls(0.3, 2.15, 4.9, "DemoDriver", None, ["（验收脚本，--demo=xxx 驱动真实界面）"],
        ["+ run(String) : void", "+ snapshot(String) : void"], GRAY, "#F8FAFC")

    # 业务逻辑层
    cls(6.0, 15.2, 5.4, "MemberService", None, ["- memberDao : MemberDao", "- orderDao : OrderDao", "+ TRIAL_DAYS = 7"],
        ["+ register(name,phone,type,pwd,confirm) : Member", "+ login(account,password) : Member", "+ recharge(memberId,plan,method) : Member", "+ hash(raw) : String"], GREEN, "#F0FDF4")
    cls(6.0, 12.05, 5.4, "MeetingService", None, ["- meetingDao : MeetingDao"],
        ["+ startMeeting(title,host) : Meeting", "+ endMeeting(m,duration,video,screen,audio): Meeting", "+ listByHost(hostId) : List<Meeting>"], GREEN, "#F0FDF4")
    cls(6.0, 9.45, 5.4, "MinutesService", None, ["- minutesDao, meetingDao : Dao", "- ffmpegService : FfmpegService", "- whisperService : WhisperService"],
        ["+ generateFromMeeting(meeting,video) : MeetingMinutes", "+ importAudio(host,title,file) : MeetingMinutes", "+ search(keyword) : List<MeetingMinutes>", "+ clearAll() : int"], GREEN, "#F0FDF4")
    cls(6.0, 6.65, 5.4, "FfmpegService", None, ["- recordProcess, screenProcess : Process", "record DeviceInfo(videos, audios)"],
        ["+ detectDevices() : DeviceInfo", "+ startRecording() / startAudioRecording()", "+ startScreenRecording() / stopRecording()", "+ extractWav(in,out) / toWav(source,wav)"], GREEN, "#F0FDF4")
    cls(6.0, 3.8, 5.4, "WhisperService / AppConfig", None, ["+ formatTranscript(raw) : String", "OpenCC 繁转简 + LEXICON 热词纠错", "WAV data 块解析 · 静音/时长检测"],
        ["+ transcribe(wav) : String", "+ AppConfig.ffmpeg() / whisperModel() / mediaDir()"], GREEN, "#F0FDF4")

    # DAO 层
    cls(12.2, 15.2, 4.9, "MemberDao", None, ["+ insert(Member) : int", "+ findByName / findByPhone", "+ findByAccount(account) : Optional<Member>", "+ findById / findAll / updateMembership"],
        ["（PreparedStatement 预编译防注入）"], AMBER, "#FFFBEB")
    cls(12.2, 12.75, 4.9, "MeetingDao", None, ["+ insert(Meeting) : int", "+ updateEnd(Meeting) : void", "+ findById / findByHost(hostId)"],
        ["（会议状态、录制文件路径持久化）"], AMBER, "#FFFBEB")
    cls(12.2, 10.50, 4.9, "MinutesDao", None, ["+ insert(MeetingMinutes) : int", "+ searchByKeyword(keyword) : List", "+ findByMeetingId(meetingId)", "+ deleteAll() : int"],
        ["（LIKE 关键字转义 % _ \\）"], AMBER, "#FFFBEB")
    cls(12.2, 8.25, 4.9, "OrderDao / DBUtil", None, ["+ OrderDao.insert / findByMember", "+ DBUtil.getConnection() : Connection", "+ DBUtil.initSchema() : void"],
        ["（执行 /db/schema.sql 自动建表）"], AMBER, "#FFFBEB")

    # 实体层
    cls(17.9, 15.2, 5.8, "Member（会员）", None, ["- id : int ; - name : String", "- password : String (SHA-256)", "- phone : String ; - userType : String", "- memberStart / memberEnd : LocalDateTime", "- createTime : LocalDateTime"],
        ["+ isActive() : boolean"], PURPLE, "#F5F3FF")
    cls(17.9, 12.05, 5.8, "RechargeOrder（充值订单）", None, ["- id : int ; - memberId : int", "- planCode / planName : String", "- days : int ; - amount : double", "- payMethod : String ; - payTime : LocalDateTime", "- status : String"],
        [], PURPLE, "#F5F3FF")
    cls(17.9, 9.25, 5.8, "Meeting（会议）", None, ["- id : int ; - title : String", "- hostId : int ; - hostName : String", "- startTime / endTime : LocalDateTime", "- status : String", "- videoPath / screenPath / audioPath : String", "- durationSec : int"],
        [], PURPLE, "#F5F3FF")
    cls(17.9, 5.9, 5.8, "MeetingMinutes（会议纪要）", None, ["- id : int ; - meetingId : int", "- title : String", "- content : String", "- createTime : LocalDateTime"],
        [], PURPLE, "#F5F3FF")
    cls(17.9, 3.25, 5.8, "MembershipPlan（套餐枚举）", "«enumeration»", ["MONTH(\"月会员\",30天,¥30.00)", "QUARTER(\"季度会员\",90天,¥88.00)", "YEAR(\"年会员\",120天,¥128.00)"],
        ["+ getDays() / getPrice() / fromCode()"], PURPLE, "#F5F3FF")

    # 层间依赖
    arrow(ax, (5.2, 14.0), (6.0, 14.0), color=BLUE, lw=1.8, ms=12)
    arrow(ax, (11.4, 14.0), (12.2, 14.0), color=GREEN, lw=1.8, ms=12)
    arrow(ax, (17.1, 14.0), (17.9, 14.0), color=AMBER, lw=1.8, ms=12)
    ax.text(5.6, 14.35, "调用", ha="center", fontsize=7, color=BLUE)
    ax.text(11.8, 14.35, "调用", ha="center", fontsize=7, color=GREEN)
    ax.text(17.5, 14.35, "映射", ha="center", fontsize=7, color=AMBER)

    # 实体关系
    arrow(ax, (20.8, 12.62), (20.8, 12.10), color=PURPLE, lw=1.2, ms=9)
    ax.text(21.0, 12.37, "1 : *", fontsize=7.3, color=PURPLE)
    arrow(ax, (19.4, 6.48), (19.4, 5.95), color=PURPLE, lw=1.2, ms=9)
    ax.text(19.6, 6.22, "1 : 0..1", fontsize=7.3, color=PURPLE)
    # 会员-会议关系（走右侧外框，避免交叉）
    ax.plot([23.95, 23.95], [13.9, 8.0], color=PURPLE, lw=1.1, ls="--")
    ax.plot([23.70, 23.95], [13.9, 13.9], color=PURPLE, lw=1.1, ls="--")
    ax.plot([23.95, 23.70], [8.0, 8.0], color=PURPLE, lw=1.1, ls="--")
    ax.text(23.82, 10.95, "主持 1 : *", fontsize=7.2, color=PURPLE, rotation=90, va="center", ha="left")

    ax.text(0.3, 16.78, "说明：实体类为 POJO；DAO 通过 DBUtil 获取 JDBC 连接访问 MySQL；Service 依赖 DAO 与外部工具封装；UI 仅通过 Service 完成业务调用，体现单一职责与分层解耦。",
            fontsize=8.2, color=GRAY)
    fig.savefig(os.path.join(OUT, "02_系统类图.png"), bbox_inches="tight", facecolor="white")
    plt.close(fig)


# ============================================================
# 图3 用例图
# ============================================================
def fig_usecase():
    fig, ax = canvas(15, 9.6)

    def actor(x, y, name):
        ax.add_patch(Ellipse((x, y + 6.2), 2.4, 3.0, fc="white", ec=NAVY, lw=1.6, zorder=3))
        ax.plot([x, x], [y + 4.7, y + 2.2], color=NAVY, lw=1.6, zorder=3)
        ax.plot([x - 2.2, x + 2.2], [y + 4.0, y + 4.0], color=NAVY, lw=1.6, zorder=3)
        ax.plot([x, x - 1.8], [y + 2.2, y + 0.3], color=NAVY, lw=1.6, zorder=3)
        ax.plot([x, x + 1.8], [y + 2.2, y + 0.3], color=NAVY, lw=1.6, zorder=3)
        ax.text(x, y - 1.0, name, ha="center", va="top", fontsize=11.5, fontweight="bold", color=NAVY)

    def uc(x, y, w, h, text, fc="#EFF6FF", ec=BLUE, fs=9.2):
        ax.add_patch(Ellipse((x, y), w, h, fc=fc, ec=ec, lw=1.4, zorder=3))
        ax.text(x, y, text, ha="center", va="center", fontsize=fs, color=NAVY, zorder=4, linespacing=1.3)

    title(ax, "智能会议系统用例图", "系统边界内为智能会议系统提供的业务功能，右侧为被调用的外部 AI / 多媒体引擎")
    rbox(ax, 25, 3.0, 50, 84.5, fc="#FBFDFF", ec=BORDER, lw=1.6, r=1.4)
    ax.text(50, 88.75, "智能会议系统", ha="center", va="center", fontsize=11.5, fontweight="bold", color=BLUE)

    actor(10, 42, "会员\n（普通用户 / 企业用户）")
    actor(90, 70, "FFmpeg 引擎")
    actor(90, 31, "Whisper AI 引擎")

    # 主用例（左列）
    LX, RX = 37.6, 64.2
    left = [
        (LX, 81.5, "会员注册"),
        (LX, 72.5, "登录系统"),
        (LX, 63.0, "发起会议 / 设置时长"),
        (LX, 53.0, "开启 / 停止屏幕共享"),
        (LX, 43.0, "结束会议并保存录制"),
        (LX, 32.5, "会员充值\n（月 / 季度 / 年）"),
        (LX, 21.5, "检索会议纪要"),
        (LX, 12.5, "导入录音生成纪要"),
    ]
    for x, y, t in left:
        uc(x, y, 20, 7.2 if "\n" not in t else 8.6, t, fs=8.9)
    # 右列（include 子用例）
    right = [
        (RX, 63.0, "音视频录制\n（摄像头 + 麦克风）", GREEN_L, GREEN),
        (RX, 53.0, "屏幕录制\n（gdigrab 桌面采集）", GREEN_L, GREEN),
        (RX, 43.0, "会议倒计时 / 录制保存", GREEN_L, GREEN),
        (RX, 32.5, "生成会议纪要\n（Whisper 转写）", GREEN_L, GREEN),
        (RX, 21.5, "查看纪要详情 / 持久化", GREEN_L, GREEN),
        (RX, 12.5, "音频提取 + AI 转写", GREEN_L, GREEN),
    ]
    for x, y, t, fc, ec in right:
        uc(x, y, 20.6, 8.4 if "\n" in t else 7.2, t, fc, ec, fs=8.9)

    # 会员到主用例连线
    for y in [81.5, 72.5, 63.0, 53.0, 43.0, 32.5, 21.5, 12.5]:
        ax.plot([12.4, 27.8], [46.5, y], color="#94A3B8", lw=1.0, zorder=1)
    # include 关系
    inc = [(LX, 63.0, RX, 63.0), (LX, 53.0, RX, 53.0), (LX, 43.0, RX, 43.0),
           (LX, 12.5, RX, 12.5), (LX, 21.5, RX, 21.5)]
    for x1, y1, x2, y2 in inc:
        arrow(ax, (x1 + 10.0, y1), (x2 - 10.3, y2), color=SKY, lw=1.3, ls="--", style="-|>", ms=9)
        ax.text(50.75, y1 + 1.5, "«include»", fontsize=7.2, color=SKY, ha="center")

    # 外部引擎
    ax.plot([74.6, 85.5], [63.0, 72.5], color=GREEN, lw=1.3, ls="--", zorder=2)
    ax.plot([74.6, 85.5], [53.0, 68.5], color=GREEN, lw=1.3, ls="--", zorder=2)
    ax.plot([74.6, 85.5], [32.5, 33.5], color=GREEN, lw=1.3, ls="--", zorder=2)
    ax.plot([74.6, 85.5], [12.5, 29.0], color=GREEN, lw=1.3, ls="--", zorder=2)
    ax.text(80.8, 70.6, "调用", fontsize=7.5, color=GREEN, rotation=32)
    ax.text(81.0, 34.0, "调用", fontsize=7.5, color=GREEN)
    ax.text(80.3, 17.5, "调用", fontsize=7.5, color=GREEN, rotation=-28)
    ax.text(50, 1.4, "图例：实线=参与者与用例关联；虚线箭头 «include» = 基础用例包含的子流程；右侧虚线 = 系统对外部引擎的调用。",
            ha="center", fontsize=8.3, color=GRAY)
    fig.savefig(os.path.join(OUT, "03_系统用例图.png"), bbox_inches="tight", facecolor="white")
    plt.close(fig)


# ============================================================
# 图4 时序图（会议录制与会议纪要生成）
# ============================================================
def fig_sequence():
    fig, ax = canvas(15.5, 10.6, (0, 100), (0, 100))
    title(ax, "会议录制与会议纪要生成时序图", "会议开始 → FFmpeg 摄像头/桌面分段录制与屏幕共享 → 拼接 MP4 → Whisper 转写 → 纪要持久化", y=98)
    parts = ["会员", "MeetingRoomView\n（会议室界面）", "MeetingService", "FfmpegService", "MinutesService", "WhisperService", "MySQL\n(smart_meeting)"]
    xs = [7.5, 23, 39, 54.5, 70.5, 85.5, 96]
    top = 86
    for x, p in zip(xs, parts):
        w = 13.5 if "\n" in p else 12
        rbox(ax, x - w / 2, top, w, 6.2 if "\n" in p else 5.2, fc=LIGHT, ec=BLUE, lw=1.3, r=0.8)
        ax.text(x, top + (3.1 if "\n" in p else 2.6), p, ha="center", va="center", fontsize=8.8, fontweight="bold", color=NAVY)
        ax.plot([x, x], [top, 5.5], color="#94A3B8", lw=0.9, ls="--", zorder=0)

    msgs = [
        (1, 0, 1, 81.5, "输入会议主题/时长，点击“发起会议”", "-"),
        (2, 1, 2, 77.3, "startMeeting(title, host) : Meeting", "-"),
        (3, 2, 6, 73.6, "INSERT meeting(status=进行中)", "-"),
        (4, 1, 3, 69.9, "startRecording(mp4, 摄像头/桌面, 麦克风) / 开关切换分段", "-"),
        (5, 3, 1, 66.2, "FFmpeg 启动 DirectShow 采集进程", "--"),
        (6, 1, 1, 62.5, "self: Timeline 倒计时 05:00 → 00:00", "-"),
        (7, 0, 1, 58.8, "点击“开始屏幕共享”", "-"),
        (8, 1, 3, 55.1, "startScreenRecording(screen.mp4)", "-"),
        (9, 3, 1, 51.4, "gdigrab 桌面录制 + JavaFX Robot 预览", "--"),
        (10, 0, 1, 47.7, "点击“结束会议并生成纪要”", "-"),
        (11, 1, 3, 44.0, "stopRecording() / stopScreenRecording()  q 收尾 + concat 分段拼接", "-"),
        (12, 1, 2, 40.3, "endMeeting(duration, video, screen)", "-"),
        (13, 2, 6, 36.6, "UPDATE meeting SET status=已结束, video_path…", "-"),
        (14, 1, 4, 32.9, "generateFromMeeting(meeting, mp4)", "-"),
        (15, 4, 3, 29.2, "extractWav(mp4 → 16kHz 单声道 WAV)", "-"),
        (16, 4, 5, 25.5, "transcribe(wav)", "-"),
        (17, 5, 5, 21.8, "self: whisper-cli 转写 + 繁转简 + 热词纠错 + 静音检测", "-"),
        (18, 5, 4, 18.0, "返回会议纪要文本", "--"),
        (19, 4, 6, 14.2, "INSERT minutes(meeting_id, title, content)", "-"),
        (20, 4, 1, 10.4, "返回 MeetingMinutes（并写入 TXT 文件）", "--"),
        (21, 1, 0, 6.6, "显示“会议已结束 · 录制文件已自动保存”", "--"),
    ]
    for no, a, b, y, label, style in msgs:
        if a == b:
            x = xs[a]
            ax.add_patch(FancyArrowPatch((x, y + 0.9), (x + 4.4, y + 0.9), arrowstyle="-", color=SKY, lw=1.2))
            ax.add_patch(FancyArrowPatch((x + 4.4, y + 0.9), (x + 4.4, y - 0.9), arrowstyle="-", color=SKY, lw=1.2))
            ax.add_patch(FancyArrowPatch((x + 4.4, y - 0.9), (x, y - 0.9), arrowstyle="-|>", mutation_scale=9, color=SKY, lw=1.2))
            ax.text(x + (-0.6 if x > 70 else 0.6), y + 1.75, f"{no}. {label}", fontsize=7.3, color="#0C4A6E",
                    ha="right" if x > 70 else "left")
        else:
            x1, x2 = xs[a], xs[b]
            color = "#2563EB" if style == "-" else "#0D9488"
            arrow(ax, (x1, y), (x2, y), color=color, lw=1.25, ls=style if style == "--" else "-", ms=10)
            ax.text((x1 + x2) / 2, y + 1.45, f"{no}. {label}", ha="center", fontsize=7.5,
                    color="#1E3A8A" if style == "-" else "#0F766E")
            if style == "-":
                ax.add_patch(Rectangle((x2 - 0.35, y - 0.7), 0.7, 1.4, fc="#DBEAFE", ec=BLUE, lw=0.7, zorder=4))
    fig.savefig(os.path.join(OUT, "04_会议录制与纪要生成时序图.png"), bbox_inches="tight", facecolor="white")
    plt.close(fig)


# ============================================================
# 图5 项目管理网络图（AON，关键路径法）
# ============================================================
TASKS = [
    # id, name, owner, dur, preds, start, end
    ("A", "需求分析与项目计划", "姚世雄", 1, [], "12-11", "12-11"),
    ("B", "系统设计(架构/类图/用例/时序)", "姚世雄、闫泽韬", 1, ["A"], "12-12", "12-12"),
    ("C", "环境配置与数据库设计", "闫泽韬", 1, ["A"], "12-12", "12-12"),
    ("D", "核心模块编码实现", "闫泽韬、姚世雄", 2, ["B", "C"], "12-13", "12-14"),
    ("E", "测试用例设计与执行", "向标", 1, ["D"], "12-15", "12-15"),
    ("F", "缺陷修复与回归复测", "闫泽韬、向标", 1, ["E"], "12-16", "12-16"),
    ("G", "项目管理文档与实训报告", "姚世雄", 1, ["F"], "12-17", "12-17"),
    ("H", "答辩准备与材料提交", "全员", 1, ["G"], "12-18", "12-18"),
]


def cpm():
    tasks = {t[0]: t for t in TASKS}
    es, ef = {}, {}
    for tid in ["A", "B", "C", "D", "E", "F", "G", "H"]:
        t = tasks[tid]
        es[tid] = max([ef[p] for p in t[4]], default=0)
        ef[tid] = es[tid] + t[3]
    total = max(ef.values())
    ls, lf = {}, {}
    order = ["A", "B", "C", "D", "E", "F", "G", "H"]
    succ = {t[0]: [x[0] for x in TASKS if t[0] in x[4]] for t in TASKS}
    for tid in reversed(order):
        t = tasks[tid]
        lf[tid] = min([ls[s] for s in succ[tid]], default=total)
        ls[tid] = lf[tid] - t[3]
    return tasks, es, ef, ls, lf, total, succ


def fig_network():
    tasks, es, ef, ls, lf, total, succ = cpm()
    fig, ax = canvas(16, 9.4, (0, 100), (0, 100))
    title(ax, "智能会议系统项目管理网络图（AON · 关键路径法）", "节点：上排 ES/EF，下排 LS/LF；中间：任务名称、编号、负责人、工期（天）", y=97.5)

    pos = {  # 左边界x, 中心y, 宽, 高
        "A": (4.0, 63.0, 13.5, 15.0),
        "B": (24.0, 76.0, 15.5, 15.0),
        "C": (24.0, 45.0, 15.5, 15.0),
        "D": (45.0, 60.5, 15.5, 15.0),
        "E": (65.0, 60.5, 14.0, 15.0),
        "F": (80.0, 29.0, 14.5, 15.0),
        "G": (60.5, 15.0, 15.0, 15.0),
        "H": (36.0, 15.0, 15.0, 15.0),
    }
    # 改用清晰的蛇形布局：A→B/C→D→E→F→G→H 自左向右分两行
    pos = {
        "A": (3.0, 55.0, 12.0, 16.0),
        "B": (20.0, 70.0, 14.0, 16.0),
        "C": (20.0, 40.0, 14.0, 16.0),
        "D": (38.5, 55.0, 14.0, 16.0),
        "E": (57.0, 55.0, 12.5, 16.0),
        "F": (74.0, 55.0, 11.0, 16.0),
        "G": (74.0, 22.0, 11.0, 16.0),
        "H": (52.0, 22.0, 12.0, 16.0),
    }
    centers = {k: (v[0] + v[2] / 2, v[1]) for k, v in pos.items()}
    colors = {"A": BLUE, "B": TEAL, "C": AMBER, "D": BLUE, "E": AMBER, "F": TEAL, "G": BLUE, "H": PURPLE}
    for tid, (x, cy, w, h) in pos.items():
        t = tasks[tid]
        crit = (es[tid] == ls[tid])
        ec = RED if crit else "#94A3B8"
        y0 = cy - h / 2
        lw = 2.2 if crit else 1.3
        # 节点主体
        rbox(ax, x, y0 + 2.0, w, h - 4.0, fc="white", ec=ec, lw=lw, r=0.4)
        # 名称区
        ax.add_patch(Rectangle((x, y0 + h - 7.0), w, 5.0, fc=colors[tid], ec="none", alpha=0.14, zorder=2))
        ax.text(x + w / 2, y0 + h - 4.5, t[1], ha="center", va="center", fontsize=7.6, fontweight="bold", color=NAVY)
        ax.plot([x, x + w], [y0 + h - 7.0, y0 + h - 7.0], color=ec, lw=0.8)
        cw = w / 3
        for j in range(1, 3):
            ax.plot([x + cw * j, x + cw * j], [y0 + 2.0, y0 + h - 7.0], color=ec, lw=0.7)
        rowy = y0 + 2.0 + (h - 9.0) / 2
        ax.text(x + cw * 0.5, rowy + 1.2, tid, ha="center", va="center", fontsize=10.0, fontweight="bold", color=colors[tid])
        ax.text(x + cw * 0.5, rowy - 1.8, "编号", ha="center", va="center", fontsize=5.8, color=GRAY)
        ax.text(x + cw * 1.5, rowy + 0.4, t[2], ha="center", va="center", fontsize=6.6, color=NAVY)
        ax.text(x + cw * 2.5, rowy + 1.2, f"{t[3]}天", ha="center", va="center", fontsize=9.0, fontweight="bold", color=NAVY)
        ax.text(x + cw * 2.5, rowy - 1.8, "工期", ha="center", va="center", fontsize=5.8, color=GRAY)
        # ES/EF 上方
        ax.text(x + 1.0, y0 + h - 1.2, str(es[tid]), ha="center", va="center", fontsize=9.2, fontweight="bold", color=GREEN)
        ax.text(x + w - 1.0, y0 + h - 1.2, str(ef[tid]), ha="center", va="center", fontsize=9.2, fontweight="bold", color=GREEN)
        ax.text(x + w / 2, y0 + h - 1.2, "ES        EF", ha="center", va="center", fontsize=5.6, color=GRAY)
        # LS/LF 下方
        ax.text(x + 1.0, y0 + 1.0, str(ls[tid]), ha="center", va="center", fontsize=9.2, fontweight="bold", color=BLUE)
        ax.text(x + w - 1.0, y0 + 1.0, str(lf[tid]), ha="center", va="center", fontsize=9.2, fontweight="bold", color=BLUE)
        ax.text(x + w / 2, y0 + 1.0, "LS        LF", ha="center", va="center", fontsize=5.6, color=GRAY)

    def connect(a, b, rad=0.0, from_side="right", to_side="left"):
        ax0, ay0, aw, ah = pos[a]; bx0, by0, bw, bh = pos[b]
        if from_side == "right" and to_side == "left":
            p1 = (ax0 + aw, ay0); p2 = (bx0, by0)
        elif from_side == "bottom" and to_side == "left":
            p1 = (ax0 + aw / 2, ay0 - ah / 2); p2 = (bx0, by0)
        elif from_side == "bottom" and to_side == "top":
            p1 = (ax0 + aw / 2, ay0 - ah / 2); p2 = (bx0 + bw / 2, by0 + bh / 2)
        elif from_side == "left" and to_side == "right":
            p1 = (ax0, ay0); p2 = (bx0 + bw, by0)
        else:
            p1 = (ax0 + aw, ay0); p2 = (bx0, by0)
        arrow(ax, p1, p2, color=RED, lw=1.8, style="-|>", rad=rad, ms=12)

    connect("A", "B"); connect("A", "C")
    connect("B", "D"); connect("C", "D")
    connect("D", "E"); connect("E", "F")
    # F -> G（F 底部到 G 顶部）
    connect("F", "G", from_side="bottom", to_side="top")
    # G -> H（G 左侧到 H 右侧）
    connect("G", "H", from_side="left", to_side="right")

    # 底部说明
    info = ("关键路径（红色，总工期 8 天）：A→B→D→E→F→G→H 与 A→C→D→E→F→G→H（两条并行关键路径）\n"
            "项目周期：2026-12-11 ~ 2026-12-18；关键任务浮动时间=0，非关键任务可适当并行以压缩工期\n"
            "绿色=最早开始 ES / 最早完成 EF；蓝色=最迟开始 LS / 最迟完成 LF")
    rbox(ax, 3.0, 1.5, 38.0, 13.5, fc="#F8FAFC", ec=BORDER, lw=1.0, r=0.8)
    ax.text(22.0, 8.25, info, ha="center", va="center", fontsize=7.3, color="#334155", linespacing=1.65)
    fig.savefig(os.path.join(OUT, "05_项目管理网络图.png"), bbox_inches="tight", facecolor="white")
    plt.close(fig)


# ============================================================
# 图6 项目管理甘特图
# ============================================================
def fig_gantt():
    fig, ax = canvas(16, 9.2, (0, 100), (0, 100))
    title(ax, "智能会议系统项目管理甘特图", "计划周期：2026-12-11 ~ 2026-12-18（8 个工作日）  负责人：姚世雄（组长）· 闫泽韬（研发）· 向标（测试）", y=97.5)
    days = ["12-11\n周五", "12-12\n周六", "12-13\n周日", "12-14\n周一", "12-15\n周二", "12-16\n周三", "12-17\n周四", "12-18\n周五"]
    left, right = 30.0, 97.0
    colw = (right - left) / 8
    top = 84.0
    rowh = 8.4
    # 日期表头
    for i, d in enumerate(days):
        ax.add_patch(Rectangle((left + i * colw, top - 7.5), colw, 7.5, fc="#1E3A8A" if i not in (1, 2) else "#475569", ec="white", lw=0.8))
        ax.text(left + (i + 0.5) * colw, top - 3.75, d, ha="center", va="center", fontsize=8.4, color="white", fontweight="bold")
    ax.add_patch(Rectangle((left + 1 * colw, top - 7.5), colw, 7.5, fc="none", ec=RED, lw=1.6, ls="--"))
    ax.add_patch(Rectangle((left + 2 * colw, top - 7.5), colw, 7.5, fc="none", ec=RED, lw=1.6, ls="--"))
    ax.text(left + 1.5 * colw, top + 1.2, "周末（并行推进设计/环境）", ha="center", fontsize=7.2, color=RED)

    day_index = {t[0]: (t[5], t[6]) for t in TASKS}
    day_map = {"12-11": 0, "12-12": 1, "12-13": 2, "12-14": 3, "12-15": 4, "12-16": 5, "12-17": 6, "12-18": 7}
    owner_color = {"A": BLUE, "B": TEAL, "C": AMBER, "D": BLUE, "E": AMBER, "F": TEAL, "G": BLUE, "H": PURPLE}
    owner_label = {"A": "姚世雄", "B": "姚世雄/闫泽韬", "C": "闫泽韬", "D": "闫泽韬/姚世雄", "E": "向标", "F": "闫泽韬/向标", "G": "姚世雄", "H": "全员"}

    # 行背景
    for r in range(8):
        y = top - 7.5 - (r + 1) * rowh
        ax.add_patch(Rectangle((2, y), right - 2, rowh, fc="#F8FAFC" if r % 2 == 0 else "white", ec="none", zorder=0))
        # 竖网格
        for i in range(9):
            ax.plot([left + i * colw, left + i * colw], [y, y + rowh], color="#E2E8F0", lw=0.6, zorder=1)
        ax.plot([2, right], [y, y], color="#E2E8F0", lw=0.8)

    for r, t in enumerate(TASKS):
        tid, name, owner, dur, _, start, end = t
        cy = top - 7.5 - (r + 0.5) * rowh
        # 行标题
        ax.text(3.0, cy, tid, ha="left", va="center", fontsize=9.5, fontweight="bold", color=owner_color[tid])
        ax.text(6.0, cy + 0.6, name, ha="left", va="center", fontsize=8.7, color=NAVY, fontweight="bold")
        ax.text(6.0, cy - 2.0, f"负责人：{owner}  ·  工期 {dur} 天  ·  进度 100%", ha="left", va="center", fontsize=6.9, color=GRAY)
        s = day_map[start]; e = day_map[end]
        bx = left + s * colw + 0.7
        bw = (e - s + 1) * colw - 1.4
        ax.add_patch(FancyBboxPatch((bx, cy - 2.1), bw, 4.4, boxstyle="round,pad=0,rounding_size=0.6",
                                    fc=owner_color[tid], ec="none", zorder=3))
        label = f"{owner_label[tid]} · {start}~{end}" if s != e else f"{owner_label[tid]}"
        ax.text(bx + bw / 2, cy + 0.1, label, ha="center", va="center", fontsize=7.0, color="white", fontweight="bold", zorder=4)
        # 里程碑
        mx = bx + bw
        ax.add_patch(Polygon([[mx, cy + 2.6], [mx + 1.0, cy], [mx, cy - 2.6], [mx - 1.0, cy]], closed=True, fc="white", ec=owner_color[tid], lw=1.2, zorder=5))

    # 底部图例
    y = top - 7.5 - 8 * rowh - 3.2
    items = [("姚世雄（组长）", BLUE), ("闫泽韬（研发工程师）", TEAL), ("向标（测试工程师）", AMBER), ("全员协作", PURPLE)]
    lx = 6
    for name, c in items:
        ax.add_patch(Rectangle((lx, y - 0.8), 3.2, 1.8, fc=c, ec="none"))
        ax.text(lx + 3.8, y + 0.1, name, ha="left", va="center", fontsize=7.8, color=NAVY)
        lx += 15
    ax.text(97, y + 0.1, "◆ 里程碑节点", ha="right", va="center", fontsize=7.8, color=GRAY)
    ax.text(50, 1.8, "说明：甘特图与网络图任务一一对应；A→B/C→D→E→F→G→H 为关键路径，总工期 8 天；B 与 C 并行、D 由研发与组长协同编码。",
            ha="center", fontsize=8.0, color=GRAY)
    fig.savefig(os.path.join(OUT, "06_项目管理甘特图.png"), bbox_inches="tight", facecolor="white")
    plt.close(fig)


if __name__ == "__main__":
    fig_architecture()
    fig_class()
    fig_usecase()
    fig_sequence()
    fig_network()
    fig_gantt()
    print("figures saved to", OUT)
    for f in sorted(os.listdir(OUT)):
        print(" -", f, os.path.getsize(os.path.join(OUT, f)) // 1024, "KB")