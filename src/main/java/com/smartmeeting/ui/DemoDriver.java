package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.config.AppConfig;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.MeetingMinutes;
import com.smartmeeting.entity.Member;
import com.smartmeeting.entity.MembershipPlan;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;

/**
 * 演示/验收脚本：通过 --demo=xxx 启动，自动操作真实界面并截图，供测试报告与答辩材料使用。
 */
public final class DemoDriver {

    private DemoDriver() {
    }

    private static Path shotsDir() {
        return AppConfig.mediaDir().getParent().getParent().resolve("screenshots");
    }

    public static void run(String demo) {
        System.out.println("[DemoDriver] " + demo);
        switch (demo) {
            case "seed" -> seedAsync();
            case "login" -> after(900, () -> {
                snapshot("01_login");
                exitAfter(300);
            });
            case "login_error" -> after(500, () -> {
                LoginView v = (LoginView) App.getStage().getScene().getRoot();
                v.accountField.setText("姚世雄");
                v.passwordField.setText("000000");
                v.doLogin();
                after(400, () -> {
                    snapshot("02_login_error");
                    exitAfter(300);
                });
            });
            case "register" -> {
                App.showRegister();
                after(600, () -> {
                    RegisterView v = (RegisterView) App.getStage().getScene().getRoot();
                    v.nameField.setText("陈思远");
                    v.phoneField.setText("13800000004");
                    v.userTypeBox.setValue("个人用户");
                    v.passwordField.setText("123456");
                    v.confirmField.setText("123456");
                    v.doRegister();
                    after(500, () -> {
                        snapshot("03_register_success");
                        exitAfter(300);
                    });
                });
            }
            case "main" -> {
                loginDemo();
                App.showMain("dashboard");
                after(1200, () -> {
                    snapshot("04_main_dashboard");
                    exitAfter(300);
                });
            }
            case "start_dialog" -> {
                loginDemo();
                App.showMain("dashboard");
                after(700, () -> {
                    MainView mv = (MainView) App.getStage().getScene().getRoot();
                    mv.openStartOverlay();
                    after(600, () -> {
                        snapshot("05_start_meeting_dialog");
                        exitAfter(300);
                    });
                });
            }
            case "meeting" -> runMeetingDemo();
            case "camera_toggle" -> runCameraToggleDemo();
            case "mic_toggle" -> runMicToggleDemo();
            case "recording_manager" -> runRecordingManagerDemo();
            case "minutes_import" -> {
                loginDemo();
                App.showMain("minutes");
                after(800, () -> {
                    MinutesView v = ((MainView) App.getStage().getScene().getRoot()).minutesView;
                    v.openImportOverlay();
                    v.importTitleField.setText("项目周例会（导入录音）");
                    v.importFileField.setText(AppConfig.mediaDir().resolve("test").resolve("meeting_sample.wav").toString());
                    after(500, () -> {
                        v.doImport();
                        waitUntil(() -> !v.importOverlay.isVisible() && v.msgLabel.getText().contains("成功"), 180000, () -> {
                            snapshot("08_minutes_imported");
                            exitAfter(300);
                        });
                    });
                });
            }
            case "minutes_search" -> {
                loginDemo();
                App.showMain("minutes");
                after(800, () -> {
                    MinutesView v = ((MainView) App.getStage().getScene().getRoot()).minutesView;
                    v.searchField.setText("会员");
                    v.doSearch();
                    after(700, () -> {
                        snapshot("09_minutes_search");
                        exitAfter(300);
                    });
                });
            }
            case "minutes_search_empty" -> {
                loginDemo();
                App.showMain("minutes");
                after(800, () -> {
                    MinutesView v = ((MainView) App.getStage().getScene().getRoot()).minutesView;
                    v.searchField.setText("区块链");
                    v.doSearch();
                    after(700, () -> {
                        snapshot("09b_minutes_search_empty");
                        exitAfter(300);
                    });
                });
            }
            case "minutes_clear" -> {
                loginDemo();
                App.showMain("minutes");
                after(800, () -> {
                    MinutesView v = ((MainView) App.getStage().getScene().getRoot()).minutesView;
                    int before = App.MINUTES_SERVICE.listAll().size();
                    long txtBefore = countMinutesTxt();
                    v.doClearAll();
                    after(500, () -> {
                        int afterCount = App.MINUTES_SERVICE.listAll().size();
                        long txtAfter = countMinutesTxt();
                        boolean listEmpty = v.table.getItems().isEmpty();
                        boolean detailEmpty = v.detailArea.getText().isEmpty()
                                && v.detailTitle.getText().equals("请选择一条会议纪要")
                                && v.detailMeta.getText().isEmpty();
                        boolean selectionCleared = v.table.getSelectionModel().getSelectedItem() == null;
                        boolean dbCleared = afterCount == 0;
                        boolean filesCleared = txtAfter == 0;
                        boolean ok = dbCleared && filesCleared && listEmpty && detailEmpty && selectionCleared;
                        System.out.println("[minutes-clear] before=" + before + " txtBefore=" + txtBefore
                                + " after=" + afterCount + " txtAfter=" + txtAfter
                                + " dbCleared=" + dbCleared + " filesCleared=" + filesCleared
                                + " listEmpty=" + listEmpty + " detailEmpty=" + detailEmpty
                                + " selectionCleared=" + selectionCleared + " ok=" + ok);
                        if (ok) {
                            snapshot("12_minutes_clear");
                        }
                        exitAfter(300);
                    });
                });
            }
            case "recharge_pay" -> {
                loginDemo();
                App.showMain("member");
                after(900, () -> {
                    MemberView v = ((MainView) App.getStage().getScene().getRoot()).memberView;
                    v.openPayment(MembershipPlan.YEAR);
                    after(600, () -> {
                        snapshot("10_recharge_payment");
                        exitAfter(300);
                    });
                });
            }
            case "recharge_done" -> {
                loginDemo();
                App.showMain("member");
                after(800, () -> {
                    MemberView v = ((MainView) App.getStage().getScene().getRoot()).memberView;
                    v.openPayment(MembershipPlan.QUARTER);
                    after(400, () -> {
                        v.doPay();
                        after(700, () -> {
                            snapshot("11_recharge_success");
                            exitAfter(300);
                        });
                    });
                });
            }
            default -> {
                System.err.println("未知 demo: " + demo);
                Platform.exit();
            }
        }
    }

