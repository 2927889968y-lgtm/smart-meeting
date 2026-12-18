# -*- coding: utf-8 -*-
"""生成智能会议系统答辩汇报 PPT（16:9）。"""
import os
from pptx import Presentation
from pptx.util import Inches, Pt, Emu
from pptx.dml.color import RGBColor
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.enum.shapes import MSO_SHAPE

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FIG = os.path.join(ROOT, "figures")
SHOT = os.path.join(ROOT, "screenshots")
OUT = os.path.join(ROOT, "docs", "智能会议系统-答辩汇报.pptx")

NAVY = RGBColor(0x0B, 0x1F, 0x3A)
BLUE = RGBColor(0x1D, 0x4E, 0xD8)
SKY = RGBColor(0x0E, 0xA5, 0xE9)
LIGHT = RGBColor(0xF1, 0xF5, 0xF9)
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
GRAY = RGBColor(0x64, 0x74, 0x8B)
DARK = RGBColor(0x1E, 0x29, 0x3B)
GREEN = RGBColor(0x0D, 0x94, 0x88)
AMBER = RGBColor(0xD9, 0x77, 0x06)
RED = RGBColor(0xDC, 0x26, 0x26)
FONT = "Microsoft YaHei"

prs = Presentation()
prs.slide_width = Inches(13.333)
prs.slide_height = Inches(7.5)
BLANK = prs.slide_layouts[6]
SW, SH = 13.333, 7.5


def add_slide():
    return prs.slides.add_slide(BLANK)


def rect(s, x, y, w, h, fill, line=None, shape=MSO_SHAPE.RECTANGLE, radius=None):
    sh = s.shapes.add_shape(shape, Inches(x), Inches(y), Inches(w), Inches(h))
    sh.fill.solid(); sh.fill.fore_color.rgb = fill
    if line is None:
        sh.line.fill.background()
    else:
        sh.line.color.rgb = line; sh.line.width = Pt(1)
    sh.shadow.inherit = False
    if radius is not None and shape == MSO_SHAPE.ROUNDED_RECTANGLE:
        try:
            sh.adjustments[0] = radius
        except Exception:
            pass
    return sh


def text(s, x, y, w, h, runs, size=16, color=DARK, bold=False, align=PP_ALIGN.LEFT,
         anchor=MSO_ANCHOR.TOP, spacing=1.15):
    tb = s.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = tb.text_frame
    tf.word_wrap = True
    tf.margin_left = tf.margin_right = Inches(0.03)
    tf.margin_top = tf.margin_bottom = Inches(0.02)
    tf.vertical_anchor = anchor
    if isinstance(runs, str):
        runs = [[(runs, {"bold": bold, "color": color, "size": size})]]
    first = True
    for line in runs:
        p = tf.paragraphs[0] if first else tf.add_paragraph()
        first = False
        p.alignment = align
        p.line_spacing = spacing
        p.space_after = Pt(3)
        if isinstance(line, str):
            line = [(line, {})]
        for t, opt in line:
            r = p.add_run(); r.text = t
            f = r.font; f.name = FONT
            f.size = Pt(opt.get("size", size)); f.bold = opt.get("bold", bold)
            f.color.rgb = opt.get("color", color)
    return tb


def header(s, kicker, title, page=None):
    rect(s, 0, 0, SW, 1.02, NAVY)
    rect(s, 0, 1.02, SW, 0.05, SKY)
    text(s, 0.55, 0.14, 10, 0.3, kicker, size=11, color=RGBColor(0x7D, 0xD3, 0xFC), bold=True)
    text(s, 0.55, 0.38, 11.5, 0.55, title, size=25, color=WHITE, bold=True)
    if page:
        text(s, 12.2, 0.42, 0.8, 0.4, f"{page:02d}", size=16, color=RGBColor(0x7D, 0xD3, 0xFC), bold=True, align=PP_ALIGN.RIGHT)


def footer(s, msg="武汉商学院 · 2024级软件工程2班 · 智能会议系统"):
    text(s, 0.55, 7.12, 9, 0.28, msg, size=9, color=GRAY)


def bullets(s, x, y, w, h, items, size=15, color=DARK, gap=6):
    tb = s.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = tb.text_frame; tf.word_wrap = True
    first = True
    for it in items:
        p = tf.paragraphs[0] if first else tf.add_paragraph()
        first = False
        p.space_after = Pt(gap); p.line_spacing = 1.2
        if isinstance(it, tuple):
            head, rest = it
            r = p.add_run(); r.text = "▍" + head
            r.font.name = FONT; r.font.size = Pt(size); r.font.bold = True; r.font.color.rgb = BLUE
            r2 = p.add_run(); r2.text = rest
            r2.font.name = FONT; r2.font.size = Pt(size); r2.font.color.rgb = color
        else:
            r = p.add_run(); r.text = "• " + it
            r.font.name = FONT; r.font.size = Pt(size); r.font.color.rgb = color
    return tb


def pic(s, path, x, y, w=None, h=None):
    if w and h:
        return s.shapes.add_picture(path, Inches(x), Inches(y), Inches(w), Inches(h))
    if w:
        return s.shapes.add_picture(path, Inches(x), Inches(y), width=Inches(w))
    return s.shapes.add_picture(path, Inches(x), Inches(y), height=Inches(h))


