package com.smartmeeting.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 全局配置：读取 classpath 下的 app.properties，并校验外部工具路径。
 * 支持通过 -Dsm.runtime=... 或环境变量 SM_RUNTIME 指定 runtime 目录，
 * 以便在任意克隆目录复现运行环境。
 */
public final class AppConfig {

    private static final Properties PROPS = new Properties();
    private static boolean loaded = false;

    private AppConfig() {
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        try (InputStream in = AppConfig.class.getResourceAsStream("/app.properties")) {
            if (in == null) {
                throw new IllegalStateException("未找到 app.properties 配置文件");
            }
            PROPS.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            loaded = true;
        } catch (IOException e) {
            throw new IllegalStateException("加载配置文件失败", e);
        }
    }

    /**
     * 解析 runtime 目录，优先级：
     * 1) JVM 参数 -Dsm.runtime=...；2) 环境变量 SM_RUNTIME；
     * 3) 当前目录或上级目录下的 runtime；4) 本机原有项目 runtime 绝对路径。
     */
    public static Path runtimeDir() {
        String sys = System.getProperty("sm.runtime");
        if (sys != null && !sys.isBlank()) {
            return Path.of(sys.trim()).toAbsolutePath().normalize();
        }
        String env = System.getenv("SM_RUNTIME");
        if (env != null && !env.isBlank()) {
            return Path.of(env.trim()).toAbsolutePath().normalize();
        }
        Path cwd = Path.of("").toAbsolutePath();
        Path parent = cwd.getParent();
        Path[] candidates = new Path[]{
                cwd.resolve("runtime"),
                parent == null ? null : parent.resolve("runtime"),
                Path.of("D:/doubaowork/面向对象/2026-12-11_智能会议系统/runtime")
        };
        for (Path p : candidates) {
            if (p != null && Files.isDirectory(p.resolve("ffmpeg"))) {
                return p.toAbsolutePath().normalize();
            }
        }
        for (Path p : candidates) {
            if (p != null && Files.isDirectory(p)) {
                return p.toAbsolutePath().normalize();
            }
        }
        return cwd.resolve("runtime").toAbsolutePath().normalize();
    }

    public static String get(String key) {
        if (!loaded) {
            load();
        }
        String sys = System.getProperty("sm." + key);
        String value;
        if (sys != null && !sys.isBlank()) {
            value = sys.trim();
        } else {
            value = PROPS.getProperty(key, "").trim();
        }
        if (value.contains("${runtime}")) {
            String rt = runtimeDir().toString().replace('\\', '/');
            value = value.replace("${runtime}", rt);
        }
        return value;
    }

    public static String dbUrl() {
        return get("db.url");
    }

    public static String dbUser() {
        return get("db.user");
    }

    public static String dbPassword() {
        return get("db.password");
    }

    public static Path ffmpeg() {
        return Path.of(get("ffmpeg"));
    }

    public static Path whisperDir() {
        return Path.of(get("whisper.dir"));
    }

    /** 优先使用配置的模型，不存在时回退到 fallback 模型。 */
    public static Path whisperModel() {
        Path p = Path.of(get("whisper.model"));
        if (Files.isRegularFile(p)) {
            return p;
        }
        return Path.of(get("whisper.model.fallback"));
    }

    public static String whisperPrompt() {
        return get("whisper.prompt");
    }

    public static Path mediaDir() {
        Path p = Path.of(get("media.dir"));
        try {
            Files.createDirectories(p.resolve("recordings"));
            Files.createDirectories(p.resolve("audio"));
            Files.createDirectories(p.resolve("minutes"));
        } catch (IOException e) {
            throw new IllegalStateException("无法创建媒体目录: " + p, e);
        }
        return p;
    }
}