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
        cmd.add(model.toString());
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
            String raw = Files.readString(outTxt, StandardCharsets.UTF_8);
            String text = formatTranscript(raw);
            if (text.isBlank()) {
                throw new BusinessException("未能从录音中识别到有效语音内容");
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
            {"姚士雄", "姚世雄"}, {"向标题出", "向标提出"}, {"标题出了", "向标提出了"}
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