def card(s, x, y, w, h, title, body, accent=BLUE, num=None, title_size=16, body_size=12):
    rect(s, x, y, w, h, WHITE, RGBColor(0xE2, 0xE8, 0xF0))
    rect(s, x, y, 0.07, h, accent)
    yy = y + 0.16
    if num is not None:
        circ = rect(s, x + 0.22, y + 0.18, 0.42, 0.42, accent, shape=MSO_SHAPE.OVAL)
        text(s, x + 0.22, y + 0.2, 0.42, 0.38, str(num), size=13, color=WHITE, bold=True, align=PP_ALIGN.CENTER)
        text(s, x + 0.72, y + 0.18, w - 0.85, 0.4, title, size=title_size, color=NAVY, bold=True)
        text(s, x + 0.25, y + 0.72, w - 0.45, h - 0.8, body, size=body_size, color=GRAY)
    else:
        text(s, x + 0.22, y + 0.14, w - 0.4, 0.4, title, size=title_size, color=NAVY, bold=True)
        text(s, x + 0.22, y + 0.62, w - 0.4, h - 0.7, body, size=body_size, color=GRAY)


# ---------------------------------------------------------------- 1 封面
s = add_slide()
rect(s, 0, 0, SW, SH, NAVY)
rect(s, 0, 0, 0.22, SH, SKY)
rect(s, 8.9, 0, 4.433, SH, RGBColor(0x10, 0x2B, 0x4E))
# 装饰圆
rect(s, 9.6, 1.1, 2.8, 2.8, RGBColor(0x14, 0x3A, 0x6B), shape=MSO_SHAPE.OVAL)
rect(s, 10.35, 1.85, 1.3, 1.3, SKY, shape=MSO_SHAPE.OVAL)
text(s, 10.35, 2.15, 1.3, 0.7, "智", size=40, color=WHITE, bold=True, align=PP_ALIGN.CENTER)
text(s, 9.55, 4.25, 3.2, 0.5, "SMART MEETING", size=18, color=RGBColor(0x7D, 0xD3, 0xFC), bold=True, align=PP_ALIGN.CENTER)
text(s, 9.55, 4.8, 3.2, 0.5, "Java · JavaFX · FFmpeg · Whisper", size=11, color=RGBColor(0x94, 0xA3, 0xB8), align=PP_ALIGN.CENTER)
text(s, 0.8, 1.15, 8, 0.4, "武汉商学院 《面向对象程序设计》期末综合实训", size=15, color=RGBColor(0x93, 0xC5, 0xFD), bold=True)
text(s, 0.8, 1.75, 8, 1.0, "智能会议系统", size=54, color=WHITE, bold=True)
text(s, 0.8, 2.95, 8, 0.5, "设计 · 实现 · 测试 · 交付  项目答辩汇报", size=20, color=RGBColor(0xCB, 0xD5, 0xE1))
rect(s, 0.82, 3.85, 1.3, 0.05, SKY)
text(s, 0.8, 4.2, 8, 1.6, [
    [("汇报人：", {"color": RGBColor(0x94, 0xA3, 0xB8), "size": 14}), ("姚世雄（组长）", {"color": WHITE, "size": 17, "bold": True})],
    [("组　员：", {"color": RGBColor(0x94, 0xA3, 0xB8), "size": 14}), ("闫泽韬（研发工程师）　向标（测试工程师）", {"color": WHITE, "size": 17, "bold": True})],
    [("专　业：", {"color": RGBColor(0x94, 0xA3, 0xB8), "size": 14}), ("软件工程 · 2024级软件工程2班", {"color": WHITE, "size": 15})],
    [("日　期：", {"color": RGBColor(0x94, 0xA3, 0xB8), "size": 14}), ("2026 年 12 月 18 日", {"color": WHITE, "size": 15})],
], spacing=1.35)

# ---------------------------------------------------------------- 2 目录
s = add_slide()
header(s, "CONTENTS", "汇报内容", 2)
items = [("01", "项目概述与技术选型", "背景、目标、六大模块与技术栈"),
         ("02", "团队分工与进度管理", "角色职责、AON 网络图、甘特图与 Git 里程碑"),
         ("03", "系统设计", "总体架构、类图、用例图、时序图"),
         ("04", "系统演示", "注册登录、会议录制、音视频录制、会员充值、纪要与查询"),
         ("05", "测试与缺陷修复", "JUnit 16 项、25 条用例与示例、15 场景、BUG-001~005"),
         ("06", "总结与展望", "项目成果、差异说明与改进方向")]
for i, (n, t, d) in enumerate(items):
    col, row = i % 2, i // 2
    x = 0.75 + col * 6.15; y = 1.55 + row * 1.75
    rect(s, x, y, 5.75, 1.45, LIGHT, RGBColor(0xE2, 0xE8, 0xF0))
    text(s, x + 0.2, y + 0.28, 1.0, 0.7, n, size=32, color=BLUE, bold=True)
    text(s, x + 1.2, y + 0.22, 4.4, 0.45, t, size=19, color=NAVY, bold=True)
    text(s, x + 1.2, y + 0.75, 4.4, 0.45, d, size=12, color=GRAY)
footer(s)

