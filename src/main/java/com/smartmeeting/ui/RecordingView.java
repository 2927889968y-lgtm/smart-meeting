package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.service.BusinessException;
import com.smartmeeting.service.RecordingService;
import com.smartmeeting.service.RecordingService.RecordingFile;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** 音视频录制管理界面：统一管理会议录制、屏幕录制与会议中独立录制生成的文件。 */
public class RecordingView extends StackPane {

    final Button refreshBtn = new Button("刷新列表");
    final Button openDirBtn = new Button("打开录制目录");
    final Label msgLabel = new Label();
    final Label summaryLabel = new Label();
    final ObservableList<RecordingFile> items = FXCollections.observableArrayList();
    final TableView<RecordingFile> table = new TableView<>();

    public RecordingView() {
        getChildren().add(buildBase());
        reload();
    }

    private VBox buildBase() {
        VBox base = new VBox(14);
        Label title = UiUtils.label("音视频录制", "page-title");
        Label sub = UiUtils.label("统一管理会议录制、屏幕录制与会议中独立录制生成的文件；录制开关请前往会议界面操作", "page-sub");

        // 录制文件列表
        Label listTitle = UiUtils.label("录制文件管理", "card-title");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        summaryLabel.getStyleClass().add("muted");
        refreshBtn.getStyleClass().add("ghost-btn");
        refreshBtn.setStyle("-fx-padding: 8 14 8 14;");
        refreshBtn.setOnAction(e -> {
            UiUtils.setSuccess(msgLabel, "列表已刷新");
            reload();
        });
        openDirBtn.getStyleClass().add("ghost-btn");
        openDirBtn.setStyle("-fx-padding: 8 14 8 14;");
        openDirBtn.setOnAction(e -> openRecordingsDir());
        HBox listHead = new HBox(10, listTitle, sp, summaryLabel, refreshBtn, openDirBtn);
        listHead.setAlignment(Pos.CENTER_LEFT);

        msgLabel.setMinHeight(18);

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox listCard = new VBox(10, listHead, msgLabel, table);
        listCard.getStyleClass().add("card");
        listCard.setPadding(new Insets(16));
        VBox.setVgrow(listCard, Priority.ALWAYS);

        base.getChildren().addAll(title, sub, listCard);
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
        table.setPlaceholder(new Label("暂无录制文件，可在会议界面开启“独立录制”后生成并回到此处管理"));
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

    /** 进入录制管理页时调用：刷新文件列表。 */
    void onShow() {
        reload();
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