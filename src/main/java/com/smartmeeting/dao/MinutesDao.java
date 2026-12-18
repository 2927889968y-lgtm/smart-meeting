package com.smartmeeting.dao;

import com.smartmeeting.entity.MeetingMinutes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 会议纪要表数据访问对象。 */
public class MinutesDao {

    public int insert(MeetingMinutes m) throws SQLException {
        String sql = "INSERT INTO minutes(meeting_id,title,content,create_time) VALUES(?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, m.getMeetingId());
            ps.setString(2, m.getTitle());
            ps.setString(3, m.getContent());
            ps.setTimestamp(4, Timestamp.valueOf(m.getCreateTime()));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    m.setId(rs.getInt(1));
                }
            }
            return m.getId();
        }
    }

    /** 根据关键字模糊查询纪要标题或正文，按生成时间倒序。 */
    public List<MeetingMinutes> searchByKeyword(String keyword) throws SQLException {
        List<MeetingMinutes> list = new ArrayList<>();
        String sql = "SELECT mi.*, m.start_time, m.host_name FROM minutes mi LEFT JOIN meeting m ON mi.meeting_id=m.id "
                + "WHERE mi.title LIKE ? OR mi.content LIKE ? ORDER BY mi.create_time DESC";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            // 转义 LIKE 通配符，保证用户输入的关键字按字面量匹配（% 与 _ 不作为通配符）
            String escaped = keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            String like = "%" + escaped + "%";
            ps.setString(1, like);
            ps.setString(2, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public List<MeetingMinutes> findAll() throws SQLException {
        return searchByKeyword("");
    }

    /** 清空会议纪要表，返回被删除的记录数。 */
    public int deleteAll() throws SQLException {
        try (Connection c = DBUtil.getConnection(); Statement st = c.createStatement()) {
            return st.executeUpdate("DELETE FROM minutes");
        }
    }

    public Optional<MeetingMinutes> findByMeetingId(int meetingId) throws SQLException {
        String sql = "SELECT mi.*, m.start_time, m.host_name FROM minutes mi LEFT JOIN meeting m ON mi.meeting_id=m.id WHERE mi.meeting_id=? ORDER BY mi.id DESC LIMIT 1";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, meetingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private MeetingMinutes map(ResultSet rs) throws SQLException {
        MeetingMinutes m = new MeetingMinutes();
        m.setId(rs.getInt("id"));
        m.setMeetingId(rs.getInt("meeting_id"));
        m.setTitle(rs.getString("title"));
        m.setContent(rs.getString("content"));
        m.setCreateTime(rs.getTimestamp("create_time").toLocalDateTime());
        Timestamp st = rs.getTimestamp("start_time");
        if (st != null) {
            m.setMeetingTime(st.toLocalDateTime());
        }
        m.setHostName(rs.getString("host_name"));
        return m;
    }
}