# ---------------------------------------------------------------- 3 项目概述
s = add_slide()
header(s, "01  PROJECT OVERVIEW", "项目概述：一站式智能会议桌面系统", 3)
text(s, 0.65, 1.35, 12, 0.5, "面向中小企业与高校例会场景，把“会员管理—会议录制与屏幕共享—独立音视频录制管理—纪要生成与检索”整合到一个 JavaFX 桌面应用中。", size=15, color=GRAY)
cards = [
    ("会议注册", "会员名称 / 联系方式 / 用户类型 / 开始与结束时间 / 创建时间入库；新用户 7 天体验期", BLUE),
    ("登录", "支持会员名称或手机号登录；SHA-256 密码摘要；成功后进入主工作台", BLUE),
    ("会议模块", "FFmpeg DirectShow 采集摄像头与麦克风；摄像头默认关闭、麦克风独立开关、实时预览与分段拼接；gdigrab 屏幕共享；结束后自动保存 MP4", GREEN),
    ("音视频录制", "开关位于会议界面：桌面+麦克风 / 摄像头+麦克风 / 仅麦克风；设备检测、实时计时；录制页统一管理文件（播放、定位、删除）", GREEN),
    ("会议会员", "月会员 30 天 ¥30 / 季度会员 90 天 ¥88 / 年会员 120 天 ¥128；模拟在线支付；有效期内到期时间顺延", AMBER),
    ("会议纪要与查询", "会议视频 → 提取 16kHz WAV → whisper.cpp 转写 → 繁转简 + 热词纠错 → 入库 + TXT；支持关键字检索、重置与清空（删库并删 TXT）", BLUE),
]
for i, (t, d, c) in enumerate(cards):
    col, row = i % 3, i // 3
    card(s, 0.65 + col * 4.05, 2.0 + row * 2.25, 3.85, 2.05, t, d, c, num=i + 1, title_size=16, body_size=11.5)
# 技术栈条
tech = ["Java 17", "JavaFX 17", "MySQL 8.0", "FFmpeg 9.0.2", "whisper.cpp 1.8.2", "OpenCC4J", "JUnit 5", "Git / GitHub"]
x = 0.65
for t in tech:
    w = 0.32 + len(t) * 0.115
    rect(s, x, 6.68, w, 0.38, RGBColor(0xE0, 0xEC, 0xFF), None, shape=MSO_SHAPE.ROUNDED_RECTANGLE, radius=0.3)
    text(s, x, 6.72, w, 0.3, t, size=10.5, color=BLUE, bold=True, align=PP_ALIGN.CENTER)
    x += w + 0.12
footer(s)

# ---------------------------------------------------------------- 4 分工
s = add_slide()
header(s, "02  TEAM & SCHEDULE", "团队分工：组长统筹 · 研发攻坚 · 测试闭环", 4)
roles = [
    ("A 组长", "姚世雄", ["需求分析与项目计划", "网络图 / 甘特图 / 架构与 UML 设计", "会员、查询模块与主界面编码", "Git 版本管理与 GitHub 公开托管"], BLUE),
    ("B 研发工程师", "闫泽韬", ["JDK、Maven、MySQL、FFmpeg、Whisper、Git 环境搭建", "数据库设计与 DAO 层", "会议录制、摄像头默认关闭/麦克风开关、屏幕共享、独立音视频录制与文件管理、Whisper 封装", "BUG-001~005 定位与修复"], GREEN),
    ("C 测试工程师", "向标", ["测试策略与 25 条用例设计", "JUnit 16 项自动化测试执行", "15 个界面验收场景与缺陷登记跟踪", "多轮回归复测与测试日志汇总"], AMBER),
]
for i, (r, name, items, c) in enumerate(roles):
    x = 0.65 + i * 4.05
    rect(s, x, 1.45, 3.85, 4.55, WHITE, RGBColor(0xE2, 0xE8, 0xF0))
    rect(s, x, 1.45, 3.85, 0.12, c)
    text(s, x + 0.25, 1.75, 3.4, 0.35, r, size=13, color=c, bold=True)
    text(s, x + 0.25, 2.1, 3.4, 0.55, name, size=26, color=NAVY, bold=True)
    bullets(s, x + 0.15, 2.9, 3.55, 3.0, items, size=13, gap=8)
# 底部会议节奏
rect(s, 0.65, 6.2, 12.05, 0.72, LIGHT)
text(s, 0.9, 6.32, 11.6, 0.5, "协作节奏：12-11 启动会 → 每日晚会 → 12-15 测试评审 → Git 提交推送 GitHub（账号：2927889968y-lgtm / sensei11451 / arisa41）", size=13, color=NAVY, bold=True)
footer(s)

