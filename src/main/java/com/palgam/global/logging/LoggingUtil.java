package com.palgam.global.logging;

import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.MDC;

/**
 * MDC 키와 로그 형식을 한곳에서 고정한다.
 *
 * <p>eventId는 사용자 응답의 {@code error.detail}에도 실린다.
 * 사용자가 알려준 eventId로 서버 로그를 바로 찾기 위한 값이므로,
 * 예상하지 못한 예외 응답에서는 반드시 함께 내려준다.
 */
public final class LoggingUtil {

    public static final String TRACE_ID = "traceId";
    public static final String EVENT_ID = "eventId";
    public static final String CLIENT_IP = "clientIp";
    public static final String MEMBER_ID = "memberId";

    public static final String[] MDC_KEYS = {TRACE_ID, EVENT_ID, CLIENT_IP, MEMBER_ID};

    private static final char[] ALPHABET = "ABCDEFGHJKMNPQRSTVWXYZ0123456789".toCharArray();
    private static final int EVENT_ID_LENGTH = 8;

    private LoggingUtil() {
    }

    /** 사용자에게 읽어줄 수 있도록 혼동되는 글자(I, L, O, U)를 뺀 8자리 식별자. */
    public static String generateEventId() {
        char[] buffer = new char[EVENT_ID_LENGTH];
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < EVENT_ID_LENGTH; i++) {
            buffer[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(buffer);
    }

    public static String currentEventId() {
        String eventId = MDC.get(EVENT_ID);
        return eventId != null ? eventId : "";
    }

    /**
     * 의도된 실패. 스택트레이스를 남기지 않는다.
     * 잘못된 입력이 반복된다고 해서 서버 오류 알림이 울리면 안 된다.
     */
    public static String logBusinessError(Logger logger, Throwable ex) {
        String eventId = currentEventId();
        logger.warn("[BusinessError] eventId={} type={} message={}",
                eventId, ex.getClass().getSimpleName(), ex.getMessage());
        return eventId;
    }

    /** 예상하지 못한 실패. 원인 예외까지 스택트레이스로 남긴다. */
    public static String logUnexpectedError(Logger logger, Throwable ex) {
        String eventId = currentEventId();
        logger.error("[UnexpectedError] eventId={} traceId={} client={} rootCause={}",
                eventId, MDC.get(TRACE_ID), MDC.get(CLIENT_IP), rootCause(ex), ex);
        return eventId;
    }

    private static Throwable rootCause(Throwable ex) {
        Throwable current = ex;
        // 순환 참조된 cause에서 무한 루프에 빠지지 않도록 진행 여부를 함께 확인한다.
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }
}
