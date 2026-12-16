package com.smartmeeting.service;

import com.smartmeeting.config.AppConfig;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Whisper（whisper.cpp，兼容 OpenAI Whisper 模型）语音转写封装。
 */
public class WhisperService {

    public String transcribe(Path wavFile) {
        Path dir = AppConfig.whisperDir();
        Path exe = dir.resolve("whisper-cli.exe");
        Path model = AppConfig.whisperModel();
        if (!Files.isRegularFile(exe)) {
            throw new BusinessException("未找到 Whisper 程序：" + exe);
        }
        if (!Files.isRegularFile(model)) {
            throw new BusinessException("未找到 Whisper 模型：" + model);
        }
        Path outPrefix = wavFile.resolveSibling(wavFile.getFileName().toString().replaceAll("\\.[^.]+$", "") + "_whisper");
        String baseName = outPrefix.getFileName().toString();
        Path outTxt = outPrefix.resolveSibling(baseName + ".txt");
        List<String> cmd = new ArrayList<>();
        cmd.add(exe.toString());
        cmd.add("-m");
        // 注意：whisper.cpp 在 Windows 下对含中文的绝对模型路径解析异常，这里使用相对 Release 目录的路径
        cmd.add(dir.relativize(model.toAbsolutePath()).toString());
        cmd.add("-f");
        cmd.add(wavFile.toAbsolutePath().toString());
        cmd.add("-l");
        cmd.add("zh");
        cmd.add("-otxt");
        cmd.add("-of");
        cmd.add(outPrefix.toAbsolutePath().toString());
        cmd.add("-np");
        String prompt = AppConfig.whisperPrompt();
        if (prompt != null && !prompt.isBlank()) {
            cmd.add("--prompt");
            cmd.add(prompt);
        }
        try {
            deleteQuietly(outTxt);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(dir.toFile());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder log = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        log.append(line).append('\n');
                    }
                } catch (IOException ignored) {
                }
            });
            reader.setDaemon(true);
            reader.start();
            boolean finished = p.waitFor(300, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                throw new BusinessException("Whisper 转写超时（超过300秒）");
            }
            if (!Files.isRegularFile(outTxt)) {
                throw new BusinessException("Whisper 未生成转写文件，日志：" + tail(log.toString(), 300));
            }
            try {
                byte[] wav = Files.readAllBytes(wavFile);
                // 解析 RIFF 块，定位真正的 data 块（FFmpeg 输出在 data 前可能带有 LIST/INFO 元数据块）
                int dataStart = -1;
                int dataEnd = -1;
                if (wav.length > 12 && wav[0] == 'R' && wav[1] == 'I' && wav[2] == 'F' && wav[3] == 'F') {
                    int pos = 12;
                    while (pos + 8 <= wav.length) {
                        String id = new String(wav, pos, 4, StandardCharsets.US_ASCII);
                        long size = (wav[pos + 4] & 0xFFL) | ((wav[pos + 5] & 0xFFL) << 8)
                                | ((wav[pos + 6] & 0xFFL) << 16) | ((wav[pos + 7] & 0xFFL) << 24);
                        if ("data".equals(id)) {
                            dataStart = pos + 8;
                            dataEnd = (int) Math.min(wav.length, dataStart + size);
                            break;
                        }
                        pos += 8 + (int) size + (int) (size & 1);
                    }
                }
                if (dataStart < 0 || dataEnd <= dataStart) {
                    throw new BusinessException("音频文件格式异常：未找到 PCM 数据块");
                }
                long bytes = dataEnd - dataStart;
                // 16kHz 单声道 16bit PCM：每秒 32000 字节，短于 1.5 秒认为无有效语音
                if (bytes < 32000L * 3 / 2) {
                    throw new BusinessException("录音时长过短（不足1.5秒），无法生成会议纪要");
                }
                // 静音检测：PCM 采样最大幅值过低说明麦克风没有采集到有效声音，避免 Whisper 在静音上产生幻觉文本
                int maxAbs = 0;
                for (int i = dataStart; i + 1 < dataEnd; i += 2) {
                    int sample = (short) ((wav[i] & 0xFF) | ((wav[i + 1] & 0xFF) << 8));
                    int abs = Math.abs(sample);
                    if (abs > maxAbs) {
                        maxAbs = abs;
                    }
                }
                if (maxAbs < 200) {
                    throw new BusinessException("录音为静音（麦克风未采集到有效声音，峰值 " + maxAbs
                            + "），请检查麦克风设备/权限，或改用“导入录音生成纪要”");
                }
            } catch (IOException ignored) {
            }
            String raw = Files.readString(outTxt, StandardCharsets.UTF_8);
            String text = formatTranscript(raw);
            if (text.isBlank()) {
                throw new BusinessException("未能从录音中识别到有效语音内容");
            }
            // 过滤 Whisper 在静音/噪声上常见的幻觉文本
            String compact = text.replaceAll("[\\s，。,.！!？?：:；;]", "");
            if (compact.contains("Amara") || compact.contains("字幕由") || compact.contains("请不吝")
                    || compact.contains("点赞") || compact.contains("订阅") || compact.contains("感谢收看")
                    || compact.length() < 4) {
                throw new BusinessException("未能从录音中识别到有效语音内容（仅检测到无意义音节或静音）");
            }
            return text;
        } catch (IOException | InterruptedException e) {
            throw new BusinessException("Whisper 转写失败：" + e.getMessage());
        }
    }

    /** 领域热词纠错表：修正 Whisper 对项目专有名词的同音误识别。 */
    private static final String[][] LEXICON = {
            {"充职", "充值"}, {"计要", "纪要"}, {"既要", "纪要"},
            {"蓄费", "续费"}, {"序费", "续费"}, {"序废", "续费"},
            {"颜泽涛", "闫泽韬"}, {"颜泽套", "闫泽韬"}, {"沿泽套", "闫泽韬"}, {"闫泽套", "闫泽韬"},
            {"姚士雄", "姚世雄"}, {"向标题出", "向标提出"}, {"标题出了", "向标提出了"}, {"项标", "向标"}
    };

    /** 整理 Whisper 输出：繁转简、热词纠错、行内多个空格转为中文逗号，行尾补齐句号。 */
    static String formatTranscript(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw;
        try {
            text = com.github.houbb.opencc4j.util.ZhConverterUtil.toSimple(raw);
        } catch (Throwable ignored) {
            // 繁简转换组件异常时直接使用原文
        }
        for (String[] pair : LEXICON) {
            text = text.replace(pair[0], pair[1]);
        }
        List<String> lines = new ArrayList<>();
        for (String line : text.split("\\R")) {
            String t = line.trim();
            if (t.isEmpty()) {
                continue;
            }
            t = t.replaceAll("\\s+", "，")
                    .replace(',', '，').replace('!', '！').replace('?', '？').replace(';', '；');
            if (!t.matches(".*[。！？，、；：.!?,;:]$")) {
                t = t + "。";
            }
            lines.add(t);
        }
        return String.join("\n", lines);
    }

    private static String tail(String s, int max) {
        return s.length() <= max ? s : s.substring(s.length() - max);
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
        }
    }
}