# ---------------------------------------------------------------- 5 进度计划
s = add_slide()
header(s, "02  SCHEDULE", "进度管理：AON 网络图 + 甘特图（8 天关键路径）", 5)
text(s, 0.65, 1.16, 12, 0.35, "计划周期 2026-12-11 ~ 2026-12-18；关键路径 A→B/C→D→E→F→G→H，总工期 8 天；B 系统设计与 C 环境/数据库并行。", size=13, color=GRAY)
pic(s, os.path.join(FIG, "05_项目管理网络图.png"), 0.55, 1.58, w=7.35)
pic(s, os.path.join(FIG, "06_项目管理甘特图.png"), 7.95, 1.58, w=5.05)
text(s, 0.65, 6.28, 12.1, 0.8, "Git 里程碑：63449f2 初始化 → 071acd8 初始版本 → 735fbb3 修复 → fe351b8 静音检测 → 7db1937 文档图表 → 0f5f8d8 Git 配置 → d9b3f76 MySQL 说明 → 4801c2c 摄像头开关 → bb5f9ab README 分工 → 02dbd70 清空复位 → 565b5c7 摄像头默认关闭 → 3edf1fc 麦克风开关 → 00dab9f 音视频录制与管理 → 05e17b4 纪要彻底清空；GitHub：github.com/2927889968y-lgtm/smart-meeting", size=11, color=GRAY)
footer(s)

# ---------------------------------------------------------------- 6 架构图
s = add_slide()
header(s, "03  SYSTEM DESIGN", "系统总体架构：四层分层、职责单一", 6)
pic(s, os.path.join(FIG, "01_系统总体架构图.png"), 0.55, 1.45, w=8.35)
text(s, 9.15, 1.55, 3.6, 0.4, "设计要点", size=18, color=NAVY, bold=True)
bullets(s, 9.05, 2.05, 3.75, 4.4, [
    ("表现层：", "LoginView / RegisterView / MainView / MeetingRoomView / RecordingView / MemberView / MinutesView 七个 JavaFX 视图"),
    ("业务层：", "MemberService、MeetingService、MinutesService、RecordingService、FfmpegService、WhisperService"),
    ("数据层：", "4 个 DAO + DBUtil，PreparedStatement 预编译防注入，schema.sql 自动建表"),
    ("实体层：", "Member、Meeting、MeetingMinutes、RechargeOrder、MembershipPlan 枚举"),
], size=12.5, gap=10)
footer(s)

# ---------------------------------------------------------------- 7 类图+时序
s = add_slide()
header(s, "03  SYSTEM DESIGN", "静态模型与动态模型：类图 & 时序图", 7)
pic(s, os.path.join(FIG, "02_系统类图.png"), 0.45, 1.35, w=6.4)
pic(s, os.path.join(FIG, "04_会议录制与纪要生成时序图.png"), 7.05, 1.55, w=5.9)
text(s, 0.6, 6.45, 6.2, 0.6, "类图：UI → Service → DAO → Entity 依赖方向清晰，新增 RecordingView/RecordingService；实体关系为 Member 1:* Meeting / RechargeOrder，Meeting 1:0..1 Minutes。", size=11, color=GRAY)
text(s, 7.05, 6.08, 5.9, 0.88, "时序图：创建“进行中”会议 → 摄像头（默认关闭）/麦克风开关切换 + 摄像头/桌面分段录制 + 屏幕共享 → q 收尾并拼接 MP4 → 提取 WAV → Whisper 转写 → 入库并落盘 TXT。", size=10.5, color=GRAY)
footer(s)

# ---------------------------------------------------------------- 8 注册登录+会员
s = add_slide()
header(s, "04  DEMO", "功能演示（一）：注册登录与会员充值", 8)
pic(s, os.path.join(SHOT, "03_register_success.png"), 0.45, 1.4, w=5.35)
pic(s, os.path.join(SHOT, "11_recharge_success.png"), 5.95, 1.4, w=5.35)
text(s, 11.45, 1.55, 1.6, 0.4, "验证要点", size=14, color=NAVY, bold=True)
bullets(s, 11.4, 2.0, 1.8, 4.3, ["7 天体验期", "SHA-256 加密", "30/90/120 天", "有效期内顺延", "订单可追溯", "退出登录返回登录页"], size=11.5, gap=7)
text(s, 0.55, 5.35, 5.3, 0.4, "注册成功：会员名称、手机号、类型、开始/结束时间写入数据库", size=12, color=DARK, align=PP_ALIGN.CENTER)
text(s, 6.05, 5.35, 5.3, 0.4, "季度会员充值：在年会员到期日上顺延 90 天至 2027-07-22", size=12, color=DARK, align=PP_ALIGN.CENTER)
rect(s, 0.65, 6.0, 12.05, 0.86, LIGHT)
text(s, 0.9, 6.04, 11.6, 0.8, [
    [("对应测试用例：", {"bold": True, "color": NAVY, "size": 12.5}), ("1~3 注册与校验、4~5 登录、6~10 会员充值 / 顺延 / 订单、25 退出登录 —— 全部通过", {"size": 12.5})],
    [("演示收尾：", {"bold": True, "color": NAVY, "size": 12}), ("主工作台右上角点击“退出登录” → 清空登录态并返回登录界面", {"size": 12})],
], spacing=1.12)
footer(s)

