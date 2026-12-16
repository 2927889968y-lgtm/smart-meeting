package com.smartmeeting.dao;

import com.smartmeeting.entity.Meeting;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 会议表数据访问对象。 */
public class MeetingDao {

    public int insert(Meeting m) throws SQLException {
        String sql = "INSERT INTO meeting(title,host_id,host_name,start_time,end_time,status,video_path,screen_path,audio_path,duration_sec) VALUES(?,?,?,?,?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, m.getTitle());
            ps.setInt(2, m.getHostId());
            ps.setString(3, m.getHostName());
            ps.setTimestamp(4, Timestamp.valueOf(m.getStartTime()));
            ps.setNull(5, Types.TIMESTAMP);
            ps.setString(6, m.getStatus());
            ps.setNull(7, Types.VARCHAR);
            ps.setNull(8, Types.VARCHAR);
            ps.setNull(9, Types.VARCHAR);
            ps.setInt(10, 0);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    m.setId(rs.getInt(1));
                }
            }
            return m.getId();
        }
    }

    public void updateEnd(Meeting m) throws SQLException {
        String sql = "UPDATE meeting SET end_time=?, status=?, video_path=?, screen_path=?, audio_path=?, duration_sec=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(m.getEndTime()));
            ps.setString(2, m.getStatus());
            ps.setString(3, m.getVideoPath());
            ps.setString(4, m.getScreenPath());
            ps.setString(5, m.getAudioPath());
            ps.setInt(6, m.getDurationSec());
            ps.setInt(7, m.getId());
            ps.executeUpdate();
        }
    }

    public Optional<Meeting> findById(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM meeting WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /** 查询某会员的会议，按开始时间倒序。 */
    public List<Meeting> findByHost(int hostId) throws SQLException {
        List<Meeting> list = new ArrayList<>();
        String sql = "SELECT * FROM meeting WHERE host_id=? ORDER BY start_time DESC";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, hostId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    private Meeting map(ResultSet rs) throws SQLException {
        Meeting m = new Meeting();
        m.setId(rs.getInt("id"));
        m.setTitle(rs.getString("title"));
        m.setHostId(rs.getInt("host_id"));
        m.setHostName(rs.getString("host_name"));
        m.setStartTime(rs.getTimestamp("start_time").toLocalDateTime());
        Timestamp et = rs.getTimestamp("end_time");
        if (et != null) {
            m.setEndTime(et.toLocalDateTime());
        }
        m.setStatus(rs.getString("status"));
        m.setVideoPath(rs.getString("video_path"));
        m.setScreenPath(rs.getString("screen_path"));
        m.setAudioPath(rs.getString("audio_path"));
        m.setDurationSec(rs.getInt("duration_sec"));
        return m;
    }
}