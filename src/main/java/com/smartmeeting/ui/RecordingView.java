package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.service.BusinessException;
import com.smartmeeting.service.FfmpegService;
import com.smartmeeting.service.RecordingService;
import com.smartmeeting.service.RecordingService.RecordingFile;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** 音视频录制与录制文件管理界面：独立录制音频/视频，管理会议与手动录制产生的文件。 */
public class RecordingView extends StackPane {

    static final String MODE_SCREEN = "视频录制 · 桌面 + 麦克风";
    static final String MODE_CAMERA = "视频录制 · 摄像头 + 麦克风";
    static final String MODE_AUDIO = "音频录制 · 仅麦克风";

    private static final DateTimeFormatter FILE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    final ComboBox<String> modeBox = new ComboBox<>();
    final Button startBtn = new Button("开始录制");
    final Button stopBtn = new Button("停止录制");
    final Button refreshBtn = new Button("刷新列表");
    final Button openDirBtn = new Button("打开录制目录");
    final Label statusLabel = new Label("就绪：请选择录制模式后开始");
    final Label msgLabel = new Label();
    final Label timerLabel = new Label("00:00");
    final Label deviceLabel = new Label();
    final Label summaryLabel = new Label();
    final ObservableList<RecordingFile> items = FXCollections.observableArrayList();
    final TableView<RecordingFile> table = new TableView<>();

    private final FfmpegService ffmpeg = App.FFMPEG_SERVICE;
    private FfmpegService.DeviceInfo devices;
    private Timeline timer;
    private int elapsedSeconds;
    private boolean recording;
    private boolean stopping;
    private Path currentOutput;
    private String currentKind = "";
    private volatile String lastFfmpegError = "";

