package com.smartmeeting.service;

import com.smartmeeting.config.AppConfig;
import com.smartmeeting.dao.DBUtil;
import com.smartmeeting.dao.MeetingDao;
import com.smartmeeting.dao.MinutesDao;
import com.smartmeeting.entity.Meeting;
import com.smartmeeting.entity.MeetingMinutes;
import com.smartmeeting.entity.Member;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 会议模块与会议纪要查询测试（集成 MySQL）。 */
class MinutesServiceTest {

    private static final MinutesService service = new MinutesService();
    private static final MeetingService meetingService = new MeetingService();
    private static final MinutesDao minutesDao = new MinutesDao();
    private static final MeetingDao meetingDao = new MeetingDao();

    @BeforeAll
    static void init() {
        AppConfig.load();
        DBUtil.initSchema();
    }

    private static Member host() {
        Member m = new Member();
        m.setId(1);
        m.setName("姚世雄");
        return m;
    }

    private int insertMinutes(String title, String content) throws Exception {
        MeetingMinutes mm = new MeetingMinutes();
        mm.setMeetingId(0);
        mm.setTitle(title);
        mm.setContent(content);
        mm.setCreateTime(LocalDateTime.now().withNano(0));
        return minutesDao.insert(mm);
    }

    @Test
    void startMeeting_BlankTitle_Rejected_AndValidSaved() throws Exception {
        assertThrows(BusinessException.class, () -> meetingService.startMeeting("   ", host()));
        Meeting m = meetingService.startMeeting("JUnit 测试会议", host());
        assertTrue(m.getId() > 0);
        assertEquals("进行中", m.getStatus());
        Meeting db = meetingDao.findById(m.getId()).orElseThrow();
        assertEquals("JUnit 测试会议", db.getTitle());
        assertEquals("进行中", db.getStatus());
    }

    @Test
    void endMeeting_PersistsDurationAndFiles() {
        Meeting m = meetingService.startMeeting("JUnit 结束测试会议", host());
        Meeting ended = meetingService.endMeeting(m, 65, "D:/media/a.mp4", "D:/media/a_screen.mp4", "D:/media/a.wav");
        assertEquals("已结束", ended.getStatus());
        assertEquals(65, ended.getDurationSec());
        assertNotNull(ended.getEndTime());
        assertEquals("D:/media/a.mp4", ended.getVideoPath());
        assertEquals("D:/media/a_screen.mp4", ended.getScreenPath());
        assertEquals("D:/media/a.wav", ended.getAudioPath());
    }

    @Test
    void search_ByKeyword_ReturnsMatchedMinutes() throws Exception {
        String kw = "JUnit关键字" + System.currentTimeMillis();
        int id = insertMinutes("测试纪要-" + kw, "本次会议讨论了" + kw + "相关功能的设计方案。");
        List<MeetingMinutes> list = service.search(kw);
        assertEquals(1, list.size());
        assertEquals(id, list.get(0).getId());
        assertTrue(list.get(0).getContent().contains(kw));
    }

    @Test
    void search_BlankKeyword_Rejected() {
        BusinessException e = assertThrows(BusinessException.class, () -> service.search("  "));
        assertTrue(e.getMessage().contains("请输入查询关键字"));
        assertThrows(BusinessException.class, () -> service.search(null));
    }

    @Test
    void search_NoMatch_ReturnsEmptyList() {
        List<MeetingMinutes> list = service.search("绝对不存在的关键字" + System.nanoTime());
        assertTrue(list.isEmpty());
    }

    @Test
    void search_SqlWildcardCharacters_ShouldBeTreatedAsLiteral() throws Exception {
        insertMinutes("通配符测试", "普通内容，不包含百分号通配符");
        List<MeetingMinutes> percent = service.search("%");
        assertTrue(percent.isEmpty(), "关键字 % 应按字面量匹配，不应返回全部纪要");
        List<MeetingMinutes> underscore = service.search("_");
        assertTrue(underscore.isEmpty(), "关键字 _ 应按字面量匹配，不应匹配任意单个字符");
    }
}