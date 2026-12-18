package com.smartmeeting.service;

import com.smartmeeting.config.AppConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/** 录制文件管理：扫描、统计和删除 runtime/media/recordings 下的音频/视频文件。 */
public class RecordingService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> AUDIO_EXT = Set.of("m4a", "wav", "mp3", "aac", "ogg", "flac");
    private static final Set<String> VIDEO_EXT = Set.of("mp4", "mov", "mkv", "avi", "flv", "webm", "wmv");

    public enum Kind {
        AUDIO("音频"), VIDEO("视频");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public record RecordingFile(Path path, Kind kind, long sizeBytes, LocalDateTime modifiedAt) {
        public String name() {
            return path.getFileName().toString();
        }

        public String sizeText() {
            return formatSize(sizeBytes);
        }

        public String modifiedText() {
            return modifiedAt == null ? "-" : modifiedAt.format(FMT);
        }

        public String sourceLabel() {
            String n = name();
            if (n.startsWith("meeting_")) {
                return n.endsWith("_screen.mp4") ? "会议屏幕录制" : "会议录制";
            }
            if (n.startsWith("audio_")) {
                return "独立音频录制";
            }
            if (n.startsWith("video_cam_")) {
                return "摄像头视频录制";
            }
            if (n.startsWith("video_screen_")) {
                return "桌面视频录制";
            }
            return "录制文件";
        }
    }

    public Path recordingsDir() {
        Path dir = AppConfig.mediaDir().resolve("recordings");
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new BusinessException("创建录制目录失败：" + e.getMessage());
        }
        return dir;
    }

    public List<RecordingFile> listAll() {
        List<RecordingFile> list = new ArrayList<>();
        Path dir = recordingsDir();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .filter(this::isSupported)
                    .forEach(p -> {
                        try {
                            Kind kind = kindOf(p);
                            list.add(new RecordingFile(p, kind, Files.size(p),
                                    LocalDateTime.ofInstant(Files.getLastModifiedTime(p).toInstant(),
                                            java.time.ZoneId.systemDefault())));
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException e) {
            throw new BusinessException("读取录制目录失败：" + e.getMessage());
        }
        list.sort(Comparator.comparing((RecordingFile f) -> f.modifiedAt(),
                Comparator.nullsLast(Comparator.reverseOrder())));
        return list;
    }

    public void delete(RecordingFile file) {
        if (file == null) {
            throw new BusinessException("请选择要删除的录制文件");
        }
        Path dir = recordingsDir().toAbsolutePath().normalize();
        Path target = file.path().toAbsolutePath().normalize();
        if (!target.startsWith(dir)) {
            throw new BusinessException("只能删除录制目录内的文件");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new BusinessException("删除录制文件失败：" + e.getMessage());
        }
    }

    private boolean isSupported(Path p) {
        try {
            return kindOf(p) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private Kind kindOf(Path p) {
        String name = p.getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            return null;
        }
        String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (AUDIO_EXT.contains(ext)) {
            return Kind.AUDIO;
        }
        if (VIDEO_EXT.contains(ext)) {
            return Kind.VIDEO;
        }
        return null;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format("%.2f MB", bytes / 1048576.0);
        }
        return String.format("%.2f GB", bytes / 1073741824.0);
    }
}