package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.entity.Member;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;

/** 会议注册界面：填写会员名称、联系方式、用户类型、密码，提交后写入数据库。 */
public class RegisterView extends HBox {

    final TextField nameField = new TextField();
    final TextField phoneField = new TextField();
    final ComboBox<String> userTypeBox = new ComboBox<>();
    final PasswordField passwordField = new PasswordField();
    final PasswordField confirmField = new PasswordField();
    final Button registerBtn = new Button("提交注册");
    final Hyperlink backLink = new Hyperlink("已有账号？返回登录");
    final Label msgLabel = new Label();
    final Label successBox = new Label();

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public RegisterView() {
        setFillHeight(true);
        getChildren().addAll(buildBrand(), buildForm());
        HBox.setHgrow(getChildren().get(1), Priority.ALWAYS);
        registerBtn.setOnAction(e -> doRegister());
        backLink.setOnAction(e -> App.showLogin(null));
    }

    private VBox buildBrand() {
        VBox box = new VBox(16);
        box.getStyleClass().add("brand-panel");
        box.setPrefWidth(430);
        box.setMinWidth(400);
        Region gap = new Region();
        VBox.setVgrow(gap, Priority.ALWAYS);
        Label logo = new Label("智");
        logo.getStyleClass().add("brand-logo");
        Label title = new Label("加入智能会议");
        title.getStyleClass().add("brand-title");
        Label en = new Label("CREATE YOUR ACCOUNT");
        en.getStyleClass().add("brand-en");
        Label sub = new Label("注册成为会员，立即开启高清会议录制、\n屏幕共享与 AI 会议纪要体验。");
        sub.getStyleClass().add("brand-sub");
        VBox tips = new VBox(12,
                feature("●  新用户注册即赠 7 天体验会员"),
                feature("●  月会员 30 天 / 季度会员 90 天 / 年会员 120 天"),
                feature("●  会员有效期、充值订单全部持久化到 MySQL"));
        tips.setPadding(new Insets(24, 0, 0, 0));
        Label ver = new Label("会员开始时间取注册时刻，结束时间自动计算");
        ver.getStyleClass().add("brand-foot");
        box.getChildren().addAll(logo, title, en, sub, tips, gap, ver);
        return box;
    }

    private Label feature(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("brand-feature");
        l.setWrapText(true);
        return l;
    }

    private VBox buildForm() {
        VBox box = new VBox(10);
        box.getStyleClass().add("form-pane");
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Double.MAX_VALUE);

        Label title = new Label("会员注册");
        title.getStyleClass().add("form-title");
        Label sub = new Label("请完整填写以下信息，带 * 为必填项");
        sub.getStyleClass().add("form-sub");

        nameField.getStyleClass().add("input");
        nameField.setPromptText("2-20位中文、字母、数字或下划线");
        nameField.setPrefHeight(40);
        phoneField.getStyleClass().add("input");
        phoneField.setPromptText("11位手机号");
        phoneField.setPrefHeight(40);
        userTypeBox.getItems().addAll("个人用户", "企业用户");
        userTypeBox.setPromptText("请选择用户类型");
        userTypeBox.setMaxWidth(Double.MAX_VALUE);
        userTypeBox.setPrefHeight(40);
        passwordField.getStyleClass().add("input");
        passwordField.setPromptText("不少于6位");
        passwordField.setPrefHeight(40);
        confirmField.getStyleClass().add("input");
        confirmField.setPromptText("请再次输入密码");
        confirmField.setPrefHeight(40);

        VBox col1 = new VBox(5, caption("会员名称 *"), nameField, caption("联系方式 *"), phoneField);
        VBox col2 = new VBox(5, caption("用户类型 *"), userTypeBox, caption("登录密码 *"), passwordField, caption("确认密码 *"), confirmField);
        HBox columns = new HBox(16, col1, col2);
        HBox.setHgrow(col1, Priority.ALWAYS);
        HBox.setHgrow(col2, Priority.ALWAYS);
        col1.setPrefWidth(240);
        col2.setPrefWidth(240);

        Label tip = new Label("会员开始时间 = 注册时刻；会员结束时间 = 注册时刻 + 7 天（体验会员）");
        tip.getStyleClass().add("tip-text");
        tip.setWrapText(true);
        HBox tipBox = new HBox(tip);
        tipBox.getStyleClass().add("tip-box");
        tipBox.setMaxWidth(496);

        successBox.getStyleClass().add("msg-success");
        successBox.setWrapText(true);
        successBox.setVisible(false);
        successBox.setManaged(false);

        registerBtn.getStyleClass().add("primary-btn");
        registerBtn.setPrefWidth(496);
        registerBtn.setPrefHeight(42);
        registerBtn.setDefaultButton(true);

        msgLabel.setMinHeight(18);
        box.getChildren().addAll(title, sub, columns, tipBox, msgLabel, successBox, registerBtn, backLink);
        VBox.setMargin(columns, new Insets(4, 0, 0, 0));
        return box;
    }

    private Label caption(String s) {
        Label l = new Label(s);
        l.getStyleClass().add("caption");
        return l;
    }

    void doRegister() {
        try {
            Member m = App.MEMBER_SERVICE.register(nameField.getText(), phoneField.getText(),
                    userTypeBox.getValue(), passwordField.getText(), confirmField.getText());
            UiUtils.setSuccess(msgLabel, "注册成功！请前往登录。");
            successBox.setText("会员名称：" + m.getName() + "    用户类型：" + m.getUserType()
                    + "\n会员开始时间：" + m.getMemberStart().format(FMT)
                    + "\n会员结束时间：" + m.getMemberEnd().format(FMT));
            UiUtils.setVisible(successBox, true);
            backLink.setText("注册成功，去登录 →");
            // 注册成功后清空密码，避免误提交重复注册
            registerBtn.setDisable(true);
        } catch (RuntimeException ex) {
            UiUtils.setError(msgLabel, ex.getMessage());
            UiUtils.setVisible(successBox, false);
        }
    }
}