# ---------------------------------------------------------------- 9 会议演示
s = add_slide()
header(s, "04  DEMO", "功能演示（二）：会议录制、摄像头/麦克风控制与屏幕共享", 9)
pic(s, os.path.join(SHOT, "06_meeting_room.png"), 0.45, 1.3, w=6.0)
pic(s, os.path.join(SHOT, "07_meeting_done.png"), 6.65, 1.3, w=6.0)
text(s, 0.55, 5.12, 6.0, 0.4, "摄像头默认关闭；麦克风独立开关；右侧新增独立录制开关与计时", size=11.5, color=DARK, align=PP_ALIGN.CENTER)
text(s, 6.75, 5.12, 5.9, 0.4, "结束会议：MP4 自动保存；静音录音被识别并提示，不产生幻觉纪要", size=11.5, color=DARK, align=PP_ALIGN.CENTER)
rect(s, 0.65, 5.75, 12.05, 0.95, LIGHT)
text(s, 0.9, 5.87, 11.6, 0.75, [
    [("技术链路：", {"bold": True, "color": NAVY, "size": 13}), ("FFmpeg dshow 摄像头+麦克风（libx264 + AAC）→ 摄像头默认关闭可手动开启、MJPEG 实时预览 → 麦克风独立开关/静音源保护 → 关闭摄像头时 gdigrab 桌面采集 → 分段 concat 拼接 → q 收尾入库", {"size": 12})],
    [("修复记录：", {"bold": True, "color": RED, "size": 13}), ("移除 -shortest 解决视频仅 0.5 秒问题（BUG-004）；实测 6 秒会议正常生成会议视频与屏幕录制分段", {"size": 12})],
], spacing=1.2)
footer(s)

# ---------------------------------------------------------------- 10 纪要演示
s = add_slide()
header(s, "04  DEMO", "功能演示（三）：Whisper 纪要生成与关键字查询", 10)
pic(s, os.path.join(SHOT, "08_minutes_imported.png"), 0.45, 1.3, w=6.05)
pic(s, os.path.join(SHOT, "09_minutes_search.png"), 6.65, 1.3, w=6.05)
text(s, 0.55, 5.12, 6.0, 0.4, "导入样例录音 → 转写生成简体纪要 → 入库 minutes 表并落盘 TXT", size=11.5, color=DARK, align=PP_ALIGN.CENTER)
text(s, 6.75, 5.12, 5.9, 0.4, "按关键字对纪要标题与正文模糊检索并倒序展示；无结果时友好提示", size=11.5, color=DARK, align=PP_ALIGN.CENTER)
rect(s, 0.65, 5.68, 12.05, 1.18, LIGHT)
text(s, 0.9, 5.77, 11.6, 1.02, [
    [("处理管线：", {"bold": True, "color": NAVY, "size": 13}), ("MP4 → 16kHz 单声道 WAV → 时长 ≥1.5s & PCM 峰值 ≥200 校验 → whisper-cli（small-q5_1 模型）→ OpenCC 繁转简 → 领域热词纠错 → 中文标点整理", {"size": 12.5})],
    [("查询安全：", {"bold": True, "color": NAVY, "size": 13}), ("LIKE 参数对 \\、%、_ 转义，输入 % 不再返回全部纪要（BUG-001 修复）", {"size": 12.5})],
    [("清空数据：", {"bold": True, "color": NAVY, "size": 13}), ("点击“清空”经确认删除数据库全部纪要与本地 TXT，列表归零；“重置”仅复位查询（BUG-005 修复）", {"size": 12.5})],
], spacing=1.12)
footer(s)

# ---------------------------------------------------------------- 11 音视频录制演示
s = add_slide()
header(s, "04  DEMO", "功能演示（四）：会议界面独立录制与录制文件管理", 11)
pic(s, os.path.join(SHOT, "14_recording_controls.png"), 0.45, 1.3, w=6.0)
pic(s, os.path.join(SHOT, "14_recording_manager.png"), 6.65, 1.3, w=6.0)
text(s, 0.55, 5.08, 6.0, 0.4, "会议界面：独立录制模式、开始/停止开关、计时、设备状态与保存反馈", size=11.5, color=DARK, align=PP_ALIGN.CENTER)
text(s, 6.75, 5.08, 6.0, 0.4, "音视频录制页：保留文件列表、播放、定位、删除、刷新与打开目录", size=11.5, color=DARK, align=PP_ALIGN.CENTER)
rect(s, 0.65, 5.58, 12.05, 1.42, LIGHT)
text(s, 0.9, 5.68, 11.6, 1.22, [
    [("开关迁移：", {"bold": True, "color": NAVY, "size": 12.5}), ("三种录制模式与开始/停止开关从录制页移入会议室右侧；独立 FFmpeg 进程不影响会议主录制，结束会议自动停止并保存。", {"size": 11.5})],
    [("管理不变：", {"bold": True, "color": NAVY, "size": 12.5}), ("RecordingView 专注录制文件管理，扫描会议录制、屏幕共享与独立录制文件；列表统计、删除确认与目录操作保持原样。", {"size": 11.5})],
    [("验收结果：", {"bold": True, "color": GREEN, "size": 12.5}), ("recording_manager 自动验收通过：音频/桌面视频各约 3 秒生成，列表展示与删除回归通过；JUnit 16/16 通过。", {"size": 11.5})],
], spacing=1.15)
footer(s)

