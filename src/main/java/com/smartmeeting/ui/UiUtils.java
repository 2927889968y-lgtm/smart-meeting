package com.smartmeeting.ui;

import javafx.scene.Node;
import javafx.scene.control.Label;

/** 界面小工具。 */
public final class UiUtils {
    private UiUtils() {
    }

    public static Label label(String text, String... classes) {
        Label l = new Label(text);
        l.getStyleClass().addAll(classes);
        return l;
    }

    public static Label labelWrap(String text, String... classes) {
        Label l = label(text, classes);
        l.setWrapText(true);
        return l;
    }

    public static void setError(Label label, String msg) {
        label.getStyleClass().remove("msg-success");
        if (!label.getStyleClass().contains("msg-error")) {
            label.getStyleClass().add("msg-error");
        }
        label.setText(msg == null ? "" : msg);
    }

    public static void setSuccess(Label label, String msg) {
        label.getStyleClass().remove("msg-error");
        if (!label.getStyleClass().contains("msg-success")) {
            label.getStyleClass().add("msg-success");
        }
        label.setText(msg == null ? "" : msg);
    }

    public static void setVisible(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}