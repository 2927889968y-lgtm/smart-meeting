package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.entity.MeetingMinutes;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** 会议纪要模块：关键字查询、纪要详情查看、导入录音生成纪要。 */
public class MinutesView extends StackPane {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    final TextField searchField = new TextField();
    final Button searchBtn = new Button("查询");
    final Button resetBtn = new Button("重置");
    final Button clearBtn = new Button("清空");
    final Button importBtn = new Button("＋ 导入录音生成纪要");
    final Label msgLabel = new Label();
    final TableView<MeetingMinutes> table = new TableView<>();
    final Label detailTitle = new Label("请选择一条会议纪要");
    final Label detailMeta = new Label();
    final TextArea detailArea = new TextArea();
    final ObservableList<MeetingMinutes> items = FXCollections.observableArrayList();

    // 导入录音弹层
    final VBox importOverlay = new VBox();
    final TextField importTitleField = new TextField();
    final TextField importFileField = new TextField();
    final Button importStartBtn = new Button("开始转写并生成纪要");
    final Button importCancelBtn = new Button("取消");
    final Label importStatusLabel = new Label();
    final ProgressIndicator importProgress = new ProgressIndicator();

    public MinutesView() {
        getChildren().add(buildBase());
        buildImportOverlay();
        UiUtils.setVisible(importOverlay, false);
        getChildren().add(importOverlay);
        reload();
    }