    private static void runMeetingDemo() {
        loginDemo();
        App.showMain("dashboard");
        after(700, () -> {
            try {
                Meeting m = App.MEETING_SERVICE.startMeeting("智能会议系统项目例会（实机录制）", App.getCurrentMember());
                App.openMeetingRoom(m, 5);
                after(2500, () -> {
                    MeetingRoomView room = (MeetingRoomView) App.getStage().getScene().getRoot();
                    room.toggleScreenShare();
                    after(3200, () -> {
                        snapshot("06_meeting_room");
                        after(400, () -> {
                            room.endMeeting();
                            waitUntil(() -> room.doneOverlay.isVisible(), 180000, () -> {
                                after(600, () -> {
                                    snapshot("07_meeting_done");
                                    exitAfter(300);
                                });
                            });
                        });
                    });
                });
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                Platform.exit();
            }
        });
    }

    private static void runCameraToggleDemo() {
        loginDemo();
        App.showMain("dashboard");
        after(700, () -> {
            try {
                Meeting m = App.MEETING_SERVICE.startMeeting("摄像头开关与实时预览验收", App.getCurrentMember());
                App.openMeetingRoom(m, 5);
                after(3500, () -> {
                    MeetingRoomView room = (MeetingRoomView) App.getStage().getScene().getRoot();
                    boolean defaultOffOk = room.cameraBtn.getText().equals("开启摄像头")
                            && !room.cameraBadge.isVisible()
                            && room.videoSourceLabel.getText().contains("摄像头已关闭");
                    System.out.println("[camera-demo] initial btn=" + room.cameraBtn.getText()
                            + " badge=" + room.cameraBadge.isVisible()
                            + " src=" + room.videoSourceLabel.getText() + " defaultOff=" + defaultOffOk);
                    if (room.cameraBtn.isDisabled() || !defaultOffOk) {
                        System.err.println("[camera-demo] FAIL initial default off");
                        Platform.exit();
                        return;
                    }
                    room.toggleCamera();
                    after(3500, () -> {
                        boolean onOk = room.cameraBtn.getText().equals("关闭摄像头")
                                && room.cameraBadge.isVisible()
                                && room.previewImage.getImage() != null;
                        System.out.println("[camera-demo] after on btn=" + room.cameraBtn.getText()
                                + " badge=" + room.cameraBadge.isVisible()
                                + " preview=" + (room.previewImage.getImage() != null) + " ok=" + onOk);
                        if (!onOk) {
                            System.err.println("[camera-demo] FAIL on");
                            Platform.exit();
                            return;
                        }
                        room.toggleCamera();
                        after(3000, () -> {
                            boolean offOk = room.cameraBtn.getText().equals("开启摄像头")
                                    && !room.cameraBadge.isVisible()
                                    && room.videoSourceLabel.getText().contains("摄像头已关闭");
                            System.out.println("[camera-demo] after off btn=" + room.cameraBtn.getText()
                                    + " badge=" + room.cameraBadge.isVisible()
                                    + " src=" + room.videoSourceLabel.getText() + " ok=" + offOk);
                            if (!offOk) {
                                System.err.println("[camera-demo] FAIL off");
                                Platform.exit();
                                return;
                            }
                            System.out.println("[camera-demo] PASS");
                            room.endMeeting();
                            waitUntil(() -> room.doneOverlay.isVisible(), 180000, () -> exitAfter(300));
                        });
                    });
                });
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                Platform.exit();
            }
        });
    }