# ---------------------------------------------------------------- 12 测试与修复
s = add_slide()
header(s, "05  TESTING", "测试与缺陷修复：从 15/16 到 16/16", 12)
# KPI 卡
kpis = [("16", "JUnit 自动化用例", BLUE), ("25", "系统测试用例", GREEN), ("5", "发现并修复缺陷", AMBER), ("0", "遗留阻塞问题", SKY)]
for i, (n, t, c) in enumerate(kpis):
    x = 0.65 + i * 3.05
    rect(s, x, 1.4, 2.8, 1.2, WHITE, RGBColor(0xE2, 0xE8, 0xF0))
    rect(s, x, 1.4, 0.08, 1.2, c)
    text(s, x + 0.2, 1.48, 1.0, 0.8, n, size=34, color=c, bold=True)
    text(s, x + 1.1, 1.75, 1.65, 0.6, t, size=12.5, color=GRAY, bold=True)
# 缺陷表
rows = [
    ("缺陷", "问题", "根因与修复", "结果"),
    ("BUG-001", "关键字 % 查询返回全部", "LIKE 通配符未转义 → 转义 \\、%、_", "回归通过"),
    ("BUG-002", "静音录音产生幻觉纪要", "WAV 按 RIFF 块解析 data 块，时长 / 峰值检测 + 幻觉过滤", "正确提示"),
    ("BUG-003", "中文模型路径崩溃 0xC0000409", "切换工作目录，模型改用相对路径", "转写正常"),
    ("BUG-004", "会议视频仅约 0.5 秒", "移除 -shortest，stdin 发送 q 收尾", "6 秒视频正常"),
    ("BUG-005", "纪要“清空”仅复位未删除数据", "确认后清空 minutes 表与纪要文本文件；新增“重置”保留查询复位", "回归通过"),
]
tw = [1.35, 3.35, 5.55, 1.6]
x0, y0 = 0.65, 2.78
rect(s, x0, y0, sum(tw), 0.38, NAVY)
cx = x0
for i, h in enumerate(rows[0]):
    text(s, cx + 0.05, y0 + 0.06, tw[i], 0.28, h, size=12, color=WHITE, bold=True, align=PP_ALIGN.CENTER if i in (0, 3) else PP_ALIGN.LEFT)
    cx += tw[i]
for ri, row in enumerate(rows[1:]):
    y = y0 + 0.38 + ri * 0.5
    rect(s, x0, y, sum(tw), 0.5, WHITE if ri % 2 == 0 else LIGHT, RGBColor(0xE2, 0xE8, 0xF0))
    cx = x0
    for i, v in enumerate(row):
        col = RED if i == 0 else (GREEN if i == 3 else DARK)
        text(s, cx + 0.05, y + 0.08, tw[i] - 0.08, 0.38, v, size=10.5 if i != 2 else 10, color=col, bold=(i in (0, 3)),
             align=PP_ALIGN.CENTER if i in (0, 3) else PP_ALIGN.LEFT)
        cx += tw[i]
# 底部：测试结论
rect(s, 0.65, 5.82, 12.05, 1.0, LIGHT)
text(s, 0.9, 5.93, 11.6, 0.82, [
    [("第一轮：", {"bold": True, "color": NAVY, "size": 13}), ("Tests run: 16, Failures: 1 —— 通配符用例失败，界面验收发现 3 个缺陷", {"size": 12.5})],
    [("最终回归：", {"bold": True, "color": GREEN, "size": 13}), ("Tests run: 16, Failures: 0, Errors: 0, Skipped: 0 → BUILD SUCCESS；15 个界面验收场景全部通过（新增 camera_toggle、mic_toggle、recording_manager、minutes_clear 回归）", {"size": 12})],
], spacing=1.2)
footer(s)

# ---------------------------------------------------------------- 13 测试用例说明与示例
s = add_slide()
header(s, "05  TESTING · TEST CASE EXAMPLES", "测试用例说明与示例：从设计方法到可验证结论", 13)
text(s, 46.8 / 72, 94.5 / 72, 853.2 / 72, 26 / 72,
     [[("测试用例说明：统一要素 + 四类设计方法", {"bold": True, "color": NAVY, "size": 17})]], size=17)
rect(s, 46.8 / 72, 124.2 / 72, 853.2 / 72, 52 / 72, RGBColor(0xEF, 0xF6, 0xFF), RGBColor(0xBF, 0xDB, 0xFE))
text(s, 51.5 / 72, 128.0 / 72, 844 / 72, 45 / 72, [
    [("▍统一要素：", {"bold": True, "color": BLUE, "size": 11.5}),
     ("用例编号 → 测试模块 → 测试目标 → 前置条件 → 输入数据 → 操作步骤 → 预期结果 → 实际结果 → 结论", {"color": DARK, "size": 11.5})],
    [("▍设计方法：", {"bold": True, "color": BLUE, "size": 11.5}),
     ("等价类划分（合法 / 非法输入） · 边界值（1.5 秒、5 位密码） · 场景法（续费顺延） · 错误推测（% / _ 通配符）", {"color": DARK, "size": 11.5})],
], size=11.5, spacing=1.25)
text(s, 46.8 / 72, 185.2 / 72, 560 / 72, 24 / 72,
     [[("典型测试用例举例（摘自 25 条系统用例）", {"bold": True, "color": NAVY, "size": 16})]], size=16)
text(s, 612.0 / 72, 187.2 / 72, 288 / 72, 20 / 72,
     [[("覆盖异常校验 / 业务规则 / 静音防护 / 缺陷回归", {"color": GRAY, "size": 10.5})]], size=10.5, align=PP_ALIGN.RIGHT)

