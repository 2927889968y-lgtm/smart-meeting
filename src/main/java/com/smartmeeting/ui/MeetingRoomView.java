package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.config.AppConfig;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.MeetingMinutes;
import com.smartmeeting.service.FfmpegService;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.robot.Robot;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicReference;

/** 会议室界面：FFmpeg 录制、倒计时、屏幕共享预览、结束会议并生成会议纪要。 */
public class MeetingRoomView extends StackPane {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Meeting meeting;
    private final FfmpegService ffmpeg = App.FFMPEG_SERVICE;
    private final int totalSeconds;
    private int remaining;
    private int elapsed = 0;
    private boolean ending = false;
    private boolean screenSharing = false;

    private final Path recordFile;
    private final Path screenFile;
    private final FfmpegService.DeviceInfo devices;
    private final String camera;
    private final String mic;

    final Label countdownLabel = new Label("05:00");
    final Label statusLabel = new Label("正在启动录制…");
    final Label videoSourceLabel = new Label();
    final Label audioSourceLabel = new Label();
    final Label recStateLabel = new Label("● REC 录制中");
    final Label pathLabel = new Label();
    final StackPane previewStack = new StackPane();
    final ImageView previewImage = new ImageView();
    final VBox placeholder = new VBox(10);
    final Label shareBadge = new Label("● 屏幕共享中 · FFmpeg 正在录制桌面");
    final Button shareBtn = new Button("开始屏幕共享");
    final Button endBtn = new Button("结束会议并生成纪要");
    final ProgressIndicator progress = new ProgressIndicator();
    final VBox doneOverlay = new VBox();
    final Label doneTitle = new Label("会议已结束");
    final Label doneDetail = new Label();
    final Button viewMinutesBtn = new Button("查看会议纪要");
    final Button backBtn = new Button("返回工作台");

    private Timeline timer;
    private Timeline previewTimeline;
    private Robot robot;
    private MeetingMinutes generatedMinutes;

    public MeetingRoomView(Meeting meeting, int durationMinutes) {
        this.meeting = meeting;
        this.totalSeconds = Math.max(durationMinutes, 1) * 60;
        this.remaining = totalSeconds;
        getStyleClass().add("meeting-root");

        devices = ffmpeg.detectDevices();
        camera = devices.defaultCamera();
        mic = devices.defaultMic();
        String ts = java.time.LocalDateTime.now().format(TS);
        recordFile = AppConfig.mediaDir().resolve("recordings").resolve("meeting_" + meeting.getId() + "_" + ts + ".mp4");
        screenFile = AppConfig.mediaDir().resolve("recordings").resolve("meeting_" + meeting.getId() + "_" + ts + "_screen.mp4");

        BorderPane base = new BorderPane();
        base.setTop(buildTop());
        base.setCenter(buildPreview());
        base.setRight(buildSide());
        buildDoneOverlay();
        UiUtils.setVisible(doneOverlay, false);
        getChildren().addAll(base, doneOverlay);

        startRecording();
        startTimer();
    }

    private HBox buildTop() {
        Label dot = new Label("● 会议进行中");
        dot.getStyleClass().add("meeting-live");
        Label title = new Label(meeting.getTitle());
        title.getStyleClass().add("meeting-title");
        VBox left = new VBox(2, dot, title);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label cdCap = UiUtils.label("会议倒计时", "side-key");
        countdownLabel.getStyleClass().add("countdown");
        VBox cd = new VBox(0, cdCap, countdownLabel);
        cd.setAlignment(Pos.CENTER_RIGHT);
        Label host = UiUtils.label("主持人：" + meeting.getHostName() + "  ·  开始于 " + meeting.getStartTime().format(FMT), "side-key");
        HBox top = new HBox(20, left, sp, host, cd);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("meeting-top");
        return top;
    }

