package edu.course.demo.library.notice;

import edu.course.demo.library.domain.LibraryException;

/**
 * 通知投递失败。短信网关返回 false 时由适配器抛出，
 * 让调用方能区分「业务拒绝」与「通知失败」。
 */
public class NoticeDeliveryException extends LibraryException {

    public NoticeDeliveryException(String message) {
        super(message);
    }
}
