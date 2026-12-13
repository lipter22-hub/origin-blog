package org.example.cmsadmin.modules.api.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SSE 分帧单元测试 — 纯单元测试
 * <p>
 * 验证把大模型吐出的 token 包装成 SSE 报文时，含换行的 token 不会丢内容。
 * SSE 协议规定：一个事件由若干 {@code 字段名:值} 行组成，行与行之间用换行分隔，
 * <b>空行表示事件结束</b>。所以字段值里不能出现裸换行 —— 出现换行就必须拆成多个 data: 行。
 * </p>
 */
class PublicAiControllerSseTest {

    @Test
    @DisplayName("单行 token：包成 data:xxx 加空行收尾")
    void singleLineToken() {
        assertEquals("data:你好\n\n", PublicAiController.toSseFrame("你好"));
    }

    @Test
    @DisplayName("含换行的 token：每一行都要单独加 data: 前缀，否则浏览器把第二行当字段名静默丢弃")
    void multiLineTokenKeepsEveryLine() {
        String token = "第一步\n第二步\n第三步";
        String frame = PublicAiController.toSseFrame(token);

        assertEquals("data:第一步\ndata:第二步\ndata:第三步\n\n", frame);
        // 反向断言：换行后必须紧跟 data:，不能有"裸行"
        for (String line : frame.split("\n")) {
            assertTrue(line.isEmpty() || line.startsWith("data:"),
                    "每一行要么是 data: 行，要么是空行（事件分隔符），实际: [" + line + "]");
        }
    }

    @Test
    @DisplayName("空 token 不能变成空事件（空事件会被当成流结束信号）")
    void blankTokenProducesNoEvent() {
        assertEquals("", PublicAiController.toSseFrame(""));
        assertEquals("", PublicAiController.toSseFrame(null));
    }

    @Test
    @DisplayName("CRLF 与裸 CR 都要归一化：SSE 只认 LF，裸 CR 会被解析成行分隔符")
    void normalizesCarriageReturn() {
        assertEquals("data:a\ndata:b\ndata:c\n\n", PublicAiController.toSseFrame("a\r\nb\rc"));
    }
}
