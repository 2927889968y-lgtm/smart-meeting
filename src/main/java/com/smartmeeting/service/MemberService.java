package com.smartmeeting.service;

import com.smartmeeting.dao.MemberDao;
import com.smartmeeting.dao.OrderDao;
import com.smartmeeting.entity.Member;
import com.smartmeeting.entity.MembershipPlan;
import com.smartmeeting.entity.RechargeOrder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 会员业务：注册、登录、会员充值。
 */
public class MemberService {

    /** 新注册用户赠送的体验会员天数。 */
    public static final int TRIAL_DAYS = 7;
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern NAME = Pattern.compile("^[\\u4e00-\\u9fa5A-Za-z0-9_]{2,20}$");

    private final MemberDao memberDao = new MemberDao();
    private final OrderDao orderDao = new OrderDao();

    /**
     * 会员注册：将会员名称、联系方式、用户类型、会员开始/结束时间、创建时间写入数据库。
     * 会员开始时间=注册时刻，结束时间=注册时刻+7天体验期。
     */
    public Member register(String name, String phone, String userType,
                           String password, String confirmPassword) {
        name = name == null ? "" : name.trim();
        phone = phone == null ? "" : phone.trim();
        userType = userType == null ? "" : userType.trim();
        if (!NAME.matcher(name).matches()) {
            throw new BusinessException("会员名称需为2-20位中文、字母、数字或下划线");
        }
        if (!PHONE.matcher(phone).matches()) {
            throw new BusinessException("请输入正确的11位手机号作为联系方式");
        }
        if (!"个人用户".equals(userType) && !"企业用户".equals(userType)) {
            throw new BusinessException("请选择用户类型（个人用户/企业用户）");
        }
        if (password == null || password.length() < 6) {
            throw new BusinessException("密码长度不能少于6位");
        }
        if (!password.equals(confirmPassword)) {
            throw new BusinessException("两次输入的密码不一致");
        }
        try {
            if (memberDao.findByName(name).isPresent()) {
                throw new BusinessException("会员名称已被注册");
            }
            if (memberDao.findByPhone(phone).isPresent()) {
                throw new BusinessException("该手机号已被注册");
            }
            LocalDateTime now = LocalDateTime.now().withNano(0);
            Member m = new Member(name, hash(password), phone, userType, now, now.plusDays(TRIAL_DAYS), now);
            memberDao.insert(m);
            return m;
        } catch (SQLException e) {
            throw new BusinessException("注册失败，数据库异常：" + e.getMessage());
        }
    }

    /** 登录：支持会员名称或手机号作为账号。 */
    public Member login(String account, String password) {
        account = account == null ? "" : account.trim();
        if (account.isEmpty() || password == null || password.isEmpty()) {
            throw new BusinessException("请输入账号和密码");
        }
        try {
            Member m = memberDao.findByAccount(account)
                    .orElseThrow(() -> new BusinessException("账号或密码错误"));
            if (!hash(password).equals(m.getPassword())) {
                throw new BusinessException("账号或密码错误");
            }
            return m;
        } catch (SQLException e) {
            throw new BusinessException("登录失败，数据库异常：" + e.getMessage());
        }
    }

    /**
     * 会员充值：月会员30天 / 季度会员90天 / 年会员120天。
     * 若当前会员仍在有效期内，新的到期时间在原到期时间上顺延；否则从当前时间起算。
     */
    public Member recharge(int memberId, MembershipPlan plan, String payMethod) {
        if (plan == null) {
            throw new BusinessException("请选择充值套餐");
        }
        if (payMethod == null || payMethod.isBlank()) {
            throw new BusinessException("请选择支付方式");
        }
        try {
            Member m = memberDao.findById(memberId)
                    .orElseThrow(() -> new BusinessException("会员不存在"));
            LocalDateTime now = LocalDateTime.now().withNano(0);
            LocalDateTime base = m.getMemberEnd() != null && m.getMemberEnd().isAfter(now) ? m.getMemberEnd() : now;
            m.setMemberEnd(base.plusDays(plan.getDays()));

            RechargeOrder order = new RechargeOrder();
            order.setMemberId(memberId);
            order.setPlanCode(plan.getCode());
            order.setPlanName(plan.getDisplayName());
            order.setDays(plan.getDays());
            order.setAmount(plan.getPrice());
            order.setPayMethod(payMethod);
            order.setPayTime(now);
            order.setStatus("已支付");
            orderDao.insert(order);
            memberDao.updateMembership(m);
            return m;
        } catch (SQLException e) {
            throw new BusinessException("充值失败，数据库异常：" + e.getMessage());
        }
    }

    public Member refresh(int memberId) {
        try {
            return memberDao.findById(memberId).orElse(null);
        } catch (SQLException e) {
            throw new BusinessException("刷新会员信息失败：" + e.getMessage());
        }
    }

    public static String hash(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}