    public RecordingView() {
        getChildren().add(buildBase());
        stopBtn.setDisable(true);
        reload();
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                stopTimer();
                if (recording) {
                    stopRecordingInternal(true);
                }
            }
        });
    }

    private VBox buildBase() {
        VBox base = new VBox(14);
        Label title = UiUtils.label("音视频录制", "page-title");
        Label sub = UiUtils.label("独立录制音频/视频，并统一管理会议录制、屏幕录制与手动录制生成的文件", "page-sub");

        // 录制控制区
        modeBox.getItems().addAll(MODE_SCREEN, MODE_CAMERA, MODE_AUDIO);
        modeBox.setValue(MODE_SCREEN);
        modeBox.setPrefWidth(290);
        modeBox.getStyleClass().add("input");
        modeBox.setStyle("-fx-padding: 4 8 4 8;");

        startBtn.getStyleClass().add("primary-btn");
        startBtn.setStyle("-fx-padding: 9 20 9 20;");
        startBtn.setOnAction(e -> startRecording());

        stopBtn.getStyleClass().add("danger-btn");
        stopBtn.setStyle("-fx-padding: 9 20 9 20;");
        stopBtn.setOnAction(e -> stopRecordingInternal(false));

        refreshBtn.getStyleClass().add("ghost-btn");
        refreshBtn.setStyle("-fx-padding: 8 14 8 14;");
        refreshBtn.setOnAction(e -> {
            UiUtils.setSuccess(msgLabel, "列表已刷新");
            reload();
        });

        openDirBtn.getStyleClass().add("ghost-btn");
        openDirBtn.setStyle("-fx-padding: 8 14 8 14;");
        openDirBtn.setOnAction(e -> openRecordingsDir());

        timerLabel.getStyleClass().add("record-timer");
        statusLabel.getStyleClass().add("record-status");
        deviceLabel.getStyleClass().add("muted");
        msgLabel.setMinHeight(18);

        Region sp1 = new Region();
        HBox.setHgrow(sp1, Priority.ALWAYS);
        HBox controlRow = new HBox(10, UiUtils.label("录制模式", "caption"), modeBox, startBtn, stopBtn,
                timerLabel, sp1, refreshBtn, openDirBtn);
        controlRow.setAlignment(Pos.CENTER_LEFT);

        VBox controlCard = new VBox(10, controlRow, deviceLabel, new HBox(12, statusLabel, msgLabel));
        controlCard.getStyleClass().add("card");
        controlCard.setPadding(new Insets(16));

        // 录制文件列表
        Label listTitle = UiUtils.label("录制文件管理", "card-title");
        Region sp2 = new Region();
        HBox.setHgrow(sp2, Priority.ALWAYS);
        summaryLabel.getStyleClass().add("muted");
        HBox listHead = new HBox(10, listTitle, sp2, summaryLabel);
        listHead.setAlignment(Pos.CENTER_LEFT);

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox listCard = new VBox(10, listHead, table);
        listCard.getStyleClass().add("card");
        listCard.setPadding(new Insets(16));
        VBox.setVgrow(listCard, Priority.ALWAYS);

        base.getChildren().addAll(title, sub, controlCard, listCard);
        VBox.setVgrow(listCard, Priority.ALWAYS);
        return base;
    }

    private void buildTable() {
        TableColumn<RecordingFile, String> typeCol = new TableColumn<>("类型");
        typeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().kind().getLabel()));
        typeCol.setPrefWidth(58);

        TableColumn<RecordingFile, String> nameCol = new TableColumn<>("文件名");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()));
        nameCol.setPrefWidth(322);

        TableColumn<RecordingFile, String> sourceCol = new TableColumn<>("来源");
        sourceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().sourceLabel()));
        sourceCol.setPrefWidth(125);

        TableColumn<RecordingFile, String> sizeCol = new TableColumn<>("大小");
        sizeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().sizeText()));
        sizeCol.setPrefWidth(85);

        TableColumn<RecordingFile, String> timeCol = new TableColumn<>("修改时间");
        timeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().modifiedText()));
        timeCol.setPrefWidth(155);

        TableColumn<RecordingFile, Void> opCol = new TableColumn<>("操作");
        opCol.setPrefWidth(205);
        opCol.setCellFactory(col -> new TableCell<>() {
            private final Button playBtn = new Button("播放");
            private final Button locateBtn = new Button("定位");
            private final Button delBtn = new Button("删除");
            private final HBox box = new HBox(6, playBtn, locateBtn, delBtn);

            {
                playBtn.getStyleClass().add("mini-btn");
                locateBtn.getStyleClass().add("mini-btn");
                delBtn.getStyleClass().addAll("mini-btn", "mini-danger");
                box.setAlignment(Pos.CENTER_LEFT);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                int idx = getIndex();
                if (empty || idx < 0 || idx >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }
                RecordingFile f = getTableView().getItems().get(idx);
                playBtn.setOnAction(e -> playRecording(f));
                locateBtn.setOnAction(e -> locateRecording(f));
                delBtn.setOnAction(e -> confirmDelete(f));
                setGraphic(box);
            }
        });

        table.getColumns().addAll(List.of(typeCol, nameCol, sourceCol, sizeCol, timeCol, opCol));
        table.setItems(items);
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("暂无录制文件，选择录制模式后点击“开始录制”"));
        table.setRowFactory(tv -> {
            TableRow<RecordingFile> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && row.getItem() != null) {
                    playRecording(row.getItem());
                }
            });
            return row;
        });
    }

    /** 进入录制页时调用：延迟探测设备并刷新列表。 */
    void onShow() {
        ensureDevices();
        updateDeviceLabel();
        reload();
        if (!recording && !stopping) {
            statusLabel.setText("就绪：请选择录制模式后开始");
        }
    }

    /** 离开录制页时调用：如果仍在录制，自动停止并保存已录内容。 */
    void onLeavePage() {
        if (recording) {
            stopRecordingInternal(true);
        }
    }

    boolean isBusyRecording() {
        return recording || stopping;
    }

    private void ensureDevices() {
        if (devices == null) {
            devices = ffmpeg.detectDevices();
        }
    }

    private void updateDeviceLabel() {
        ensureDevices();
        String mic = devices != null && devices.defaultMic() != null ? devices.defaultMic() : "未检测到（视频将使用静音音轨）";
        String cam = devices != null && devices.defaultCamera() != null ? devices.defaultCamera() : "未检测到（可使用桌面录制）";
        deviceLabel.setText("音频输入：" + mic + "    |    摄像头：" + cam);
    }

    void startRecording() {
        if (recording || stopping) {
            UiUtils.setError(msgLabel, "当前已有录制任务，请先停止");
            return;
        }
        if (!ffmpeg.isAvailable()) {
            UiUtils.setError(msgLabel, "未找到 FFmpeg，无法录制：" + "请检查 runtime/ffmpeg/ffmpeg.exe");
            return;
        }
        ensureDevices();
        updateDeviceLabel();
        String mode = modeBox.getValue();
        String micName = devices == null ? null : devices.defaultMic();
        String camName = devices == null ? null : devices.defaultCamera();
        boolean audioOnly = MODE_AUDIO.equals(mode);
        boolean useCamera = MODE_CAMERA.equals(mode);
        if (audioOnly && (micName == null || micName.isBlank())) {
            UiUtils.setError(msgLabel, "未检测到可用麦克风，无法开始音频录制");
            return;
        }
        if (useCamera && (camName == null || camName.isBlank())) {
            UiUtils.setError(msgLabel, "未检测到可用摄像头，请改用桌面录制");
            return;
        }

        String ts = LocalDateTime.now().format(FILE_FMT);
        String prefix = audioOnly ? "audio_" : (useCamera ? "video_cam_" : "video_screen_");
        Path out = App.RECORDING_SERVICE.recordingsDir().resolve(prefix + ts + (audioOnly ? ".m4a" : ".mp4"));
        try {
            lastFfmpegError = "";
            if (audioOnly) {
                ffmpeg.startAudioRecording(out, micName, this::handleFfmpegLog);
            } else {
                ffmpeg.startRecording(out, useCamera ? camName : null, micName, this::handleFfmpegLog);
            }
            recording = true;
            stopping = false;
            currentOutput = out;
            currentKind = audioOnly ? "音频" : "视频";
            elapsedSeconds = 0;
            timerLabel.setText("00:00");
            statusLabel.setText("● 正在录制" + currentKind + "：" + out.getFileName());
            statusLabel.setStyle("-fx-text-fill: #DC2626; -fx-font-weight: bold;");
            modeBox.setDisable(true);
            startBtn.setDisable(true);
            stopBtn.setDisable(false);
            UiUtils.setSuccess(msgLabel, "录制已开始，输出文件：" + out.getFileName());
            startTimer();
        } catch (Exception e) {
            recording = false;
            stopping = false;
            currentOutput = null;
            modeBox.setDisable(false);
            startBtn.setDisable(false);
            stopBtn.setDisable(true);
            statusLabel.setText("就绪：录制启动失败");
            statusLabel.setStyle("-fx-text-fill: #64748B; -fx-font-weight: normal;");
            UiUtils.setError(msgLabel, "启动录制失败：" + e.getMessage());
        }
    }

    private void stopRecordingInternal(boolean silent) {
        if (!recording || stopping) {
            return;
        }
        stopping = true;
        stopTimer();
        final Path out = currentOutput;
        stopBtn.setDisable(true);
        startBtn.setDisable(true);
        modeBox.setDisable(true);
        if (!silent) {
            statusLabel.setText("正在停止录制并保存文件…");
            statusLabel.setStyle("-fx-text-fill: #B45309; -fx-font-weight: bold;");
        }
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                ffmpeg.stopRecording();
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            recording = false;
            stopping = false;
            modeBox.setDisable(false);
            startBtn.setDisable(false);
            stopBtn.setDisable(true);
            statusLabel.setStyle("-fx-text-fill: #64748B; -fx-font-weight: normal;");
            boolean saved = out != null && Files.isRegularFile(out);
            long size = 0;
            if (saved) {
                try {
                    size = Files.size(out);
                } catch (IOException ignored) {
                }
                saved = size > 0;
            }
            if (!silent) {
                statusLabel.setText("就绪：录制已停止");
                if (saved) {
                    UiUtils.setSuccess(msgLabel, "已保存：" + out.getFileName() + "（" + RecordingService.formatSize(size) + "）");
                } else {
                    String detail = lastFfmpegError == null || lastFfmpegError.isBlank() ? "" : "（" + trimError(lastFfmpegError) + "）";
                    UiUtils.setError(msgLabel, "录制文件尚未生成或为空，请检查 FFmpeg 环境" + detail);
                }
            }
            currentOutput = null;
            reload();
        });
        task.setOnFailed(e -> {
            recording = false;
            stopping = false;
            modeBox.setDisable(false);
            startBtn.setDisable(false);
            stopBtn.setDisable(true);
            statusLabel.setStyle("-fx-text-fill: #64748B; -fx-font-weight: normal;");
            if (!silent) {
                statusLabel.setText("就绪：录制停止异常");
                Throwable ex = task.getException();
                UiUtils.setError(msgLabel, "停止录制失败：" + (ex == null ? "未知错误" : ex.getMessage()));
            }
            currentOutput = null;
            reload();
        });
        Thread th = new Thread(task, "recording-stop");
        th.setDaemon(true);
        th.start();
    }

    private String trimError(String s) {
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        return t.length() > 80 ? t.substring(0, 80) + "…" : t;
    }

    private void handleFfmpegLog(String line) {
        if (line == null) {
            return;
        }
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("error") || lower.contains("failed") || lower.contains("could not") || lower.contains("no such")) {
            lastFfmpegError = line;
            Platform.runLater(() -> {
                if (recording && !stopping) {
                    statusLabel.setText("录制中（FFmpeg 提示：" + trimError(line) + "）");
                }
            });
        }
    }

    private void startTimer() {
        stopTimer();
        elapsedSeconds = 0;
        timer = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), e -> {
            elapsedSeconds++;
            timerLabel.setText(String.format("%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60));
        }));
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
    }

    private void stopTimer() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    void reload() {
        try {
            List<RecordingFile> list = App.RECORDING_SERVICE.listAll();
            items.setAll(list);
            long audio = list.stream().filter(f -> f.kind() == RecordingService.Kind.AUDIO).count();
            long video = list.size() - audio;
            long total = list.stream().mapToLong(RecordingFile::sizeBytes).sum();
            summaryLabel.setText("共 " + list.size() + " 个文件 · 视频 " + video + " · 音频 " + audio
                    + " · 合计 " + RecordingService.formatSize(total));
        } catch (BusinessException e) {
            UiUtils.setError(msgLabel, e.getMessage());
        }
    }

    private void playRecording(RecordingFile f) {
        try {
            if (!Files.isRegularFile(f.path())) {
                UiUtils.setError(msgLabel, "文件不存在：" + f.name());
                reload();
                return;
            }
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(f.path().toFile());
                UiUtils.setSuccess(msgLabel, "已调用系统播放器打开：" + f.name());
            } else {
                UiUtils.setError(msgLabel, "当前系统不支持直接打开文件，请使用“定位”后手动播放");
            }
        } catch (Exception e) {
            UiUtils.setError(msgLabel, "打开录制文件失败：" + e.getMessage());
        }
    }

    private void locateRecording(RecordingFile f) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", "/select," + f.path().toAbsolutePath()).start();
            } else if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(f.path().getParent().toFile());
            } else {
                UiUtils.setError(msgLabel, "当前系统不支持打开文件夹");
                return;
            }
            UiUtils.setSuccess(msgLabel, "已定位文件：" + f.name());
        } catch (Exception e) {
            UiUtils.setError(msgLabel, "定位文件失败：" + e.getMessage());
        }
    }

    private void confirmDelete(RecordingFile f) {
        if (recording && currentOutput != null
                && currentOutput.toAbsolutePath().normalize().equals(f.path().toAbsolutePath().normalize())) {
            UiUtils.setError(msgLabel, "当前文件正在录制，请先停止录制后再删除");
            return;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("删除录制文件");
        alert.setHeaderText(null);
        alert.setContentText("确定删除“" + f.name() + "”吗？\n删除后无法恢复。");
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                App.RECORDING_SERVICE.delete(f);
                UiUtils.setSuccess(msgLabel, "已删除：" + f.name());
                reload();
            } catch (BusinessException e) {
                UiUtils.setError(msgLabel, e.getMessage());
            }
        }
    }

    private void openRecordingsDir() {
        try {
            Path dir = App.RECORDING_SERVICE.recordingsDir();
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(dir.toFile());
            } else {
                UiUtils.setError(msgLabel, "当前系统不支持打开文件夹");
            }
        } catch (Exception e) {
            UiUtils.setError(msgLabel, "打开录制目录失败：" + e.getMessage());
        }
    }
}