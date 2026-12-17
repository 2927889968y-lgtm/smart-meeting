package com.smartmeeting.ui;

import com.smartmeeting.App;
import com.smartmeeting.entity.Member;
import com.smartmeeting.entity.MembershipPlan;
import com.smartmeeting.entity.RechargeOrder;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 会员中心：展示会员信息、会员充值（月/季/年）与充值订单。 */
public class MemberView extends StackPane {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    final Label nameLabel = new Label();
    final Label typeLabel = new Label();
    final Label phoneLabel = new Label();
    final Label startLabel = new Label();
    final Label endLabel = new Label();
    final Label remainLabel = new Label();
    final Label statusBadge = new Label();
    final Label toastLabel = new Label();

    final Map<MembershipPlan, VBox> planCards = new EnumMap<>(MembershipPlan.class);
    final Map<MembershipPlan, Button> planButtons = new EnumMap<>(MembershipPlan.class);
    MembershipPlan selectedPlan;

    final VBox payOverlay = new VBox();
    final Label payPlanLabel = new Label();
    final Label payAmountLabel = new Label();
    final ToggleGroup payGroup = new ToggleGroup();
    final Button confirmPayBtn = new Button("确认支付");
    final Button cancelPayBtn = new Button("取消");
    final Label payMsgLabel = new Label();

    final ObservableList<RechargeOrder> orders = FXCollections.observableArrayList();
    final TableView<RechargeOrder> orderTable = new TableView<>();
    private Runnable onMemberChanged;

    public MemberView() {
        getChildren().add(buildBase());
        buildPayOverlay();
        UiUtils.setVisible(payOverlay, false);
        getChildren().add(payOverlay);
        refreshMember();
        reloadOrders();
    }

    public void setOnMemberChanged(Runnable onMemberChanged) {
        this.onMemberChanged = onMemberChanged;
    }

