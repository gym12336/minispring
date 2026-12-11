package edu.course.demo.library.notice;

import java.util.ArrayList;
import java.util.List;

/**
 * 第三方模拟短信网关（任务书给定的不可修改组件）。
 *
 * <p><b>纪律：本类的类声明与 {@link #pushText(String, String)} 签名必须与任务书完全一致，
 * 也不得为了让适配器好用而去改它。</b>适配器负责处理它的返回值语义。</p>
 *
 * <p>为了可观察，本模拟组件记录了调用参数与次数（任务书要求"模拟短信网关并记录调用"）；
 * 这些记录方法不改变 {@code pushText} 的契约。</p>
 */
public final class LegacySmsClient {

    private final List<String> phones = new ArrayList<>();
    private final List<String> texts = new ArrayList<>();
    private boolean nextResult = true;

    /**
     * 模拟发送短信。返回 true 表示网关受理成功，false 表示失败。
     * 不接入真实网络。
     */
    public boolean pushText(String phone, String text) {
        phones.add(phone);
        texts.add(text);
        return nextResult;
    }

    /** 测试用：设定下一次 pushText 的返回值。 */
    public void setNextResult(boolean nextResult) {
        this.nextResult = nextResult;
    }

    public int callCount() {
        return phones.size();
    }

    public String lastPhone() {
        return phones.isEmpty() ? null : phones.get(phones.size() - 1);
    }

    public String lastText() {
        return texts.isEmpty() ? null : texts.get(texts.size() - 1);
    }
}
