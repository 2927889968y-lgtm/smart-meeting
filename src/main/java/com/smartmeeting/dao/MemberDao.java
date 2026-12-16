package com.smartmeeting.dao;

import com.smartmeeting.entity.Member;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 会员表数据访问对象。 */
public class MemberDao {

    public int insert(Member m) throws SQLException {
        String sql = "INSERT INTO member(name,password,phone,user_type,member_start,member_end,create_time) VALUES(?,?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, m.getName());
            ps.setString(2, m.getPassword());
            ps.setString(3, m.getPhone());
            ps.setString(4, m.getUserType());
            ps.setTimestamp(5, Timestamp.valueOf(m.getMemberStart()));
            ps.setTimestamp(6, Timestamp.valueOf(m.getMemberEnd()));
            ps.setTimestamp(7, Timestamp.valueOf(m.getCreateTime()));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    m.setId(rs.getInt(1));
                }
            }
            return m.getId();
        }
    }

    public Optional<Member> findByName(String name) throws SQLException {
        return findOne("SELECT * FROM member WHERE name=?", name);
    }

    public Optional<Member> findByPhone(String phone) throws SQLException {
        return findOne("SELECT * FROM member WHERE phone=?", phone);
    }

    public Optional<Member> findById(int id) throws SQLException {
        return findOne("SELECT * FROM member WHERE id=?", id);
    }

    /** 按会员名称或手机号查询（用于登录）。 */
    public Optional<Member> findByAccount(String account) throws SQLException {
        String sql = "SELECT * FROM member WHERE name=? OR phone=? LIMIT 1";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, account);
            ps.setString(2, account);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<Member> findAll() throws SQLException {
        List<Member> list = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM member ORDER BY id DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public void updateMembership(Member m) throws SQLException {
        String sql = "UPDATE member SET member_start=?, member_end=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(m.getMemberStart()));
            ps.setTimestamp(2, Timestamp.valueOf(m.getMemberEnd()));
            ps.setInt(3, m.getId());
            ps.executeUpdate();
        }
    }

    private Optional<Member> findOne(String sql, Object arg) throws SQLException {
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, arg);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private Member map(ResultSet rs) throws SQLException {
        Member m = new Member();
        m.setId(rs.getInt("id"));
        m.setName(rs.getString("name"));
        m.setPassword(rs.getString("password"));
        m.setPhone(rs.getString("phone"));
        m.setUserType(rs.getString("user_type"));
        m.setMemberStart(rs.getTimestamp("member_start").toLocalDateTime());
        m.setMemberEnd(rs.getTimestamp("member_end").toLocalDateTime());
        m.setCreateTime(rs.getTimestamp("create_time").toLocalDateTime());
        return m;
    }
}