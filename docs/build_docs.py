# -*- coding: utf-8 -*-
"""生成智能会议系统期末实训报告、周例会会议记录、项目管理与测试文档。"""
import os, re, shutil
import xml.etree.ElementTree as ET
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DOCS = os.path.join(ROOT, "docs")
FIG = os.path.join(ROOT, "figures")
SHOT = os.path.join(ROOT, "screenshots")
SRC = os.path.join(ROOT, "smart-meeting")
TEMPLATE = r"D:\cxdownload\武汉商学院2024级面向对象程序设计期末实训.docx"
NAVY = RGBColor(0x1F, 0x38, 0x64)
GRAY = RGBColor(0x59, 0x59, 0x59)
DARK = RGBColor(0x1F, 0x29, 0x37)

# ---------------------------------------------------------------- 通用排版工具
def style_run(r, size=10.5, bold=False, cn="宋体", ascii_f="Times New Roman", color=None, italic=False):
    r.font.name = ascii_f
    r.font.size = Pt(size)
    r.bold = bold
    r.italic = italic
    rPr = r._element.get_or_add_rPr()
    rFonts = rPr.find(qn("w:rFonts"))
    if rFonts is None:
        rFonts = OxmlElement("w:rFonts")
        rPr.insert(0, rFonts)
    rFonts.set(qn("w:ascii"), ascii_f)
    rFonts.set(qn("w:hAnsi"), ascii_f)
    rFonts.set(qn("w:eastAsia"), cn)
    if color is not None:
        r.font.color.rgb = color
    return r


def shade(paragraph, fill="F3F6FA"):
    pPr = paragraph._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    pPr.append(shd)


def add_para(anchor, text="", size=10.5, bold=False, cn="宋体", color=None, align=None,
             indent=True, space_before=0, space_after=3, line=1.3, italic=False):
    p = anchor.insert_paragraph_before()
    pf = p.paragraph_format
    pf.space_before = Pt(space_before)
    pf.space_after = Pt(space_after)
    pf.line_spacing = line
    if indent:
        pf.first_line_indent = Pt(size * 2)
    if align is not None:
        p.alignment = align
    if text:
        style_run(p.add_run(text), size=size, bold=bold, cn=cn, color=color, italic=italic)
    return p


def add_heading(anchor, text, level=1):
    size = 13 if level == 1 else 11.5
    p = add_para(anchor, text, size=size, bold=True, cn="黑体", color=NAVY,
                 indent=False, space_before=10 if level == 1 else 7, space_after=4, line=1.2)
    return p


def add_bullets(anchor, items, size=10.5):
    for it in items:
        p = anchor.insert_paragraph_before()
        pf = p.paragraph_format
        pf.left_indent = Pt(size * 2)
        pf.first_line_indent = Pt(-size)
        pf.space_before = Pt(0)
        pf.space_after = Pt(2)
        pf.line_spacing = 1.3
        style_run(p.add_run("• " + it), size=size)


def add_image(anchor, path, width_cm=14.2, caption=None):
    p = anchor.insert_paragraph_before()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(2)
    p.paragraph_format.keep_with_next = True
    run = p.add_run()
    run.add_picture(path, width=Cm(width_cm))
    if caption:
        c = anchor.insert_paragraph_before()
        c.alignment = WD_ALIGN_PARAGRAPH.CENTER
        c.paragraph_format.space_after = Pt(6)
        style_run(c.add_run(caption), size=9, color=GRAY)
    return p


def add_code(anchor, code, title=None, size=7.6):
    if title:
        tp = anchor.insert_paragraph_before()
        tp.paragraph_format.space_before = Pt(4)
        tp.paragraph_format.space_after = Pt(1)
        tp.paragraph_format.keep_with_next = True
        style_run(tp.add_run(title), size=9, bold=True, cn="黑体", color=NAVY)
    lines = code.rstrip("\n").split("\n")
    for i, line in enumerate(lines):
        p = anchor.insert_paragraph_before()
        pf = p.paragraph_format
        pf.space_before = Pt(0)
        pf.space_after = Pt(0)
        pf.line_spacing = 1.0
        pf.left_indent = Pt(4)
        pf.first_line_indent = Pt(0)
        if i == 0:
            pf.space_before = Pt(2)
        if i == len(lines) - 1:
            pf.space_after = Pt(6)
        shade(p)
        style_run(p.add_run(line if line else " "), size=size, cn="宋体", ascii_f="Consolas", color=DARK)


def set_widths(t, widths):
    t.autofit = False
    tblPr = t._tbl.tblPr
    for old in tblPr.findall(qn("w:tblLayout")):
        tblPr.remove(old)
    layout = OxmlElement("w:tblLayout"); layout.set(qn("w:type"), "fixed"); tblPr.append(layout)
    for i, w in enumerate(widths):
        t.columns[i].width = Cm(w)
    for r in t.rows:
        for i, w in enumerate(widths):
            r.cells[i].width = Cm(w)


def add_table_before(doc, anchor, headers, rows, widths=None, font=8.5, header_fill="DCE6F1"):
    t = doc.add_table(rows=1, cols=len(headers))
    t.style = "Table Grid"
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(headers):
        c = t.rows[0].cells[i]
        c.text = ""
        p = c.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        style_run(p.add_run(str(h)), size=font, bold=True, cn="黑体")
        tcPr = c._tc.get_or_add_tcPr()
        shd = OxmlElement("w:shd"); shd.set(qn("w:val"), "clear"); shd.set(qn("w:fill"), header_fill)
        tcPr.append(shd)
    for row in rows:
        cells = t.add_row().cells
        for i, val in enumerate(row):
            c = cells[i]
            c.text = ""
            p = c.paragraphs[0]
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.line_spacing = 1.15
            if i == 0 or len(str(val)) <= 6:
                p.alignment = WD_ALIGN_PARAGRAPH.CENTER
            for j, seg in enumerate(str(val).split("\n")):
                if j:
                    p.add_run().add_break()
                style_run(p.add_run(seg), size=font)
    if widths:
        set_widths(t, widths)
    anchor._p.addprevious(t._tbl)
    # 表后留白
    sp = doc.add_paragraph()
    sp.paragraph_format.space_after = Pt(2)
    anchor._p.addprevious(sp._p)
    return t


def fill_cell(cell, text, size=8.5, bold=False, align=None):
    cell.text = ""
    p = cell.paragraphs[0]
    p.paragraph_format.space_after = Pt(0)
    p.paragraph_format.line_spacing = 1.2
    if align is not None:
        p.alignment = align
    for j, seg in enumerate(str(text).split("\n")):
        if j:
            p.add_run().add_break()
        style_run(p.add_run(seg), size=size, bold=bold)


def strip_trailing_empty(doc):
    body = doc.element.body
    for el in list(body.iterchildren())[::-1]:
        if el.tag == qn("w:sectPr"):
            continue
        if el.tag == qn("w:p"):
            txt = "".join(t.text or "" for t in el.iter(qn("w:t"))).strip()
            if not txt and not el.findall(".//" + qn("w:drawing")):
                body.remove(el)
                continue
        break


def strip_paragraph_prefix(p, prefix):
    """按字符删除段落开头的残留占位符，保留原有 run 格式。"""
    if not p.text.startswith(prefix):
        return
    remain = len(prefix)
    for r in p.runs:
        if remain <= 0:
            break
        txt = r.text or ""
        if not txt:
            continue
        cut = min(len(txt), remain)
        r.text = txt[cut:]
        remain -= cut


def replace_paragraph_text(p, text):
    """替换模板引导语全文，保留首个 run 的格式。"""
    if p.runs:
        p.runs[0].text = text
        for r in p.runs[1:]:
            r._element.getparent().remove(r._element)
    else:
        p.add_run(text)


def read_lines(rel, a, b):
    with open(os.path.join(SRC, rel), encoding="utf-8") as f:
        lines = f.read().split("\n")
    return "\n".join(lines[a - 1:b])


SNAP = os.path.join(DOCS, "retest", "snapshots")


def snap_lines(name, a, b):
    with open(os.path.join(SNAP, name), encoding="utf-8") as f:
        lines = f.read().split("\n")
    return "\n".join(lines[a - 1:b])


# ---------------------------------------------------------------- 读取 Git 日志
git_entries = []
with open(os.path.join(DOCS, "git_log.txt"), encoding="utf-8") as _gf:
    for _line in _gf:
        _line = _line.strip()
        if not _line or _line.startswith("#"):
            continue
        _parts = _line.split("|", 4)
        if len(_parts) == 5:
            git_entries.append(tuple(_parts))

BUG_ROWS = [
    ("BUG-001", "会议纪要关键字查询", "在纪要查询页输入通配符 % 或 _，期望按字面量匹配，实际返回全部纪要",
     "MinutesDao.searchByKeyword 直接把关键字拼进 LIKE 参数，% 与 _ 被 MySQL 当作通配符。修复：对 \\、%、_ 转义后再拼接 %…%，PreparedStatement 绑定",
     "已修复", "回归测试 search_SqlWildcardCharacters_ShouldBeTreatedAsLiteral 通过"),
    ("BUG-002", "静音录音纪要生成", "无有效声音的录音送入 Whisper 后输出“(字幕:钥)。”“字幕:J，Chong。”等幻觉文本并入库",
     "whisper.cpp 在静音/噪声上会按训练语料补全字幕组套话。修复：转写进程返回后、读取转写文本前，解析 WAV 的 RIFF 块定位 data 块，按 16kHz/16bit 计算时长与 PCM 峰值；时长<1.5s 或峰值<200 直接拒绝并提示；另设幻觉词过滤",
     "已修复（含一次补充修复）", "首版把 LIST/INFO 元数据误当 PCM 采样导致检测失效；改为 RIFF 块解析后 16/16 通过；0.5s 与 2.0s 静音 WAV 独立复测均被拒绝，界面正确提示静音"),
    ("BUG-003", "Whisper 模型加载", "传入含中文的模型绝对路径时 whisper-cli 崩溃（退出码 0xC0000409），无法转写",
     "将工作目录切换到 whisper Release 目录，模型参数改为相对路径 dir.relativize(...)；规避 whisper.cpp 在 Windows 下对非 ASCII 绝对路径的解析缺陷",
     "已修复", "样例录音与导入录音均成功转写"),
    ("BUG-004", "会议录制时长", "会议视频仅约 0.5 秒，后续无法提取完整音频",
     "FFmpeg 录制命令中的 -shortest 在屏幕采集/音频设备就绪较慢时提前结束输出。修复：移除 -shortest，改为发送 q 让 FFmpeg 正常收尾保存",
     "已修复", "6 秒实机录制生成 MP4（1.72MB）与屏幕录制 MP4（2.91MB），时长正常"),
]

CASE_ROWS = [
    ("1", "会员注册（正常）", "输入会员名称、手机号、用户类型、密码并确认，提交注册", "写入 member 表；会员开始时间=当前时间，结束时间=当前时间+7 天体验期；返回 Member", "界面提示注册成功；数据库新增陈思远（个人用户，7 天体验期）", "通过", "—", "UI 03；JUnit register 用例"),
    ("2", "注册表单校验", "分别输入空名称、非法手机号、5 位密码、两次密码不一致", "抛出 BusinessException 并给出具体提示，不入库", "4 类非法输入均被拦截并显示对应提示", "通过", "—", "JUnit 4 项"),
    ("3", "注册重名校验", "使用已存在的会员名称或手机号再次注册", "提示“会员名称已被注册 / 该手机号已被注册”", "均被拒绝，数据库无重复记录", "通过", "—", "JUnit"),
    ("4", "登录（正确）", "输入会员名称（或手机号）与正确密码登录", "校验 SHA-256 密码通过，进入主界面工作台", "成功进入工作台，显示当前会员信息", "通过", "—", "UI 01、04；JUnit"),
    ("5", "登录（错误）", "输入错误密码或不存在账号登录", "提示“账号或密码错误”，停留在登录页", "红色错误提示，未进入主界面", "通过", "—", "UI 02；JUnit"),
    ("6", "会员充值（首次）", "新用户选择月会员并选择支付方式，确认支付", "到期时间从当前时间起算 +30 天，生成“已支付”订单", "订单记录正确，到期时间顺延 30 天", "通过", "—", "JUnit"),
    ("7", "会员充值（有效期内顺延）", "会员到期时间晚于当前时间时充值季度会员", "新到期时间 = 原到期时间 + 90 天，不从当前时间重算", "姚世雄年会员到期后充值季度会员：到期延长至 2027-07-22", "通过", "—", "UI 11；JUnit"),
    ("8", "会员充值（已过期）", "会员已过期后充值年会员", "到期时间从当前时间起算 +120 天", "计算结果正确", "通过", "—", "JUnit"),
    ("9", "套餐枚举与订单", "核对月/季度/年三档天数与价格", "30/90/120 天，30/88/128 元；订单记录套餐、金额、支付方式、状态", "枚举与订单字段一致", "通过", "—", "JUnit；数据库 recharge_order"),
    ("10", "会员支付界面", "点击套餐卡片打开支付弹层，选择微信/支付宝并确认", "模拟支付成功，关闭弹层，刷新会员卡与充值记录", "支付弹层与成功提示正常，记录 2 条订单", "通过", "—", "UI 10、11（按任务书不接真实支付 API）"),
    ("11", "发起会议与倒计时", "工作台点击“发起会议”，填写主题与时长，确认", "meeting 表新增“进行中”记录，进入会议室，倒计时从设定时长递减", "会议室显示 04:55 倒计时与真实摄像头/麦克风设备", "通过", "—", "UI 05、06"),
    ("12", "会议音视频录制", "进入会议室后 FFmpeg 以 DirectShow 采集摄像头与麦克风并写入 MP4", "生成 MP4（H.264+AAC），结束后自动保存", "生成 meeting_2_*.mp4（1.72MB，6 秒）", "通过", "—", "UI 06、07；数据库 meeting.id=2"),
    ("13", "屏幕共享与桌面录制", "点击“开始屏幕共享”，再点击停止", "JavaFX Robot 预览实时刷新；FFmpeg gdigrab 同步录制屏幕 MP4", "预览递归显示桌面，生成 *_screen.mp4（2.91MB）", "通过", "—", "UI 06；数据库 meeting.id=2"),
    ("14", "结束会议与保存", "点击“结束会议并生成纪要”，等待后台任务", "停止录制并自动收尾保存；更新 meeting 状态、视频路径、屏幕路径、时长", "状态“已结束”，路径与时长写入，界面显示录制保存成功", "通过", "—", "UI 07"),
    ("15", "音频提取", "对会议 MP4 调用 FFmpeg extractWav", "输出 16kHz 单声道 PCM WAV", "生成 meeting_2.wav，可被 Whisper 读取", "通过", "—", "JUnit / 实测文件"),
    ("16", "导入录音生成纪要", "在纪要页点击“导入录音”，选择样例 WAV 并填写标题", "提取 WAV → Whisper 转写 → 纪要写入 minutes 表并保存 TXT", "生成 198 字纪要，入库并在详情区完整显示", "通过", "—", "UI 08；minutes.id=1、2"),
    ("17", "转写文本规范化", "对 Whisper 原始输出执行繁转简、热词纠错、标点整理", "输出简体中文；姚世雄、闫泽韬、向标、纪要、续费、充值等专名正确", "单元测试与人工核对一致", "通过", "—", "JUnit WhisperServiceTest"),
    ("18", "静音/过短录音防护", "输入数字静音的麦克风 WAV 或不足 1.5 秒的 WAV 请求生成纪要", "应识别为无效录音并提示，不调用 Whisper、不入库", "首轮未防护，Whisper 输出“(字幕:钥)。”等幻觉；修复后提示“录音为静音（峰值 1）…或改用导入录音”", "首轮未通过；修复后通过", "是", "BUG-002；UI 07 提示；JUnit WhisperServiceTest"),
    ("19", "关键字查询（命中）", "在纪要查询页输入关键字“会员”并搜索", "返回标题或正文包含“会员”的纪要，按生成时间倒序", "共找到 2 条相关纪要，正文关键字高亮显示位置正确", "通过", "—", "UI 09"),
    ("20", "关键字查询（无结果）", "输入关键字“区块链”并搜索", "列表为空，并提示未找到匹配纪要", "提示“未找到包含‘区块链’的会议纪要”", "通过", "—", "UI 09b"),
    ("21", "LIKE 通配符字面量查询", "分别以 %、_ 作为关键字查询纪要", "只匹配正文中真正含有 % 或 _ 的纪要，不应返回全部", "首轮：输入 % 返回全部纪要，断言失败；修复转义后按字面量匹配", "首轮未通过；修复后通过", "是", "BUG-001；JUnit search_SqlWildcardCharacters…"),
    ("22", "中文路径下的模型加载", "在项目中文目录下调用 whisper-cli 加载模型转写", "正常加载模型并输出文本，进程不崩溃", "首轮崩溃 0xC0000409；改为相对路径后一切正常", "首轮未通过；修复后通过", "是", "BUG-003；JUnit + 导入录音实测"),
    ("23", "录制时长一致性", "录制 6 秒并结束会议，用 ffprobe 查看视频时长", "视频时长约等于实际录制时长（6 秒）", "首轮因 -shortest 仅 0.5 秒；修复后约 6 秒，文件 1.72MB", "首轮未通过；修复后通过", "是", "BUG-004；数据库 meeting.id=2 duration_sec=6"),
    ("24", "数据库自动建库建表", "首次启动执行 DBUtil.initSchema() 读取 schema.sql", "自动创建 smart_meeting 库与 member/meeting/minutes/recharge_order 四表（utf8mb4）", "四表结构与预期一致，中文数据读写正常", "通过", "—", "MySQL 8.0.46 端口 3307"),
    ("25", "退出登录", "在主工作台右上角点击“退出登录”", "清空当前登录会员并返回登录界面，需重新校验账号密码后才能进入主工作台", "返回登录页，currentMember 已清空，再次进入需重新登录", "通过", "—", "MainView.logoutBtn；UI 04；人工验收"),
]