    private StackPane buildPreview() {
        previewStack.getStyleClass().add("preview-pane");
        previewStack.setPadding(new Insets(16));
        StackPane.setMargin(previewStack, new Insets(16, 0, 16, 16));

        previewImage.setPreserveRatio(true);
        previewImage.setSmooth(true);
        previewImage.fitWidthProperty().bind(previewStack.widthProperty().subtract(40));
        previewImage.fitHeightProperty().bind(previewStack.heightProperty().subtract(40));

        Label icon = new Label("🖥");
        icon.setStyle("-fx-font-size:44px;");
        Label hint = UiUtils.label("屏幕共享未开启", "preview-hint");
        Label hint2 = UiUtils.label("点击右侧“开始屏幕共享”，可实时预览并录制当前桌面", "side-key");
        placeholder.getChildren().addAll(icon, hint, hint2);
        placeholder.setAlignment(Pos.CENTER);

        shareBadge.getStyleClass().add("preview-badge");
        StackPane.setAlignment(shareBadge, Pos.TOP_LEFT);
        StackPane.setMargin(shareBadge, new Insets(20, 0, 0, 20));
        UiUtils.setVisible(shareBadge, false);

        previewStack.getChildren().addAll(placeholder, previewImage, shareBadge);
        return previewStack;
    }

    private VBox buildSide() {
        VBox side = new VBox(12);
        side.getStyleClass().add("meeting-side");

        Label infoTitle = UiUtils.label("会议信息", "side-title");
        videoSourceLabel.getStyleClass().add("side-val");
        videoSourceLabel.setWrapText(true);
        audioSourceLabel.getStyleClass().add("side-val");
        audioSourceLabel.setWrapText(true);
        recStateLabel.getStyleClass().add("side-val-rec");
        videoSourceLabel.setText(camera != null ? "摄像头 · " + camera : "桌面采集（未检测到摄像头，自动降级）");
        audioSourceLabel.setText(mic != null ? "麦克风 · " + mic : "静音源（未检测到麦克风，自动降级）");
        pathLabel.getStyleClass().add("side-key");
        pathLabel.setWrapText(true);
        pathLabel.setText("保存至：" + recordFile.getFileName());
        VBox infoBox = new VBox(8,
                row("主持人", meeting.getHostName()),
                row("开始时间", meeting.getStartTime().format(FMT)),
                row("视频源", videoSourceLabel),
                row("音频源", audioSourceLabel),
                row("录制状态", recStateLabel));
        infoBox.getStyleClass().add("side-box");

        Label recTitle = UiUtils.label("录制与共享", "side-title");
        shareBtn.getStyleClass().add("share-btn");
        shareBtn.setOnAction(e -> toggleScreenShare());
        endBtn.getStyleClass().add("end-btn");
        endBtn.setOnAction(e -> endMeeting());
        progress.setPrefSize(24, 24);
        progress.setStyle("-fx-progress-color: #38BDF8;");
        UiUtils.setVisible(progress, false);
        statusLabel.getStyleClass().add("status-bar");
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(36);
        VBox recBox = new VBox(10, shareBtn, endBtn, progress, statusLabel, pathLabel);
        recBox.getStyleClass().add("side-box");

        Region sp = new Region();
        VBox.setVgrow(sp, Priority.ALWAYS);
        Label tip = UiUtils.label("提示：会议结束后将自动保存 MP4 视频，并调用 Whisper 将语音转写为会议纪要持久化保存。", "side-key");
        tip.setWrapText(true);
        side.getChildren().addAll(infoTitle, infoBox, recTitle, recBox, sp, tip);
        return side;
    }

    private HBox row(String key, String val) {
        Label k = UiUtils.label(key, "side-key");
        k.setMinWidth(56);
        Label v = UiUtils.label(val, "side-val");
        v.setWrapText(true);
        HBox h = new HBox(8, k, v);
        return h;
    }

    private HBox row(String key, Label v) {
        Label k = UiUtils.label(key, "side-key");
        k.setMinWidth(56);
        HBox h = new HBox(8, k, v);
        return h;
    }

    private void startRecording() {
        if (!ffmpeg.isAvailable()) {
            statusLabel.setText("未找到 FFmpeg，录制功能不可用");
            recStateLabel.setText("● 未录制");
            return;
        }
        try {
            ffmpeg.startRecording(recordFile, camera, mic, msg -> Platform.runLater(() -> {
                // 仅展示关键错误，避免刷屏
                if (msg.contains("Error") || msg.contains("failed") || msg.contains("No such")) {
                    statusLabel.setText(msg.length() > 90 ? msg.substring(0, 90) + "…" : msg);
                }
            }));
            statusLabel.setText("录制中：FFmpeg 正在采集音视频，会议结束后自动保存 MP4");
        } catch (Exception e) {
            recStateLabel.setText("● 录制启动失败");
            statusLabel.setText("录制启动失败：" + e.getMessage());
        }
    }

