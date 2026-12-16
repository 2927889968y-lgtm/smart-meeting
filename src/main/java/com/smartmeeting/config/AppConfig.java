package com.smartmeeting.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 全局配置：读取 classpath 下的 app.properties，并校验外部工具路径。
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

    public static String get(String key) {
        if (!loaded) {
            load();
        }
        String sys = System.getProperty("sm." + key);
        if (sys != null && !sys.isBlank()) {
            return sys.trim();
        }
        return PROPS.getProperty(key, "").trim();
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