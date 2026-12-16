package com.smartmeeting.entity;

/**
 * 会员充值套餐枚举。
 * 按月会员30天、季度会员90天、年会员120天（按实训要求设定）。
 */
public enum MembershipPlan {
    MONTH("MONTH", "月会员", 30, 30.00),
    QUARTER("QUARTER", "季度会员", 90, 88.00),
    YEAR("YEAR", "年会员", 120, 128.00);

    private final String code;
    private final String displayName;
    private final int days;
    private final double price;

    MembershipPlan(String code, String displayName, int days, double price) {
        this.code = code;
        this.displayName = displayName;
        this.days = days;
        this.price = price;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
    public int getDays() { return days; }
    public double getPrice() { return price; }

    public static MembershipPlan fromCode(String code) {
        for (MembershipPlan p : values()) {
            if (p.code.equalsIgnoreCase(code)) {
                return p;
            }
        }
        throw new IllegalArgumentException("未知会员套餐: " + code);
    }
}