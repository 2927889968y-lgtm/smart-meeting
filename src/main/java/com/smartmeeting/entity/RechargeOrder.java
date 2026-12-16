package com.smartmeeting.entity;

import java.time.LocalDateTime;

/** 充值订单实体，对应 recharge_order 表。 */
public class RechargeOrder {
    private int id;
    private int memberId;
    private String planCode;
    private String planName;
    private int days;
    private double amount;
    private String payMethod;
    private LocalDateTime payTime;
    private String status;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getMemberId() { return memberId; }
    public void setMemberId(int memberId) { this.memberId = memberId; }
    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public int getDays() { return days; }
    public void setDays(int days) { this.days = days; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public String getPayMethod() { return payMethod; }
    public void setPayMethod(String payMethod) { this.payMethod = payMethod; }
    public LocalDateTime getPayTime() { return payTime; }
    public void setPayTime(LocalDateTime payTime) { this.payTime = payTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}