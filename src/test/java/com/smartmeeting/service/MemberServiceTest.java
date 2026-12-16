package com.smartmeeting.service;

import com.smartmeeting.config.AppConfig;
import com.smartmeeting.dao.DBUtil;
import com.smartmeeting.dao.MemberDao;
import com.smartmeeting.dao.OrderDao;
import com.smartmeeting.entity.Member;
import com.smartmeeting.entity.MembershipPlan;
import com.smartmeeting.entity.RechargeOrder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 会员注册、登录、充值功能测试（集成 MySQL）。 */
class MemberServiceTest {

    private static final MemberService service = new MemberService();
    private static final MemberDao memberDao = new MemberDao();
    private static final OrderDao orderDao = new OrderDao();
    private static int seq = 0;

    @BeforeAll
    static void init() {
        AppConfig.load();
        DBUtil.initSchema();
    }

    private static synchronized int nextId() {
        return ++seq + (int) (System.currentTimeMillis() % 100000);
    }

    private Member newMember() {
        int n = nextId();
        String phone = "139" + String.format("%08d", n % 100000000);
        return service.register("测试员" + n, phone, "个人用户", "123456", "123456");
    }

    @Test
    void register_Success_WritesAllRequiredFieldsToDatabase() throws Exception {
        int n = nextId();
        String name = "测试用户" + n;
        String phone = "158" + String.format("%08d", n % 100000000);
        LocalDateTime before = LocalDateTime.now().withNano(0);
        Member m = service.register(name, phone, "企业用户", "abc123", "abc123");
        assertTrue(m.getId() > 0, "应生成主键");
        assertNotNull(m.getCreateTime(), "创建时间应写入");
        assertEquals(m.getMemberStart().plusDays(7), m.getMemberEnd(), "体验会员应为7天");
        assertFalse(m.getMemberStart().isBefore(before), "会员开始时间应为注册时刻");

        Member db = memberDao.findById(m.getId()).orElseThrow();
        assertEquals(name, db.getName());
        assertEquals(phone, db.getPhone());
        assertEquals("企业用户", db.getUserType());
        assertEquals(m.getMemberStart(), db.getMemberStart());
        assertEquals(m.getMemberEnd(), db.getMemberEnd());
        assertEquals(m.getCreateTime(), db.getCreateTime());
        assertNotEquals("abc123", db.getPassword(), "密码不应明文存储");
    }

    @Test
    void register_DuplicateNameOrPhone_Rejected() {
        Member m = newMember();
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.register(m.getName(), "15700000001", "个人用户", "123456", "123456"));
        assertTrue(e1.getMessage().contains("名称"));
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.register("另一个用户" + nextId(), m.getPhone(), "个人用户", "123456", "123456"));
        assertTrue(e2.getMessage().contains("手机号"));
    }

    @Test
    void register_InvalidInput_Rejected() {
        assertThrows(BusinessException.class, () -> service.register("a", "15600000002", "个人用户", "123456", "123456"));
        assertThrows(BusinessException.class, () -> service.register("合法名称甲", "12345", "个人用户", "123456", "123456"));
        assertThrows(BusinessException.class, () -> service.register("合法名称乙", "15600000003", "非法类型", "123456", "123456"));
        assertThrows(BusinessException.class, () -> service.register("合法名称丙", "15600000004", "个人用户", "12345", "12345"));
        assertThrows(BusinessException.class, () -> service.register("合法名称丁", "15600000005", "个人用户", "123456", "654321"));
    }

    @Test
    void login_ByNameOrPhone_Success_AndWrongPasswordRejected() {
        Member m = newMember();
        assertEquals(m.getId(), service.login(m.getName(), "123456").getId());
        assertEquals(m.getId(), service.login(m.getPhone(), "123456").getId());
        BusinessException e = assertThrows(BusinessException.class, () -> service.login(m.getName(), "wrong-password"));
        assertTrue(e.getMessage().contains("账号或密码错误"));
        assertThrows(BusinessException.class, () -> service.login("", ""));
    }

    @Test
    void recharge_Month_ExtendsFromCurrentExpiry() throws Exception {
        Member m = newMember();
        LocalDateTime oldEnd = m.getMemberEnd();
        Member updated = service.recharge(m.getId(), MembershipPlan.MONTH, "微信支付");
        assertEquals(oldEnd.plusDays(30), updated.getMemberEnd(), "月会员应在原到期时间上顺延30天");
        Member db = memberDao.findById(m.getId()).orElseThrow();
        assertEquals(updated.getMemberEnd(), db.getMemberEnd());
        List<RechargeOrder> orders = orderDao.findByMember(m.getId());
        assertEquals(1, orders.size());
        assertEquals("月会员", orders.get(0).getPlanName());
        assertEquals(30, orders.get(0).getDays());
        assertEquals(30.00, orders.get(0).getAmount(), 0.001);
        assertEquals("已支付", orders.get(0).getStatus());
    }

    @Test
    void recharge_QuarterAndYear_DaysAre90And120() {
        Member m1 = newMember();
        Member u1 = service.recharge(m1.getId(), MembershipPlan.QUARTER, "支付宝");
        assertEquals(m1.getMemberEnd().plusDays(90), u1.getMemberEnd());
        Member m2 = newMember();
        Member u2 = service.recharge(m2.getId(), MembershipPlan.YEAR, "银行卡");
        assertEquals(m2.getMemberEnd().plusDays(120), u2.getMemberEnd(), "年会员按实训要求为120天");
    }

    @Test
    void recharge_ExpiredMember_ExtendsFromNow() throws Exception {
        Member m = newMember();
        m.setMemberEnd(LocalDateTime.now().minusDays(3).withNano(0));
        memberDao.updateMembership(m);
        LocalDateTime before = LocalDateTime.now();
        Member updated = service.recharge(m.getId(), MembershipPlan.MONTH, "支付宝");
        LocalDateTime after = LocalDateTime.now();
        assertFalse(updated.getMemberEnd().isBefore(before.plusDays(30).minusSeconds(1)), "过期会员应从当前时间起算");
        assertFalse(updated.getMemberEnd().isAfter(after.plusDays(30).plusSeconds(1)));
    }

    @Test
    void recharge_InvalidPlanOrPayMethod_Rejected() {
        Member m = newMember();
        assertThrows(BusinessException.class, () -> service.recharge(m.getId(), null, "微信支付"));
        assertThrows(BusinessException.class, () -> service.recharge(m.getId(), MembershipPlan.MONTH, " "));
        assertThrows(BusinessException.class, () -> service.recharge(99999999, MembershipPlan.MONTH, "微信支付"));
    }
}