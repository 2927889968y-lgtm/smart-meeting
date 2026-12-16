package com.smartmeeting.entity;

import java.time.LocalDateTime;

/** 会议实体，对应 meeting 表。 */
public class Meeting {
    private int id;
    private String title;
    private int hostId;
    private String hostName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;
    private String videoPath;
    private String screenPath;
    private String audioPath;
    private int durationSec;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public int getHostId() { return hostId; }
    public void setHostId(int hostId) { this.hostId = hostId; }
    public String getHostName() { return hostName; }
    public void setHostName(String hostName) { this.hostName = hostName; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVideoPath() { return videoPath; }
    public void setVideoPath(String videoPath) { this.videoPath = videoPath; }
    public String getScreenPath() { return screenPath; }
    public void setScreenPath(String screenPath) { this.screenPath = screenPath; }
    public String getAudioPath() { return audioPath; }
    public void setAudioPath(String audioPath) { this.audioPath = audioPath; }
    public int getDurationSec() { return durationSec; }
    public void setDurationSec(int durationSec) { this.durationSec = durationSec; }
}