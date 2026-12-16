package com.smartmeeting.ui;

import com.smartmeeting.App;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** 登录界面。 */
public class LoginView extends HBox {

    final TextField accountField = new TextField();
    final PasswordField passwordField = new PasswordField();
    final Button loginBtn = new Button("登 录");
    final Hyperlink registerLink = new Hyperlink("还没有账号？立即注册");
    final Label msgLabel = new Label();

    public LoginView(String presetAccount) {
        setFillHeight(true);
        getChildren().addAll(buildBrand(), buildForm());
        HBox.setHgrow(getChildren().get(1), Priority.ALWAYS);
        if (presetAccount != null && !presetAccount.isBlank()) {
            accountField.setText(presetAccount);
        }
        loginBtn.setOnAction(e -> doLogin());
        passwordField.setOnAction(e -> doLogin());
        registerLink.setOnAction(e -> App.showRegister());
    }

    private VBox buildBrand() {
        VBox box = new VBox(16);
        box.getStyleClass().add("brand-panel");
        box.setPrefWidth(470);
        box.setMinWidth(430);
        Region gap = new Region();
        VBox.setVgrow(gap, Priority.ALWAYS);

        Label logo = new Label("智");
        logo.getStyleClass().add("brand-logo");
        Label title = new Label("智能会议系统");
        title.getStyleClass().add("brand-title");
        Label en = new Label("SMART MEETING SYSTEM");
        en.getStyleClass().add("brand-en");
        Label sub = new Label("让每一场会议都有迹可循——\n高清录制、屏幕共享、AI 会议纪要一体化协作平台。");
        sub.getStyleClass().add("brand-sub");
        sub.setWrapText(true);

        VBox features = new VBox(14);
        features.setPadding(new Insets(26, 0, 0, 0));
        features.getChildren().addAll(
                feature("●  音视频 + 屏幕共享同步录制，自动保存 MP4"),
                feature("●  会议倒计时与屏幕共享动态预览"),
                feature("●  Whisper AI 语音转写，一键生成会议纪要"),
                feature("●  纪要关键字检索，MySQL 持久化存储")
        );

        Label ver = new Label("武汉商学院 · 2024 级面向对象程序设计期末实训  v1.0");
        ver.getStyleClass().add("brand-foot");

        box.getChildren().addAll(logo, title, en, sub, features, gap, ver);
        return box;
    }

    private HBox feature(String text) {
        Label dot = new Label("");
        Label l = new Label(text);
        l.getStyleClass().add("brand-feature");
        l.setWrapText(true);
        HBox h = new HBox(6, dot, l);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private VBox buildForm() {
        VBox box = new VBox(14);
        box.getStyleClass().add("form-pane");
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Double.MAX_VALUE);

        Label title = new Label("欢迎登录");
        title.getStyleClass().add("form-title");
        Label sub = new Label("使用会员名称或手机号登录智能会议系统");
        sub.getStyleClass().add("form-sub");

        Label c1 = new Label("账号");
        c1.getStyleClass().add("caption");
        accountField.getStyleClass().add("input");
        accountField.setPromptText("请输入会员名称或手机号");
        accountField.setPrefHeight(42);

        Label c2 = new Label("密码");
        c2.getStyleClass().add("caption");
        passwordField.getStyleClass().add("input");
        passwordField.setPromptText("请输入登录密码");
        passwordField.setPrefHeight(42);

        loginBtn.getStyleClass().add("primary-btn");
        loginBtn.setMaxWidth(Double.MAX_VALUE);
        loginBtn.setPrefHeight(44);
        loginBtn.setDefaultButton(true);

        msgLabel.setMinHeight(18);
        registerLink.setPadding(new Insets(4, 0, 0, 0));

        VBox fields = new VBox(6, c1, accountField, c2, passwordField);
        fields.setMaxWidth(420);
        fields.setPrefWidth(420);

        box.getChildren().addAll(title, sub, new Region(), fields, msgLabel, loginBtn, registerLink);
        VBox.setMargin(fields, new Insets(8, 0, 0, 0));
        ((VBox) box).setSpacing(12);
        // 让按钮宽度与输入框一致
        loginBtn.setMaxWidth(420);
        return box;
    }

    void doLogin() {
        try {
            var member = App.MEMBER_SERVICE.login(accountField.getText(), passwordField.getText());
            App.setCurrentMember(member);
            App.showMain(null);
        } catch (RuntimeException ex) {
            UiUtils.setError(msgLabel, ex.getMessage());
        }
    }
}