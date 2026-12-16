package com.smartmeeting.entity;

import java.time.LocalDateTime;

/** 会员实体，对应 member 表。 */
public class Member {
    private int id;
    private String name;
    private String password;
    private String phone;
    private String userType;
    private LocalDateTime memberStart;
    private LocalDateTime memberEnd;
    private LocalDateTime createTime;

    public Member() {
    }

    public Member(String name, String password, String phone, String userType,
                  LocalDateTime memberStart, LocalDateTime memberEnd, LocalDateTime createTime) {
        this.name = name;
        this.password = password;
        this.phone = phone;
        this.userType = userType;
        this.memberStart = memberStart;
        this.memberEnd = memberEnd;
        this.createTime = createTime;
    }

    /** 当前是否为有效会员（未过期）。 */
    public boolean isActive() {
        return memberEnd != null && memberEnd.isAfter(LocalDateTime.now());
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getUserType() { return userType; }
    public void setUserType(String userType) { this.userType = userType; }
    public LocalDateTime getMemberStart() { return memberStart; }
    public void setMemberStart(LocalDateTime memberStart) { this.memberStart = memberStart; }
    public LocalDateTime getMemberEnd() { return memberEnd; }
    public void setMemberEnd(LocalDateTime memberEnd) { this.memberEnd = memberEnd; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}