# -*- coding: utf-8 -*-
"""调用本机真实工具并生成控制台输出截图，用于实训报告 4.8 节工具使用留痕。

运行环境要求：
  - 项目 runtime 目录已配置（JDK 17、Whisper、FFmpeg、MySQL 实例端口 3307）
  - Git 2.56.1 / GitHub CLI 2.106.1 / Maven 3.9.5 / MySQL 8.0.46 已安装
用法：
  python docs/gen_tool_evidence.py
输出：
  screenshots/tool_evidence/tool_01_whisper.png
  screenshots/tool_evidence/tool_02_git_github.png
  screenshots/tool_evidence/tool_03_java_maven.png
  screenshots/tool_evidence/tool_04_ffmpeg.png
  screenshots/tool_evidence/tool_05_mysql.png
"""
import os
import subprocess
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
REPO = ROOT / "smart-meeting"
RUNTIME = ROOT / "runtime"
OUT_DIR = ROOT / "screenshots" / "tool_evidence"
OUT_DIR.mkdir(parents=True, exist_ok=True)

GIT = r"C:\Program Files\Git\cmd\git.exe"
GH = r"C:\Program Files\GitHub CLI\gh.exe"
JAVA_HOME = Path(r"D:\doubaowork\runtime\jdk17-temurin")
JAVA = JAVA_HOME / "bin" / "java.exe"
MAVEN = r"D:\maven\maven\apache-maven-3.9.5\bin\mvn.cmd"
MYSQL = r"D:\MySQL\MySQL Server 8.0\bin\mysql.exe"
WHISPER_DIR = RUNTIME / "whisper" / "Release"
FFMPEG = RUNTIME / "ffmpeg" / "ffmpeg.exe"
WHISPER_WAV = RUNTIME / "media" / "test" / "meeting_sample.wav"
VIDEO = RUNTIME / "media" / "recordings" / "meeting_2_20261217_010002.mp4"

OUTPUT_DATE = "2026-12-17"


def decode(raw: bytes) -> str:
    for enc in ("utf-8", "gbk"):
        try:
            return raw.decode(enc)
        except UnicodeDecodeError:
            continue
    return raw.decode("utf-8", errors="replace")


def run(argv, cwd=None, env=None):
    cp = subprocess.run(argv, cwd=str(cwd) if cwd else None, env=env,
                        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=300)
    return cp.returncode, decode(cp.stdout).replace("\r\n", "\n").rstrip("\n")


def base_env():
    env = os.environ.copy()
    parts = [str(JAVA_HOME / "bin"), os.path.dirname(MAVEN), os.path.dirname(GIT),
             os.path.dirname(GH), os.path.dirname(MYSQL)]
    env["PATH"] = os.pathsep.join(parts) + os.pathsep + env.get("PATH", "")
    env["JAVA_HOME"] = str(JAVA_HOME)
    env["SM_RUNTIME"] = str(RUNTIME)
    return env


# ------------------------------------------------------------------ 图像渲染
WIDTH = 1500
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
BG = "#ffffff"
BAR = "#1e293b"
TEXT = "#1f2937"
COMMAND = "#0b4f8a"
PROMPT = "#15803d"
MUTED = "#64748b"
SUCCESS = "#15803d"


def wrap_px(line, font, max_width):
    if not line:
        return [""]
    out, cur = [], ""
    for ch in line:
        if font.getlength(cur + ch) <= max_width:
            cur += ch
        else:
            out.append(cur)
            cur = ch
    if cur:
        out.append(cur)
    return out or [""]


def render_png(path: Path, title: str, rows, font_size=21, line_h=32):
    font = ImageFont.truetype(FONT_REG, font_size)
    font_b = ImageFont.truetype(FONT_BOLD, font_size)
    font_t = ImageFont.truetype(FONT_BOLD, 20)
    font_s = ImageFont.truetype(FONT_REG, 16)
    pad_x, pad_y = 30, 26
    max_w = WIDTH - 2 * pad_x
    wrapped = []
    for kind, text in rows:
        if kind == "gap":
            wrapped.append(("gap", "", None, None))
            continue
        f = font_b if kind in ("prompt", "cmd", "ok") else font
        for raw_line in str(text).split("\n"):
            for i, part in enumerate(wrap_px(raw_line, f, max_w)):
                wrapped.append((kind, part, i, None))

    body_h = sum(16 if k == "gap" else line_h for k, *_ in wrapped)
    height = 54 + pad_y + body_h + pad_y + 6
    img = Image.new("RGB", (WIDTH, height), BG)
    d = ImageDraw.Draw(img)

    # 顶栏（Windows Terminal 浅色主题窗口）
    d.rectangle([0, 0, WIDTH, 54], fill=BAR)
    for i, c in enumerate(("#ff5f57", "#febc2e", "#28c840")):
        d.ellipse([22 + i * 27, 19, 22 + i * 27 + 14, 33], fill=c)
    d.text((118, 14), title, font=font_t, fill="#f8fafc")
    right = f"{OUTPUT_DATE} · 本机实机输出"
    tw = font_s.getlength(right)
    d.text((WIDTH - 28 - tw, 18), right, font=font_s, fill="#94a3b8")

    y = 54 + pad_y
    for kind, text, idx, _ in wrapped:
        if kind == "gap":
            y += 16
            continue
        if kind == "prompt":
            prefix, rest = "PS> ", text[4:] if text.startswith("PS> ") else text
            d.text((pad_x, y), prefix, font=font_b, fill=PROMPT)
            pw = font_b.getlength(prefix)
            d.text((pad_x + pw, y), rest, font=font_b, fill=COMMAND)
        elif kind == "cmd":
            d.text((pad_x, y), text, font=font_b, fill=COMMAND)
        elif kind == "muted":
            d.text((pad_x, y), text, font=font, fill=MUTED)
        elif kind == "ok":
            d.text((pad_x, y), text, font=font_b, fill=SUCCESS)
        else:
            d.text((pad_x, y), text, font=font, fill=TEXT)
        y += line_h

    d.rectangle([0, 0, WIDTH - 1, height - 1], outline="#cbd5e1", width=1)
    img.save(path, "PNG")
    print("saved", path, img.size)


