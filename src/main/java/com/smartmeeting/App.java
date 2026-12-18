package com.smartmeeting;

import com.smartmeeting.config.AppConfig;
import com.smartmeeting.dao.DBUtil;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.Member;
import com.smartmeeting.service.FfmpegService;
import com.smartmeeting.service.MeetingService;
import com.smartmeeting.service.MemberService;
import com.smartmeeting.service.MinutesService;
import com.smartmeeting.service.RecordingService;
import com.smartmeeting.ui.DemoDriver;
import com.smartmeeting.ui.LoginView;
import com.smartmeeting.ui.MainView;
import com.smartmeeting.ui.MeetingRoomView;
import com.smartmeeting.ui.RegisterView;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.List;

/** 智能会议系统启动入口。 */
public class App extends Application {

    public static final MemberService MEMBER_SERVICE = new MemberService();
    public static final MeetingService MEETING_SERVICE = new MeetingService();
    public static final MinutesService MINUTES_SERVICE = new MinutesService();
    public static final RecordingService RECORDING_SERVICE = new RecordingService();
    public static final FfmpegService FFMPEG_SERVICE = new FfmpegService();

    /** 会议结束后跳转纪要页时需要选中的纪要ID。 */
    public static int pendingMinutesId = -1;

    private static Stage stage;
    private static Member currentMember;
    private static String demoName;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        stage.setMinWidth(1180);
        stage.setMinHeight(760);
        List<String> args = getParameters().getRaw();
        for (String a : args) {
            if (a.startsWith("--demo=")) {
                demoName = a.substring("--demo=".length());
            }
        }
        try {
            AppConfig.load();
            DBUtil.initSchema();
        } catch (RuntimeException e) {
            System.err.println("启动初始化失败: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
        showLogin(null);
        if (demoName != null && !demoName.isBlank()) {
            DemoDriver.run(demoName);
        }
    }

    public static Stage getStage() {
        return stage;
    }

    public static Member getCurrentMember() {
        return currentMember;
    }

    public static void setCurrentMember(Member m) {
        currentMember = m;
    }

    public static String getDemoName() {
        return demoName;
    }

    private static void applyCss(Scene scene) {
        var css = App.class.getResource("/css/app.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
    }

    public static void showLogin(String presetAccount) {
        switchScene(new LoginView(presetAccount), "登录", 1120, 720);
    }

    public static void showRegister() {
        switchScene(new RegisterView(), "会员注册", 1120, 740);
    }

    public static void showMain(String page) {
        if (currentMember == null) {
            showLogin(null);
            return;
        }
        MainView view = new MainView();
        switchScene(view, "工作台", 1280, 800);
        if (page != null) {
            view.showPage(page);
        }
    }

    public static void openMeetingRoom(Meeting meeting, int durationMinutes) {
        MeetingRoomView room = new MeetingRoomView(meeting, durationMinutes);
        switchScene(room, "会议室 - " + meeting.getTitle(), 1280, 800);
    }

    public static void switchScene(Parent root, String title, double w, double h) {
        Scene scene = new Scene(root, w, h);
        applyCss(scene);
        stage.setScene(scene);
        stage.setTitle("智能会议系统 · " + title);
        stage.centerOnScreen();
        if (!stage.isShowing()) {
            stage.show();
        }
    }
}