# 测试用例示例表
tc_cols = [56, 176, 232, 280, 109.2]
tc_x = [46.8]
for cw in tc_cols:
    tc_x.append(tc_x[-1] + cw)
tc_total = sum(tc_cols)
tc_head_y, tc_head_h, tc_row_h = 218.0, 28.0, 50.0
tc_row_y0 = tc_head_y + tc_head_h
rect(s, 46.8 / 72, tc_head_y / 72, tc_total / 72, tc_head_h / 72, NAVY)
tc_headers = [("编号", PP_ALIGN.CENTER), ("测试项（设计方法）", PP_ALIGN.LEFT), ("测试数据 / 操作步骤", PP_ALIGN.LEFT), ("预期结果", PP_ALIGN.LEFT), ("实际结论", PP_ALIGN.CENTER)]
for i, (label, align) in enumerate(tc_headers):
    text(s, (tc_x[i] + 3.6) / 72, (tc_head_y + 4.5) / 72, (tc_cols[i] - 7.2) / 72, 20 / 72,
         [[(label, {"bold": True, "color": WHITE, "size": 11.5})]], size=11.5, align=align)
tc_rows = [
    ("TC-02", "注册表单校验（等价类/边界值）", "空名称 / 非法手机号 / 5 位密码 / 两次密码不一致，分别提交注册", "拦截全部 4 类非法输入并提示具体原因，不写入 member 表", [("通过", GREEN, True)]),
    ("TC-07", "会员充值与到期顺延（场景法）", "有效期内会员充值季度套餐：原到期日顺延 90 天，而非从当前时间重算", "原到期时间加 90 天至 2027-07-22，并生成“已支付”订单", [("通过", GREEN, True)]),
    ("TC-18", "静音 / 过短录音防护（边界值）", "输入数字静音 WAV，或时长不足 1.5 秒的 WAV 请求生成纪要", "识别为无效录音并提示；不调用 Whisper、不写入 minutes 表", [("首轮失败", RED, True), ("回归通过", GREEN, True)]),
    ("TC-21", "LIKE 通配符查询（错误推测）", "关键字分别输入 % 和 _ 执行纪要模糊检索，验证 SQL LIKE 转义", "仅匹配正文真正含有 % 或 _ 的纪要，不因通配符返回全部记录", [("首轮失败", RED, True), ("回归通过", GREEN, True)]),
]
for ri, (cid, item, steps, expected, results) in enumerate(tc_rows):
    y = tc_row_y0 + ri * tc_row_h
    rect(s, 46.8 / 72, y / 72, tc_total / 72, tc_row_h / 72, WHITE if ri % 2 == 0 else LIGHT, RGBColor(0xE2, 0xE8, 0xF0))
    ty, th = (y + 5.0) / 72, (tc_row_h - 8.0) / 72
    text(s, (tc_x[0] + 3.6) / 72, ty, (tc_cols[0] - 7.2) / 72, th,
         [[(cid, {"bold": True, "color": BLUE, "size": 10.5})]], size=10.5, align=PP_ALIGN.CENTER, spacing=1.18)
    text(s, (tc_x[1] + 3.6) / 72, ty, (tc_cols[1] - 7.2) / 72, th,
         [[(item, {"bold": True, "color": NAVY, "size": 10.5})]], size=10.5, spacing=1.18)
    text(s, (tc_x[2] + 3.6) / 72, ty, (tc_cols[2] - 7.2) / 72, th,
         [[(steps, {"color": DARK, "size": 10.5})]], size=10.5, spacing=1.18)
    text(s, (tc_x[3] + 3.6) / 72, ty, (tc_cols[3] - 7.2) / 72, th,
         [[(expected, {"color": DARK, "size": 10.5})]], size=10.5, spacing=1.18)
    text(s, (tc_x[4] + 3.6) / 72, ty, (tc_cols[4] - 7.2) / 72, th,
         [[(txt, {"bold": b, "color": col, "size": 10.0})] for txt, col, b in results], size=10.0, align=PP_ALIGN.CENTER, spacing=1.18)
tc_note_y = tc_row_y0 + 4 * tc_row_h + 14
rect(s, 46.8 / 72, tc_note_y / 72, tc_total / 72, 38 / 72, LIGHT, RGBColor(0xE2, 0xE8, 0xF0))
text(s, 51.5 / 72, (tc_note_y + 4.0) / 72, 844 / 72, 30 / 72, [
    [("判定口径：", {"bold": True, "color": NAVY, "size": 11}),
     ("通过 = 实际与预期一致；首轮失败 = 差异可复现并登记缺陷（TC-18 → BUG-002，TC-21 → BUG-001），修复后回归通过。", {"color": DARK, "size": 11})],
], size=11, spacing=1.2)
s.notes_slide.notes_text_frame.text = (
    "这页说明测试用例的写法与示例。每条用例统一包含编号、模块、目标、前置条件、输入数据、操作步骤、预期结果、实际结果和结论，"
    "并综合使用等价类、边界值、场景法和错误推测进行设计。示例覆盖注册表单校验、会员充值与到期顺延、静音录音防护以及 LIKE 通配符查询。"
    "其中 TC-18 和 TC-21 首轮失败并分别登记为 BUG-002、BUG-001，修复后均回归通过。"
)
footer(s)