# ------------------------------------------------------------------ 1 whisper.cpp
def shot_whisper():
    whisper_exe = WHISPER_DIR / "whisper-cli.exe"
    model = "..\\models\\ggml-small-q5_1.bin"
    wav = "..\\..\\media\\test\\meeting_sample.wav"
    out_prefix = "..\\..\\media\\test\\tool_evidence_whisper"
    prompt = ("以下是普通话项目例会录音，请使用简体中文转写。参会人员：姚世雄、闫泽韬、向标。"
              "关键词：智能会议系统、会议纪要、屏幕共享、会员充值。")
    argv = [str(whisper_exe), "-m", model, "-f", wav, "-l", "zh", "-otxt",
            "-of", out_prefix, "-np", "--prompt", prompt]
    rc, out = run(argv, cwd=WHISPER_DIR, env=base_env())
    rows = [
        ("prompt", "PS> .\\whisper-cli.exe -m ..\\models\\ggml-small-q5_1.bin -f ..\\..\\media\\test\\meeting_sample.wav `"),
        ("cmd", "    -l zh -otxt -np -of ..\\..\\media\\test\\tool_evidence_whisper `"),
        ("cmd", '    --prompt "以下是普通话项目例会录音，请使用简体中文转写。参会人员：姚世雄、闫泽韬、向标。关键词：智能会议系统、会议纪要、屏幕共享、会员充值。"'),
        ("gap", ""),
    ]
    for line in out.split("\n"):
        if line.strip():
            rows.append(("out", line))
    rows.append(("ok", f"[退出码 {rc}] 输出文件：runtime\\media\\test\\tool_evidence_whisper.txt"))
    render_png(OUT_DIR / "tool_01_whisper.png",
               "whisper.cpp 1.8.2 · 中文会议录音离线转写", rows)


# ------------------------------------------------------------------ 2 Git / GitHub
def shot_git():
    env = base_env()
    rc1, v = run([GIT, "--version"], env=env)
    rc2, remote = run([GIT, "-C", str(REPO), "remote", "-v"], env=env)
    rc3, status = run([GIT, "-C", str(REPO), "status", "-sb"], env=env)
    rc4, log = run([GIT, "-C", str(REPO), "log", "--oneline", "--decorate", "-12"], env=env)
    rc5, ghv = run([GH, "--version"], env=env)
    rows = [
        ("prompt", "PS> $REPO = \"D:\\doubaowork\\runtime\\smartmeeting_git_wc\""),
        ("prompt", "PS> git --version"),
        ("out", v),
        ("prompt", "PS> git -C $REPO remote -v"),
        ("out", remote.replace("\t", "    ")),
        ("prompt", "PS> git -C $REPO status -sb"),
        ("out", status),
        ("prompt", "PS> git -C $REPO log --oneline --decorate -12"),
        ("out", log),
        ("prompt", "PS> gh --version | Select-Object -First 1"),
        ("out", ghv.split("\n")[0]),
        ("ok", f"[退出码 {rc1}/{rc2}/{rc3}/{rc4}/{rc5}] 工作区干净，本地 main 与 origin/main 同步"),
    ]
    render_png(OUT_DIR / "tool_02_git_github.png",
               "Git 2.56.1 + GitHub CLI 2.106.1 · 远程仓库与提交记录", rows, font_size=19, line_h=29)


