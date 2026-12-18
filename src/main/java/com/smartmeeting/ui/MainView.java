package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.Member;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 登录后的主界面：会议中心 / 音视频录制 / 会议纪要 / 会员中心。 */
public class MainView extends StackPane {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    final StackPane contentPane = new StackPane();
    final Map<String, Button> navButtons = new HashMap<>();
    final Label badgeLabel = new Label();
    final Label userLabel = new Label();
    final Button rechargeBtn = new Button("会员充值");
    final Button logoutBtn = new Button("退出登录");
    final RecordingView recordingView = new RecordingView();
    final MinutesView minutesView = new MinutesView();
    final MemberView memberView = new MemberView();
    final ObservableList<Meeting> meetings = FXCollections.observableArrayList();
    final TableView<Meeting> meetingTable = new TableView<>();

    // 发起会议弹层
    final VBox startOverlay = new VBox();
    final TextField topicField = new TextField();
    final ComboBox<String> durationBox = new ComboBox<>();
    final Button startConfirmBtn = new Button("开始会议");
    final Button startCancelBtn = new Button("取消");
    final Label startMsgLabel = new Label();

    private String currentPage = "";

    private Label heroSubLabel;
    private Label memberExpireHintLabel;
    private final Timeline memberRefreshTimer;

    public MainView() {
        BorderPane base = new BorderPane();
        base.setTop(buildHeader());
        base.setLeft(buildSidebar());
        base.setCenter(contentPane);
        contentPane.getStyleClass().add("content");
        buildStartOverlay();
        UiUtils.setVisible(startOverlay, false);
        getChildren().addAll(base, startOverlay);

        memberView.setOnMemberChanged(this::refreshMemberUi);
        memberRefreshTimer = new Timeline(new KeyFrame(javafx.util.Duration.seconds(30), e -> refreshMemberUi()));
        memberRefreshTimer.setCycleCount(Timeline.INDEFINITE);
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                memberRefreshTimer.stop();
            } else {
                refreshMemberUi();
                memberRefreshTimer.play();
            }
        });

        showPage("dashboard");
    }

    private HBox buildHeader() {
        Label logo = new Label("智");
        logo.getStyleClass().add("brand-logo");
        logo.setStyle("-fx-min-width:34;-fx-min-height:34;-fx-max-width:34;-fx-max-height:34;-fx-font-size:16;");
        Label brand = new Label("智能会议系统");
        brand.getStyleClass().add("header-brand");
        Label sub = new Label("SMART MEETING");
        sub.getStyleClass().add("header-sub");
        VBox brandBox = new VBox(-1, brand, sub);
        HBox brandRow = new HBox(10, logo, brandBox);
        brandRow.setAlignment(Pos.CENTER_LEFT);

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        badgeLabel.getStyleClass().add("badge");
        rechargeBtn.getStyleClass().add("ghost-btn");
        rechargeBtn.setOnAction(e -> showPage("member"));
        logoutBtn.getStyleClass().add("ghost-btn");
        logoutBtn.setOnAction(e -> {
            App.setCurrentMember(null);
            App.showLogin(null);
        });
        userLabel.getStyleClass().add("muted");
        HBox header = new HBox(12, brandRow, sp, badgeLabel, rechargeBtn, userLabel, logoutBtn);
        header.getStyleClass().add("header");
        return header;
    }

    private VBox buildSidebar() {
        VBox side = new VBox(6);
        side.getStyleClass().add("sidebar");
        Label cap1 = UiUtils.label("工作空间", "sidebar-caption");
        Button b1 = navButton("会议中心", "dashboard");
        Button b2 = navButton("音视频录制", "recording");
        Button b3 = navButton("会议纪要", "minutes");
        Button b4 = navButton("会员中心", "member");
        Region sp = new Region();
        VBox.setVgrow(sp, Priority.ALWAYS);
        Label cap2 = UiUtils.label("AI 驱动 · 声文同步", "sidebar-caption");
        Label ver = UiUtils.label("v1.0.0  ·  2024级实训项目", "sidebar-caption");
        side.getChildren().addAll(cap1, b1, b2, b3, b4, sp, cap2, ver);
        return side;
    }

    private Button navButton(String text, String key) {
        Button b = new Button(text);
        b.getStyleClass().add("nav-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> showPage(key));
        navButtons.put(key, b);
        return b;
    }

    public void showPage(String key) {
        if (!key.equals(currentPage) && "recording".equals(currentPage)) {
            recordingView.onLeavePage();
        }
        currentPage = key;
        navButtons.forEach((k, b) -> {
            b.getStyleClass().remove("nav-btn-active");
            if (k.equals(key)) {
                b.getStyleClass().add("nav-btn-active");
            }
        });
        refreshHeader();
        switch (key) {
            case "recording" -> {
                recordingView.onShow();
                contentPane.getChildren().setAll(recordingView);
            }
            case "minutes" -> {
                minutesView.reload();
                contentPane.getChildren().setAll(minutesView);
            }
            case "member" -> {
                memberView.refreshMember();
                memberView.reloadOrders();
                contentPane.getChildren().setAll(memberView);
            }
            default -> contentPane.getChildren().setAll(buildDashboard());
        }
    }

    public String getCurrentPage() {
        return currentPage;
    }

    void refreshHeader() {
        Member m = App.getCurrentMember();
        if (m == null) {
            return;
        }
        userLabel.setText("欢迎，" + m.getName());
        badgeLabel.getStyleClass().remove("badge-expired");
        if (m.isActive()) {
            long days = Math.max(Duration.between(LocalDateTime.now(), m.getMemberEnd()).toDays(), 0);
            badgeLabel.setText(m.getUserType() + " · 会员剩余 " + days + " 天");
        } else {
            badgeLabel.setText("会员已过期，请充值");
            badgeLabel.getStyleClass().add("badge-expired");
        }
    }

    /** 会员状态变化或定时器触发时，刷新顶部徽章、工作台与会员中心。 */
    void refreshMemberUi() {
        Member m = App.getCurrentMember();
        if (m == null) {
            return;
        }
        refreshHeader();
        if ("dashboard".equals(currentPage)) {
            refreshDashboardMemberInfo();
        }
        if ("member".equals(currentPage)) {
            memberView.refreshMember();
        }
    }

    private void refreshDashboardMemberInfo() {
        Member m = App.getCurrentMember();
        if (m == null) {
            return;
        }
        if (heroSubLabel != null) {
            heroSubLabel.setText(buildHeroSubText(m));
        }
        if (memberExpireHintLabel != null) {
            memberExpireHintLabel.setText(m.isActive()
                    ? "有效期至 " + m.getMemberEnd().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                    : "会员已过期");
        }
    }

    private String buildHeroSubText(Member m) {
        LocalDateTime now = LocalDateTime.now();
        return "今天是 " + now.format(DateTimeFormatter.ofPattern("yyyy年MM月dd日")) + "  ·  "
                + (m.isActive() ? "会员有效期至 " + m.getMemberEnd().format(FMT) : "会员已过期，请前往会员中心充值")
                + "  ·  一键开启高清会议录制与 AI 纪要";
    }

    private VBox buildDashboard() {
        Member m = App.getCurrentMember();
        VBox page = new VBox(16);

        LocalDateTime now = LocalDateTime.now();
        String greet = now.getHour() < 12 ? "上午好" : now.getHour() < 18 ? "下午好" : "晚上好";
        Label heroTitle = UiUtils.label(greet + "，" + m.getName(), "hero-title");
        heroSubLabel = UiUtils.label(buildHeroSubText(m), "hero-sub");
        Label heroSub = heroSubLabel;
        Region hsp = new Region();
        HBox.setHgrow(hsp, Priority.ALWAYS);
        Button startBtn = new Button("＋ 发起新会议");
        startBtn.getStyleClass().add("hero-btn");
        startBtn.setOnAction(e -> openStartOverlay());
        Region hsp2 = new Region();
        HBox hero = new HBox(16, new VBox(6, heroTitle, heroSub), hsp2, startBtn);
        hero.setAlignment(Pos.CENTER_LEFT);
        hero.getStyleClass().add("hero-card");

        // 统计卡片 + 快捷入口
        int meetingCount = 0;
        int minutesCount = 0;
        try {
            meetingCount = App.MEETING_SERVICE.listByHost(m.getId()).size();
        } catch (RuntimeException ignored) {
        }
        try {
            minutesCount = App.MINUTES_SERVICE.listAll().size();
        } catch (RuntimeException ignored) {
        }
        memberExpireHintLabel = UiUtils.label(m.isActive()
                ? "有效期至 " + m.getMemberEnd().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                : "会员已过期", "muted");
        VBox s1 = new VBox(4, UiUtils.label("会员类型", "stat-label"),
                UiUtils.label(m.getUserType(), "stat-value"), memberExpireHintLabel);
        s1.getStyleClass().add("card");
        s1.setPadding(new Insets(16, 20, 16, 20));
        VBox s2 = statCard("累计会议", String.valueOf(meetingCount), "已发起并录制的会议");
        VBox s3 = statCard("会议纪要", String.valueOf(minutesCount), "AI 转写并持久化保存");
        HBox stats = new HBox(16);
        for (VBox c : List.of(s1, s2, s3)) {
            HBox.setHgrow(c, Priority.ALWAYS);
            stats.getChildren().add(c);
        }

        // 最近会议
        Label recentTitle = UiUtils.label("最近会议", "card-title");
        buildMeetingTable();
        reloadMeetings();
        VBox recentCard = new VBox(10, recentTitle, meetingTable);
        recentCard.getStyleClass().add("card");
        recentCard.setPadding(new Insets(16));
        VBox.setVgrow(meetingTable, Priority.ALWAYS);
        VBox.setVgrow(recentCard, Priority.ALWAYS);

        page.getChildren().addAll(hero, stats, recentCard);
        return page;
    }

    private VBox statCard(String label, String value, String hint) {
        Label l = UiUtils.label(label, "stat-label");
        Label v = UiUtils.label(value, "stat-value");
        Label h = UiUtils.label(hint, "muted");
        VBox box = new VBox(4, l, v, h);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16, 20, 16, 20));
        return box;
    }

    private void buildMeetingTable() {
        if (!meetingTable.getColumns().isEmpty()) {
            return;
        }
        TableColumn<Meeting, String> c1 = new TableColumn<>("会议主题");
        c1.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        c1.setPrefWidth(260);
        TableColumn<Meeting, String> c2 = new TableColumn<>("开始时间");
        c2.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStartTime().format(FMT)));
        c2.setPrefWidth(150);
        TableColumn<Meeting, String> c3 = new TableColumn<>("时长");
        c3.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatDuration(c.getValue().getDurationSec())));
        c3.setPrefWidth(90);
        TableColumn<Meeting, String> c4 = new TableColumn<>("状态");
        c4.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        c4.setPrefWidth(90);
        TableColumn<Meeting, String> c5 = new TableColumn<>("录制文件");
        c5.setCellValueFactory(c -> new ReadOnlyStringWrapper(fileName(c.getValue().getVideoPath())));
        c5.setPrefWidth(220);
        meetingTable.getColumns().addAll(List.of(c1, c2, c3, c4, c5));
        meetingTable.setItems(meetings);
        meetingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        meetingTable.setPlaceholder(new Label("还没有会议记录，点击右上角“发起新会议”开始第一场会议吧"));
    }

    private static String fileName(String path) {
        if (path == null || path.isBlank()) {
            return "-";
        }
        int i = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return i >= 0 ? path.substring(i + 1) : path;
    }

    private static String formatDuration(int sec) {
        if (sec <= 0) {
            return "-";
        }
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    void reloadMeetings() {
        try {
            Member m = App.getCurrentMember();
            if (m != null) {
                meetings.setAll(App.MEETING_SERVICE.listByHost(m.getId()));
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void buildStartOverlay() {
        startOverlay.getStyleClass().add("overlay-dim");
        startOverlay.setAlignment(Pos.CENTER);
        VBox card = new VBox(12);
        card.getStyleClass().add("overlay-card");
        card.setPrefWidth(480);
        card.setMaxWidth(480);
        Label t = UiUtils.label("发起新会议", "form-title");
        Label tip = UiUtils.label("会议开始后默认使用桌面采集 + 麦克风录制（摄像头默认关闭，摄像头与麦克风均可在会议中手动开关），支持屏幕共享，结束后自动保存视频并由 Whisper 生成会议纪要。", "muted");
        tip.setWrapText(true);
        Label c1 = UiUtils.label("会议主题", "caption");
        topicField.getStyleClass().add("input");
        topicField.setPromptText("例如：智能会议系统项目例会");
        Label c2 = UiUtils.label("会议时长（倒计时结束自动结束会议）", "caption");
        durationBox.getItems().addAll("1 分钟（快速演示）", "3 分钟", "5 分钟", "10 分钟", "30 分钟");
        durationBox.setValue("5 分钟");
        durationBox.setMaxWidth(Double.MAX_VALUE);
        durationBox.setPrefHeight(40);
        startMsgLabel.setMinHeight(18);
        startConfirmBtn.getStyleClass().add("primary-btn");
        startCancelBtn.getStyleClass().add("ghost-btn");
        startConfirmBtn.setOnAction(e -> doStartMeeting());
        startCancelBtn.setOnAction(e -> UiUtils.setVisible(startOverlay, false));
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox btns = new HBox(10, sp, startCancelBtn, startConfirmBtn);
        card.getChildren().addAll(t, tip, c1, topicField, c2, durationBox, startMsgLabel, btns);
        startOverlay.getChildren().add(card);
    }

    void openStartOverlay() {
        topicField.setText("智能会议系统项目例会");
        startMsgLabel.setText("");
        UiUtils.setVisible(startOverlay, true);
    }

    void doStartMeeting() {
        try {
            String title = topicField.getText();
            Meeting m = App.MEETING_SERVICE.startMeeting(title, App.getCurrentMember());
            String sel = durationBox.getValue();
            int minutes = 5;
            if (sel != null) {
                String digits = sel.replaceAll("[^0-9]", "");
                if (!digits.isEmpty()) {
                    minutes = Integer.parseInt(digits);
                }
            }
            UiUtils.setVisible(startOverlay, false);
            App.openMeetingRoom(m, minutes);
        } catch (RuntimeException ex) {
            UiUtils.setError(startMsgLabel, ex.getMessage());
        }
    }
}