# ---------------------------------------------------------------- 14 AI 辅助与差异
s = add_slide()
header(s, "06  AI & DIFFERENCES", "AI 辅助开发与实现差异说明", 14)
text(s, 0.65, 1.35, 6.1, 0.4, "AI 辅助：提示词 → 结果 → 本地验证", size=17, color=NAVY, bold=True)
bullets(s, 0.55, 1.85, 6.25, 4.9, [
    ("需求与架构：", "AI 给出分层包结构、Maven 依赖、四表 schema 与六大模块实现方案，小组按计划拆分落地"),
    ("环境搭建：", "FFmpeg 从 imageio-ffmpeg wheel 提取；模型经 hf-mirror.com 下载；版本管理由 SlikSVN 切换 Git 并迁移历史至 GitHub 公开仓库"),
    ("排错修复：", "AI 协助定位 LIKE 通配符、静音幻觉、中文模型路径、-shortest、纪要清空未删除数据五个缺陷，全部在本机复现并回归验证"),
    ("文档交付：", "AI 辅助生成 6 张设计图、报告/会议记录排版；会议界面独立录制开关与录制文件管理页同步更新；所有截图、测试日志、数据库与 Git 提交日志均为本地真实执行结果"),
], size=12.5, gap=9)
text(s, 7.1, 1.35, 5.7, 0.4, "与任务书 / 示例要求的差异", size=17, color=NAVY, bold=True)
diffs = [
    ("AI 接口", "在线 Whisper OpenAI API → 本地 whisper.cpp + OpenAI Whisper 模型（离线、无 Key）"),
    ("麦克风与录音", "本机麦克风采集为数字静音 → 麦克风开关 + 静音保护 + 检测提示；新增独立音视频录制与导入录音验证通道"),
    ("屏幕共享", "单机演示级：摄像头默认关闭可手动开启、麦克风独立开关、gdigrab 录制 + Robot 预览（未实现 WebRTC 多端）"),
    ("在线支付", "按任务书允许采用模拟支付弹层，未接支付宝 / 微信真实 API"),
    ("进度计划", "未装 Project → Python Matplotlib 按 CPM 绘制 AON 网络图与甘特图（8 天）"),
]
yy = 1.85
for k, v in diffs:
    rect(s, 7.1, yy, 5.55, 0.84, LIGHT, RGBColor(0xE2, 0xE8, 0xF0))
    text(s, 7.22, yy + 0.08, 1.25, 0.3, k, size=12, color=BLUE, bold=True)
    text(s, 7.22, yy + 0.35, 5.3, 0.48, v, size=10.5, color=DARK)
    yy += 0.95
footer(s)

# ---------------------------------------------------------------- 15 总结
s = add_slide()
rect(s, 0, 0, SW, SH, NAVY)
rect(s, 0, 0, SW, 0.08, SKY)
text(s, 0.9, 0.75, 11.6, 0.8, "项目总结与展望", size=36, color=WHITE, bold=True)
rect(s, 0.93, 1.68, 1.4, 0.06, SKY)
cols = [
    ("项目成果", ["六大模块全部实现并通过真实验收（含独立音视频录制管理）", "16 项 JUnit + 25 条系统用例 + 15 个界面验收场景", "5 个缺陷修复并回归 16/16", "Git 提交历史 + GitHub 三人协作 + 6 张设计图"], GREEN),
    ("亮点", ["FFmpeg 摄像头默认关闭 / 麦克风独立开关 / 实时预览 / 分段拼接", "会议界面独立录制开关 + 屏幕共享 + 录制文件统一管理", "whisper.cpp 本地离线转写 + 热词纠错 + 纪要真正清空", "WAV 静音检测 + 分层架构与单元测试"], SKY),
    ("不足与展望", ["本机麦克风采集为数字静音，依赖静音保护与导入录音验证", "录制文件使用系统默认播放器，未内嵌播放与剪辑", "单机屏幕共享，未支持多端实时；未接云支付与云端大模型", "后续：接口抽象、WebRTC、内嵌播放器与音量显示"], AMBER),
]
for i, (t, items, c) in enumerate(cols):
    x = 0.9 + i * 4.05
    rect(s, x, 2.15, 3.75, 3.5, RGBColor(0x10, 0x2B, 0x4E))
    rect(s, x, 2.15, 3.75, 0.08, c)
    text(s, x + 0.25, 2.4, 3.25, 0.45, t, size=20, color=WHITE, bold=True)
    bullets(s, x + 0.18, 3.0, 3.4, 2.5, items, size=12, color=RGBColor(0xCB, 0xD5, 0xE1), gap=7)
text(s, 0.9, 6.05, 11.6, 0.7, "谢谢各位老师！请批评指正", size=30, color=WHITE, bold=True, align=PP_ALIGN.CENTER)
text(s, 0.9, 6.75, 11.6, 0.4, "智能会议系统 · 组长 姚世雄 · 研发 闫泽韬 · 测试 向标", size=13, color=RGBColor(0x94, 0xA3, 0xB8), align=PP_ALIGN.CENTER)

prs.save(OUT)
print("saved", OUT, len(prs.slides), "slides")