    private VBox buildBase() {
        VBox base = new VBox(16);
        Label title = UiUtils.label("会员中心", "page-title");
        Label sub = UiUtils.label("在线充值即时生效，月会员 30 天、季度会员 90 天、年会员 120 天", "page-sub");

        // 会员信息卡
        nameLabel.getStyleClass().add("page-title");
        typeLabel.getStyleClass().add("badge");
        statusBadge.getStyleClass().add("badge");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox nameRow = new HBox(12, nameLabel, typeLabel, sp, statusBadge);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        phoneLabel.getStyleClass().add("muted");
        startLabel.getStyleClass().add("muted");
        endLabel.getStyleClass().add("muted");
        remainLabel.getStyleClass().add("muted");
        HBox info1 = new HBox(28, phoneLabel, startLabel);
        HBox info2 = new HBox(28, endLabel, remainLabel);
        VBox infoCard = new VBox(8, nameRow, info1, info2);
        infoCard.getStyleClass().add("card");

        // 套餐卡片
        HBox plans = new HBox(16);
        for (MembershipPlan p : MembershipPlan.values()) {
            VBox card = buildPlanCard(p);
            HBox.setHgrow(card, Priority.ALWAYS);
            plans.getChildren().add(card);
        }

        // 充值记录
        Label orderTitle = UiUtils.label("充值记录", "card-title");
        TableColumn<RechargeOrder, String> c1 = new TableColumn<>("套餐");
        c1.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPlanName()));
        TableColumn<RechargeOrder, String> c2 = new TableColumn<>("天数");
        c2.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getDays() + " 天"));
        TableColumn<RechargeOrder, String> c3 = new TableColumn<>("金额");
        c3.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.format("¥%.2f", c.getValue().getAmount())));
        TableColumn<RechargeOrder, String> c4 = new TableColumn<>("支付方式");
        c4.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPayMethod()));
        TableColumn<RechargeOrder, String> c5 = new TableColumn<>("支付时间");
        c5.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPayTime().format(FMT)));
        TableColumn<RechargeOrder, String> c6 = new TableColumn<>("状态");
        c6.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        orderTable.getColumns().addAll(List.of(c1, c2, c3, c4, c5, c6));
        orderTable.setItems(orders);
        orderTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        orderTable.setPrefHeight(170);
        orderTable.setPlaceholder(new Label("暂无充值记录"));
        toastLabel.setMinHeight(20);
        VBox orderCard = new VBox(10, orderTitle, orderTable);
        orderCard.getStyleClass().add("card");
        orderCard.setPadding(new Insets(16));

        base.getChildren().addAll(title, sub, infoCard, plans, toastLabel, orderCard);
        VBox.setVgrow(orderCard, Priority.ALWAYS);
        return base;
    }

    private VBox buildPlanCard(MembershipPlan p) {
        VBox card = new VBox(8);
        card.getStyleClass().add("plan-card");
        Label name = UiUtils.label(p.getDisplayName(), "plan-name");
        Label days = UiUtils.label("会员有效期 " + p.getDays() + " 天", "plan-days");
        Label price = UiUtils.label(String.format("¥%.2f", p.getPrice()), "plan-price");
        Label unit = UiUtils.label("在线支付 · 即时到账", "plan-days");
        String extra = switch (p) {
            case MONTH -> "适合短期项目冲刺";
            case QUARTER -> "适合课程实训周期";
            case YEAR -> "适合长期团队协作";
        };
        Label desc = UiUtils.label(extra, "muted");
        Button btn = new Button("立即开通");
        btn.getStyleClass().add("primary-btn");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setOnAction(e -> openPayment(p));
        planCards.put(p, card);
        planButtons.put(p, btn);
        card.getChildren().addAll(name, days, price, unit, desc, btn);
        return card;
    }

    private void buildPayOverlay() {
        payOverlay.getStyleClass().add("overlay-dim");
        payOverlay.setAlignment(Pos.CENTER);
        VBox card = new VBox(12);
        card.getStyleClass().add("overlay-card");
        card.setPrefWidth(440);
        card.setMaxWidth(440);
        Label t = UiUtils.label("订单支付（模拟在线支付）", "form-title");
        payPlanLabel.getStyleClass().add("muted");
        payAmountLabel.getStyleClass().add("plan-price");
        Label pm = UiUtils.label("请选择支付方式", "caption");
        HBox methods = new HBox(14);
        for (String m : List.of("微信支付", "支付宝", "银行卡")) {
            RadioButton rb = new RadioButton(m);
            rb.getStyleClass().add("radio-btn");
            rb.setToggleGroup(payGroup);
            rb.setUserData(m);
            methods.getChildren().add(rb);
        }
        ((RadioButton) payGroup.getToggles().get(0)).setSelected(true);
        payMsgLabel.setMinHeight(18);
        payMsgLabel.setWrapText(true);
        confirmPayBtn.getStyleClass().add("primary-btn");
        cancelPayBtn.getStyleClass().add("ghost-btn");
        confirmPayBtn.setOnAction(e -> doPay());
        cancelPayBtn.setOnAction(e -> UiUtils.setVisible(payOverlay, false));
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox btns = new HBox(10, sp, cancelPayBtn, confirmPayBtn);
        card.getChildren().addAll(t, payPlanLabel, payAmountLabel, pm, methods, payMsgLabel, btns);
        payOverlay.getChildren().add(card);
    }

    void openPayment(MembershipPlan p) {
        selectedPlan = p;
        payPlanLabel.setText("充值套餐：" + p.getDisplayName() + "（" + p.getDays() + " 天）");
        payAmountLabel.setText(String.format("应付金额：¥%.2f", p.getPrice()));
        payMsgLabel.setText("");
        payMsgLabel.getStyleClass().removeAll("msg-error", "msg-success");
        UiUtils.setVisible(payOverlay, true);
    }

    void doPay() {
        if (selectedPlan == null) {
            UiUtils.setError(payMsgLabel, "请选择充值套餐");
            return;
        }
        RadioButton rb = (RadioButton) payGroup.getSelectedToggle();
        if (rb == null) {
            UiUtils.setError(payMsgLabel, "请选择支付方式");
            return;
        }
        try {
            String method = (String) rb.getUserData();
            Member updated = App.MEMBER_SERVICE.recharge(App.getCurrentMember().getId(), selectedPlan, method);
            App.setCurrentMember(updated);
            UiUtils.setVisible(payOverlay, false);
            refreshMember();
            reloadOrders();
            if (onMemberChanged != null) {
                onMemberChanged.run();
            }
            UiUtils.setSuccess(toastLabel, "充值成功！「" + selectedPlan.getDisplayName() + "」" + selectedPlan.getDays()
                    + " 天已到账，会员有效期延长至 " + updated.getMemberEnd().format(FMT));
        } catch (RuntimeException ex) {
            UiUtils.setError(payMsgLabel, ex.getMessage());
        }
    }

    void refreshMember() {
        Member m = App.getCurrentMember();
        if (m == null) {
            return;
        }
        nameLabel.setText(m.getName());
        typeLabel.setText(m.getUserType());
        phoneLabel.setText("联系方式：" + m.getPhone());
        startLabel.setText("会员开始：" + m.getMemberStart().format(FMT));
        endLabel.setText("会员到期：" + m.getMemberEnd().format(FMT));
        LocalDateTime now = LocalDateTime.now();
        if (m.isActive()) {
            long left = Duration.between(now, m.getMemberEnd()).toDays();
            long hours = Duration.between(now, m.getMemberEnd()).toHours() % 24;
            remainLabel.setText("剩余有效期：" + left + " 天 " + hours + " 小时");
            statusBadge.setText("● 会员有效");
            statusBadge.getStyleClass().remove("badge-expired");
        } else {
            remainLabel.setText("会员已过期，请及时充值");
            statusBadge.setText("● 会员已过期");
            if (!statusBadge.getStyleClass().contains("badge-expired")) {
                statusBadge.getStyleClass().add("badge-expired");
            }
        }
    }

    void reloadOrders() {
        try {
            if (App.getCurrentMember() != null) {
                orders.setAll(new com.smartmeeting.dao.OrderDao().findByMember(App.getCurrentMember().getId()));
            }
        } catch (Exception e) {
            UiUtils.setError(toastLabel, "加载充值记录失败：" + e.getMessage());
        }
    }
}