    private void startTimer() {
        updateCountdown();
        timer = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (ending) {
                return;
            }
            elapsed++;
            remaining--;
            updateCountdown();
            if (remaining <= 0) {
                statusLabel.setText("倒计时结束，正在自动结束会议…");
                endMeeting();
            }
        }));
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
    }

    private void updateCountdown() {
        int r = Math.max(remaining, 0);
        countdownLabel.setText(String.format("%02d:%02d", r / 60, r % 60));
        if (r <= 60) {
            if (!countdownLabel.getStyleClass().contains("countdown-warn")) {
                countdownLabel.getStyleClass().add("countdown-warn");
            }
        }
    }

    void toggleScreenShare() {
        if (ending) {
            return;
        }
        if (!screenSharing) {
            try {
                if (ffmpeg.isAvailable()) {
                    ffmpeg.startScreenRecording(screenFile, null);
                }
                screenSharing = true;
                shareBtn.setText("停止屏幕共享");
                shareBtn.getStyleClass().add("share-btn-active");
                UiUtils.setVisible(shareBadge, true);
                UiUtils.setVisible(placeholder, false);
                startPreview();
                statusLabel.setText("屏幕共享中：JavaFX 实时预览桌面，FFmpeg 同步录制屏幕共享视频");
            } catch (Exception e) {
                statusLabel.setText("屏幕共享启动失败：" + e.getMessage());
            }
        } else {
            stopScreenShareInternal();
            statusLabel.setText("屏幕共享已停止，会议录制继续进行中…");
        }
    }

    private void startPreview() {
        try {
            if (robot == null) {
                robot = new Robot();
            }
        } catch (Exception e) {
            statusLabel.setText("无法创建屏幕预览：" + e.getMessage());
        }
        previewTimeline = new Timeline(new KeyFrame(Duration.millis(350), e -> {
            if (robot == null || !screenSharing) {
                return;
            }
            try {
                Image img = robot.getScreenCapture(null, 0, 0, 1280, 720);
                previewImage.setImage(img);
            } catch (Exception ignored) {
            }
        }));
        previewTimeline.setCycleCount(Timeline.INDEFINITE);
        previewTimeline.play();
    }

    private void stopScreenShareInternal() {
        screenSharing = false;
        if (previewTimeline != null) {
            previewTimeline.stop();
        }
        previewImage.setImage(null);
        UiUtils.setVisible(placeholder, true);
        UiUtils.setVisible(shareBadge, false);
        shareBtn.setText("开始屏幕共享");
        shareBtn.getStyleClass().remove("share-btn-active");
        if (ffmpeg.isScreenRecording()) {
            ffmpeg.stopScreenRecording();
        }
    }

    /** 结束会议：停止录制 -> 保存会议 -> 提取音频 -> Whisper 生成纪要。 */
    void endMeeting() {
        if (ending) {
            return;
        }
        ending = true;
        if (timer != null) {
            timer.stop();
        }
        if (previewTimeline != null) {
            previewTimeline.stop();
        }
        shareBtn.setDisable(true);
        endBtn.setDisable(true);
        UiUtils.setVisible(progress, true);
        statusLabel.setText("正在结束会议、保存录制文件并生成会议纪要，请稍候…");
        final int finalElapsed = Math.max(elapsed, 1);
        final boolean hadScreen = screenSharing || ffmpeg.isScreenRecording();
        screenSharing = false;

        Task<Object[]> task = new Task<>() {
            @Override
            protected Object[] call() {
                if (hadScreen) {
                    ffmpeg.stopScreenRecording();
                }
                ffmpeg.stopRecording();
                String videoPath = Files.exists(recordFile) && recordFile.toFile().length() > 0 ? recordFile.toString() : null;
                String screenPath = hadScreen && Files.exists(screenFile) && screenFile.toFile().length() > 0 ? screenFile.toString() : null;
                Meeting updated = App.MEETING_SERVICE.endMeeting(meeting, finalElapsed, videoPath, screenPath, null);
                MeetingMinutes mm = null;
                String error = null;
                try {
                    mm = App.MINUTES_SERVICE.generateFromMeeting(updated, recordFile);
                    String audio = AppConfig.mediaDir().resolve("audio").resolve("meeting_" + meeting.getId() + ".wav").toString();
                    updated = App.MEETING_SERVICE.endMeeting(updated, finalElapsed, videoPath, screenPath, audio);
                } catch (RuntimeException ex) {
                    error = ex.getMessage();
                }
                return new Object[]{updated, mm, error, videoPath, screenPath};
            }
        };
        task.setOnSucceeded(e -> {
            UiUtils.setVisible(progress, false);
            Meeting updated = (Meeting) task.getValue()[0];
            generatedMinutes = (MeetingMinutes) task.getValue()[1];
            String error = (String) task.getValue()[2];
            String videoPath = (String) task.getValue()[3];
            String screenPath = (String) task.getValue()[4];
            showDone(updated, generatedMinutes, error, videoPath, screenPath);
        });
        task.setOnFailed(e -> {
            UiUtils.setVisible(progress, false);
            Throwable ex = task.getException();
            statusLabel.setText("结束会议失败：" + (ex == null ? "未知错误" : ex.getMessage()));
            ending = false;
            endBtn.setDisable(false);
            shareBtn.setDisable(false);
        });
        Thread th = new Thread(task, "end-meeting");
        th.setDaemon(true);
        th.start();
    }

    private void showDone(Meeting updated, MeetingMinutes mm, String error, String videoPath, String screenPath) {
        recStateLabel.setText("● 录制已保存");
        statusLabel.setText("会议已结束");
        doneTitle.setText("会议已结束 · 录制文件已自动保存");
        StringBuilder sb = new StringBuilder();
        sb.append("会议主题：").append(updated.getTitle()).append('\n');
        sb.append("会议时长：").append(String.format("%02d:%02d", updated.getDurationSec() / 60, updated.getDurationSec() % 60)).append('\n');
        sb.append("会议视频：").append(videoPath == null ? "未生成" : recordFile.getFileName() + "（" + sizeMB(recordFile) + " MB）").append('\n');
        sb.append("屏幕共享录制：").append(screenPath == null ? "未开启" : screenFile.getFileName() + "（" + sizeMB(screenFile) + " MB）").append('\n');
        sb.append("音频文件：").append(updated.getAudioPath() == null ? "-" : Path.of(updated.getAudioPath()).getFileName()).append('\n');
        if (mm != null) {
            sb.append("会议纪要：AI 转写成功，共 ").append(mm.getContent().length()).append(" 字，已持久化保存至数据库与文本文件");
        } else {
            sb.append("会议纪要：未生成（").append(error == null ? "未知原因" : error).append("）\n可前往“会议纪要”页导入录音生成纪要");
        }
        doneDetail.setText(sb.toString());
        doneDetail.setWrapText(true);
        UiUtils.setVisible(viewMinutesBtn, mm != null);
        UiUtils.setVisible(doneOverlay, true);
    }

    private static String sizeMB(Path p) {
        try {
            return String.format("%.2f", Files.size(p) / 1024.0 / 1024.0);
        } catch (Exception e) {
            return "0.00";
        }
    }

    private void buildDoneOverlay() {
        doneOverlay.getStyleClass().add("overlay-dim");
        doneOverlay.setAlignment(Pos.CENTER);
        VBox card = new VBox(14);
        card.getStyleClass().add("done-card");
        card.setPrefWidth(600);
        card.setMaxWidth(600);
        doneTitle.getStyleClass().add("done-title");
        doneDetail.getStyleClass().add("muted");
        doneDetail.setWrapText(true);
        doneDetail.setLineSpacing(4);
        VBox detailBox = new VBox(doneDetail);
        detailBox.setStyle("-fx-background-color:#F8FAFC;-fx-background-radius:10;-fx-padding:14;");
        viewMinutesBtn.getStyleClass().add("primary-btn");
        backBtn.getStyleClass().add("ghost-btn");
        viewMinutesBtn.setOnAction(e -> {
            if (generatedMinutes != null) {
                App.pendingMinutesId = generatedMinutes.getId();
            }
            App.showMain("minutes");
        });
        backBtn.setOnAction(e -> App.showMain("dashboard"));
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox btns = new HBox(10, sp, backBtn, viewMinutesBtn);
        card.getChildren().addAll(doneTitle, detailBox, btns);
        doneOverlay.getChildren().add(card);
    }
}