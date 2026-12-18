package edu.course.demo.library;

import edu.course.demo.library.notice.LegacySmsClient;
import edu.course.demo.library.notice.NoticeDeliveryException;
import edu.course.demo.library.notice.NoticeSender;
import edu.course.demo.library.notice.SmsNoticeAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T17：短信适配器（对应任务书 L07、L08）。
 *
 * <p>验证两件事：参数被正确转发给第三方；{@code false} 被映射为可识别异常。
 * 同时确认没有为适配去改 {@link LegacySmsClient}。</p>
 */
@DisplayName("T17 第三方短信适配")
class T17SmsAdapterTest {

    private LegacySmsClient client;
    private NoticeSender sender;

    /** 每个测试都给适配器接上一个新的模拟短信客户端，避免上次的发送记录影响本次计数。 */
    @BeforeEach
    void setUp() {
        client = new LegacySmsClient();
        sender = new SmsNoticeAdapter(client);
    }

    /** 用 {@code send} 发送一条到期提醒，再核对短信客户端的记录，确认号码和正文都没变，也没有重复发送。 */
    @Test
    @DisplayName("L07 适配器把接收者与内容原样转给 pushText，且只调用一次")
    void adaptsSendToPushText() {
        sender.send("13800000000", "您借阅的《重构》将于 14 天后到期");

        assertAll(
                () -> assertEquals(1, client.callCount()),
                () -> assertEquals("13800000000", client.lastPhone()),
                () -> assertEquals("您借阅的《重构》将于 14 天后到期", client.lastText())
        );
    }

    /** 故意让短信发送失败，检查适配器是否只尝试一次，并通过异常告诉调用者哪个号码发送失败。 */
    @Test
    @DisplayName("L08 网关返回 false 时抛 NoticeDeliveryException，消息含接收者")
    void mapsFalseToException() {
        client.setNextResult(false);

        NoticeDeliveryException ex = assertThrows(NoticeDeliveryException.class,
                () -> sender.send("13900000000", "借阅成功"));

        assertAll(
                () -> assertTrue(ex.getMessage().contains("13900000000")),
                () -> assertEquals(1, client.callCount(), "失败前确实调用过第三方")
        );
    }

    /** 检查短信适配器是否实现了统一的通知接口，确保需要 {@code NoticeSender} 的地方可以使用它。 */
    @Test
    @DisplayName("适配器对外是 NoticeSender，调用方无需知道 LegacySmsClient")
    void adapterIsUsableAsNoticeSender() {
        assertTrue(sender instanceof NoticeSender);
        assertTrue(NoticeSender.class.isAssignableFrom(SmsNoticeAdapter.class));
    }
}
