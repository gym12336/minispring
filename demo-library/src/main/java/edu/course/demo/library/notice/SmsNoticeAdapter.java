package edu.course.demo.library.notice;

import java.util.Objects;

/**
 * 短信通知适配器（适配器模式）。
 *
 * <p>把不可修改的 {@link LegacySmsClient}（{@code boolean pushText(String, String)}）
 * 适配成系统期望的 {@link NoticeSender}（{@code void send(String, String)}）：</p>
 * <ul>
 *   <li>参数一一对应：recipient 直接作为手机号，message 作为短信正文；</li>
 *   <li>返回值语义转换：{@code false} → {@link NoticeDeliveryException}，
 *       因为 NoticeSender 的契约是"发不出就报错"，不能静默吞掉；</li>
 *   <li>变化被关在这一层：切换通知渠道只换一个 Bean，不改 BorrowWorkflow 与 NoticeListener。</li>
 * </ul>
 */
public class SmsNoticeAdapter implements NoticeSender {

    private final LegacySmsClient client;

    public SmsNoticeAdapter(LegacySmsClient client) {
        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public void send(String recipient, String message) {
        boolean accepted = client.pushText(recipient, message);
        if (!accepted) {
            throw new NoticeDeliveryException(
                    "短信通知失败: recipient=" + recipient + ", message=" + message);
        }
    }
}
