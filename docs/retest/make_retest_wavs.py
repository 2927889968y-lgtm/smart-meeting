# -*- coding: utf-8 -*-
"""生成 BUG-002 复测用 WAV：0.5 秒静音（过短）与 2.0 秒静音（时长够但无有效声音）。"""
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
out = ROOT / "runtime" / "retest_media"
out.mkdir(parents=True, exist_ok=True)

for name, seconds in [("too_short_0.5s.wav", 0.5), ("silent_2.0s.wav", 2.0)]:
    path = out / name
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(16000)
        w.writeframes(b"\x00\x00" * int(16000 * seconds))
    print(path, path.stat().st_size)