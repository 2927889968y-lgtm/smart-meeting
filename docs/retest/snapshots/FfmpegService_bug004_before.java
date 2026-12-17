package com.smartmeeting.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * FFmpeg 封装：DirectShow 设备探测、摄像头+麦克风录制、屏幕共享录制、音频提取。
 */
public class FfmpegService {

    private final Path ffmpeg = com.smartmeeting.config.AppConfig.ffmpeg();
    private Process recordProcess;
    private Process screenProcess;
    private final StringBuilder recordLog = new StringBuilder();

    public record DeviceInfo(List<String> videos, List<String> audios) {
        public boolean hasCamera() { return !videos.isEmpty(); }
        public boolean hasMic() { return !audios.isEmpty(); }
        public String defaultCamera() { return videos.isEmpty() ? null : videos.get(0); }
        public String defaultMic() {
            for (String a : audios) {
                if (a.contains("麦克风") || a.toLowerCase().contains("microphone")) {
                    return a;
                }
            }
            return audios.isEmpty() ? null : audios.get(0);
        }
    }

    public boolean isAvailable() {
        return Files.isRegularFile(ffmpeg);
    }

    /** 通过 ffmpeg -list_devices true -f dshow -i dummy 解析本机摄像头与麦克风。 */
    public DeviceInfo detectDevices() {
        List<String> videos = new ArrayList<>();
        List<String> audios = new ArrayList<>();
        if (!isAvailable()) {
            return new DeviceInfo(videos, audios);
        }
        try {
            ProcessBuilder pb = new ProcessBuilder(ffmpeg.toString(), "-hide_banner", "-list_devices", "true",
                    "-f", "dshow", "-i", "dummy");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.contains("Alternative name")) {
                        continue;
                    }
                    String dev = extractQuoted(line);
                    if (dev == null) {
                        continue;
                    }
                    if (line.contains("(video)")) {
                        videos.add(dev);
                    } else if (line.contains("(audio)")) {
                        audios.add(dev);
                    }
                }
            }
            p.waitFor();
        } catch (Exception e) {
            recordLog.append("设备探测失败: ").append(e.getMessage()).append('\n');
        }
        return new DeviceInfo(videos, audios);
    }

    private static String extractQuoted(String line) {
        int a = line.indexOf('"');
        int b = line.indexOf('"', a + 1);
        if (a >= 0 && b > a) {
            return line.substring(a + 1, b);
        }
        return null;
    }

    /**
     * 开始会议录制：优先使用摄像头 + 麦克风（DirectShow），设备缺失时自动降级为屏幕采集 + 静音音频。
     */
    public synchronized void startRecording(Path outFile, String camera, String mic, Consumer<String> logSink) throws IOException {
        if (recordProcess != null && recordProcess.isAlive()) {
            return;
        }
        Files.createDirectories(outFile.getParent());
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpeg.toString());
        cmd.add("-y");
        cmd.add("-hide_banner");
        cmd.add("-loglevel");
        cmd.add("warning");
        if (camera != null && !camera.isBlank()) {
            cmd.addAll(List.of("-f", "dshow", "-rtbufsize", "80M", "-i", "video=" + camera));
        } else {
            cmd.addAll(List.of("-f", "gdigrab", "-framerate", "10", "-i", "desktop"));
        }
        if (mic != null && !mic.isBlank()) {
            cmd.addAll(List.of("-f", "dshow", "-rtbufsize", "64M", "-i", "audio=" + mic));
        } else {
            cmd.addAll(List.of("-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo"));
        }
        cmd.addAll(List.of("-map", "0:v:0", "-map", "1:a:0",
                "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p", "-r", "15",
                "-c:a", "aac", "-b:a", "128k", "-shortest", outFile.toString()));
        recordLog.setLength(0);
        recordProcess = startProcess(cmd, "record", logSink);
    }

    /** 开始屏幕共享录制：FFmpeg gdigrab 采集整个桌面。 */
    public synchronized void startScreenRecording(Path outFile, Consumer<String> logSink) throws IOException {
        if (screenProcess != null && screenProcess.isAlive()) {
            return;
        }
        Files.createDirectories(outFile.getParent());
        List<String> cmd = List.of(ffmpeg.toString(), "-y", "-hide_banner", "-loglevel", "warning",
                "-f", "gdigrab", "-framerate", "10", "-i", "desktop",
                "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p", "-r", "10",
                outFile.toString());
        screenProcess = startProcess(cmd, "screen", logSink);
    }

    private Process startProcess(List<String> cmd, String tag, Consumer<String> logSink) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.contains("real-time buffer") || line.contains("Last message repeated")) {
                        continue;
                    }
                    String msg = "[" + tag + "] " + line;
                    recordLog.append(msg).append('\n');
                    if (logSink != null) {
                        logSink.accept(msg);
                    }
                }
            } catch (IOException ignored) {
            }
        }, "ffmpeg-log-" + tag);
        reader.setDaemon(true);
        reader.start();
        return p;
    }

    /** 向 FFmpeg 标准输入发送 q，让其完成文件收尾并自动保存。 */
    public synchronized void stopRecording() {
        recordProcess = stop(recordProcess);
    }

    public synchronized void stopScreenRecording() {
        screenProcess = stop(screenProcess);
    }

    private Process stop(Process p) {
        if (p == null) {
            return null;
        }
        try {
            if (p.isAlive()) {
                p.getOutputStream().write("q\n".getBytes(StandardCharsets.US_ASCII));
                p.getOutputStream().flush();
                if (!p.waitFor(12, java.util.concurrent.TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                    p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS);
                }
            }
        } catch (Exception e) {
            p.destroyForcibly();
        }
        return null;
    }

    public boolean isRecording() {
        return recordProcess != null && recordProcess.isAlive();
    }

    public boolean isScreenRecording() {
        return screenProcess != null && screenProcess.isAlive();
    }

    public String getRecordLog() {
        return recordLog.toString();
    }

    /** 从视频中提取 16kHz 单声道 WAV，供 Whisper 识别。 */
    public void extractWav(Path input, Path wavOut) throws IOException, InterruptedException {
        Files.createDirectories(wavOut.getParent());
        List<String> cmd = List.of(ffmpeg.toString(), "-y", "-hide_banner", "-loglevel", "error",
                "-i", input.toString(), "-vn", "-ac", "1", "-ar", "16000", "-c:a", "pcm_s16le", wavOut.toString());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (code != 0 || !Files.isRegularFile(wavOut) || Files.size(wavOut) == 0) {
            throw new IOException("FFmpeg 提取音频失败(code=" + code + "): " + out.trim());
        }
    }

    /** 将任意音频/视频文件转为 16kHz 单声道 WAV。 */
    public void toWav(Path input, Path wavOut) throws IOException, InterruptedException {
        extractWav(input, wavOut);
    }
}