package com.smartmeeting.dao;

import com.smartmeeting.entity.RechargeOrder;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/** 充值订单表数据访问对象。 */
public class OrderDao {

    public int insert(RechargeOrder o) throws SQLException {
        String sql = "INSERT INTO recharge_order(member_id,plan_code,plan_name,days,amount,pay_method,pay_time,status) VALUES(?,?,?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, o.getMemberId());
            ps.setString(2, o.getPlanCode());
            ps.setString(3, o.getPlanName());
            ps.setInt(4, o.getDays());
            ps.setDouble(5, o.getAmount());
            ps.setString(6, o.getPayMethod());
            ps.setTimestamp(7, Timestamp.valueOf(o.getPayTime()));
            ps.setString(8, o.getStatus());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    o.setId(rs.getInt(1));
                }
            }
            return o.getId();
        }
    }

    public List<RechargeOrder> findByMember(int memberId) throws SQLException {
        List<RechargeOrder> list = new ArrayList<>();
        String sql = "SELECT * FROM recharge_order WHERE member_id=? ORDER BY pay_time DESC";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    RechargeOrder o = new RechargeOrder();
                    o.setId(rs.getInt("id"));
                    o.setMemberId(rs.getInt("member_id"));
                    o.setPlanCode(rs.getString("plan_code"));
                    o.setPlanName(rs.getString("plan_name"));
                    o.setDays(rs.getInt("days"));
                    o.setAmount(rs.getDouble("amount"));
                    o.setPayMethod(rs.getString("pay_method"));
                    o.setPayTime(rs.getTimestamp("pay_time").toLocalDateTime());
                    o.setStatus(rs.getString("status"));
                    list.add(o);
                }
            }
        }
        return list;
    }
}