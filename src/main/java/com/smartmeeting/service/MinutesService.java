package com.smartmeeting.service;

import com.smartmeeting.config.AppConfig;
import com.smartmeeting.dao.MeetingDao;
import com.smartmeeting.dao.MinutesDao;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.MeetingMinutes;
import com.smartmeeting.entity.Member;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 会议纪要业务：音视频 -> Whisper 转写 -> 持久化（MySQL + 文本文件）-> 关键字查询。
 */
public class MinutesService {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final MinutesDao minutesDao = new MinutesDao();
    private final MeetingDao meetingDao = new MeetingDao();
    private final FfmpegService ffmpegService = new FfmpegService();
    private final WhisperService whisperService = new WhisperService();

    /**
     * 会议结束后：从会议视频中提取音频 -> Whisper 转写 -> 保存纪要。
     */
    public MeetingMinutes generateFromMeeting(Meeting meeting, Path videoFile) {
        if (meeting == null) {
            throw new BusinessException("会议不存在");
        }
        if (videoFile == null || !Files.isRegularFile(videoFile) || videoFile.toFile().length() == 0) {
            throw new BusinessException("会议录制文件不存在，无法生成纪要");
        }
        Path wav = AppConfig.mediaDir().resolve("audio").resolve("meeting_" + meeting.getId() + ".wav");
        try {
            ffmpegService.extractWav(videoFile, wav);
        } catch (Exception e) {
            throw new BusinessException("提取会议音频失败：" + e.getMessage());
        }
        String content = whisperService.transcribe(wav);
        return saveMinutes(meeting.getId(), meeting.getTitle(), content);
    }

    /**
     * 导入已有录音/视频文件生成纪要（用于补录或离线会议）。
     */
    public MeetingMinutes importAudio(Member host, String title, File source) {
        title = title == null ? "" : title.trim();
        if (title.isEmpty()) {
            throw new BusinessException("请输入纪要标题");
        }
        if (host == null) {
            throw new BusinessException("请先登录");
        }
        if (source == null || !source.isFile()) {
            throw new BusinessException("请选择有效的音频或视频文件");
        }
        try {
            LocalDateTime now = LocalDateTime.now().withNano(0);
            Meeting m = new Meeting();
            m.setTitle(title);
            m.setHostId(host.getId());
            m.setHostName(host.getName());
            m.setStartTime(now);
            m.setStatus("已结束");
            meetingDao.insert(m);

            Path wav = AppConfig.mediaDir().resolve("audio").resolve("import_" + m.getId() + ".wav");
            ffmpegService.toWav(source.toPath(), wav);
            String content = whisperService.transcribe(wav);

            m.setEndTime(LocalDateTime.now().withNano(0));
            m.setAudioPath(wav.toString());
            meetingDao.updateEnd(m);
            return saveMinutes(m.getId(), title, content);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("导入音频生成纪要失败：" + e.getMessage());
        }
    }

    private MeetingMinutes saveMinutes(int meetingId, String meetingTitle, String content) {
        try {
            LocalDateTime now = LocalDateTime.now().withNano(0);
            MeetingMinutes mm = new MeetingMinutes();
            mm.setMeetingId(meetingId);
            mm.setTitle(meetingTitle + " · 会议纪要");
            mm.setContent(content);
            mm.setCreateTime(now);
            minutesDao.insert(mm);

            // 同步持久化为文本文件
            Path txt = AppConfig.mediaDir().resolve("minutes")
                    .resolve("minutes_" + meetingId + "_" + now.format(FILE_TS) + ".txt");
            String fileBody = "会议主题：" + meetingTitle + "\n生成时间：" + now + "\n\n" + content + "\n";
            Files.writeString(txt, fileBody, StandardCharsets.UTF_8);
            return mm;
        } catch (SQLException | IOException e) {
            throw new BusinessException("保存会议纪要失败：" + e.getMessage());
        }
    }

    /** 按关键字查询会议纪要（标题或正文包含关键字）。 */
    public List<MeetingMinutes> search(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new BusinessException("请输入查询关键字");
        }
        try {
            return minutesDao.searchByKeyword(keyword.trim());
        } catch (SQLException e) {
            throw new BusinessException("查询会议纪要失败：" + e.getMessage());
        }
    }

    public List<MeetingMinutes> listAll() {
        try {
            return minutesDao.findAll();
        } catch (SQLException e) {
            throw new BusinessException("加载会议纪要失败：" + e.getMessage());
        }
    }

    /**
     * 真正清空会议纪要：删除 minutes 表中的全部记录，并同步删除本地纪要文本文件。
     * 会议记录与录制文件不受影响，返回被删除的数据库纪要条数。
     */
    public int clearAll() {
        int deleted;
        try {
            deleted = minutesDao.deleteAll();
        } catch (SQLException e) {
            throw new BusinessException("清空会议纪要失败：" + e.getMessage());
        }
        Path dir = AppConfig.mediaDir().resolve("minutes");
        if (Files.isDirectory(dir)) {
            try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".txt"))
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (IOException ignored) {
                            }
                        });
            } catch (IOException ignored) {
            }
        }
        return deleted;
    }
}