    private VBox buildBase() {
        VBox base = new VBox(14);
        base.setPadding(new Insets(0));

        Label title = UiUtils.label("会议纪要", "page-title");
        Label sub = UiUtils.label("会议结束后由 Whisper AI 自动转写生成，支持按关键字检索纪要文本", "page-sub");
        VBox head = new VBox(4, title, sub);

        searchField.getStyleClass().add("input");
        searchField.setPromptText("输入关键字，如：会员、屏幕共享、答辩");
        searchField.setPrefHeight(38);
        searchField.setPrefWidth(340);
        searchField.setOnAction(e -> doSearch());
        searchBtn.getStyleClass().add("primary-btn");
        searchBtn.setOnAction(e -> doSearch());
        resetBtn.getStyleClass().add("ghost-btn");
        resetBtn.setOnAction(e -> resetQuery());
        clearBtn.getStyleClass().add("danger-ghost-btn");
        clearBtn.setOnAction(e -> confirmClearAll());
        importBtn.getStyleClass().add("ghost-btn");
        importBtn.setOnAction(e -> openImportOverlay());
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox searchBar = new HBox(10, searchField, searchBtn, resetBtn, clearBtn, sp, importBtn);
        searchBar.setAlignment(Pos.CENTER_LEFT);

        msgLabel.setMinHeight(18);

        TableColumn<MeetingMinutes, String> cTitle = new TableColumn<>("纪要标题");
        cTitle.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        cTitle.setPrefWidth(300);
        TableColumn<MeetingMinutes, String> cMTime = new TableColumn<>("会议时间");
        cMTime.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getMeetingTime() == null ? "-" : c.getValue().getMeetingTime().format(FMT)));
        cMTime.setPrefWidth(140);
        TableColumn<MeetingMinutes, String> cCTime = new TableColumn<>("生成时间");
        cCTime.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCreateTime() == null ? "-" : c.getValue().getCreateTime().format(FMT)));
        cCTime.setPrefWidth(140);
        table.getColumns().addAll(java.util.List.of(cTitle, cMTime, cCTime));
        table.setItems(items);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("暂无会议纪要，结束一场会议或导入录音即可自动生成"));
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> showDetail(sel));

        detailTitle.getStyleClass().add("card-title");
        detailTitle.setWrapText(true);
        detailArea.getStyleClass().add("minutes-text");
        detailArea.setEditable(false);
        detailArea.setWrapText(true);
        detailArea.setPromptText("会议纪要正文将显示在这里…");
        VBox.setVgrow(detailArea, Priority.ALWAYS);
        detailMeta.getStyleClass().add("muted");
        VBox detailBox = new VBox(8, detailTitle, detailMeta, detailArea);
        detailBox.getStyleClass().add("card");
        detailBox.setPrefWidth(430);
        detailBox.setMinWidth(360);

        VBox tableBox = new VBox(table);
        VBox.setVgrow(table, Priority.ALWAYS);
        tableBox.getStyleClass().add("card");
        tableBox.setPadding(new Insets(8));
        HBox.setHgrow(tableBox, Priority.ALWAYS);

        HBox body = new HBox(16, tableBox, detailBox);
        VBox.setVgrow(body, Priority.ALWAYS);
        base.getChildren().addAll(head, searchBar, msgLabel, body);
        VBox.setVgrow(base, Priority.ALWAYS);
        return base;
    }

    private void buildImportOverlay() {
        importOverlay.getStyleClass().add("overlay-dim");
        importOverlay.setAlignment(Pos.CENTER);
        VBox card = new VBox(12);
        card.getStyleClass().add("overlay-card");
        card.setMaxWidth(480);
        card.setPrefWidth(480);
        Label t = UiUtils.label("导入录音生成会议纪要", "form-title");
        Label tip = UiUtils.label("选择一段会议录音/视频（MP3、WAV、MP4 等），系统将调用 FFmpeg 提取音频并用 Whisper 转写为文字纪要。", "muted");
        tip.setWrapText(true);
        Label c1 = UiUtils.label("纪要标题", "caption");
        importTitleField.getStyleClass().add("input");
        importTitleField.setPromptText("例如：项目例会（录音导入）");
        Label c2 = UiUtils.label("音频/视频文件路径", "caption");
        importFileField.getStyleClass().add("input");
        importFileField.setPromptText("例如：D:/.../meeting_sample.wav");
        importStatusLabel.setWrapText(true);
        importStatusLabel.setMinHeight(20);
        importProgress.setPrefSize(22, 22);
        UiUtils.setVisible(importProgress, false);
        importStartBtn.getStyleClass().add("primary-btn");
        importCancelBtn.getStyleClass().add("ghost-btn");
        importStartBtn.setOnAction(e -> doImport());
        importCancelBtn.setOnAction(e -> UiUtils.setVisible(importOverlay, false));
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox btns = new HBox(10, importProgress, sp, importCancelBtn, importStartBtn);
        btns.setAlignment(Pos.CENTER_LEFT);
        card.getChildren().addAll(t, tip, c1, importTitleField, c2, importFileField, importStatusLabel, btns);
        importOverlay.getChildren().add(card);
    }

    void openImportOverlay() {
        importStatusLabel.setText("");
        importStatusLabel.getStyleClass().removeAll("msg-error", "msg-success");
        UiUtils.setVisible(importOverlay, true);
    }

    void reload() {
        try {
            List<MeetingMinutes> list = App.MINUTES_SERVICE.listAll();
            items.setAll(list);
            if (list.isEmpty()) {
                showDetail(null);
            }
        } catch (RuntimeException e) {
            UiUtils.setError(msgLabel, e.getMessage());
        }
    }

    void doSearch() {
        try {
            List<MeetingMinutes> list = App.MINUTES_SERVICE.search(searchField.getText());
            items.setAll(list);
            if (list.isEmpty()) {
                UiUtils.setError(msgLabel, "未找到包含“" + searchField.getText().trim() + "”的会议纪要，请更换关键字重试");
                showDetail(null);
            } else {
                UiUtils.setSuccess(msgLabel, "共找到 " + list.size() + " 条与“" + searchField.getText().trim() + "”相关的会议纪要");
                table.getSelectionModel().select(0);
            }
        } catch (RuntimeException e) {
            UiUtils.setError(msgLabel, e.getMessage());
        }
    }

    void showDetail(MeetingMinutes m) {
        if (m == null) {
            detailTitle.setText("请选择一条会议纪要");
            detailMeta.setText("");
            detailArea.clear();
            return;
        }
        String meta = (m.getMeetingTime() == null ? "" : "会议时间：" + m.getMeetingTime().format(FMT) + "    ")
                + "生成时间：" + m.getCreateTime().format(FMT);
        detailTitle.setText(m.getTitle());
        detailMeta.setText(meta);
        detailArea.setText(m.getContent());
    }

    /** 重置查询条件：清空搜索框、恢复全部纪要列表并清空右侧详情显示，不删除任何数据。 */
    void resetQuery() {
        searchField.clear();
        msgLabel.setText("");
        table.getSelectionModel().clearSelection();
        showDetail(null);
        reload();
        table.scrollTo(0);
        UiUtils.setSuccess(msgLabel, "已重置查询条件，恢复全部会议纪要");
    }

    /** 清空按钮：确认后真正删除数据库中的全部会议纪要与本地纪要文本文件。 */
    private void confirmClearAll() {
        int count;
        try {
            count = App.MINUTES_SERVICE.listAll().size();
        } catch (RuntimeException e) {
            UiUtils.setError(msgLabel, e.getMessage());
            return;
        }
        if (count == 0) {
            UiUtils.setError(msgLabel, "当前没有可清空的会议纪要");
            return;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("清空会议纪要");
        alert.setHeaderText("此操作将删除全部会议纪要");
        alert.setContentText("确定清空全部 " + count + " 条会议纪要吗？\n"
                + "数据库中的纪要记录与本地纪要文本文件将被删除，操作不可恢复；会议记录与录制文件不受影响。");
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            doClearAll();
        }
    }

    /** 执行真正的清空操作（供确认弹层与自动化验收调用）。 */
    void doClearAll() {
        try {
            int deleted = App.MINUTES_SERVICE.clearAll();
            searchField.clear();
            msgLabel.setText("");
            table.getSelectionModel().clearSelection();
            showDetail(null);
            reload();
            table.scrollTo(0);
            UiUtils.setSuccess(msgLabel, "已清空 " + deleted + " 条会议纪要（数据库记录与本地文本文件已删除）");
        } catch (RuntimeException e) {
            UiUtils.setError(msgLabel, "清空会议纪要失败：" + e.getMessage());
        }
    }

    void doImport() {
        final String title = importTitleField.getText().trim();
        final String path = importFileField.getText().trim();
        if (title.isEmpty()) {
            UiUtils.setError(importStatusLabel, "请输入纪要标题");
            return;
        }
        File f = new File(path);
        if (path.isEmpty() || !f.isFile()) {
            UiUtils.setError(importStatusLabel, "文件不存在，请填写正确的音频/视频文件路径");
            return;
        }
        UiUtils.setVisible(importProgress, true);
        importStartBtn.setDisable(true);
        UiUtils.setError(importStatusLabel, "正在调用 FFmpeg 提取音频并转写，请稍候…");
        Task<MeetingMinutes> task = new Task<>() {
            @Override
            protected MeetingMinutes call() {
                return App.MINUTES_SERVICE.importAudio(App.getCurrentMember(), title, f);
            }
        };
        task.setOnSucceeded(e -> {
            UiUtils.setVisible(importProgress, false);
            importStartBtn.setDisable(false);
            UiUtils.setVisible(importOverlay, false);
            reload();
            MeetingMinutes mm = task.getValue();
            for (MeetingMinutes it : items) {
                if (it.getId() == mm.getId()) {
                    table.getSelectionModel().select(it);
                    break;
                }
            }
            UiUtils.setSuccess(msgLabel, "纪要生成成功，已持久化保存到数据库与文本文件");
        });
        task.setOnFailed(e -> {
            UiUtils.setVisible(importProgress, false);
            importStartBtn.setDisable(false);
            Throwable ex = task.getException();
            UiUtils.setError(importStatusLabel, ex == null ? "生成失败" : ex.getMessage());
        });
        Thread th = new Thread(task, "import-minutes");
        th.setDaemon(true);
        th.start();
    }
}