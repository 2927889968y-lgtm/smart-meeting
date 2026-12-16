package com.smartmeeting.service;

import com.smartmeeting.dao.MeetingDao;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.Member;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/** 会议业务：开始会议、结束会议并保存录制文件信息。 */
public class MeetingService {

    private final MeetingDao meetingDao = new MeetingDao();

    public Meeting startMeeting(String title, Member host) {
        title = title == null ? "" : title.trim();
        if (title.isEmpty()) {
            throw new BusinessException("会议主题不能为空");
        }
        if (title.length() > 100) {
            throw new BusinessException("会议主题不能超过100个字符");
        }
        if (host == null) {
            throw new BusinessException("请先登录");
        }
        try {
            Meeting m = new Meeting();
            m.setTitle(title);
            m.setHostId(host.getId());
            m.setHostName(host.getName());
            m.setStartTime(LocalDateTime.now().withNano(0));
            m.setStatus("进行中");
            meetingDao.insert(m);
            return m;
        } catch (SQLException e) {
            throw new BusinessException("创建会议失败：" + e.getMessage());
        }
    }

    public Meeting endMeeting(Meeting m, int durationSec, String videoPath, String screenPath, String audioPath) {
        try {
            m.setEndTime(LocalDateTime.now().withNano(0));
            m.setStatus("已结束");
            m.setDurationSec(Math.max(durationSec, 0));
            m.setVideoPath(videoPath);
            m.setScreenPath(screenPath);
            m.setAudioPath(audioPath);
            meetingDao.updateEnd(m);
            return meetingDao.findById(m.getId()).orElse(m);
        } catch (SQLException e) {
            throw new BusinessException("结束会议失败：" + e.getMessage());
        }
    }

    public List<Meeting> listByHost(int hostId) {
        try {
            return meetingDao.findByHost(hostId);
        } catch (SQLException e) {
            throw new BusinessException("查询会议列表失败：" + e.getMessage());
        }
    }

    public Meeting findById(int id) {
        try {
            return meetingDao.findById(id).orElse(null);
        } catch (SQLException e) {
            throw new BusinessException("查询会议失败：" + e.getMessage());
        }
    }
}