    private static void runMicToggleDemo() {
        loginDemo();
        App.showMain("dashboard");
        after(700, () -> {
            try {
                Meeting m = App.MEETING_SERVICE.startMeeting("麦克风开关验收", App.getCurrentMember());
                App.openMeetingRoom(m, 5);
                after(3500, () -> {
                    MeetingRoomView room = (MeetingRoomView) App.getStage().getScene().getRoot();
                    boolean initialOk = !room.micBtn.isDisabled()
                            && room.micBtn.getText().equals("关闭麦克风")
                            && room.audioSourceLabel.getText().contains("麦克风");
                    System.out.println("[mic-demo] initial btn=" + room.micBtn.getText()
                            + " src=" + room.audioSourceLabel.getText() + " ok=" + initialOk);
                    if (!initialOk) {
                        System.err.println("[mic-demo] FAIL initial");
                        Platform.exit();
                        return;
                    }
                    room.toggleMic();
                    after(3000, () -> {
                        boolean offOk = room.micBtn.getText().equals("开启麦克风")
                                && room.audioSourceLabel.getText().contains("麦克风已关闭")
                                && room.statusLabel.getText().contains("麦克风已关闭");
                        System.out.println("[mic-demo] after off btn=" + room.micBtn.getText()
                                + " src=" + room.audioSourceLabel.getText()
                                + " status=" + room.statusLabel.getText() + " ok=" + offOk);
                        if (!offOk) {
                            System.err.println("[mic-demo] FAIL off");
                            Platform.exit();
                            return;
                        }
                        room.toggleMic();
                        after(3000, () -> {
                            boolean onOk = room.micBtn.getText().equals("关闭麦克风")
                                    && room.audioSourceLabel.getText().contains("麦克风")
                                    && room.statusLabel.getText().contains("麦克风已开启");
                            System.out.println("[mic-demo] after on btn=" + room.micBtn.getText()
                                    + " src=" + room.audioSourceLabel.getText()
                                    + " status=" + room.statusLabel.getText() + " ok=" + onOk);
                            if (!onOk) {
                                System.err.println("[mic-demo] FAIL on");
                                Platform.exit();
                                return;
                            }
                            System.out.println("[mic-demo] PASS");
                            room.endMeeting();
                            waitUntil(() -> room.doneOverlay.isVisible(), 180000, () -> exitAfter(300));
                        });
                    });
                });
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                Platform.exit();
            }
        });
    }

