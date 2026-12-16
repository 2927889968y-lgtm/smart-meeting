package com.smartmeeting.entity;

import java.time.LocalDateTime;

/** 会议纪要实体，对应 minutes 表。 */
public class MeetingMinutes {
    private int id;
    private int meetingId;
    private String title;
    private String content;
    private LocalDateTime createTime;
    private LocalDateTime meetingTime;
    private String hostName;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getMeetingId() { return meetingId; }
    public void setMeetingId(int meetingId) { this.meetingId = meetingId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getMeetingTime() { return meetingTime; }
    public void setMeetingTime(LocalDateTime meetingTime) { this.meetingTime = meetingTime; }
    public String getHostName() { return hostName; }
    public void setHostName(String hostName) { this.hostName = hostName; }
}