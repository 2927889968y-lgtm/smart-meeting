package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.config.AppConfig;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.MeetingMinutes;
import com.smartmeeting.service.BusinessException;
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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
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
    final Label previewIcon = new Label("🖥");
    final Label previewHint = new Label("屏幕共享未开启");
    final Label previewHint2 = new Label("点击右侧“开始屏幕共享”，可实时预览并录制当前桌面");
    final Label shareBadge = new Label("● 屏幕共享中 · FFmpeg 正在录制桌面");
    final Label cameraBadge = new Label("● 摄像头实时预览");
    final Button cameraBtn = new Button("开启摄像头");
    final Button micBtn = new Button("关闭麦克风");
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
    private boolean cameraOn;
    private boolean micOn;
    private boolean switchingCamera = false;
    private boolean switchingMic = false;
    private final List<Path> recordParts = new ArrayList<>();
    private int recordPartSeq = 0;
    private Path currentRecordPart;
    private Image lastCameraFrame;

    public MeetingRoomView(Meeting meeting, int durationMinutes) {
        this.meeting = meeting;
        this.totalSeconds = Math.max(durationMinutes, 1) * 60;
        this.remaining = totalSeconds;
        getStyleClass().add("meeting-root");

        devices = ffmpeg.detectDevices();
        camera = devices.defaultCamera();
        cameraOn = false; // 默认关闭摄像头，使用桌面采集 + 麦克风录制，由用户手动开启
        mic = devices.defaultMic();
        micOn = mic != null; // 麦克风默认开启（如检测到设备），可在会议中手动开关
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

        previewIcon.setStyle("-fx-font-size:44px;");
        previewHint.getStyleClass().add("preview-hint");
        previewHint2.getStyleClass().add("side-key");
        placeholder.getChildren().addAll(previewIcon, previewHint, previewHint2);
        placeholder.setAlignment(Pos.CENTER);

        shareBadge.getStyleClass().add("preview-badge");
        StackPane.setAlignment(shareBadge, Pos.TOP_LEFT);
        StackPane.setMargin(shareBadge, new Insets(20, 0, 0, 20));
        UiUtils.setVisible(shareBadge, false);
        cameraBadge.getStyleClass().add("preview-badge");
        StackPane.setAlignment(cameraBadge, Pos.TOP_LEFT);
        StackPane.setMargin(cameraBadge, new Insets(20, 0, 0, 20));
        UiUtils.setVisible(cameraBadge, false);

        previewStack.getChildren().addAll(placeholder, previewImage, cameraBadge, shareBadge);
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
        videoSourceLabel.setText(camera != null && cameraOn ? "摄像头 · " + camera : (camera == null ? "桌面采集（未检测到摄像头，自动降级）" : "桌面采集（摄像头已关闭）"));
        audioSourceLabel.setText(mic != null && micOn ? "麦克风 · " + mic : (mic == null ? "静音源（未检测到麦克风，自动降级）" : "静音源（麦克风已关闭）"));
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
        cameraBtn.getStyleClass().add("share-btn");
        cameraBtn.setOnAction(e -> toggleCamera());
        updateCameraUi();
        if (camera == null) {
            cameraBtn.setText("未检测到摄像头");
            cameraBtn.setDisable(true);
        }
        micBtn.getStyleClass().add("share-btn");
        micBtn.setOnAction(e -> toggleMic());
        updateMicUi();
        if (mic == null) {
            micBtn.setText("未检测到麦克风");
            micBtn.setDisable(true);
        }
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
        VBox recBox = new VBox(10, cameraBtn, micBtn, shareBtn, endBtn, progress, statusLabel, pathLabel);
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
            startRecordSegment();
            statusLabel.setText(recordingStatusText());
        } catch (Exception e) {
            recStateLabel.setText("● 录制启动失败");
            statusLabel.setText("录制启动失败：" + e.getMessage());
        }
    }

    private void startRecordSegment() throws IOException {
        recordPartSeq++;
        String base = recordFile.getFileName().toString().replaceFirst("\\.mp4$", "");
        Path part = recordFile.resolveSibling(base + "_part" + recordPartSeq + ".mp4");
        recordParts.add(part);
        currentRecordPart = part;
        java.util.function.Consumer<byte[]> frameSink = cameraOn && camera != null ? this::onCameraFrame : null;
        ffmpeg.startRecording(part, cameraOn ? camera : null, micOn ? mic : null, msg -> Platform.runLater(() -> {
            // 仅展示关键错误，避免刷屏
            if (msg.contains("Error") || msg.contains("failed") || msg.contains("No such")) {
                statusLabel.setText(msg.length() > 90 ? msg.substring(0, 90) + "…" : msg);
            }
        }), frameSink);
        refreshPreviewState();
    }

    private void onCameraFrame(byte[] jpeg) {
        Platform.runLater(() -> {
            try {
                Image img = new Image(new ByteArrayInputStream(jpeg));
                if (img.isError()) {
                    return;
                }
                lastCameraFrame = img;
                if (!screenSharing && cameraOn && !ending) {
                    previewImage.setImage(img);
                    UiUtils.setVisible(placeholder, false);
                }
            } catch (Exception ignored) {
            }
        });
    }

    private String recordingStatusText() {
        String video = cameraOn ? "摄像头" : "桌面";
        String audio = micOn ? "麦克风" : "静音源（麦克风已关闭）";
        String preview = cameraOn ? "并实时预览" : "";
        return "录制中：FFmpeg 正在采集" + video + "与" + audio + preview + "，会议结束后自动保存 MP4";
    }

    void updateCameraUi() {
        cameraBtn.setText(cameraOn ? "关闭摄像头" : "开启摄像头");
        videoSourceLabel.setText(camera != null && cameraOn
                ? "摄像头 · " + camera
                : (camera == null ? "桌面采集（未检测到摄像头，自动降级）" : "桌面采集（摄像头已关闭）"));
        refreshPreviewState();
    }

    void updateMicUi() {
        micBtn.setText(micOn ? "关闭麦克风" : "开启麦克风");
        audioSourceLabel.setText(mic != null && micOn
                ? "麦克风 · " + mic
                : (mic == null ? "静音源（未检测到麦克风，自动降级）" : "静音源（麦克风已关闭）"));
    }

    private void refreshPreviewState() {
        if (screenSharing) {
            UiUtils.setVisible(placeholder, false);
            UiUtils.setVisible(shareBadge, true);
            UiUtils.setVisible(cameraBadge, false);
            return;
        }
        UiUtils.setVisible(shareBadge, false);
        boolean cameraActive = camera != null && cameraOn;
        UiUtils.setVisible(cameraBadge, cameraActive);
        if (cameraActive && lastCameraFrame != null) {
            previewImage.setImage(lastCameraFrame);
            UiUtils.setVisible(placeholder, false);
            return;
        }
        previewImage.setImage(null);
        UiUtils.setVisible(placeholder, true);
        if (cameraActive) {
            previewIcon.setText("📷");
            previewHint.setText("摄像头预览中…");
            previewHint2.setText("实时画面将在录制启动后显示");
        } else if (camera != null) {
            previewIcon.setText("📷");
            previewHint.setText("摄像头已关闭");
            previewHint2.setText("点击右侧“开启摄像头”恢复实时预览与录制");
        } else {
            previewIcon.setText("🖥");
            previewHint.setText("未检测到摄像头");
            previewHint2.setText("点击右侧“开始屏幕共享”，可实时预览并录制当前桌面");
        }
    }

    void toggleCamera() {
        if (ending || switchingCamera || switchingMic || camera == null) {
            return;
        }
        switchingCamera = true;
        final boolean targetOn = !cameraOn;
        cameraBtn.setDisable(true);
        micBtn.setDisable(true);
        shareBtn.setDisable(true);
        endBtn.setDisable(true);
        statusLabel.setText("正在" + (targetOn ? "开启" : "关闭") + "摄像头，请稍候…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                ffmpeg.stopRecording();
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            switchingCamera = false;
            if (ending) {
                return;
            }
            cameraBtn.setDisable(false);
            micBtn.setDisable(false);
            shareBtn.setDisable(false);
            endBtn.setDisable(false);
            cameraOn = targetOn;
            if (!cameraOn) {
                lastCameraFrame = null;
            }
            updateCameraUi();
            try {
                startRecordSegment();
                if (cameraOn) {
                    statusLabel.setText(micOn
                            ? "摄像头已开启：FFmpeg 正在采集摄像头、麦克风并实时预览"
                            : "摄像头已开启：FFmpeg 正在采集摄像头与静音源（麦克风已关闭）并实时预览");
                } else {
                    statusLabel.setText(micOn
                            ? "摄像头已关闭：已切换为桌面采集 + 麦克风录制"
                            : "摄像头已关闭：已切换为桌面采集 + 静音源录制");
                }
            } catch (Exception ex) {
                statusLabel.setText("切换摄像头失败：" + ex.getMessage());
            }
        });
        task.setOnFailed(e -> {
            switchingCamera = false;
            cameraBtn.setDisable(false);
            micBtn.setDisable(false);
            shareBtn.setDisable(false);
            endBtn.setDisable(false);
            Throwable ex = task.getException();
            statusLabel.setText("切换摄像头失败：" + (ex == null ? "未知错误" : ex.getMessage()));
        });
        Thread th = new Thread(task, "toggle-camera");
        th.setDaemon(true);
        th.start();
    }

    void toggleMic() {
        if (ending || switchingMic || switchingCamera || mic == null) {
            return;
        }
        switchingMic = true;
        final boolean targetOn = !micOn;
        cameraBtn.setDisable(true);
        micBtn.setDisable(true);
        shareBtn.setDisable(true);
        endBtn.setDisable(true);
        statusLabel.setText("正在" + (targetOn ? "开启" : "关闭") + "麦克风，请稍候…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                ffmpeg.stopRecording();
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            switchingMic = false;
            if (ending) {
                return;
            }
            cameraBtn.setDisable(false);
            micBtn.setDisable(false);
            shareBtn.setDisable(false);
            endBtn.setDisable(false);
            micOn = targetOn;
            updateMicUi();
            try {
                startRecordSegment();
                if (micOn) {
                    statusLabel.setText(cameraOn
                            ? "麦克风已开启：FFmpeg 正在采集摄像头、麦克风并实时预览"
                            : "麦克风已开启：FFmpeg 正在采集桌面与麦克风");
                } else {
                    statusLabel.setText(cameraOn
                            ? "麦克风已关闭：已切换为摄像头 + 静音源录制"
                            : "麦克风已关闭：已切换为桌面采集 + 静音源录制");
                }
            } catch (Exception ex) {
                statusLabel.setText("切换麦克风失败：" + ex.getMessage());
            }
        });
        task.setOnFailed(e -> {
            switchingMic = false;
            cameraBtn.setDisable(false);
            micBtn.setDisable(false);
            shareBtn.setDisable(false);
            endBtn.setDisable(false);
            Throwable ex = task.getException();
            statusLabel.setText("切换麦克风失败：" + (ex == null ? "未知错误" : ex.getMessage()));
        });
        Thread th = new Thread(task, "toggle-mic");
        th.setDaemon(true);
        th.start();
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
                refreshPreviewState();
                previewImage.setImage(null);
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
        shareBtn.setText("开始屏幕共享");
        shareBtn.getStyleClass().remove("share-btn-active");
        if (ffmpeg.isScreenRecording()) {
            ffmpeg.stopScreenRecording();
        }
        refreshPreviewState();
    }

    /** 结束会议：停止录制 -> 拼接摄像头切换分段 -> 保存会议 -> 提取音频 -> Whisper 生成纪要。 */
    void endMeeting() {
        if (ending || switchingCamera || switchingMic) {
            return;
        }
        ending = true;
        if (timer != null) {
            timer.stop();
        }
        if (previewTimeline != null) {
            previewTimeline.stop();
        }
        cameraBtn.setDisable(true);
        micBtn.setDisable(true);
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
                Path usableVideo = null;
                try {
                    usableVideo = ffmpeg.concatVideos(new ArrayList<>(recordParts), recordFile);
                } catch (Exception mergeEx) {
                    // 分段拼接异常时回退到当前最后一段，避免整场会议无法保存
                    if (currentRecordPart != null && Files.isRegularFile(currentRecordPart)
                            && currentRecordPart.toFile().length() > 0) {
                        usableVideo = currentRecordPart;
                    }
                }
                String videoPath = usableVideo != null && Files.exists(usableVideo) && usableVideo.toFile().length() > 0
                        ? usableVideo.toString() : null;
                String screenPath = hadScreen && Files.exists(screenFile) && screenFile.toFile().length() > 0 ? screenFile.toString() : null;
                Meeting updated = App.MEETING_SERVICE.endMeeting(meeting, finalElapsed, videoPath, screenPath, null);
                MeetingMinutes mm = null;
                String error = null;
                try {
                    if (usableVideo == null) {
                        throw new BusinessException("会议录制文件不存在，无法生成纪要");
                    }
                    mm = App.MINUTES_SERVICE.generateFromMeeting(updated, usableVideo);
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
            cameraBtn.setDisable(false);
            micBtn.setDisable(false);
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
        sb.append("会议视频：").append(videoPath == null ? "未生成" : Path.of(videoPath).getFileName() + "（" + sizeMB(Path.of(videoPath)) + " MB）").append('\n');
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