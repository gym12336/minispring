package edu.course.minispring;

/** An interceptor event. Only timer-end includes a duration. */
public record AopEvent(String stage, String method, Long elapsedNanos) {
}
