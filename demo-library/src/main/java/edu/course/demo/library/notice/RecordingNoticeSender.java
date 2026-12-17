package edu.course.demo.library.notice;

import java.util.ArrayList;
import java.util.List;

/**
 * 可记录调用次数、接收者与内容的模拟通知器。
 * 任务书要求「通知使用可记录接收者、内容与调用次数的模拟组件或测试替身，不发送真实消息」。
 */
public class RecordingNoticeSender implements NoticeSender {

    private final List<String> recipients = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();

    @Override
    public void send(String recipient, String message) {
        recipients.add(recipient);
        messages.add(message);
    }

    public int callCount() {
        return recipients.size();
    }

    public List<String> recipients() {
        return List.copyOf(recipients);
    }

    public List<String> messages() {
        return List.copyOf(messages);
    }

    public String lastRecipient() {
        return recipients.isEmpty() ? null : recipients.get(recipients.size() - 1);
    }

    public String lastMessage() {
        return messages.isEmpty() ? null : messages.get(messages.size() - 1);
    }

    public boolean sentOnceTo(String recipient, String message) {
        return recipients.size() == 1
                && recipients.get(0).equals(recipient)
                && messages.get(0).equals(message);
    }

    public void reset() {
        recipients.clear();
        messages.clear();
    }
}
