package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a message type as a timer-delivered message.
 *
 * <p>OTP processes model timeouts by receiving timed messages rather than
 * blocking sleep. {@code timer:send_after/3} delivers a message after a
 * delay; the process handles it like any other message.
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                          Java 26
 * ────────────────────────────    ─────────────────────────────────────
 * timer:send_after(Ms, Pid, Msg) → ProcTimer.sendAfter(delayMs, proc, msg)
 * timer:send_interval(Ms, Pid, Msg) → ProcTimer.sendInterval(periodMs, proc, msg)
 * timer:cancel(TRef)           →   ProcTimer.cancel(ref)
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * // Timer message type
 * @OtpTimer(
 *     type = TimerType.SEND_AFTER,
 *     delayMs = 30000,
 *     description = "Session inactivity timeout"
 * )
 * record SessionTimeout(SessionId sessionId) implements SessionMsg {}
 *
 * // In the process handler
 * BiFunction<SessionState, SessionMsg, SessionState> handler = (state, msg) -> {
 *     return switch (msg) {
 *         case SessionStart(var sid) -> {
 *             // Start inactivity timer
 *             ProcTimer.sendAfter(30000, this, new SessionTimeout(sid));
 *             yield state.withPhase(SessionPhase.ACTIVE);
 *         }
 *         case SessionTimeout(var sid) -> {
 *             // Close session on timeout
 *             yield state.withPhase(SessionPhase.CLOSED);
 *         }
 *         // ...
 *     };
 * };
 * }</pre>
 *
 * @see org.acme.ProcTimer
 * @see OtpMessage
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpTimer {

    /**
     * Timer delivery type.
     */
    enum TimerType {
        /** One-shot timer — delivers message once after delay. */
        SEND_AFTER,

        /** Periodic timer — delivers message repeatedly at intervals. */
        SEND_INTERVAL
    }

    /**
     * The type of timer.
     *
     * @return timer type (default: {@code SEND_AFTER})
     */
    TimerType type() default TimerType.SEND_AFTER;

    /**
     * Delay in milliseconds before message delivery.
     *
     * <p>For {@code SEND_AFTER}: delay before single delivery.
     * For {@code SEND_INTERVAL}: period between deliveries.
     *
     * @return delay in milliseconds
     */
    long delayMs();

    /**
     * Human-readable description of this timer's purpose.
     *
     * @return description text
     */
    String description() default "";
}