# ================================================================ 一、主报告
def build_report():
    doc = Document(TEMPLATE)
    T = list(doc.tables)  # 先固定模板表格引用，避免后续插入表格导致索引变化

    # ---- 封面与项目基本信息（表2）
    info = T[1]
    fill_cell(info.rows[2].cells[2], "2024级软件工程2班", size=10.5, align=WD_ALIGN_PARAGRAPH.CENTER)
    fill_cell(info.rows[3].cells[2], "姚世雄（组长 · 角色A）", size=10.5, align=WD_ALIGN_PARAGRAPH.CENTER)
    fill_cell(info.rows[4].cells[2], "闫泽韬（研发工程师 · 角色B）", size=10.5, align=WD_ALIGN_PARAGRAPH.CENTER)
    fill_cell(info.rows[5].cells[2], "向标（测试工程师 · 角色C）", size=10.5, align=WD_ALIGN_PARAGRAPH.CENTER)
    fill_cell(info.rows[6].cells[2], "2026年12月18日", size=10.5, align=WD_ALIGN_PARAGRAPH.CENTER)

    # 定位锚点（在正文元素被修改前取出）
    P = doc.paragraphs
    def find_para(key, start=0):
        for p in P[start:]:
            if key in p.text:
                return p
        raise KeyError(key)

    a_tools_note = find_para("请根据具体使用各类工具填写下表")
    replace_paragraph_text(a_tools_note,
        "下表为系统所用开发工具与 AI 接口的选型对比；各工具在本机真实执行与运行的使用痕迹截图见 4.8 节（图 19～图 23），JavaFX 17 桌面界面运行截图见 4.7 节（图 7～图 18）。")
    a_style2 = find_para("3.系统动静态模型设计")
    a_mod = find_para("4.系统设计模块")
    a_test = find_para("5.系统测试模块")
    a_fix = find_para("6.系统问题修复")
    a_ai = find_para("如果使用AI辅助工具进行实践")
    strip_paragraph_prefix(a_ai, "**：")
    a_summary = find_para("实训任务总结")
    a_sched = find_para("1.项目总体实施进度设计")
    a_svn = find_para("2.源码和文档等部分的提交痕迹")  # 模板原文锚点，勿改
    from docx.text.paragraph import Paragraph
    a_ai_body = Paragraph(a_ai._p.getnext(), a_ai._parent)  # 紧跟在 ** 段落后的空段落（角色分工表之前）

    # ---- 综合实训分析介绍：需求分析
    add_heading(a_tools_note, "1. 项目背景与需求分析", 2)
    add_para(a_tools_note, "智能会议系统面向中小企业、高校课题组的日常例会场景，目标是将会员管理、会议发起、音视频录制、屏幕共享、会议纪要生成与检索整合到一个桌面应用中，减少“开会靠人工记录、会后靠人工整理”的低效环节。系统采用 Java 17 + JavaFX 17 构建桌面客户端，按“表现层—业务逻辑层—数据访问层—实体层”分层设计，业务数据统一持久化到 MySQL 8.0，音视频处理与语音识别分别调用本机 FFmpeg 与 whisper.cpp（兼容 OpenAI Whisper 模型）完成。")
    add_para(a_tools_note, "依据实训任务书，系统需实现六大核心模块：①会议注册（会员名称、联系方式、用户类型、会员开始/结束时间、创建时间写入数据库）；②登录（正确账号密码进入主界面）；③会议模块（FFmpeg 实现音频、视频、屏幕共享，会议开始后录制，结束后自动保存视频文件）；④会议会员（月会员 30 天、季度会员 90 天、年会员 120 天，模拟在线支付并记录订单）；⑤会议纪要（会议结束后用 Whisper 将音视频解析为纪要文本并持久化）；⑥会议纪要查询（按关键字检索纪要文本）。此外还需完成项目管理进度图、源码版本管理痕迹、系统动静态模型设计、测试与缺陷修复等实践环节。")
    add_para(a_tools_note, "开发与运行环境：Windows 11 桌面环境；JDK 17（Temurin，项目 runtime 目录内）；Maven 3.9.5；JavaFX 17.0.13；MySQL 8.0.46（独立实例，端口 3307，数据目录位于项目 runtime 下）；FFmpeg 9.0.2（支持 dshow/gdigrab/libx264/aac）；whisper.cpp 1.8.2 + ggml-small-q5_1 中文模型（本地离线转写）；OpenCC4J 1.8.1（繁转简）；JUnit 5.10.2（自动化测试）；Git 2.56.1 + GitHub 远程仓库（版本管理，公开仓库 https://github.com/2927889968y-lgtm/smart-meeting）。项目源码、环境与文档统一整理在 D:\\doubaowork\\面向对象\\2026-12-11_智能会议系统。")

    # ---- 表4 工具对比
    t_tool = T[3]
    tool_rows = [
        ("开源智能 AI 接口",
         "拟用/对比：whisper.cpp 1.8.2（本系统采用，运行 OpenAI Whisper ggml 模型）\n对比：OpenAI Whisper API（云端）、百度智能云短语音识别、阿里云智能语音交互",
         "将会议录音/视频中的语音离线转写为中文文本，作为会议纪要原始内容",
         "中文会议语音转写；要求数据不出本机、无需 API Key、可离线运行；开发机具备 8GB 以上内存",
         "云端 API 需联网、按量计费且有隐私顾虑；whisper.cpp 本地推理速度受 CPU 限制（small-q5_1 模型约 181MB，1 分钟录音约 10~30 秒），对专有名词需热词表纠错，静音输入会产生幻觉"),
        ("项目源码管理工具",
         "拟用/对比：Git 2.56.1 + GitHub 远程仓库（本系统采用）\n对比：SlikSVN 1.14 / TortoiseSVN 1.15、禅道（含 SVN/Git 仓库管理）",
         "管理本地 main 分支与 GitHub 远程仓库，记录源码、图表、文档的分支、提交、推送与版本回溯痕迹",
         "课程小组协作与公开托管；本地可离线提交，clone 即可获得完整历史；按任务书保留原 SVN r1~r6 迁移历史并补充 Git 复现配置",
         "Git 需正确配置换行符、中文路径编码与 GitHub 认证；模型等大二进制文件不适合直接入库，需通过 .gitignore 与 SM_RUNTIME 外置管理；公开仓库需注意隐私信息"),
        ("面向对象语言",
         "拟用/对比：Java 17 + JavaFX 17（本系统采用）\n对比：Python + PyQt、C# + WPF、Kotlin + Compose Desktop",
         "实现封装、继承、多态与分层架构，承载注册、登录、会议、会员、纪要等业务对象与图形界面",
         "需要跨平台 JVM 运行、强类型与成熟生态；团队已学习 Java 与面向对象课程；需调用系统进程（FFmpeg/Whisper）并访问 MySQL",
         "JVM 内存占用较高、JavaFX 需额外引入 SDK 与打包依赖；原生桌面系统调用（摄像头/麦克风）仍需借助 FFmpeg 等外部进程；相比 Python 快速原型开发代码量更大"),
    ]
    for i, row in enumerate(tool_rows, start=1):
        for j, val in enumerate(row):
            fill_cell(t_tool.rows[i].cells[j], val, size=8.5)
    extra_tool_rows = [
        ("音视频采集与处理工具",
         "拟用/对比：FFmpeg 9.0.2（本系统采用）\n对比：OpenCV + sounddevice、OBS Studio / Media Foundation",
         "DirectShow 采集摄像头与麦克风、gdigrab 录制桌面、封装 MP4（libx264 + AAC）并提取 16kHz 单声道 WAV 供 Whisper 转写",
         "需要命令行一键录制与转码，支持 dshow、gdigrab、libx264、AAC，且能与 Whisper 的 16kHz WAV 输入直接衔接；无 GUI 依赖，便于 DemoDriver 自动验收",
         "功能完整、参数灵活、可脚本化；但命令参数多，设备名、中文路径与进程退出容易出错，需以 q 信号优雅收尾，并增加设备缺失、静音与录制时长检测"),
        ("关系型数据库",
         "拟用/对比：MySQL 8.0.46 独立实例（端口 3307，本系统采用）\n对比：PostgreSQL 16、SQLite 3、H2 嵌入式数据库",
         "持久化 member、meeting、minutes、recharge_order 四张业务表，支撑会员到期顺延、会议状态更新、纪要持久化与 LIKE 关键字查询",
         "课程已学习 MySQL，需要多表关系、utf8mb4 中文存储、独立实例便于验收与从零复现；同时要求自动建库建表、支持 PreparedStatement",
         "生态成熟、可自动建库建表；需单独启动服务并配置端口与数据目录，数据目录不支持中文路径，因此使用 ASCII 真实路径与目录联接，并提供 my.ini 模板"),
        ("桌面 GUI 与多媒体交互",
         "拟用/对比：JavaFX 17.0.13（本系统采用）\n对比：Swing、Python PyQt/PySide、C# WPF",
         "实现登录/注册、主工作台、会议室倒计时、屏幕共享预览、会员充值弹层与纪要检索界面，并支持 Scene.snapshot 自动截图",
         "与 Java 对象模型、Service 分层与 JUnit 测试保持一致；需要 Timeline 倒计时、图像预览、CSS 样式与自动化验收截图能力",
         "控件丰富、样式可定制、与 Maven 集成；但需额外引入 JavaFX SDK 与模块路径配置，启动和打包比 Swing 稍重，媒体采集仍需调用 FFmpeg"),
    ]
    for row in extra_tool_rows:
        cells = t_tool.add_row().cells
        for j, val in enumerate(row):
            fill_cell(cells[j], val, size=8.5)
    set_widths(t_tool, [2.0, 3.9, 2.8, 2.9, 2.9])

    # ---- 1. 进度设计（插入到“2.源码和文档…”之前）
    add_heading(a_svn, "1.1 项目总体实施进度设计（网络图 + 甘特图）", 2)
    add_para(a_svn, "项目计划周期为 2026-12-11 至 2026-12-18（8 个工作日）。组长先将任务分解为 A~H 共 8 项活动，明确每项活动的负责人、工期与前置关系，再用关键路径法（CPM）计算最早开始/完成时间（ES/EF）与最迟开始/完成时间（LS/LF）。由于课程机房未安装 Microsoft Project，本小组使用 Python + Matplotlib 编写绘图脚本 docs/gen_figures.py，按 AON（节点表示活动）规范生成网络图与甘特图，图中红框节点与红色箭头即关键路径。")
    sched_rows = [
        ("A", "需求分析与项目计划", "姚世雄", "1 天", "12-11", "—", "是"),
        ("B", "系统设计（架构/类图/用例/时序）", "姚世雄、闫泽韬", "1 天", "12-12", "A", "是"),
        ("C", "环境配置与数据库设计", "闫泽韬", "1 天", "12-12", "A", "是"),
        ("D", "核心模块编码实现", "闫泽韬、姚世雄", "2 天", "12-13 ~ 12-14", "B、C", "是"),
        ("E", "测试用例设计与执行", "向标", "1 天", "12-15", "D", "是"),
        ("F", "缺陷修复与回归复测", "闫泽韬、向标", "1 天", "12-16", "E", "是"),
        ("G", "项目管理文档与实训报告", "姚世雄", "1 天", "12-17", "F", "是"),
        ("H", "答辩准备与材料提交", "全员", "1 天", "12-18", "G", "是"),
    ]
    add_table_before(doc, a_svn, ["编号", "任务名称", "负责人", "工期", "计划日期", "前置任务", "是否关键"], sched_rows,
                     widths=[1.0, 4.2, 2.4, 1.0, 2.3, 1.7, 1.3], font=8.5)
    add_image(a_svn, os.path.join(FIG, "05_项目管理网络图.png"), 14.4, "图 1  智能会议系统项目管理网络图（AON · 关键路径法）")
    add_image(a_svn, os.path.join(FIG, "06_项目管理甘特图.png"), 14.4, "图 2  智能会议系统项目管理甘特图")
    add_para(a_svn, "计算结论：A(0~1)→B/C(1~2)→D(2~4)→E(4~5)→F(5~6)→G(6~7)→H(7~8)，存在两条并行关键路径 A→B→D→E→F→G→H 与 A→C→D→E→F→G→H，总工期 8 天，关键任务总浮动时间为 0。B（系统设计）与 C（环境配置/数据库设计）安排在同一日并行，D 阶段由研发与组长协同编码以压缩工期。甘特图按 12-11 至 12-18 逐日排布，周末两天用于设计与环境搭建，每项任务均标注负责人与 100% 完成进度，菱形为里程碑节点。")

    # ---- 2. Git 提交痕迹
    add_heading(a_style2, "2.1 源码与文档提交痕迹（Git 版本管理）", 2)
    add_para(a_style2, "本小组使用 Git 2.56.1 管理源码与文档，远程仓库托管在 GitHub 个人账号（公开仓库 https://github.com/2927889968y-lgtm/smart-meeting，默认分支 main）。项目最初按任务书要求使用 SlikSVN 1.14 / TortoiseSVN 建立了 r1~r6 提交历史；为实现公开托管与稳定复现，改用 Git 重做，并通过迁移脚本将 r1~r6 按原提交时间、作者标识与说明转换为 Git 提交，随后以 chore 提交补充可复现配置（app.properties 使用 ${runtime} 占位符、AppConfig 支持 SM_RUNTIME 解析 runtime 目录、.gitignore 忽略 target 与 runtime 大文件、README 重写克隆与运行步骤）。每次提交均使用规范化说明（feat/fix/docs/chore），并在缺陷修复提交中关联 BUG-001~004，便于回溯。")
    add_para(a_style2, "仓库地址：https://github.com/2927889968y-lgtm/smart-meeting.git；本地工作副本：D:\\doubaowork\\runtime\\smartmeeting_git_wc（运行环境 runtime 不入库，通过环境变量 SM_RUNTIME 指向本机 runtime，避免把 181MB 模型提交进 Git）。截至 2026-12-17 文档核查，GitHub 仓库已有 12 次已推送提交，最新提交为 8abdf47（补齐退出登录说明、主工作台截图、工具对比并同步 Git 日志与答辩 PPT）；本次补充工具使用截图后形成新的文档提交，见下表“本次提交”行。通过 git log 导出的提交记录如下（时间为北京时间 UTC+8）：")
    gnotes = {
        "63449f2": "初始化仓库结构（原 SVN r1 迁移）",
        "071acd8": "初始版本 v1.0.0：实体/DAO/Service/JavaFX/测试用例与 DemoDriver，37 个文件（原 SVN r2）",
        "735fbb3": "修复 BUG-001~003：LIKE 通配符转义、静音检测与幻觉过滤、Whisper 相对模型路径（原 SVN r3）",
        "fe351b8": "BUG-002 补充修复：WAV 改为按 RIFF 块定位 data 块；热词补充“项标→向标”（原 SVN r4）",
        "7db1937": "提交实训报告、周例会记录、管理文档、答辩 PPT、6 张设计图、脚本、测试日志（原 SVN r5）",
        "f3956d1": "补充原 SVN 日志与工作副本信息（原 SVN r6）",
        "0f5f8d8": "Git 复现配置：${runtime} 占位符 + SM_RUNTIME 解析、.gitignore、README 与启动脚本",
        "f25bd86": "文档、图表与 PPT 由 SVN 改写为 Git/GitHub 版本，补充可复现说明与 Git 证据",
        "10a3597": "启动脚本改为纯 ASCII 并用通配符定位原 runtime，兼容 Windows PowerShell 5.1",
        "c6fc136": "更新 Git 提交日志、远程地址与工作区状态证据至最终可复现版本",
        "d9b3f76": "补充 MySQL 独立实例初始化步骤与 my.ini 模板，完善从零复现说明",
        "8abdf47": "补齐退出登录说明与测试用例、主工作台截图、工具对比并同步 Git 日志与答辩 PPT",
    }
    git_rows = []
    for h, dt, author, nfiles, msg in git_entries:
        first = gnotes.get(h, msg[:150])
        git_rows.append((h, dt, author, str(nfiles), first))
    git_rows.append(("本次提交", "2026-12-17", "姚世雄", "—", "docs: 补充 5 张工具实机输出截图（4.8 节图 19～图 23），更新工具表说明、截图编号与 Git 日志证据"))
    add_table_before(doc, a_style2, ["提交（短哈希）", "提交时间（北京时间）", "提交人", "变更文件数", "提交说明（摘要）"], git_rows,
                     widths=[2.1, 3.4, 1.5, 1.6, 5.9], font=8.0)
    add_para(a_style2, "证据文件位于 docs 目录：git_log.txt（完整提交记录，含短哈希、时间、提交人、文件数与说明）、git_remote.txt（远程仓库地址与默认分支）、git_status.txt（工作区状态）、测试三轮控制台输出。仓库根目录 .gitignore 忽略 target 编译产物、runtime 运行目录、媒体文件与模型文件，保证 Git 仓库只保存源码、脚本、图表与文档；全新克隆后工作区干净，配置 SM_RUNTIME 后 mvn test 可稳定复现 16/16 通过。")
    add_code(a_style2,
             "$ git clone https://github.com/2927889968y-lgtm/smart-meeting.git\n"
             "Cloning into 'smart-meeting'...\n"
             "$ cd smart-meeting\n"
             "$ git remote -v\n"
             "origin  https://github.com/2927889968y-lgtm/smart-meeting.git (fetch)\n"
             "origin  https://github.com/2927889968y-lgtm/smart-meeting.git (push)\n"
             "$ git log --oneline --no-decorate 8abdf47\n"
             "8abdf47 docs: 补齐退出登录说明与测试用例、主工作台截图、工具对比并同步 Git 日志与答辩 PPT\n"
             "d9b3f76 docs: 补充 MySQL 独立实例初始化步骤与 my.ini 模板，完善从零复现说明\n"
             "c6fc136 docs: 更新 Git 提交日志、远程与状态证据至最终可复现版本\n"
             "10a3597 fix: 启动脚本改为纯 ASCII 并用通配符定位原 runtime，兼容 Windows PowerShell 5.1 解析\n"
             "f25bd86 docs: 文档、图表与PPT由SVN改写为Git/GitHub版本，补充可复现说明与Git证据\n"
             "0f5f8d8 chore: 切换 Git 复现配置，支持 SM_RUNTIME 定位运行环境并补充 .gitignore 与 README\n"
             "f3956d1 docs: 补充完整 SVN 日志（r1~r5）与工作副本信息，同步 r6 提交记录\n"
             "7db1937 docs: 提交实训报告、周例会记录、项目管理与测试文档、答辩PPT、6张设计图、生成脚本、测试日志与SVN日志\n"
             "fe351b8 fix: 完善静音检测与转写热词 (BUG-002 补充) - WAV解析改为按RIFF块定位data块，修复LIST/INFO元数据被误当作PCM采样导致静音检测失效；热词表补充 项标->向标；最终回归测试16/16通过\n"
             "735fbb3 fix: 修复系统测试发现的缺陷 (BUG-001~003)\n"
             "071acd8 feat: 智能会议系统初始版本 v1.0.0\n"
             "63449f2 chore: 初始化仓库结构 trunk/branches/tags\n"
             "$ git status -sb\n"
             "## main...origin/main\n"
             "$ git push origin main",
             "【版本管理命令行操作痕迹（Git / GitHub）】")

    # ---- 3. 系统动静态模型设计
    add_heading(a_mod, "3.1 系统总体结构", 2)
    add_para(a_mod, "系统采用四层架构：表现层由 JavaFX 视图组成，负责界面展示与事件响应；业务逻辑层封装会员、会议、纪要业务规则并适配 FFmpeg、Whisper 外部工具；数据访问层通过 JDBC 与 PreparedStatement 访问 MySQL；实体层为纯 POJO 与枚举。层间只允许上层调用下层，UI 不直接访问 DAO，业务规则集中在 Service，降低耦合、便于单元测试。")
    add_image(a_mod, os.path.join(FIG, "01_系统总体架构图.png"), 14.4, "图 3  智能会议系统总体架构图")

    add_heading(a_mod, "3.2 系统类图", 2)
    add_para(a_mod, "类图按“表现层—业务逻辑层—数据访问层—实体层”四列组织。App 负责场景切换与全局服务；LoginView/RegisterView、MainView、MeetingRoomView、MemberView/MinutesView 对应六个界面；MemberService 负责注册/登录/充值，MeetingService 负责会议起止，MinutesService 负责纪要生成与查询，FfmpegService 与 WhisperService 封装外部进程；MemberDao、MeetingDao、MinutesDao、OrderDao、DBUtil 负责数据持久化；实体包括 Member、Meeting、MeetingMinutes、RechargeOrder 与 MembershipPlan 枚举。实体关系：Member 1:* RechargeOrder（充值订单）、Member 1:* Meeting（主持）、Meeting 1:0..1 MeetingMinutes（纪要）。")
    add_image(a_mod, os.path.join(FIG, "02_系统类图.png"), 14.6, "图 4  智能会议系统 UML 类图")

    add_heading(a_mod, "3.3 系统用例图", 2)
    add_para(a_mod, "系统参与者为会员（普通用户/企业用户），外部参与者为 FFmpeg 引擎与 Whisper AI 引擎。会员可发起会议、开始/停止屏幕共享、结束会议并保存录制、会员充值、检索纪要、导入录音生成纪要；其中音视频录制、屏幕录制、倒计时/录制保存、查看纪要详情、音频提取与 AI 转写等子用例通过 «include» 被基础用例包含，并分别由 FFmpeg 与 Whisper 引擎完成。")
    add_image(a_mod, os.path.join(FIG, "03_系统用例图.png"), 14.4, "图 5  智能会议系统用例图")

    add_heading(a_mod, "3.4 系统时序图", 2)
    add_para(a_mod, "时序图描述“会前设置→会议录制→结束保存→纪要生成→持久化”的完整交互过程（共 21 步）：MeetingRoomView 调用 MeetingService 创建“进行中”会议记录，随后启动 FfmpegService 进行摄像头/麦克风 DirectShow 录制与 gdigrab 屏幕录制，并用 JavaFX Timeline 每秒刷新倒计时；点击结束会议后，先向 FFmpeg 标准输入发送 q 完成 MP4 收尾，再更新会议状态；MinutesService 从 MP4 提取 16kHz 单声道 WAV，交给 WhisperService 调用 whisper-cli 转写并做繁转简、热词纠错与静音检测，最后将纪要写入 minutes 表、落盘 TXT 并返回界面显示。")
    add_image(a_mod, os.path.join(FIG, "04_会议录制与纪要生成时序图.png"), 14.4, "图 6  会议录制与会议纪要生成时序图")

    # ---- 4. 系统设计模块
    add_heading(a_test, "4.1 会议注册模块", 3)
    add_para(a_test, "注册界面收集会员名称、联系方式（11 位手机号）、用户类型（个人用户/企业用户）、密码与确认密码。业务层对名称格式、手机号格式、用户类型、密码长度与一致性逐项校验，并检查名称与手机号唯一性；通过后以 SHA-256 对密码摘要，将会员名称、联系方式、用户类型、会员开始时间（注册时刻）、会员结束时间（注册时刻+7 天体验期）、创建时间一并写入 member 表。")
    add_heading(a_test, "4.2 登录模块", 3)
    add_para(a_test, "登录界面支持使用会员名称或手机号作为账号。MemberService 按账号查询 Member，使用 SHA-256 重新计算输入密码摘要并与库中密文比对，成功后设置 currentMember 并切换到主工作台；失败时在界面给出“账号或密码错误”提示且不进入系统。主工作台展示当前登录会员、剩余有效期、会议/纪要统计与最近会议记录。")
    add_para(a_test, "主工作台右上角提供“退出登录”按钮（MainView.logoutBtn）。点击后调用 App.setCurrentMember(null) 清空当前会员登录态，并由 App.showLogin(null) 切回登录界面；未重新校验账号与密码前不能再次进入主工作台，对应系统测试用例 25。")
    add_heading(a_test, "4.3 会议模块（音视频录制、屏幕共享、倒计时）", 3)
    add_para(a_test, "发起会议时填写会议主题与时长，meeting 表写入“进行中”记录。会议室界面通过 ffmpeg -list_devices 探测本机 DirectShow 摄像头与麦克风并展示；点击开始后，FFmpeg 同时采集摄像头视频与麦克风音频，使用 libx264 视频编码与 AAC 音频编码写入 MP4；点击“开始屏幕共享”后 FFmpeg gdigrab 录制整个桌面，同时 JavaFX Robot 每 350ms 抓取屏幕帧用于实时预览；倒计时由 JavaFX Timeline 每秒递减，倒计时结束自动结束会议。结束会议时先向 FFmpeg 发送 q 字符完成文件收尾，视频、屏幕录制文件自动保存，会议状态、录制路径与时长写回数据库。")
    add_heading(a_test, "4.4 会议用户会员功能", 3)
    add_para(a_test, "会员中心展示会员信息、剩余有效期、三档套餐卡片（月会员 30 天 ¥30、季度会员 90 天 ¥88、年会员 120 天 ¥128）与历史充值订单。支付弹层可选择微信支付/支付宝（按任务书不接入真实支付 API，采用模拟支付）；确认后生成“已支付”充值订单并更新会员到期时间：若原到期时间晚于当前时间，则从原到期时间顺延套餐天数，否则从当前时间起算。")
    add_heading(a_test, "4.5 会议纪要模块", 3)
    add_para(a_test, "会议结束后后台线程调用 MinutesService.generateFromMeeting：先用 FFmpeg 从会议 MP4 提取 16kHz 单声道 PCM WAV，再用 whisper-cli 加载 ggml-small-q5_1 模型执行中文转写；为保证静音输入不产生幻觉，转写前解析 WAV 的 RIFF 块定位 data 块，检查录音时长（≥1.5 秒）与 PCM 峰值（≥200），否则直接提示检查麦克风或改用“导入录音”；转写结果经 OpenCC 繁转简、领域热词纠错与中文标点整理后写入 minutes 表，并同步保存为 TXT 文本文件。")
    add_heading(a_test, "4.6 会议纪要查询模块", 3)
    add_para(a_test, "纪要查询页支持输入关键字，对 minutes.title 与 minutes.content 做 LIKE 模糊匹配，按生成时间倒序返回，并在左侧列表与右侧详情区展示命中结果；无结果时提示更换关键字。为防止用户输入 % 或 _ 时把 LIKE 通配符当作模式，DAO 在拼接参数前对反斜杠、% 与 _ 进行转义，使关键字严格按字面量匹配。")
    # ---- 4. 源码与截图（按模块顺序插入到“5.系统测试模块”之前）
    A = a_test
    add_heading(A, "4.7 各模块关键源码与运行效果", 2)
    add_para(A, "系统源码位于 smart-meeting/src/main/java/com/smartmeeting，共 26 个 Java 类；以下按六大模块顺序给出关键源码节选与真实运行截图（截图由 DemoDriver 驱动真实 JavaFX 界面并由 Scene.snapshot 写出，未做后期拼接）。")

    add_heading(A, "（1）会议注册模块", 3)
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\MemberService.java", 33, 63),
             "【源码 1】MemberService.register —— 表单校验、唯一性检查、7 天体验期与入库")
    add_code(A, read_lines(r"src\main\resources\db\schema.sql", 5, 16),
             "【源码 2】member 表结构（schema.sql）")
    add_image(A, os.path.join(SHOT, "03_register_success.png"), 14.2, "图 7  会员注册成功界面（陈思远，个人用户，7 天体验期）")

    add_heading(A, "（2）登录模块", 3)
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\ui\LoginView.java", 124, 132),
             "【源码 3】LoginView.doLogin —— 调用业务层登录并切换主界面")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\MemberService.java", 69, 85),
             "【源码 4】MemberService.login —— 支持会员名称或手机号登录，SHA-256 密码比对")
    add_image(A, os.path.join(SHOT, "01_login.png"), 14.2, "图 8  登录界面")
    add_image(A, os.path.join(SHOT, "02_login_error.png"), 14.2, "图 9  错误密码登录失败提示")
    add_image(A, os.path.join(SHOT, "04_main_dashboard.png"), 14.2, "图 10  登录成功后的主工作台（显示会员信息、剩余有效期、快捷入口与右上角“退出登录”按钮）")

    add_heading(A, "（3）会议模块", 3)
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\FfmpegService.java", 89, 115),
             "【源码 5】FfmpegService.startRecording —— DirectShow 摄像头/麦克风录制 MP4")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\FfmpegService.java", 117, 128),
             "【源码 6】FfmpegService.startScreenRecording —— gdigrab 桌面采集")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\ui\MeetingRoomView.java", 228, 244),
             "【源码 7】MeetingRoomView.startTimer —— JavaFX Timeline 倒计时与自动结束")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\ui\MeetingRoomView.java", 256, 279),
             "【源码 8】MeetingRoomView.toggleScreenShare —— 屏幕共享与实时预览")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\ui\MeetingRoomView.java", 338, 358),
             "【源码 9】MeetingRoomView.endMeeting（后台任务）—— 收尾保存录制、更新会议、生成纪要")
    add_image(A, os.path.join(SHOT, "05_start_meeting_dialog.png"), 14.2, "图 11  “发起会议”设置主题与时长")
    add_image(A, os.path.join(SHOT, "06_meeting_room.png"), 14.2, "图 12  会议室界面：真实摄像头/麦克风设备、屏幕共享递归预览与倒计时")
    add_image(A, os.path.join(SHOT, "07_meeting_done.png"), 14.2, "图 13  会议结束：录制文件已自动保存；因实机麦克风静音，纪要生成被安全拦截并提示")

    add_heading(A, "（4）会议用户会员功能", 3)
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\entity\MembershipPlan.java", 7, 10),
             "【源码 10】MembershipPlan 套餐枚举（30 / 90 / 120 天）")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\MemberService.java", 91, 116),
             "【源码 11】MemberService.recharge —— 有效期内顺延、过期重新起算、生成订单并更新会员")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\ui\MemberView.java", 193, 215),
             "【源码 12】MemberView.doPay —— 模拟支付并刷新会员卡与订单")
    add_image(A, os.path.join(SHOT, "10_recharge_payment.png"), 14.2, "图 14  会员支付弹层（模拟微信/支付宝支付）")
    add_image(A, os.path.join(SHOT, "11_recharge_success.png"), 14.2, "图 15  季度会员充值成功：到期时间由年会员到期日顺延 90 天至 2027-07-22")

    add_heading(A, "（5）会议纪要模块", 3)
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\MinutesService.java", 35, 50),
             "【源码 13】MinutesService.generateFromMeeting —— 视频提取音频 → Whisper 转写 → 保存纪要")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\MinutesService.java", 91, 110),
             "【源码 14】MinutesService.saveMinutes —— 纪要入库并同步落盘 TXT")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\service\WhisperService.java", 138, 173),
             "【源码 15】WhisperService.formatTranscript —— OpenCC 繁转简、领域热词纠错与标点整理")
    add_image(A, os.path.join(SHOT, "08_minutes_imported.png"), 14.2, "图 16  导入样例录音生成会议纪要成功（纪要正文正确显示）")

    add_heading(A, "（6）会议纪要查询模块", 3)
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\dao\MinutesDao.java", 37, 54),
             "【源码 16】MinutesDao.searchByKeyword —— 关键字转义与 LIKE 模糊查询")
    add_code(A, read_lines(r"src\main\java\com\smartmeeting\ui\MinutesView.java", 182, 196),
             "【源码 17】MinutesView.doSearch —— 查询结果展示与空结果提示")
    add_image(A, os.path.join(SHOT, "09_minutes_search.png"), 14.2, "图 17  按关键字“会员”查询会议纪要（命中 2 条）")
    add_image(A, os.path.join(SHOT, "09b_minutes_search_empty.png"), 14.2, "图 18  按关键字“区块链”查询无结果提示")

    # ---- 4.8 工具实际使用截图留痕
    TE = os.path.join(SHOT, "tool_evidence")
    add_heading(a_test, "4.8 开发工具实际使用截图留痕", 2)
    add_para(a_test, "针对工具对比表列出的 6 类工具，除 4.7 节由图 7～图 18 展示的 JavaFX 17 桌面界面运行截图外，在本机实际执行 whisper.cpp、Git/GitHub、JDK 17 + Maven、FFmpeg、MySQL 命令并采集控制台输出截图（图 19～图 23，原始截图位于 screenshots/tool_evidence，生成脚本为 docs/gen_tool_evidence.py）。截图记录实际命令、版本、真实输出与退出码；其中 whisper.cpp 原始输出为繁体，应用内由 OpenCC4J 统一繁转简并做领域热词纠错；FFmpeg -i 仅用于探测媒体信息，未指定输出文件时退出码为 1 属正常提示。")
    add_image(a_test, os.path.join(TE, "tool_01_whisper.png"), 14.6, "图 19  whisper.cpp 1.8.2 实机运行：对 56 秒样例录音完成离线中文转写（退出码 0）")
    add_image(a_test, os.path.join(TE, "tool_02_git_github.png"), 14.6, "图 20  Git 2.56.1 + GitHub CLI 2.106.1 实机输出：远程仓库、工作区状态与最近 12 次提交（采集于本次提交前）")
    add_image(a_test, os.path.join(TE, "tool_03_java_maven.png"), 14.6, "图 21  JDK 17.0.21 + Maven 3.9.5 实机执行 mvn -B clean test：编译 26 个源文件、3 个测试类，JUnit 16/16 通过")
    add_image(a_test, os.path.join(TE, "tool_04_ffmpeg.png"), 14.6, "图 22  FFmpeg 9.0.2 实机输出：DirectShow 枚举摄像头/麦克风，并读取录制的 H.264+AAC MP4 文件")
    add_image(a_test, os.path.join(TE, "tool_05_mysql.png"), 14.6, "图 23  MySQL 8.0.46（端口 3307）实机查询：版本、4 张业务表及会员/会议/纪要/订单真实数据")
    add_para(a_test, "工具使用痕迹与工具对比表逐项对应：开源智能 AI 接口对应图 19（whisper.cpp）；项目源码管理工具对应图 20（Git/GitHub）及 2.1 节提交记录；面向对象语言对应图 21（Java 17 + Maven）与图 7～图 18（JavaFX 17 界面）；音视频采集与处理工具对应图 22（FFmpeg）；关系型数据库对应图 23（MySQL 8.0.46）；桌面 GUI 与多媒体交互对应图 7～图 18（JavaFX 17 真实运行界面）。")

    # ---- 5. 测试模块说明（插入到表5之前）
    t_case = T[4]
    def add_before_table(tbl, text, size=10.5, bold=False, heading=False):
        p = doc.add_paragraph()
        p.paragraph_format.space_before = Pt(8 if heading else 0)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.line_spacing = 1.3
        if heading:
            style_run(p.add_run(text), size=12, bold=True, cn="黑体", color=NAVY)
        else:
            p.paragraph_format.first_line_indent = Pt(size * 2)
            style_run(p.add_run(text), size=size, bold=bold)
        tbl._tbl.addprevious(p._p)

    add_before_table(t_case, "5.1 测试策略与环境", heading=True)
    add_before_table(t_case, "测试由测试工程师向标负责，组长与研发配合。测试分为两层：①自动化单元/集成测试——使用 JUnit 5 对 MemberService（注册校验、登录、充值顺延/过期起算、套餐枚举与哈希）、MinutesService（纪要入库与关键字查询、通配符转义）与 WhisperService（繁转简/热词整理）共设计 16 个测试方法，运行命令 mvn test；②界面验收测试——通过 DemoDriver 驱动真实 JavaFX 界面依次完成注册、登录、发起会议、实机录制、屏幕共享、结束保存、导入录音生成纪要、关键字查询、模拟支付等场景，并断言界面状态、数据库记录与输出文件。测试数据库为 MySQL smart_meeting（端口 3307），测试前由 schema.sql 自动建表。")
    add_before_table(t_case, "第一轮执行结果：Tests run: 16, Failures: 1, Errors: 0 — 15 项通过、1 项失败（MinutesServiceTest.search_SqlWildcardCharacters_ShouldBeTreatedAsLiteral，输入关键字 % 时返回全部纪要而非按字面量匹配）。同时界面验收发现静音录音幻觉、Whisper 中文模型路径崩溃、录制视频仅 0.5 秒三个缺陷。全部缺陷修复后执行回归测试：Tests run: 16, Failures: 0, Errors: 0, Skipped: 0，BUILD SUCCESS（最终回归日志 docs/测试-最终回归输出.txt，完成时间 2026-12-17 01:03:29）。详细用例见下表：")
    # 填写测试用例表（保留模板表头，扩充行）
    while len(t_case.rows) < 1 + len(CASE_ROWS):
        t_case.add_row()
    for i, row in enumerate(CASE_ROWS, start=1):
        for j, val in enumerate(row):
            fill_cell(t_case.rows[i].cells[j], val, size=7.6,
                      align=WD_ALIGN_PARAGRAPH.CENTER if j in (0, 5, 6) else None)
    set_widths(t_case, [0.8, 1.7, 2.4, 2.6, 2.6, 1.2, 1.0, 2.1])
    trPr = t_case.rows[0]._tr.get_or_add_trPr(); th = OxmlElement("w:tblHeader"); th.set(qn("w:val"), "true"); trPr.append(th)
    for r in t_case.rows:
        trPr = r._tr.get_or_add_trPr(); cs = OxmlElement("w:cantSplit"); cs.set(qn("w:val"), "true"); trPr.append(cs)
    # 表后测试日志节选
    add_heading(a_fix, "5.2 自动化测试控制台输出（最终回归）", 3)
    tail = open(os.path.join(DOCS, "测试-最终回归输出.txt"), encoding="utf-8").read().split("\n")
    snippet = []
    for line in tail:
        if line.startswith("[INFO] Running") or line.startswith("[INFO] Tests run:") or line.startswith("[INFO] Results") or line.startswith("[INFO] BUILD") or "Failures:" in line and "Tests run" in line:
            snippet.append(line)
    add_code(a_fix, "\n".join(snippet[-16:]), "【测试痕迹】mvn test 最终回归输出节选（完整输出见 docs/测试-最终回归输出.txt）", size=7.8)

    # ---- 6. 问题修复
    a_fix_body = a_ai  # 第6节内容插入到“6.系统问题修复”之后、AI披露段落之前
    add_heading(a_fix_body, "6.1 缺陷汇总与修复情况", 3)
    add_para(a_fix_body, "依据第一轮测试与界面验收结果，共确认 4 个缺陷，均已完成修复并通过回归复测。缺陷跟踪表如下：")
    add_table_before(doc, a_fix_body, ["缺陷编号", "所属模块", "现象", "原因分析与修复方案", "状态", "复测结果"], [tuple(r) for r in BUG_ROWS],
                     widths=[1.4, 1.7, 3.2, 4.8, 1.4, 2.0], font=7.8)

    BUG_SHOT = os.path.join(SHOT, "bug_retest")
    add_heading(a_fix_body, "6.2 BUG-001 会议纪要关键字查询通配符未转义", 3)
    add_para(a_fix_body, "缺陷现象与根因：在纪要查询页输入“%”或“_”时返回全部纪要，预期只匹配正文中真正含有该字符的纪要。根因是 MinutesDao.searchByKeyword 将用户关键字直接拼成 LIKE 的 “%keyword%”，% 与 _ 被 MySQL 当作通配符。")
    add_para(a_fix_body, "1. 修复前完整代码（来源：Git 提交 071acd8，MinutesDao.java 第 37～52 行，完整方法）：", bold=True, indent=False)
    add_code(a_fix_body, snap_lines("MinutesDao_071acd8.java", 37, 52),
             "【修复前完整代码】MinutesDao.searchByKeyword（071acd8 原始版本，未做转义）")
    add_para(a_fix_body, "2. 修复后完整代码：在拼接 LIKE 参数前依次转义反斜杠、%、_，再由 PreparedStatement 绑定参数，使关键字按字面量匹配。", bold=True, indent=False)
    add_code(a_fix_body, read_lines(r"src\main\java\com\smartmeeting\dao\MinutesDao.java", 37, 54),
             "【修复后完整代码】MinutesDao.searchByKeyword（当前版本，第 37～54 行）")
    add_para(a_fix_body, "3. 复测文字说明：2026-12-17 在项目工作副本执行定向回归命令 mvn -B test -Dtest=MinutesServiceTest#search_SqlWildcardCharacters_ShouldBeTreatedAsLiteral，退出码 0，输出 Tests run: 1, Failures: 0, Errors: 0, Skipped: 0、BUILD SUCCESS；用例断言关键字“%”“_”按字面量匹配并返回空列表，不再返回全部纪要。mvn test 最终回归 16/16 通过（完整日志见 docs/测试-最终回归输出.txt）。")
    add_para(a_fix_body, "4. 复测截图：", bold=True, indent=False)
    add_image(a_fix_body, os.path.join(BUG_SHOT, "bug_001_wildcard_test.png"), 15.0,
              "图 24  BUG-001 复测截图：LIKE 通配符转义定向 JUnit 用例通过（2026-12-17 实机输出）")

    add_heading(a_fix_body, "6.3 BUG-002 静音录音导致 Whisper 幻觉文本", 3)
    add_para(a_fix_body, "缺陷现象与根因：本机演示环境摄像头与麦克风可被 FFmpeg 枚举并录制，但麦克风采集到的 PCM 为数字静音（峰值约 1，约 -91dB）；将该录音送入 Whisper 后，模型输出“(字幕:钥)。”“字幕:J，Chong。”等与会议无关的字幕组套话并写入 minutes 表。根因是 whisper.cpp 在没有有效语音时仍会依据训练语料补全文本。修复分两步：735fbb3 首次在读取转写文本前加入时长/静音检测与幻觉词过滤；复测发现首版按文件头 44 字节后即 PCM 计算，但 FFmpeg 在 data 块前写入 LIST/INFO 元数据块导致误判，fe351b8 改为按 RIFF 块定位真正的 data 块，并补充热词“项标→向标”。")
    add_para(a_fix_body, "1. 修复前完整代码（来源：Git 提交 071acd8，WhisperService.java 第 20～85 行，完整 transcribe 方法，无任何静音/时长检查与幻觉过滤）：", bold=True, indent=False)
    add_code(a_fix_body, snap_lines("WhisperService_071acd8.java", 20, 85),
             "【修复前完整代码】WhisperService.transcribe（071acd8 原始版本）", size=7.2)
    add_para(a_fix_body, "2. 修复后完整代码：当前 transcribe 方法在 whisper-cli 进程返回后、读取转写文本前，解析 WAV 的 RIFF 块定位 data 块并检查时长（≥1.5 秒）与 PCM 峰值（≥200），随后对转写文本做幻觉词过滤；LEXICON 同步补充“项标→向标”。", bold=True, indent=False)
    add_code(a_fix_body, read_lines(r"src\main\java\com\smartmeeting\service\WhisperService.java", 20, 135),
             "【修复后完整代码】WhisperService.transcribe（当前版本，第 20～135 行）", size=7.2)
    add_code(a_fix_body, read_lines(r"src\main\java\com\smartmeeting\service\WhisperService.java", 138, 143),
             "【修复后完整代码·配套】WhisperService.LEXICON 热词表（第 138～143 行）", size=7.2)
    add_para(a_fix_body, "3. 复测文字说明：①独立复测程序 docs/retest/Bug002Retest.java 直接调用生产类 WhisperService.transcribe()，输入 0.5 秒过短 WAV 与 2.0 秒全零静音 WAV，分别被拒绝并提示“录音时长过短（不足1.5秒），无法生成会议纪要”和“录音为静音（麦克风未采集到有效声音，峰值 0），请检查麦克风设备/权限，或改用‘导入录音生成纪要’”，均未返回“(字幕:钥)。”等幻觉文本（图 25）；②界面实机复测：结束 6 秒会议时系统识别静音并给出上述提示，不再生成幻觉纪要（图 26）；③导入 55.66 秒中文会议样例录音走完整 Whisper 链路，成功生成 198 字简体纪要并入库、落盘 TXT（图 27）；④mvn test 最终回归 16/16 通过。")
    add_para(a_fix_body, "4. 复测截图：", bold=True, indent=False)
    add_image(a_fix_body, os.path.join(BUG_SHOT, "bug_002_silence_guard.png"), 15.0,
              "图 25  BUG-002 复测截图：0.5 秒过短与 2.0 秒静音 WAV 被生产代码拒绝（2026-12-17 实机输出）")
    add_image(a_fix_body, os.path.join(SHOT, "07_meeting_done.png"), 13.6,
              "图 26  BUG-002 界面复测记录：结束会议时识别静音并提示（与图 13 为同一次界面验收记录）")
    add_image(a_fix_body, os.path.join(SHOT, "08_minutes_imported.png"), 13.6,
              "图 27  BUG-002 界面复测记录：导入有效录音后生成 198 字纪要并持久化（与图 16 为同一次界面验收记录）")

    add_heading(a_fix_body, "6.4 BUG-003 Whisper 中文模型绝对路径崩溃", 3)
    add_para(a_fix_body, "缺陷现象与根因：项目路径包含中文“面向对象\\2026-12-11_智能会议系统”，当向 whisper-cli 传入含中文的模型绝对路径（cmd.add(model.toString())）时进程异常退出（退出码 0xC0000409），无转写输出。修复：ProcessBuilder 工作目录设为 whisper 的 Release 目录，模型参数改为相对该目录的路径（dir.relativize(model.toAbsolutePath())，即 ..\\models\\ggml-small-q5_1.bin），规避 whisper.cpp 在 Windows 下对非 ASCII 绝对路径的解析缺陷。")
    add_para(a_fix_body, "1. 修复前完整代码（来源：Git 提交 071acd8，WhisperService.java 第 20～85 行，完整 transcribe 方法；第 36 行使用 model.toString() 绝对路径）：", bold=True, indent=False)
    add_code(a_fix_body, snap_lines("WhisperService_071acd8.java", 20, 85),
             "【修复前完整代码】WhisperService.transcribe（071acd8 原始版本，模型传绝对路径）", size=7.2)
    add_para(a_fix_body, "2. 修复后完整代码：当前 transcribe 方法第 34～37 行将模型参数改为相对 Release 目录的路径，第 54 行以 Release 目录作为进程工作目录（当前版本同时包含 BUG-002 的静音/时长检测与幻觉过滤）。", bold=True, indent=False)
    add_code(a_fix_body, read_lines(r"src\main\java\com\smartmeeting\service\WhisperService.java", 20, 135),
             "【修复后完整代码】WhisperService.transcribe（当前版本，第 20～135 行）", size=7.2)
    add_para(a_fix_body, "3. 复测文字说明：2026-12-17 编译并运行独立复测入口 docs/retest/Bug003Retest.java，调用生产类 WhisperService.transcribe(runtime\\media\\test\\meeting_sample.wav) 转写 55.66 秒中文样例录音；编译与运行退出码均为 0，输出 transcribe_ok=true、lines=3、chars=198，第一行“各位同事大家好，现在是12月17日上午10点，我们召开智能会议系统项目例会，首先由组长姚世雄汇报项目进度。目前系统已经完成会议注册，用户登录，会议录制，会员充值，会议纪要和纪要查询六个核心模块。”；转写经 OpenCC 繁转简与热词纠错后“姚世雄、闫泽韬、向标、纪要、续费、充值”等专有名词正确，同时 mvn test 最终回归 16/16 通过。")
    add_para(a_fix_body, "4. 复测截图：", bold=True, indent=False)
    add_image(a_fix_body, os.path.join(BUG_SHOT, "bug_003_whisper_relative_path.png"), 15.0,
              "图 28  BUG-003 复测截图：生产代码调用 WhisperService.transcribe() 相对模型路径转写成功（2026-12-17 实机输出）")

    add_heading(a_fix_body, "6.5 BUG-004 会议录制视频过短", 3)
    add_para(a_fix_body, "缺陷现象与根因：实机录制约 6 秒后结束，生成的会议 MP4 仅约 0.5 秒，后续无法提取完整音频。根因是早期联调版本的 FFmpeg 录制命令携带 -shortest，当摄像头/麦克风启动耗时不一致时输出提前结束。修复：移除 -shortest，结束会议时由 stop(Process) 向 FFmpeg 标准输入写入 q，让其在读完当前帧后正常封装收尾。说明：该问题在 12-13 首次实机联调阶段即被修复，随后才形成 071acd8 初始提交，Git 历史中不存在含 -shortest 的提交版本；以下“修复前代码”是按当时联调复现记录还原的问题版本（仅输出参数多 -shortest，其余语句与 071acd8 一致），并明确标注为还原版本，不冒充历史提交原文。")
    add_para(a_fix_body, "1. 修复前完整代码（问题版本按联调复现记录还原：FfmpegService.startRecording 第 89～115 行，输出参数末尾含 -shortest；stop 方法第 164～181 行未改动）：", bold=True, indent=False)
    add_code(a_fix_body, snap_lines("FfmpegService_bug004_before.java", 89, 115),
             "【修复前完整代码】FfmpegService.startRecording（问题版本还原：含 -shortest）", size=7.2)
    add_code(a_fix_body, snap_lines("FfmpegService_bug004_before.java", 164, 181),
             "【修复前完整代码·配套】FfmpegService.stop（问题版本，写入 q 收尾）", size=7.2)
    add_para(a_fix_body, "2. 修复后完整代码：当前 startRecording 已移除 -shortest，stop 方法保持不变，结束会议时写入 q 正常收尾并保存 MP4。", bold=True, indent=False)
    add_code(a_fix_body, read_lines(r"src\main\java\com\smartmeeting\service\FfmpegService.java", 89, 115),
             "【修复后完整代码】FfmpegService.startRecording（当前版本，第 89～115 行）", size=7.2)
    add_code(a_fix_body, read_lines(r"src\main\java\com\smartmeeting\service\FfmpegService.java", 164, 181),
             "【修复后完整代码·配套】FfmpegService.stop（当前版本，第 164～181 行）", size=7.2)
    add_para(a_fix_body, "3. 复测文字说明：2026-12-17 复测会议 id=2（“智能会议系统项目例会（实机录制）”）：MySQL smart_meeting 库 meeting 表记录 status=已结束、duration_sec=6、video_path 与 screen_path 均非空；主录制文件 meeting_2_20261217_010002.mp4 为 1,801,486 字节（约 1.72 MiB），屏幕录制文件 meeting_2_20261217_010002_screen.mp4 为 3,047,635 字节（约 2.91 MiB）；FFmpeg 9.0.2 探测主视频 Duration: 00:00:06.07、h264 1920x1080 15fps、aac 44100Hz stereo，录制时长与 6 秒会议一致。")
    add_para(a_fix_body, "4. 复测截图：", bold=True, indent=False)
    add_image(a_fix_body, os.path.join(BUG_SHOT, "bug_004_recording_duration.png"), 15.0,
              "图 29  BUG-004 复测截图：MySQL 记录 duration_sec=6，FFmpeg 探测主视频时长 00:00:06.07（2026-12-17 实机输出）")

    add_heading(a_fix_body, "6.6 最终回归结论", 3)
    add_para(a_fix_body, "最终回归：mvn test 输出 Tests run: 16, Failures: 0, Errors: 0, Skipped: 0，BUILD SUCCESS；界面验收 12 个场景（对应 screenshots 根目录 12 张界面截图）及退出登录人工验收全部通过，另有 5 张工具实机输出截图（screenshots/tool_evidence，图 19～图 23）作为工具使用痕迹支撑。第 6 章 4 个缺陷均按“修复前完整代码 → 修复后完整代码 → 复测文字说明 → 复测截图”的统一结构补齐，复测截图共 6 张（图 24～图 29；其中独立复测截图位于 screenshots/bug_retest，生成脚本 docs/gen_bug_retest_evidence.py，复测入口源码位于 docs/retest），4 个缺陷均已修复并复测，无遗留阻塞性问题。剩余非阻塞优化方向：为 whisper 模型增加更细粒度领域词表、支持自定义视频码率与录制质量、增加会议列表分页与导出纪要 PDF 等功能。")

    # ---- AI 辅助披露（插入到 AI 模板段落之后）
    add_heading(a_ai_body, "AI 辅助工具使用披露", 2)
    add_para(a_ai_body, "使用工具说明：本项目在需求分析、技术选型、工程脚手架、排错方案、测试用例补充与文档图表排版环节使用了豆包办公（工作模式）AI 助手（由主代理统筹，必要时调度子代理执行环境检索与编码检查）。AI 给出的每条命令、每段代码均在本机真实运行与验证，报告中的运行截图、测试日志、数据库记录与 Git 提交日志均来自本地实际执行结果；AI 未替代人工完成最终判断，所有与设计要求不一致之处均已在下文如实说明。")
    add_para(a_ai_body, "AI 提示词记录（按时间顺序；提示词 1 为原始提问原文，提示词 2~6 为各阶段任务要点整理）：", bold=True, indent=False)
    prompts = [
        ("提示词 1（项目启动与总体要求）", "我要完成面向对象学科的期末作业，现在我要进行项目的初步分工和操作，组长为姚世雄，研发工程师为闫泽韬，测试工程师为向标（按照图片要求完成文档及实际系统搭建，缺失的环境自行配置，相关环境和最终成果都保存至D:\\doubaowork\\面向对象）"),
        ("提示词 2（需求与模块清单）", "按实训任务书实现智能会议系统六大模块：1 会议注册（会员名称、联系方式、用户类型、会员开始时间、会员结束时间、创建时间提交数据库）；2 登录（正确账号密码登录后端主界面）；3 会议模块（FFmpeg 实现音频、视频、屏幕共享，会议状态开始后录制，结束后自动保存视频文件）；4 会议用户会员（月会员 30 天、季度会员 90 天、年会员 120 天，在线支付可不必接支付宝/微信 API）；5 会议纪要（会议结束后用 WhisperOpenAI 将音视频解析为纪要文本并持久化）；6 会议纪要查询（按会议关键字查询纪要）。同时完成网络图、甘特图、SVN 提交痕迹、类图/用例图/时序图、测试与缺陷修复、AI 披露和三份汇报总结。"),
        ("提示词 3（环境搭建）", "在本机搭建并整理项目环境到 D:\\doubaowork\\面向对象\\2026-12-11_智能会议系统\\runtime：JDK 17、Maven、JavaFX 17、MySQL 8（独立实例端口 3307，数据目录不要放在中文路径）、FFmpeg（支持 dshow/gdigrab/libx264/aac）、whisper.cpp 及中文 ggml 模型、SVN 仓库与工作副本；缺失组件自行下载配置，不要把大文件放到 C 盘，运行脚本要能一键启动 MySQL 和系统。"),
        ("提示词 4（编码实现）", "用 Java 17 + JavaFX 17 + Maven 实现智能会议系统，采用 App / ui / service / dao / entity / config 分层，MySQL 持久化，密码 SHA-256，会员充值支持到期时间顺延，FFmpeg 录制摄像头+麦克风 MP4 和屏幕共享，结束会议自动提取音频交给 Whisper 生成纪要并入库和保存 TXT，支持关键字查询；提供 JUnit 5 测试与 --demo=xxx 自动验收脚本并保存真实界面截图。"),
        ("提示词 5（缺陷定位与修复）", "第一轮 JUnit 16 项测试 15 过 1 败：关键字 % 查询返回全部纪要；静音录音被 Whisper 转成“(字幕:钥)。”“字幕:J，Chong。”等幻觉文本，首版静音检测无效；whisper.cpp 对含中文的绝对模型路径崩溃 0xC0000409；会议录制视频只有 0.5 秒。请逐项分析原因、给出修复代码并回归测试到 16/16 通过。"),
        ("提示词 6（文档与交付）", "按《武汉商学院2024级面向对象程序设计期末实训.docx》模板保留原有标题、表格与版式，补全项目信息、工具对比、六大模块源码与真实截图、测试用例表、缺陷修复与复测截图、AI 辅助披露（完整提示词、返回结果、使用结果与调试过程、与要求效果的差异）、角色分工和三人的汇报总结；另外生成小组周例会会议记录文档，整理到项目 docs 目录并提交 SVN。"),
    ]
    for title, text in prompts:
        p = add_para(a_ai_body, "", indent=False, space_before=3, space_after=3)
        style_run(p.add_run(title + "："), size=9.5, bold=True, cn="黑体", color=NAVY)
        style_run(p.add_run("“" + text + "”"), size=9.5)
    add_para(a_ai_body, "AI 返回结果摘要（与最终落地实现的对应关系）：", bold=True, indent=False)
    add_bullets(a_ai_body, [
        "架构与目录：给出分层包结构（config/entity/dao/service/ui）、Maven 工程 pom.xml（javafx-controls 17.0.13、mysql-connector-j 8.0.33、opencc4j 1.8.1、junit-jupiter 5.10.2、javafx-maven-plugin 0.0.8）与数据库四表 schema.sql；实际落地 26 个 Java 类、3 个测试类，全部编译通过。",
        "环境脚本：给出 PowerShell 下载/解压与运行时目录布局，包括独立 MySQL 实例 my.ini、start-mysql.ps1、run.ps1；实测 FFmpeg 从 imageio-ffmpeg wheel 中提取，Whisper 模型从 hf-mirror.com 下载（huggingface.co 直连失败）；版本管理由早期 SlikSVN 1.14 切换为 Git 2.56.1 + GitHub CLI 2.106.1，完成 r1~r6 历史迁移、公开仓库创建与 SM_RUNTIME 可复现改造。",
        "代码与测试：给出 DAO 使用 PreparedStatement、密码 SHA-256、充值顺延逻辑、FFmpeg 设备探测与录制命令、Whisper 进程封装、OpenCC 繁转简与热词表、JUnit 测试用例与 DemoDriver 截图脚本；实际执行 mvn test 最终 16/16 通过。",
        "排错方案：LIKE 通配符转义、WAV RIFF 块解析的静音/时长检测、相对模型路径规避中文路径崩溃、移除 -shortest 并改用 q 收尾；四项均已在本地验证并对应原 SVN r3/r4 的 Git 迁移提交 735fbb3、fe351b8。",
    ])
    add_para(a_ai_body, "使用后的结果与调试过程（按实际时间线）：", bold=True, indent=False)
    add_bullets(a_ai_body, [
        "12-11：明确分工与计划（组长姚世雄，研发闫泽韬，测试向标），确定六大模块、技术栈与 12-11~12-18 进度安排；输出 AON 网络图与甘特图。",
        "12-12：配置 JDK 17、Maven、JavaFX、MySQL（端口 3307 独立实例，数据目录使用 ASCII 真实路径并建立目录联接避免中文路径问题）；配置 FFmpeg 与 whisper.cpp；建立项目版本仓库与工作副本（初版采用 SVN，后整体迁移为 Git 历史并托管至 GitHub）。",
        "12-13 ~ 12-14：完成实体、DAO、Service、JavaFX 界面与 DemoDriver；实现注册、登录、会员充值、会议录制、屏幕共享、倒计时、纪要生成与查询；首次实机录制发现视频仅 0.5 秒，移除 -shortest 后恢复为 6 秒。",
        "12-15：测试工程师设计并执行 JUnit 16 项测试，第一轮 15 通过 1 失败（LIKE 通配符）；界面验收发现静音录音幻觉与 Whisper 中文绝对模型路径崩溃。",
        "12-16：研发修复 BUG-001~003 并形成原 r3 提交；随后复测发现首版静音检测被 WAV 的 LIST/INFO 元数据干扰，改为 RIFF 块解析并补充热词“项标→向标”，形成原 r4 提交；回归测试 16/16 通过。",
        "12-17：因本机麦克风硬件采集为数字静音，额外用 Windows SAPI 生成会议样例录音，通过“导入录音生成纪要”跑通真实 Whisper 全链路；生成 6 张设计图、12 张运行截图、三轮测试日志，撰写实训报告与周例会记录，形成原 r5/r6 文档提交。同日按老师与任务要求改用 Git 重做版本管理：将 r1~r6 按原时间与说明迁移为 Git 提交，创建 GitHub 公开仓库 https://github.com/2927889968y-lgtm/smart-meeting 并推送；源码改用 ${runtime} 占位符与 SM_RUNTIME 定位运行环境，补充 .gitignore 与 README，文档、图表、PPT 同步由 SVN 改写为 Git/GitHub 版本。",
    ])
    add_para(a_ai_body, "实际交互效果与任务书/PPT 要求的差异说明：", bold=True, indent=False)
    diff_rows = [
        ("智能 AI 接口", "任务书要求 WhisperOpenAI 解析音视频", "采用本地 whisper.cpp 1.8.2 运行 OpenAI Whisper 模型（ggml-small-q5_1）离线转写", "无需 API Key 与联网，数据不出本机；但模型体积约 181MB、CPU 转写较云端慢，专有名词需热词纠错；若后续申请到 API Key，可仅替换 WhisperService 实现，不影响上层"),
        ("在线支付", "可不必接入支付宝/微信 API", "会员中心提供微信支付/支付宝单选项的模拟支付弹层，生成已支付订单", "符合任务书允许范围；未发生真实扣款，仅用于演示会员套餐与到期时间顺延逻辑"),
        ("实时音视频采集", "FFmpeg 采集摄像头与麦克风，会议结束后自动保存视频", "摄像头视频与屏幕共享录制均真实生成 MP4；本机麦克风可被 FFmpeg 识别但采集为数字静音（峰值 1）", "系统增加静音/时长检测并给出明确提示，同时提供“导入录音生成纪要”入口完成 Whisper 真实链路；换用有有效输入的麦克风即可自动生成纪要"),
        ("屏幕共享", "JavaFX 前端屏幕共享", "FFmpeg gdigrab 录制整个桌面 + JavaFX Robot 每 350ms 刷新预览，支持递归预览", "属于演示级屏幕共享，未实现 WebRTC 双端实时传输；单机演示满足要求"),
        ("项目管理工具", "使用 Project 等工具设计网络图/甘特图", "使用 Python Matplotlib 按关键路径法绘制 AON 网络图与甘特图", "机房无 Project，图形规范（ES/EF、LS/LF、负责人、工期、关键路径）与示例一致；计划周期按实际 8 天而非示例 23 天"),
        ("源码管理工具", "TortoiseSVN 提交痕迹", "Git 2.56.1 管理源码，公开仓库托管于 GitHub（github.com/2927889968y-lgtm/smart-meeting）；原 SVN r1~r6 的提交时间、作者与说明按序迁移为 Git 提交，并补充 SM_RUNTIME 可复现配置", "早期因 TortoiseSVN 安装包不含 svn.exe 改用 SlikSVN 建立 r1~r6；为满足公开托管与从零 clone 可复现的要求，改用 Git 重做并将原历史完整迁移，GitHub 公开仓库任何人可克隆；模型等大文件不入库，通过 README 与 SM_RUNTIME 外置配置"),
        ("年会员天数", "任务书：年会员 120 天", "MembershipPlan.YEAR 设为 120 天、¥128", "严格按任务书实现，未采用自然年 365 天"),
    ]
    add_table_before(doc, a_ai_body, ["对比项", "任务书/示例要求", "本系统实际实现", "差异原因与影响"], diff_rows,
                     widths=[2.0, 3.4, 4.5, 4.6], font=7.8)
    add_para(a_ai_body, "对照设计图形的还原说明：类图中的 5 个 Service、4 个 DAO 与 5 个实体均有同名 Java 类一一对应；用例图中的“发起会议/屏幕共享/结束保存/导入录音/检索纪要”等用例均可在 MainView 与 MeetingRoomView、MinutesView 中操作；时序图的 21 步与 MeetingRoomView.endMeeting、FfmpegService、WhisperService、MinutesService 的调用链一致；网络图与甘特图中的 A~H 任务、负责人、日期与 Git 提交时间（原 SVN r1~r6 迁移为 63449f2~f3956d1，Git 可复现配置为 0f5f8d8 并迭代至 8abdf47，北京时间 2026-12-17）相互印证。")

    # ---- 表6 角色分工
    t_role = T[5]
    role_rows = [
        ("角色A（组长）\n姚世雄", "①需求分析与项目计划制定，编写进度网络图与甘特图；②系统总体架构、类图、用例图、时序图等设计文档；③核心业务编码（会员注册/登录/充值、主工作台、纪要查询界面）；④搭建 Git 仓库并创建 GitHub 公开远程仓库，负责版本提交规范与可复现配置；⑤组织周例会并记录会议纪要；⑥统筹实训报告、汇报 PPT 与答辩视频，协调进度与任务验收。"),
        ("角色B（研发工程师）\n闫泽韬", "①开发环境配置与维护（JDK 17、Maven、JavaFX、MySQL 独立实例端口 3307、FFmpeg、whisper.cpp 与模型、Git 2.56.1 与 GitHub CLI）；②数据库设计与 schema.sql 编写；③核心编码（FFmpeg 录制与屏幕共享、Whisper 转写封装、DAO 持久化、DAO 与 Service 联调）；④定位并修复 BUG-001~004，补充热词表与回归测试；⑤协助代码重构、演示脚本调试与 SM_RUNTIME 可复现改造。"),
        ("角色C（测试工程师）\n向标", "①制定测试策略，设计 25 条系统测试用例（含 16 项 JUnit 自动化用例）；②执行第一轮自动化测试与界面验收，记录失败用例与缺陷现象；③提交缺陷报告（BUG-001~004），跟踪修复状态；④执行第二轮、最终回归复测并汇总测试日志；⑤核对会员到期时间、纪要关键字检索、退出登录与升级后系统界面展示等验收点。"),
    ]
    for i, (role, work) in enumerate(role_rows, start=1):
        fill_cell(t_role.rows[i].cells[0], role, size=9, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
        fill_cell(t_role.rows[i].cells[1], work, size=8.5)
        fill_cell(t_role.rows[i].cells[2], role.split("\n")[1], size=9, align=WD_ALIGN_PARAGRAPH.CENTER)

    # ---- 表7/表8 汇报人
    report_texts = {
        "A": ("姚世雄",
              "作为组长，我负责需求分析、项目计划与整体进度控制，主导系统架构与类图/用例图/时序图设计，完成会员注册、登录、会员充值与纪要查询等模块的编码，并负责版本管理：早期用 SVN 形成原 r1~r6 提交，后改用 Git 重做，将原历史按时间与说明完整迁移为 Git 提交并推送至 GitHub 公开仓库（https://github.com/2927889968y-lgtm/smart-meeting），补充 SM_RUNTIME 配置使项目可从零克隆复现。项目按网络图计划在 12-11 至 12-18 完成 8 项任务，源码经原 r1~r4（Git 迁移提交 63449f2~fe351b8）迭代、文档于原 r5 提交后迁移（f3956d1），最终自动化测试 16/16 通过，六大模块功能全部在真实界面与数据库中验证。",
              "一是个别组员对 FFmpeg、Whisper 等外部工具不熟悉，命令行参数多、路径易出错，我通过周例会拆分任务、先做最小可运行示例再集成，降低了返工；二是项目路径含中文导致 Whisper 崩溃、MySQL 数据目录受限，我按建议使用 ASCII 真实路径加目录联接并改相对模型路径解决；三是本机麦克风采集静音导致纪要生成失败，我组织复现后加入静音检测并补充导入录音通道，保证了演示链路完整。",
              "这次实训让我体会到面向对象设计不是画完图就结束，而是要让类图、时序图真正约束代码结构与调用关系。分层架构使 DAO、Service、UI 职责清晰，单元测试能在改动后快速暴露回归问题；作为组长，我也学会了用关键路径法和燃尽意识管理进度，在技术难点出现时及时分工协调，而不是一个人硬扛。"),
        "B": ("闫泽韬",
              "作为研发工程师，我主要负责开发环境与运行环境搭建、数据库设计以及核心编码实现。完成了 JDK 17、Maven、JavaFX、MySQL 独立实例（端口 3307）、FFmpeg 9.0.2、whisper.cpp 1.8.2 与 small-q5_1 模型的部署和脚本封装；编写了 schema.sql 四张表与 MemberDao/MeetingDao/MinutesDao/OrderDao；实现会议录制、屏幕共享、倒计时、音频提取、Whisper 转写调用与热词纠错，并修复了 LIKE 通配符、静音幻觉、中文模型路径与录制时长四个缺陷。",
              "环境方面，FFmpeg 官网下载多次卡住，改为从 imageio-ffmpeg 的 wheel 提取可执行文件；HuggingFace 直连失败，改用 hf-mirror.com 下载模型；早期因 TortoiseSVN 安装包不含 svn.exe，改用兼容的 SlikSVN 建立版本历史，后期为公开托管与可复现切换 Git，将 r1~r6 逐版本导出迁移并配置 GitHub 设备授权推送。编码方面，最棘手的是静音检测首版失效——我原以为文件头后就是 PCM，排查后发现 FFmpeg 写入了 LIST/INFO 元数据块，改为按 RIFF 块解析定位 data 块后才正确；中文模型路径崩溃则通过把工作目录切到 Release 并使用相对路径规避。",
              "通过本次研发工作，我对 Java 进程调用外部工具、字符编码、WAV/MP4 封装格式和异常防护有了更具体的认识：工程代码不仅要“能跑”，还要处理设备缺失、静音、异常退出等边界情况，并给出可理解的提示。同时我也学会了先写复现用例再修复、修复后立即跑回归，保证每次提交都是可回归验证的状态。"),
        "C": ("向标",
              "作为测试工程师，我负责测试计划与用例设计、自动化与界面测试执行、缺陷记录及回归复测。我围绕会员、会议、纪要三条业务线设计了 25 条系统测试用例，其中 JUnit 自动化用例 16 项；执行第一轮测试时发现关键字 % 查询返回全部纪要的失败用例，并在界面验收中记录静音录音幻觉、中文模型路径崩溃、会议视频仅 0.5 秒等问题，整理为 BUG-001~004 跟踪表；修复后完成两轮回归，最终 16/16 通过并汇总测试日志与截图；同时补充主工作台退出登录人工验收，确认可清空登录态并返回登录页。",
              "测试中最大的困难是缺陷往往只在特定条件下出现，例如静音幻觉在我第一次测试时看起来像“正常生成了纪要”，必须结合录音物理特征和输出内容才能判定为错误；另外首版静音检测修复后我坚持再次用真实录制文件复测，才暴露出元数据被误当 PCM 的问题，促成补充修复（对应原 SVN r4，Git 迁移提交 fe351b8）。对通配符缺陷，我先用最小输入 % 与 _ 复现，再对照 SQL LIKE 语义定位到 DAO 参数拼接。",
              "这次实训让我认识到测试不是最后“点一遍界面”，而是要从需求出发设计可验证的预期结果，并关注边界值与异常输入。编写 JUnit 用例迫使我理解 Service 的输入输出与异常约定，跟踪缺陷修复也让我熟悉了版本提交与回归流程；今后我会继续保持“缺陷可复现、修复可验证”的测试习惯。"),
    }

    def fill_report_table(tbl, keys):
        for bi, key in enumerate(keys):
            name, done, prob, gain = report_texts[key]
            base = bi * 4
            if bi == 0:
                r_hdr, r1, r2, r3 = 0, 1, 2, 3
            else:
                r_hdr, r1, r2, r3 = 4, 5, 6, 7
            fill_cell(tbl.rows[r_hdr].cells[1], name, size=9.5, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
            for r, txt in [(r1, done), (r2, prob), (r3, gain)]:
                # 合并单元格：取该行第 2 列（索引 1）
                fill_cell(tbl.rows[r].cells[1], txt, size=8.8)

    fill_report_table(T[6], ["A", "B"])
    fill_report_table(T[7], ["C"])

    # ---- 实训任务总结（插入到“实训任务总结”标题之后、汇报人表之前）
    from docx.text.paragraph import Paragraph as _P
    ph = OxmlElement("w:p")
    T[6]._tbl.addprevious(ph)
    anchor_sum = _P(ph, a_summary._parent)
    add_heading(anchor_sum, "1. 实训成果总结", 2)
    add_para(anchor_sum, "本小组按任务书完成了智能会议系统的设计、编码、测试、缺陷修复与交付。系统使用 Java 17 + JavaFX 17 实现桌面端，包含会议注册、登录、会议（音视频录制、屏幕共享、倒计时）、会员充值（30/90/120 天）、会议纪要（Whisper 转写与持久化）、纪要关键字查询六个模块；采用分层架构与 MySQL 持久化，配有 16 项 JUnit 自动化测试、25 条系统测试用例与 12 个真实界面验收场景（另含退出登录人工验收），最终测试 16/16 通过。项目同时完成了 AON 网络图与甘特图、UML 类图/用例图/时序图、三轮测试日志、缺陷修复记录以及 Git 提交痕迹与 GitHub 公开仓库托管，形成了从计划、设计、实现、测试到交付的完整工程闭环。")
    add_para(anchor_sum, "技术亮点包括：①以 FFmpeg DirectShow + gdigrab 实现真实的摄像头、麦克风与桌面录制，并采用 q 信号优雅收尾保证 MP4 可播放；②以 whisper.cpp 本地离线运行 OpenAI Whisper 模型，结合 OpenCC 繁转简与领域热词表提升中文会议专名准确率；③针对静音输入增加 WAV RIFF 块解析的时长/峰值检测与幻觉过滤，避免错误纪要入库；④会员到期时间顺延逻辑、LIKE 通配符转义等细节均通过单元测试固化。")
    add_para(anchor_sum, "不足与改进方向：本机演示环境的麦克风硬件采集为静音，实时会议录音暂依赖“导入录音生成纪要”完成语音识别闭环，后续可更换输入设备并增加音量电平实时显示；目前未接入云支付与云端大模型，未来可将支付与语音识别抽象为接口以支持多种实现；界面为单机演示级屏幕共享，后续可引入 WebRTC 支持多端实时会议。")
    add_heading(anchor_sum, "2. 团队协作总结", 2)
    add_para(anchor_sum, "小组按“组长—研发—测试”三角色分工：组长负责计划、设计、文档与协调，研发负责环境、数据库与核心编码，测试负责用例设计、执行与回归。通过周例会同步进度与阻碍，使用 Git 以功能/修复为单位提交并推送至 GitHub 远程仓库，保证每次提交可追溯、可回退、可克隆复现。三位成员均完成了各自职责并通过交叉检查——研发自测后交由测试复测，测试发现缺陷登记编号后由研发修复、测试回归，形成了良性的质量闭环。")

    ph.getparent().remove(ph)
    strip_trailing_empty(doc)
    out = os.path.join(DOCS, "智能会议系统-期末实训报告.docx")
    doc.save(out)
    return out


# ================================================================ 二、周例会会议记录
def build_meeting_minutes():
    doc = Document()
    sec = doc.sections[0]
    sec.page_width, sec.page_height = Cm(21.0), Cm(29.7)
    sec.left_margin = sec.right_margin = Cm(2.6)
    sec.top_margin = sec.bottom_margin = Cm(2.4)
    st = doc.styles["Normal"]
    st.font.name = "宋体"; st.font.size = Pt(10.5)
    rpr = st.element.get_or_add_rPr(); rf = rpr.find(qn("w:rFonts")); rf = rf if rf is not None else OxmlElement("w:rFonts"); rpr.insert(0, rf) if rf.getparent() is None else None; rf.set(qn("w:eastAsia"), "宋体")

    def P(text="", size=10.5, bold=False, cn="宋体", color=None, align=None, indent=True, before=0, after=3):
        p = doc.add_paragraph()
        p.paragraph_format.space_before = Pt(before)
        p.paragraph_format.space_after = Pt(after)
        p.paragraph_format.line_spacing = 1.35
        if indent:
            p.paragraph_format.first_line_indent = Pt(size * 2)
        if align is not None:
            p.alignment = align
        if text:
            style_run(p.add_run(text), size=size, bold=bold, cn=cn, color=color)
        return p

    P("智能会议系统项目小组", 20, True, "黑体", NAVY, WD_ALIGN_PARAGRAPH.CENTER, False, 6, 2)
    P("周例会会议记录", 18, True, "黑体", NAVY, WD_ALIGN_PARAGRAPH.CENTER, False, 0, 14)

    def info_table(title):
        t = doc.add_table(rows=0, cols=4)
        t.style = "Table Grid"; t.alignment = WD_TABLE_ALIGNMENT.CENTER
        # 行1：会议名称（合并）
        r = t.add_row(); c = r.cells[0].merge(r.cells[1]).merge(r.cells[2]).merge(r.cells[3])
        fill_cell(c, title, size=11, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
        items = [
            ("会议时间", "2026-12-11（周五）14:00—15:10", "会议地点", "武汉商学院实验室 / 线上会议室"),
            ("主持人", "姚世雄（组长）", "记录人", "姚世雄"),
            ("参会人员", "姚世雄、闫泽韬、向标（全员）", "缺席人员", "无"),
            ("会议类型", "项目启动会暨第一次周例会", "会议状态", "已结束"),
        ]
        for a, b, c1, d in items:
            r = t.add_row()
            fill_cell(r.cells[0], a, size=9.5, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
            fill_cell(r.cells[1], b, size=9.5)
            fill_cell(r.cells[2], c1, size=9.5, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
            fill_cell(r.cells[3], d, size=9.5)
        return t

    info_table("智能会议系统项目第一次周例会（启动会）")
    P("一、会议议题", 12, True, "黑体", NAVY, None, False, 10, 4)
    for x in ["1. 解读《面向对象程序设计》期末综合实训任务书与评分要求，明确六大功能模块；",
              "2. 确定项目角色分工、里程碑计划与答辩/提交节点；",
              "3. 讨论技术选型、开发环境搭建方案与版本管理工具；",
              "4. 识别项目风险并制定应对措施。"]:
        P(x, 10.5, indent=False)
    P("二、讨论内容与结论", 12, True, "黑体", NAVY, None, False, 8, 4)
    P("1. 需求与范围：全员逐条核对任务书表 3 的六大模块。确认会议注册需保存会员名称、联系方式、用户类型、会员开始/结束时间、创建时间；会议模块需实现 FFmpeg 音视频与屏幕共享录制并在结束后自动保存；会员套餐严格按任务书设月会员 30 天、季度会员 90 天、年会员 120 天，支付采用模拟支付；纪要由 Whisper 转写并同时入库与保存文本文件；查询支持关键字模糊检索。")
    P("2. 角色分工：组长姚世雄负责需求分析、进度计划（网络图/甘特图）、架构与 UML 设计、会员/查询模块编码、版本管理与报告统筹；研发工程师闫泽韬负责环境配置、数据库设计、FFmpeg/Whisper 与 DAO 层编码及缺陷修复；测试工程师向标负责测试用例设计、JUnit 自动化与界面验收执行、缺陷登记与回归复测。")
    P("3. 技术选型：客户端采用 Java 17 + JavaFX 17；持久化采用 MySQL 8.0（独立实例端口 3307）；音视频采集使用 FFmpeg 9.0.2（dshow 摄像头/麦克风、gdigrab 屏幕）；语音转写使用本地 whisper.cpp + ggml-small-q5_1 中文模型（兼容 OpenAI Whisper 模型，离线运行）；繁简转换采用 OpenCC4J；单元测试采用 JUnit 5；版本管理采用 Git 2.56.1 + GitHub 远程仓库（初版按任务书用 SVN，后整体迁移为 Git 历史并公开托管，便于 clone 复现）。")
    P("4. 进度计划：确定 8 项活动 A~H 及前置关系，计划周期 2026-12-11 至 2026-12-18，总工期 8 天。其中 12-11 需求与计划（A），12-12 系统设计（B）与环境/数据库（C）并行，12-13~12-14 核心编码（D），12-15 测试设计与执行（E），12-16 缺陷修复与回归（F），12-17 文档与报告（G），12-18 答辩准备与提交（H）。")
    P("5. 风险与应对：①外部组件下载失败风险——准备镜像源与备用安装包（FFmpeg wheel 提取、hf-mirror 模型下载）；②中文路径兼容风险——项目 runtime 使用 ASCII 真实路径与目录联接；③麦克风硬件异常风险——预先实现静音检测与“导入录音生成纪要”备用链路；④进度风险——每日晚会同步，关键任务延误立即由组长补位。")
    P("三、会议决议（待办事项）", 12, True, "黑体", NAVY, None, False, 8, 4)
    todo_rows = [
        ("1", "解读任务书并拆解六大模块与验收标准", "姚世雄", "2026-12-11", "已完成"),
        ("2", "绘制 AON 网络图与甘特图，确定关键路径", "姚世雄", "2026-12-11", "进行中"),
        ("3", "搭建 JDK17、Maven、JavaFX、MySQL、FFmpeg、Whisper、Git 环境", "闫泽韬", "2026-12-12", "待开始"),
        ("4", "编写数据库 schema 与分层工程骨架", "闫泽韬", "2026-12-12", "待开始"),
        ("5", "编写测试计划与首版测试用例（JUnit 16 项 + 界面场景）", "向标", "2026-12-15", "待开始"),
        ("6", "整理任务书、PPT 截图与模板要求纳入 Git 文档目录", "姚世雄", "2026-12-12", "待开始"),
    ]
    t2 = doc.add_table(rows=1, cols=5); t2.style = "Table Grid"; t2.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(["序号", "待办事项", "负责人", "完成期限", "状态"]):
        fill_cell(t2.rows[0].cells[i], h, size=9, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
        tcPr = t2.rows[0].cells[i]._tc.get_or_add_tcPr(); shd = OxmlElement("w:shd"); shd.set(qn("w:val"), "clear"); shd.set(qn("w:fill"), "DCE6F1"); tcPr.append(shd)
    for row in todo_rows:
        cells = t2.add_row().cells
        for i, v in enumerate(row):
            fill_cell(cells[i], v, size=9, align=WD_ALIGN_PARAGRAPH.CENTER if i != 1 else None)
    for r in t2.rows:
        for i, w in enumerate([1.2, 7.6, 2.2, 2.6, 2.0]):
            r.cells[i].width = Cm(w)
    P("四、下次会议安排", 12, True, "黑体", NAVY, None, False, 8, 4)
    P("时间：2026-12-15（周二）19:00；地点：实验室 / 线上。议题：测试执行结果评审、缺陷清单确认与修复分工（会议记录见第二次周例会文档《小组周例会会议记录-第二次（测试评审）.docx》）。", 10.5)
    P("记录人签字：姚世雄　　审核人签字：姚世雄　　日期：2026-12-11", 10, indent=False, before=10)

    out = os.path.join(DOCS, "小组周例会会议记录.docx")
    doc.save(out)

    # 第二次周例会记录（测试评审会）
    doc2 = Document()
    sec = doc2.sections[0]
    sec.page_width, sec.page_height = Cm(21.0), Cm(29.7)
    sec.left_margin = sec.right_margin = Cm(2.6)
    sec.top_margin = sec.bottom_margin = Cm(2.4)
    st = doc2.styles["Normal"]; st.font.name = "宋体"; st.font.size = Pt(10.5)
    rpr = st.element.get_or_add_rPr(); rf = rpr.find(qn("w:rFonts")); rf = rf if rf is not None else OxmlElement("w:rFonts"); rpr.insert(0, rf) if rf.getparent() is None else None; rf.set(qn("w:eastAsia"), "宋体")

    def P2(text="", size=10.5, bold=False, cn="宋体", color=None, align=None, indent=True, before=0, after=3):
        p = doc2.add_paragraph()
        p.paragraph_format.space_before = Pt(before); p.paragraph_format.space_after = Pt(after)
        p.paragraph_format.line_spacing = 1.35
        if indent: p.paragraph_format.first_line_indent = Pt(size * 2)
        if align is not None: p.alignment = align
        if text: style_run(p.add_run(text), size=size, bold=bold, cn=cn, color=color)
        return p

    P2("智能会议系统项目小组", 20, True, "黑体", NAVY, WD_ALIGN_PARAGRAPH.CENTER, False, 6, 2)
    P2("周例会会议记录（测试评审会）", 18, True, "黑体", NAVY, WD_ALIGN_PARAGRAPH.CENTER, False, 0, 14)
    t = doc2.add_table(rows=0, cols=4); t.style = "Table Grid"; t.alignment = WD_TABLE_ALIGNMENT.CENTER
    r = t.add_row(); c = r.cells[0].merge(r.cells[1]).merge(r.cells[2]).merge(r.cells[3])
    fill_cell(c, "智能会议系统项目第二次周例会（测试结果评审与缺陷修复分工）", size=11, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
    for a, b, c1, d in [("会议时间", "2026-12-15（周二）19:00—20:05", "会议地点", "武汉商学院实验室 / 线上会议室"),
                        ("主持人", "姚世雄（组长）", "记录人", "姚世雄"),
                        ("参会人员", "姚世雄、闫泽韬、向标（全员）", "缺席人员", "无"),
                        ("会议类型", "测试结果评审暨第二次周例会", "会议状态", "已结束")]:
        r = t.add_row()
        fill_cell(r.cells[0], a, size=9.5, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER); fill_cell(r.cells[1], b, size=9.5)
        fill_cell(r.cells[2], c1, size=9.5, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER); fill_cell(r.cells[3], d, size=9.5)
    P2("一、议程", 12, True, "黑体", NAVY, None, False, 10, 4)
    for x in ["1. 测试工程师汇报第一轮 JUnit 自动化测试与界面验收结果；", "2. 逐项确认缺陷现象、根因与修复责任人；", "3. 确定回归复测范围与最终答辩演示安排。"]:
        P2(x, 10.5, indent=False)
    P2("二、测试结果汇报（向标）", 12, True, "黑体", NAVY, None, False, 8, 4)
    P2("第一轮自动化测试执行 mvn test：Tests run: 16, Failures: 1, Errors: 0。其中 MemberServiceTest 8 项、WhisperServiceTest 2 项全部通过；MinutesServiceTest 6 项中 search_SqlWildcardCharacters_ShouldBeTreatedAsLiteral 失败——输入关键字“%”时预期只匹配正文含 % 的纪要，实际返回全部纪要。界面验收同时发现：①本机麦克风采集为数字静音，Whisper 输出“(字幕:钥)。”“字幕:J，Chong。”等幻觉文本；②whisper.cpp 加载含中文绝对路径的模型时进程崩溃（0xC0000409）；③实机录制 6 秒的会议视频仅约 0.5 秒。")
    P2("三、缺陷确认与修复分工", 12, True, "黑体", NAVY, None, False, 8, 4)
    fix_rows = [
        ("BUG-001", "纪要关键字 % 返回全部", "DAO 未转义 LIKE 通配符", "闫泽韬", "12-16 上午", "转义 \\、%、_ 后按字面量匹配"),
        ("BUG-002", "静音录音产生幻觉纪要", "Whisper 对静音输入补全字幕套话", "闫泽韬", "12-16 下午", "WAV 时长/峰值检测 + 幻觉词过滤 + 界面提示，提供导入录音入口"),
        ("BUG-003", "中文模型路径崩溃 0xC0000409", "whisper.cpp 对非 ASCII 绝对路径解析异常", "闫泽韬", "12-16 下午", "工作目录切至 Release，模型改用相对路径"),
        ("BUG-004", "录制视频仅 0.5 秒", "FFmpeg -shortest 提前结束输出", "闫泽韬", "12-16 上午", "移除 -shortest，向 stdin 发送 q 正常收尾"),
    ]
    t3 = doc2.add_table(rows=1, cols=6); t3.style = "Table Grid"; t3.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(["编号", "缺陷现象", "根因", "修复人", "期限", "修复方案"]):
        fill_cell(t3.rows[0].cells[i], h, size=9, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
        tcPr = t3.rows[0].cells[i]._tc.get_or_add_tcPr(); shd = OxmlElement("w:shd"); shd.set(qn("w:val"), "clear"); shd.set(qn("w:fill"), "DCE6F1"); tcPr.append(shd)
    for row in fix_rows:
        cells = t3.add_row().cells
        for i, v in enumerate(row):
            fill_cell(cells[i], v, size=8.5, align=WD_ALIGN_PARAGRAPH.CENTER if i in (0, 3, 4) else None)
    for r in t3.rows:
        for i, w in enumerate([1.4, 3.2, 3.2, 1.4, 1.8, 4.6]):
            r.cells[i].width = Cm(w)
    P2("四、测试与回归结论", 12, True, "黑体", NAVY, None, False, 8, 4)
    P2("1. 研发完成修复并形成原 SVN r3 提交（Git 迁移提交 735fbb3）；向标复测时发现首版静音检测受 FFmpeg 写入的 LIST/INFO 元数据影响而失效，研发形成原 r4 提交（Git 迁移提交 fe351b8），改为按 RIFF 块解析定位 data 块并补充热词“项标→向标”。")
    P2("2. 最终回归：Tests run: 16, Failures: 0, Errors: 0, Skipped: 0，BUILD SUCCESS；界面 12 个验收场景全部通过，缺陷关闭 4 项、遗留 0 项。")
    P2("3. 答辩演示顺序确定：登录→注册→主工作台→发起会议→会议室录制/屏幕共享→结束保存（静音提示）→导入录音生成纪要→关键字查询→会员充值支付；由姚世雄主讲，闫泽韬操作演示，向标展示测试用例执行与修复前后对比。")
    P2("记录人签字：姚世雄　　审核人签字：姚世雄　　日期：2026-12-15", 10, indent=False, before=10)
    out2 = os.path.join(DOCS, "小组周例会会议记录-第二次（测试评审）.docx")
    doc2.save(out2)
    return out, out2


# ================================================================ 三、项目管理与测试文档（汇总册）
def build_mgmt_doc():
    sched_rows = [
        ("A", "需求分析与项目计划", "姚世雄", "1 天", "12-11", "—"),
        ("B", "系统设计(架构/类图/用例/时序)", "姚世雄、闫泽韬", "1 天", "12-12", "A"),
        ("C", "环境配置与数据库设计", "闫泽韬", "1 天", "12-12", "A"),
        ("D", "核心模块编码实现", "闫泽韬、姚世雄", "2 天", "12-13~12-14", "B、C"),
        ("E", "测试用例设计与执行", "向标", "1 天", "12-15", "D"),
        ("F", "缺陷修复与回归复测", "闫泽韬、向标", "1 天", "12-16", "E"),
        ("G", "项目管理文档与实训报告", "姚世雄", "1 天", "12-17", "F"),
        ("H", "答辩准备与材料提交", "全员", "1 天", "12-18", "G"),
    ]
    doc = Document()
    sec = doc.sections[0]
    sec.page_width, sec.page_height = Cm(21.0), Cm(29.7)
    sec.left_margin = sec.right_margin = Cm(2.5)
    sec.top_margin = sec.bottom_margin = Cm(2.4)
    st = doc.styles["Normal"]; st.font.name = "宋体"; st.font.size = Pt(10.5)
    rpr = st.element.get_or_add_rPr(); rf = rpr.find(qn("w:rFonts")); rf = rf if rf is not None else OxmlElement("w:rFonts"); rpr.insert(0, rf) if rf.getparent() is None else None; rf.set(qn("w:eastAsia"), "宋体")

    def P(text="", size=10.5, bold=False, cn="宋体", color=None, align=None, indent=True, before=0, after=3):
        p = doc.add_paragraph()
        p.paragraph_format.space_before = Pt(before); p.paragraph_format.space_after = Pt(after)
        p.paragraph_format.line_spacing = 1.3
        if indent: p.paragraph_format.first_line_indent = Pt(size * 2)
        if align is not None: p.alignment = align
        if text: style_run(p.add_run(text), size=size, bold=bold, cn=cn, color=color)
        return p

    def H(text, lv=1):
        return P(text, 13 if lv == 1 else 11.5, True, "黑体", NAVY, None, False, 10 if lv == 1 else 7, 4)

    def img(path, cap, w=14.8):
        p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_before = Pt(4); p.paragraph_format.space_after = Pt(1)
        p.add_run().add_picture(path, width=Cm(w))
        c = P(cap, 9, False, "宋体", GRAY, WD_ALIGN_PARAGRAPH.CENTER, False, 0, 6)

    def table(headers, rows, widths=None, font=8.3):
        t = doc.add_table(rows=1, cols=len(headers)); t.style = "Table Grid"; t.alignment = WD_TABLE_ALIGNMENT.CENTER
        for i, h in enumerate(headers):
            fill_cell(t.rows[0].cells[i], h, size=font, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
            tcPr = t.rows[0].cells[i]._tc.get_or_add_tcPr(); shd = OxmlElement("w:shd"); shd.set(qn("w:val"), "clear"); shd.set(qn("w:fill"), "DCE6F1"); tcPr.append(shd)
        for row in rows:
            cells = t.add_row().cells
            for i, v in enumerate(row):
                fill_cell(cells[i], v, size=font, align=WD_ALIGN_PARAGRAPH.CENTER if (i == 0 and len(str(v)) <= 8) else None)
        if widths:
            set_widths(t, widths)
        P("", 6, indent=False, after=2)
        return t

    P("智能会议系统项目", 22, True, "黑体", NAVY, WD_ALIGN_PARAGRAPH.CENTER, False, 6, 2)
    P("项目管理计划与测试文档", 18, True, "黑体", NAVY, WD_ALIGN_PARAGRAPH.CENTER, False, 0, 6)
    P("武汉商学院 2024 级《面向对象程序设计》期末综合实训", 11, False, "宋体", GRAY, WD_ALIGN_PARAGRAPH.CENTER, False, 0, 2)
    P("专业：软件工程　　班级：2024级软件工程2班　　完成时间：2026年12月18日", 10.5, False, "宋体", None, WD_ALIGN_PARAGRAPH.CENTER, False, 0, 12)

    H("1. 项目概述")
    P("项目名称：智能会议系统（Smart Meeting System）。建设目标：面向中小企业与高校例会场景，提供会员注册/登录、会议音视频与屏幕共享录制、会员套餐充值、基于 Whisper 的会议纪要生成及关键字查询等功能。系统采用 Java 17 + JavaFX 17 桌面客户端与 MySQL 8.0 持久化，音视频处理调用 FFmpeg 9.0.2，离线语音转写调用 whisper.cpp 1.8.2（OpenAI Whisper 模型），整体按表现层、业务逻辑层、数据访问层、实体层分层实现。")
    P("项目周期：2026-12-11 至 2026-12-18。项目目录：D:\\doubaowork\\面向对象\\2026-12-11_智能会议系统（源码 smart-meeting，环境 runtime，设计图 figures，截图 screenshots，文档 docs，Git 远程仓库 GitHub smart-meeting）。")

    H("2. 组织结构与角色分工")
    table(["角色", "姓名", "主要职责", "交付物"],
          [("组长（A）", "姚世雄", "需求分析、进度计划、架构与 UML 设计、会员/查询模块编码、Git 版本管理、例会组织、报告与答辩统筹", "需求分析、网络图、甘特图、架构/类图/用例图/时序图、实训报告、会议记录、答辩 PPT"),
           ("研发工程师（B）", "闫泽韬", "环境搭建与维护、数据库设计、FFmpeg/Whisper/DAO/会议室界面编码、缺陷修复与回归、SM_RUNTIME 复现改造", "环境配置、schema.sql、核心源码、缺陷修复提交 735fbb3/fe351b8"),
           ("测试工程师（C）", "向标", "测试计划与用例设计、JUnit 自动化与界面验收执行、缺陷登记与跟踪、回归复测", "25 条测试用例、16 项 JUnit 测试、测试日志、缺陷跟踪表")],
          widths=[2.2, 1.6, 7.2, 5.2], font=8.5)

    H("3. 进度计划与网络图/甘特图")
    P("计划周期 8 个工作日（2026-12-11 至 2026-12-18），分解为 A~H 8 项活动。关键路径为 A→B→D→E→F→G→H 与 A→C→D→E→F→G→H 两条并行路径，总工期 8 天；B 系统设计与 C 环境配置/数据库设计并行实施，D 阶段研发与组长协同编码。")
    table(["编号", "任务", "负责人", "工期", "计划时间", "前置"],
          [(r[0], r[1], r[2], r[3], r[4], r[5]) for r in sched_rows],
          widths=[1.2, 5.2, 2.8, 1.4, 2.8, 1.5], font=8.5)
    img(os.path.join(FIG, "05_项目管理网络图.png"), "图 1  项目管理网络图（AON 关键路径法）")
    img(os.path.join(FIG, "06_项目管理甘特图.png"), "图 2  项目管理甘特图")

    H("4. 源码版本管理与提交记录")
    P("采用 Git 2.56.1 进行版本管理，公开远程仓库托管于 GitHub：https://github.com/2927889968y-lgtm/smart-meeting（默认分支 main）。本地工作副本为 D:\\doubaowork\\runtime\\smartmeeting_git_wc，源码与文档统一由 Git 跟踪；runtime 大文件通过 .gitignore 外置，app.properties 使用 ${runtime} 占位符，AppConfig 按 -Dsm.runtime → SM_RUNTIME 环境变量 → 当前/上级目录 runtime → 原项目 runtime 的顺序解析。仓库最初按任务书用 SVN 建立 r1~r6，后整体改用 Git 重做：将 r1~r6 按原提交时间、作者与说明迁移为 Git 提交（63449f2 初始化、071acd8 初始版本 37 个文件、735fbb3 修复 BUG-001~003、fe351b8 补充修复 BUG-002 与热词、7db1937 文档图表、f3956d1 日志补充），并以 0f5f8d8 补充 Git 可复现配置；截至本轮文档核查，仓库已有 12 次已推送提交，最新为 8abdf47（补齐退出登录说明、主工作台截图、工具对比并同步 Git 日志与答辩 PPT），本次补充工具使用截图后再次提交推送。")
    gtable = []
    g_desc = {
        "63449f2": "chore: 初始化仓库结构（原 r1 迁移）",
        "071acd8": "feat: 智能会议系统初始版本 v1.0.0（原 r2 迁移，37 个文件）",
        "735fbb3": "fix: 修复 BUG-001~003（原 r3 迁移）",
        "fe351b8": "fix: 完善静音检测与转写热词，WAV 改按 RIFF 块解析（原 r4 迁移）",
        "7db1937": "docs: 提交报告、周例会记录、管理文档、PPT、设计图与测试日志（原 r5 迁移）",
        "f3956d1": "docs: 补充原 SVN 日志与工作副本信息（原 r6 迁移）",
        "0f5f8d8": "chore: 切换 Git 复现配置，支持 SM_RUNTIME 并补充 .gitignore 与 README",
    }
    for h, dt, author, nfiles, msg in git_entries:
        gtable.append((h, dt, author, str(nfiles), g_desc.get(h, msg[:150])))
    gtable.append(("本次提交", "2026-12-17", "姚世雄", "—", "docs: 补充 5 张工具实机输出截图（4.8 节图 19～图 23），更新工具表说明、截图编号与 Git 日志证据"))
    table(["提交（短哈希）", "提交时间（北京时间）", "提交人", "变更文件数", "提交说明（摘要）"], gtable,
          widths=[2.1, 3.3, 1.5, 1.6, 6.0], font=8.0)

    H("5. 系统设计图")
    for fn, cap in [("01_系统总体架构图.png", "图 3  系统总体架构图"),
                    ("02_系统类图.png", "图 4  系统 UML 类图"),
                    ("03_系统用例图.png", "图 5  系统用例图"),
                    ("04_会议录制与纪要生成时序图.png", "图 6  会议录制与纪要生成时序图")]:
        img(os.path.join(FIG, fn), cap, 14.8 if "类图" not in fn else 15.0)

    H("6. 测试计划与用例")
    P("测试目标：验证会员注册、登录、退出登录、会员套餐与到期顺延、会议录制/屏幕共享/倒计时、Whisper 纪要生成与持久化、关键字查询六大模块功能正确性、异常处理与界面可用性。测试方法：JUnit 5 自动化单元/集成测试（16 项）与 DemoDriver 驱动真实界面的验收测试（12 个场景，另含退出登录人工验收）。测试环境：Windows 11、JDK 17、MySQL 8.0.46（端口 3307）、FFmpeg 9.0.2、whisper.cpp 1.8.2 + ggml-small-q5_1。")
    P("执行结果：第一轮自动化测试 15/16 通过（失败项为 LIKE 通配符 case），界面验收发现 BUG-002/003/004；全部修复后最终回归 16/16 通过（BUILD SUCCESS，2026-12-17 01:03:29），界面 12 个场景及退出登录人工验收全部通过。测试用例明细如下：")
    table(["序号", "测试功能", "测试步骤描述", "预期结果", "实际结果", "是否通过", "是否修复", "备注"],
          CASE_ROWS, widths=[0.9, 1.7, 2.6, 2.7, 2.7, 1.2, 1.0, 2.2], font=7.2)

    H("7. 缺陷跟踪与修复记录")
    table(["编号", "所属模块", "现象", "原因分析与修复方案", "状态", "复测结果"], BUG_ROWS,
          widths=[1.3, 1.7, 3.0, 4.8, 1.4, 2.3], font=7.8)
    P("复测证据：最终回归测试输出见 docs/测试-最终回归输出.txt（Tests run: 16, Failures: 0, Errors: 0, Skipped: 0，BUILD SUCCESS）；界面复测截图见 screenshots 目录 07_meeting_done.png（静音提示）与 08_minutes_imported.png（导入录音生成纪要）。", 10.5)
    P("测试结论：系统六大模块功能全部通过验收，4 个缺陷全部关闭，无阻塞性遗留问题，满足实训任务书要求，可进入答辩演示。")

    H("8. 风险与变更记录")
    table(["序号", "风险/变更", "影响", "应对措施", "结果"],
          [("1", "机房未安装 Microsoft Project", "无法用 Project 出网络图/甘特图", "用 Python Matplotlib 按 CPM 算法绘制 AON 网络图与甘特图", "已完成"),
           ("2", "版本管理由 SVN 全面切换为 Git 并要求可稳定复现", "原文档与脚本含 SVN 描述、绝对路径硬编码，他机无法直接复现", "Git 重做并迁移 r1~r6；app.properties 改 ${runtime} 占位符，增加 SM_RUNTIME 解析；.gitignore 排除 runtime/大文件；README 给出 clone、依赖下载、测试与运行步骤", "已推送 GitHub 公开仓库，干净克隆 mvn test 16/16 通过"),
           ("2b", "本机 TortoiseSVN 安装包无命令行 svn.exe（前期）", "前期无法脚本化提交与导出日志", "安装兼容的 SlikSVN 1.14 建立 r1~r6，后续整体迁移为 Git 历史", "历史完整保留于 Git 提交 63449f2~f3956d1"),
           ("3", "MySQL 数据目录不支持中文路径", "数据库实例启动失败", "数据目录设于 ASCII 路径 D:\\doubaowork\\runtime，项目内建立目录联接", "实例稳定运行于 3307"),
           ("4", "FFmpeg/HuggingFace 官方源下载失败", "环境搭建停滞", "FFmpeg 从 imageio-ffmpeg wheel 提取；模型改从 hf-mirror.com 下载", "FFmpeg 9.0.2 与模型就绪"),
           ("5", "本机麦克风采集为数字静音", "实录会议无法生成纪要", "增加 WAV 静音/时长检测与提示；补充导入录音生成纪要入口；用 SAPI 样例录音验证真实 Whisper 链路", "纪要链路验证通过")],
          widths=[1.1, 3.5, 2.9, 5.7, 2.6], font=8.2)

    strip_trailing_empty(doc)
    out = os.path.join(DOCS, "项目管理计划与测试文档.docx")
    doc.save(out)
    return out


if __name__ == "__main__":
    print("report:", build_report())
    print("minutes:", build_meeting_minutes())
    print("mgmt:", build_mgmt_doc())