    private static long countMinutesTxt() {
        Path dir = AppConfig.mediaDir().resolve("minutes");
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (var stream = Files.list(dir)) {
            return stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".txt"))
                    .count();
        } catch (Exception e) {
            return -1;
        }
    }

    private static void runRecordingManagerDemo() {
        loginDemo();
        App.showMain("dashboard");
        after(700, () -> {
            try {
                Meeting m = App.MEETING_SERVICE.startMeeting("独立录制开关与录制管理验收", App.getCurrentMember());
                App.openMeetingRoom(m, 5);
                after(2500, () -> {
                    MeetingRoomView room = (MeetingRoomView) App.getStage().getScene().getRoot();
                    boolean controlsOk = room.manualModeBox.getItems().size() == 3
                            && room.manualRecordBtn.getText().equals("开始独立录制")
                            && room.manualRecordBtn.isVisible();
                    System.out.println("[recording-demo] controlsOk=" + controlsOk
                            + " mode=" + room.manualModeBox.getValue());
                    if (!controlsOk) {
                        System.err.println("[recording-demo] FAIL controls");
                        Platform.exit();
                        return;
                    }
                    room.manualModeBox.setValue(MeetingRoomView.MODE_AUDIO);
                    room.startManualRecording();
                    after(3000, () -> {
                        room.manualRecordBtn.fire();
                        waitUntil(() -> !room.isManualBusy(), 30000, () -> {
                            var audioFile = App.RECORDING_SERVICE.listAll().stream()
                                    .filter(f -> f.name().startsWith("audio_") && f.sizeBytes() > 0)
                                    .findFirst().orElse(null);
                            boolean audioOk = audioFile != null;
                            System.out.println("[recording-demo] afterAudio audioOk=" + audioOk
                                    + (audioFile == null ? "" : " audioSize=" + audioFile.sizeBytes())
                                    + " status=" + room.manualStatusLabel.getText());
                            room.manualModeBox.setValue(MeetingRoomView.MODE_SCREEN);
                            room.startManualRecording();
                            after(3000, () -> {
                                room.manualRecordBtn.fire();
                                waitUntil(() -> !room.isManualBusy(), 30000, () -> {
                                    var videoFile = App.RECORDING_SERVICE.listAll().stream()
                                            .filter(f -> f.name().startsWith("video_screen_") && f.sizeBytes() > 0)
                                            .findFirst().orElse(null);
                                    boolean videoOk = videoFile != null;
                                    System.out.println("[recording-demo] afterVideo videoOk=" + videoOk
                                            + (videoFile == null ? "" : " videoSize=" + videoFile.sizeBytes())
                                            + " status=" + room.manualStatusLabel.getText());
                                    snapshot("14_recording_controls");
                                    room.endMeeting();
                                    waitUntil(() -> room.doneOverlay.isVisible(), 180000, () -> {
                                        App.showMain("recording");
                                        after(1000, () -> {
                                            MainView mv = (MainView) App.getStage().getScene().getRoot();
                                            RecordingView v = mv.recordingView;
                                            boolean listedAudio = v.items.stream()
                                                    .anyMatch(f -> f.name().startsWith("audio_") && f.sizeBytes() > 0);
                                            boolean listedVideo = v.items.stream()
                                                    .anyMatch(f -> f.name().startsWith("video_screen_") && f.sizeBytes() > 0);
                                            int before = v.items.size();
                                            snapshot("14_recording_manager");
                                            boolean deleteOk = false;
                                            try {
                                                if (audioFile != null) {
                                                    App.RECORDING_SERVICE.delete(audioFile);
                                                }
                                                if (videoFile != null) {
                                                    App.RECORDING_SERVICE.delete(videoFile);
                                                }
                                                v.reload();
                                                long remainAudio = v.items.stream()
                                                        .filter(f -> audioFile != null && f.name().equals(audioFile.name())).count();
                                                long remainVideo = v.items.stream()
                                                        .filter(f -> videoFile != null && f.name().equals(videoFile.name())).count();
                                                int removed = (audioFile == null ? 0 : 1) + (videoFile == null ? 0 : 1);
                                                deleteOk = v.items.size() == before - removed && remainAudio == 0 && remainVideo == 0;
                                            } catch (RuntimeException ex) {
                                                System.err.println("[recording-demo] delete failed: " + ex.getMessage());
                                            }
                                            boolean ok = controlsOk && audioOk && videoOk && listedAudio && listedVideo && deleteOk;
                                            System.out.println("[recording-demo] controlsOk=" + controlsOk
                                                    + " audioOk=" + audioOk + " videoOk=" + videoOk
                                                    + " listedAudio=" + listedAudio + " listedVideo=" + listedVideo
                                                    + " deleteOk=" + deleteOk + " ok=" + ok);
                                            if (!ok) {
                                                System.err.println("[recording-demo] FAIL");
                                            }
                                            exitAfter(300);
                                        });
                                    });
                                });
                            });
                        });
                    });
                });
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                Platform.exit();
            }
        });
    }

    private static void seedAsync() {
        Thread t = new Thread(() -> {
            try {
                Member m = ensureDemoUser();
                App.setCurrentMember(m);
                // 演示前重置为体验会员到期规则：如无订单则充值年会员
                var dao = new com.smartmeeting.dao.OrderDao();
                if (dao.findByMember(m.getId()).isEmpty()) {
                    m = App.MEMBER_SERVICE.recharge(m.getId(), MembershipPlan.YEAR, "微信支付");
                    App.setCurrentMember(m);
                }
                var minutes = App.MINUTES_SERVICE.listAll();
                boolean exists = minutes.stream().anyMatch(x -> x.getTitle().contains("样例录音"));
                if (!exists) {
                    Path wav = AppConfig.mediaDir().resolve("test").resolve("meeting_sample.wav");
                    App.MINUTES_SERVICE.importAudio(m, "智能会议系统项目例会（样例录音）", wav.toFile());
                }
                System.out.println("[seed] done, member=" + m.getName() + " end=" + m.getMemberEnd());
            } catch (Throwable e) {
                e.printStackTrace();
            }
            Platform.runLater(() -> {
                System.out.println("[seed] exit");
                Platform.exit();
            });
        }, "seed");
        t.setDaemon(true);
        t.start();
        after(120000, () -> {
            System.err.println("[seed] timeout");
            Platform.exit();
        });
    }

    /** 注册三名小组成员（已存在则忽略），并登录组长姚世雄。 */
    private static Member ensureDemoUser() {
        String[][] users = {
                {"姚世雄", "13800000001", "企业用户"},
                {"闫泽韬", "13800000002", "个人用户"},
                {"向标", "13800000003", "个人用户"}
        };
        for (String[] u : users) {
            try {
                App.MEMBER_SERVICE.register(u[0], u[1], u[2], "123456", "123456");
            } catch (RuntimeException ignored) {
                // 已存在
            }
        }
        Member m = App.MEMBER_SERVICE.login("姚世雄", "123456");
        App.setCurrentMember(m);
        return m;
    }

    static void loginDemo() {
        ensureDemoUser();
    }

    static void after(double ms, Runnable r) {
        PauseTransition p = new PauseTransition(Duration.millis(ms));
        p.setOnFinished(e -> {
            try {
                r.run();
            } catch (Throwable t) {
                t.printStackTrace();
                System.err.println("[DemoDriver] step failed, exit");
                Platform.exit();
            }
        });
        p.play();
    }

    static void exitAfter(double ms) {
        after(ms, () -> {
            System.out.println("[DemoDriver] exit");
            Platform.exit();
        });
    }

    static void waitUntil(BooleanSupplier cond, long timeoutMs, Runnable onSuccess) {
        long start = System.currentTimeMillis();
        Timeline tl = new Timeline();
        tl.getKeyFrames().add(new KeyFrame(Duration.millis(300), e -> {
            try {
                if (cond.getAsBoolean()) {
                    tl.stop();
                    after(300, onSuccess);
                } else if (System.currentTimeMillis() - start > timeoutMs) {
                    System.err.println("[DemoDriver] waitUntil timeout");
                    tl.stop();
                    Platform.exit();
                }
            } catch (Throwable t) {
                t.printStackTrace();
                Platform.exit();
            }
        }));
        tl.setCycleCount(Timeline.INDEFINITE);
        tl.play();
    }

    static void snapshot(String name) {
        try {
            WritableImage wi = App.getStage().getScene().snapshot(null);
            int w = (int) wi.getWidth();
            int h = (int) wi.getHeight();
            BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            PixelReader pr = wi.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    bi.setRGB(x, y, pr.getArgb(x, y));
                }
            }
            Path dir = shotsDir();
            Files.createDirectories(dir);
            File out = dir.resolve(name + ".png").toFile();
            ImageIO.write(bi, "png", out);
            System.out.println("[DemoDriver] snapshot -> " + out.getAbsolutePath());
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }
}