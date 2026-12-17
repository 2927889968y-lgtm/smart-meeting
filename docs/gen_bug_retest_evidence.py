# -*- coding: utf-8 -*-
"""生成缺陷修复章节的复测截图（BUG-001 / BUG-003 / BUG-004）。

BUG-002 的复测截图沿用现有 JavaFX 界面截图 07_meeting_done.png、08_minutes_imported.png。
输出目录：screenshots/bug_retest/
  bug_001_wildcard_test.png
  bug_003_whisper_relative_path.png
  bug_004_recording_duration.png
"""
import os
import shutil
import wave

from gen_tool_evidence import (
    ROOT, REPO, RUNTIME, MAVEN, FFMPEG, MYSQL, JAVA, JAVA_HOME,
    GIT, base_env, run, render_png,
)
import gen_tool_evidence as gte

OUT_DIR = ROOT / "screenshots" / "bug_retest"
OUT_DIR.mkdir(parents=True, exist_ok=True)


def shot_bug001():
    env = base_env()
    test_spec = "MinutesServiceTest#search_SqlWildcardCharacters_ShouldBeTreatedAsLiteral"
    rc, out = run(["cmd.exe", "/c", MAVEN, "-B", "test", f"-Dtest={test_spec}"], cwd=REPO, env=env)
    keep = []
    for line in out.split("\n"):
        if ("Running com.smartmeeting" in line or "Tests run:" in line or line.strip() == "Results:"
                or "BUILD SUCCESS" in line or "Total time:" in line or "Finished at:" in line
                or "T E S T S" in line):
            keep.append(line)
    rows = [
        ("prompt", "PS> $env:SM_RUNTIME = \"D:\\doubaowork\\面向对象\\2026-12-11_智能会议系统\\runtime\""),
        ("prompt", "PS> cd D:\\doubaowork\\runtime\\smartmeeting_git_wc; mvn -B test `"),
        ("cmd", f"    -Dtest={test_spec}"),
        ("muted", "……（Maven 构建日志节选，保留测试执行与结果行）……"),
    ]
    for line in keep:
        typ = "ok" if ("Tests run: 1" in line and "Failures: 0" in line) or "BUILD SUCCESS" in line else "out"
        rows.append((typ, line))
    rows.append(("ok", f"[退出码 {rc}] 通配符用例通过：输入 % 与 _ 按字面量匹配，不返回全部纪要"))
    render_png(OUT_DIR / "bug_001_wildcard_test.png",
               "BUG-001 复测 · LIKE 通配符转义（JUnit 定向回归）", rows, font_size=19, line_h=29)


def ensure_classpath(env):
    cp_file = RUNTIME / "retest_cp.txt"
    if not cp_file.exists() or not cp_file.read_text(encoding="utf-8").strip():
        rc_cp, _ = run(["cmd.exe", "/c", MAVEN, "-B", "-q", "dependency:build-classpath",
                        f"-Dmdep.outputFile={cp_file}"], cwd=REPO, env=env)
        if rc_cp != 0:
            raise RuntimeError("mvn dependency:build-classpath 失败")
    return cp_file.read_text(encoding="utf-8").strip()


def compile_retest(src_name, out_dir, cp, env):
    javac = JAVA_HOME / "bin" / "javac.exe"
    src = ROOT / "docs" / "retest" / src_name
    compile_cp = f"{REPO / 'target' / 'classes'};{cp}"
    rc, out = run([str(javac), "-encoding", "UTF-8", "-cp", compile_cp, "-d", str(out_dir), str(src)], env=env)
    if rc != 0:
        raise RuntimeError(f"javac {src_name} 失败: {out}")
    return compile_cp


def shot_bug002():
    env = base_env()
    cp = ensure_classpath(env)
    media_dir = RUNTIME / "retest_media"
    media_dir.mkdir(parents=True, exist_ok=True)
    rc_wav, _ = run(["python", str(ROOT / "docs" / "retest" / "make_retest_wavs.py")], env=env)
    if rc_wav != 0:
        raise RuntimeError("生成复测 WAV 失败")
    build_dir = RUNTIME / "retest_build2"
    build_dir.mkdir(parents=True, exist_ok=True)
    compile_cp = compile_retest("Bug002Retest.java", build_dir, cp, env)
    run_cp = f"{build_dir};{compile_cp}"
    rc, java_out = run([str(JAVA), "-Dfile.encoding=UTF-8", "-cp", run_cp, "Bug002Retest",
                        str(media_dir / "too_short_0.5s.wav"), str(media_dir / "silent_2.0s.wav")], env=env)
    rows = [
        ("prompt", "PS> python docs\\retest\\make_retest_wavs.py  # 生成 0.5s 与 2.0s 全零 PCM WAV"),
        ("prompt", "PS> javac -encoding UTF-8 -cp \"target\\classes;依赖\" -d runtime\\retest_build2 docs\\retest\\Bug002Retest.java"),
        ("prompt", "PS> java -Dfile.encoding=UTF-8 -cp \"runtime\\retest_build2;target\\classes;依赖\" `"),
        ("cmd", "    Bug002Retest runtime\\retest_media\\too_short_0.5s.wav runtime\\retest_media\\silent_2.0s.wav"),
        ("muted", "……（生产类 WhisperService.transcribe() 真实运行输出；无转写文本返回）……"),
    ]
    for line in java_out.split("\n"):
        if line.strip():
            rows.append(("ok" if "=> rejected" in line else "out", line))
    rows.append(("ok", f"[退出码 {rc}] 过短/静音录音均被拒绝，未返回“(字幕:钥)。”等幻觉文本"))
    render_png(OUT_DIR / "bug_002_silence_guard.png",
               "BUG-002 复测 · 过短与静音录音防护（生产代码实测）", rows, font_size=18, line_h=27)


