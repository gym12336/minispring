package edu.course.demo.library.event;

import edu.course.demo.library.notice.NoticeSender;

import java.util.Objects;

/**
 * 通知监听器：借阅成功后给借阅者发送一条模拟通知。
 *
 * <p>只依赖 {@link NoticeSender} 接口，因此邮件实现与短信适配器可以互换，
 * 本类一行都不用改——这是 L07 要验证的「变化被关在适配层」。</p>
 */
public class NoticeListener implements BorrowListener {

    private final NoticeSender noticeSender;

    public NoticeListener(NoticeSender noticeSender) {
        this.noticeSender = Objects.requireNonNull(noticeSender, "noticeSender");
    }

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        noticeSender.send(event.userId(),
                "《" + event.bookTitle() + "》借阅成功，借期 " + event.days() + " 天");
    }
}
