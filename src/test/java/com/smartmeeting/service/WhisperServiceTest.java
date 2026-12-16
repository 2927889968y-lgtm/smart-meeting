package com.smartmeeting.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Whisper 转写文本后处理测试：繁转简、热词纠错与标点整理。 */
class WhisperServiceTest {

    @Test
    void formatTranscript_ConvertsTraditionalAndFixesHotwords() {
        String raw = "目前系統已經完成會議註冊,用戶登錄,會員充職,會議計要和計要查詢。\n"
                + "研發工程師顏澤濤已經完成音視頻採集和屏幕共享功能。\n"
                + "測試工程師向標題出了三個問題,其中會員蓄費時間計算錯誤的問題已經修復。";
        String out = WhisperService.formatTranscript(raw);
        assertTrue(out.contains("系统已经完成会议注册"), out);
        assertTrue(out.contains("会员充值"), out);
        assertTrue(out.contains("会议纪要和纪要查询"), out);
        assertTrue(out.contains("闫泽韬"), out);
        assertTrue(out.contains("续费"), out);
        assertTrue(out.contains("向标提出了三个问题"), out);
        assertFalse(out.matches("(?s).*[A-Za-z,].*"), "不应残留英文逗号");
        String[] lines = out.split("\n");
        assertEquals(3, lines.length);
        for (String line : lines) {
            assertTrue(line.endsWith("。"), "每行应以句号结尾: " + line);
        }
    }

    @Test
    void formatTranscript_BlankInput_ReturnsEmpty() {
        assertEquals("", WhisperService.formatTranscript(""));
        assertEquals("", WhisperService.formatTranscript(null));
    }
}