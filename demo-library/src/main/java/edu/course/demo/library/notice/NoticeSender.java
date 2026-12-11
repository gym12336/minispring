package edu.course.demo.library.notice;

/**
 * 通知接口。任务书要求：邮件实现与短信适配器都实现本接口，
 * 切换渠道不得要求修改借阅主流程与通知监听器。
 */
public interface NoticeSender {

    void send(String recipient, String message);
}