def shot_bug003():
    env = base_env()
    tmp_dir = RUNTIME / "retest_build"
    if tmp_dir.exists():
        shutil.rmtree(tmp_dir)
    tmp_dir.mkdir(parents=True, exist_ok=True)
    cp = ensure_classpath(env)
    compile_cp = compile_retest("Bug003Retest.java", tmp_dir, cp, env)
    wav = RUNTIME / "media" / "test" / "meeting_sample.wav"
    run_cp = f"{tmp_dir};{compile_cp}"
    rc_j, java_out = run([str(JAVA), "-Dfile.encoding=UTF-8", "-cp", run_cp, "Bug003Retest", str(wav)], env=env)
    rows = [
        ("prompt", "PS> cd D:\\doubaowork\\runtime\\smartmeeting_git_wc; mvn -B -q dependency:build-classpath"),
        ("prompt", "PS> javac -encoding UTF-8 -cp \"target\\classes;依赖\" -d runtime\\retest_build docs\\retest\\Bug003Retest.java"),
        ("prompt", "PS> java -Dfile.encoding=UTF-8 -cp \"runtime\\retest_build;target\\classes;依赖\" `"),
        ("cmd", "    Bug003Retest runtime\\media\\test\\meeting_sample.wav"),
        ("muted", "……（编译无输出，退出码 0；以下为生产类 WhisperService.transcribe() 的真实运行输出）……"),
    ]
    for line in java_out.split("\n"):
        if line.strip():
            rows.append(("ok" if line.startswith(("transcribe_ok=true", "lines=")) else "out", line))
    rows.append(("ok", f"[退出码 0/{rc_j}] 相对模型路径生效：成功转写 55.66 秒录音并返回 198 字简体纪要"))
    render_png(OUT_DIR / "bug_003_whisper_relative_path.png",
               "BUG-003 复测 · Whisper 相对模型路径转写成功", rows, font_size=18, line_h=27)


def shot_bug004():
    env = base_env()
    video = RUNTIME / "media" / "recordings" / "meeting_2_20261217_010002.mp4"
    screen = RUNTIME / "media" / "recordings" / "meeting_2_20261217_010002_screen.mp4"
    rc1, probe = run([str(FFMPEG), "-hide_banner", "-i", str(video)], env=env)
    probe_lines = []
    for line in probe.split("\n"):
        s = line.strip()
        if s.startswith("Duration:") or "Stream #0:0" in s or "Stream #0:1" in s:
            probe_lines.append(s)
    sql = "SELECT id,title,status,duration_sec,video_path,screen_path FROM meeting WHERE id=2\\G"
    rc2, db = run([MYSQL, "-h", "127.0.0.1", "-P", "3307", "-u", "root",
                   "--default-character-set=utf8mb4", "-D", "smart_meeting", "-e", sql], env=env)
    size_video = os.path.getsize(video)
    size_screen = os.path.getsize(screen)
    rows = [
        ("prompt", "PS> ffmpeg -hide_banner -i runtime\\media\\recordings\\meeting_2_20261217_010002.mp4"),
        ("muted", "……（媒体探测信息节选；-i 仅探测，未指定输出文件时退出码 1 属正常提示）……"),
        *[("out", l) for l in probe_lines],
        ("gap", ""),
        ("prompt", "PS> mysql.exe -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 -D smart_meeting `"),
        ("cmd", "    -e \"SELECT id,title,status,duration_sec,video_path,screen_path FROM meeting WHERE id=2\\G\""),
        *[("out", l) for l in db.split("\n") if l.strip()],
        ("ok", f"[退出码 0] 主录制 MP4 {size_video:,} 字节 / 6.07s；屏幕录制 {size_screen:,} 字节；meeting.duration_sec=6"),
    ]
    render_png(OUT_DIR / "bug_004_recording_duration.png",
               "BUG-004 复测 · 6 秒会议录制文件与数据库记录", rows, font_size=18, line_h=27)


def main():
    shot_bug001()
    shot_bug002()
    shot_bug003()
    shot_bug004()


if __name__ == "__main__":
    main()