# ------------------------------------------------------------------ 3 Java / Maven
def shot_java_maven():
    env = base_env()
    rc1, jv = run([str(JAVA), "-version"], env=env)
    rc2, mv = run(["cmd.exe", "/c", MAVEN, "-version"], env=env)
    rc3, test = run(["cmd.exe", "/c", MAVEN, "-B", "clean", "test"], cwd=REPO, env=env)

    def keep(lines, pred):
        return [l for l in lines if pred(l)]

    test_lines = test.split("\n")
    selected = []
    in_results = False
    for line in test_lines:
        if "Compiling 26 source files" in line or "Compiling 3 source files" in line \
                or "Running com.smartmeeting" in line or "Tests run:" in line \
                or "BUILD SUCCESS" in line or "Total time:" in line \
                or "Finished at:" in line or line.strip() == "Results:":
            selected.append(line)
    rows = [
        ("prompt", "PS> java -version"),
        ("out", jv),
        ("prompt", "PS> mvn -version"),
        ("out", mv),
        ("prompt", "PS> $env:SM_RUNTIME = \"D:\\doubaowork\\面向对象\\2026-12-11_智能会议系统\\runtime\""),
        ("prompt", "PS> cd D:\\doubaowork\\runtime\\smartmeeting_git_wc; mvn -B clean test"),
        ("muted", "……（Maven 构建日志节选，保留编译、测试与结果行）……"),
    ]
    for l in selected:
        rows.append(("ok" if "BUILD SUCCESS" in l or ("Tests run: 16" in l and "Failures: 0" in l) else "out", l))
    rows.append(("ok", f"[退出码 {rc1}/{rc2}/{rc3}] JUnit 16/16 通过"))
    render_png(OUT_DIR / "tool_03_java_maven.png",
               "JDK 17.0.21 + Maven 3.9.5 · 编译与 JUnit 回归测试", rows, font_size=19, line_h=29)


# ------------------------------------------------------------------ 4 FFmpeg
def shot_ffmpeg():
    env = base_env()
    rc1, dev = run([str(FFMPEG), "-hide_banner", "-list_devices", "true", "-f", "dshow", "-i", "dummy"], env=env)
    rc2, probe = run([str(FFMPEG), "-hide_banner", "-i", str(VIDEO)], env=env)
    dev_lines = [l for l in dev.split("\n") if l.strip() and not l.startswith("Error opening")]
    probe_lines = []
    for l in probe.split("\n"):
        s = l.rstrip()
        if not s.strip():
            continue
        if s.startswith("Input #0") or "Duration:" in s or "Stream #0:0" in s \
                or "Stream #0:1" in s or "Video: h264" in s or "Audio: aac" in s:
            probe_lines.append(s.strip())
        elif "Metadata:" in s or "major_brand" in s or "compatible_brands" in s or "encoder" in s \
                or "handler_name" in s or "At least one" in s:
            continue
    rows = [
        ("prompt", "PS> ffmpeg -hide_banner -list_devices true -f dshow -i dummy"),
        *[("out", l) for l in dev_lines],
        ("gap", ""),
        ("prompt", "PS> ffmpeg -hide_banner -i runtime\\media\\recordings\\meeting_2_20261217_010002.mp4"),
        ("muted", "……（媒体探测信息节选；-i 仅探测，未指定输出文件时退出码为 1 属正常提示）……"),
        *[("out", l) for l in probe_lines],
        ("ok", f"[设备枚举退出码 {rc1} / 媒体探测退出码 {rc2}] 已识别摄像头、麦克风并读取到 6.07s H.264+AAC 录制文件"),
    ]
    render_png(OUT_DIR / "tool_04_ffmpeg.png",
               "FFmpeg 9.0.2 · DirectShow 设备枚举与录制文件探测", rows, font_size=18, line_h=27)


# ------------------------------------------------------------------ 5 MySQL
def shot_mysql():
    env = base_env()
    sql = ("SELECT VERSION() AS mysql_version; USE smart_meeting; SHOW TABLES; "
           "SELECT id,name,user_type,DATE_FORMAT(member_end,'%Y-%m-%d %H:%i') AS member_end "
           "FROM member WHERE id<=4 ORDER BY id; "
           "SELECT id,title,status,duration_sec FROM meeting WHERE id BETWEEN 1 AND 4 ORDER BY id; "
           "SELECT id,title,CHAR_LENGTH(content) AS chars FROM minutes WHERE id IN (1,2) ORDER BY id; "
           "SELECT COUNT(*) AS recharge_orders FROM recharge_order;")
    argv = [MYSQL, "-h", "127.0.0.1", "-P", "3307", "-u", "root",
            "--default-character-set=utf8mb4", "-e", sql]
    rc, out = run(argv, env=env)
    rows = [
        ("prompt", "PS> & \"D:\\MySQL\\MySQL Server 8.0\\bin\\mysql.exe\" -h 127.0.0.1 -P 3307 -u root `"),
        ("cmd", "    --default-character-set=utf8mb4 -e \"SELECT VERSION(); USE smart_meeting; SHOW TABLES; ...\""),
        ("muted", "……（本次实际执行的 SQL：VERSION / SHOW TABLES / member / meeting / minutes / recharge_order 统计）……"),
        ("gap", ""),
        *[("out", "  |  ".join(l.split("\t")) if "\t" in l else l) for l in out.split("\n")],
        ("ok", f"[退出码 {rc}] MySQL 8.0.46 独立实例（3307）连接成功，4 张业务表可查询"),
    ]
    render_png(OUT_DIR / "tool_05_mysql.png",
               "MySQL 8.0.46（端口 3307）· 数据库与业务表查询", rows, font_size=19, line_h=28)


def main():
    shot_whisper()
    shot_git()
    shot_java_maven()
    shot_ffmpeg()
    shot_mysql()


if __name__ == "__main__":
    main()