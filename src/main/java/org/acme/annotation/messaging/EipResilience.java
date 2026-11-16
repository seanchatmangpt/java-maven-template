package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a resilience pattern — EIP fault tolerance.
 *
 * <p>Resilience patterns handle failures gracefully, ensuring message
 * processing continues even when individual components fail.
 *
 * <h2>Resilience Patterns</h2>
 *
 * <table border="1">
 *   <caption>Resilience Pattern Types</caption>
 *   <tr><th>Pattern</th><th>Description</th></tr>
 *   <tr><td>{@code DEAD_LETTER_CHANNEL}</td><td>Captures failed messages for analysis</td></tr>
 *   <tr><td>{@code INVALID_MESSAGE_CHANNEL}</td><td>Routes malformed messages</td></tr>
 *   <tr><td>{@code SUPERVISION_STORM}</td><td>Prevents cascading failures with rate limiting</td></tr>
 *   <tr><td>{@code CONTROL_BUS}</td><th>Runtime management and monitoring</td></tr>
 *   <tr><td>{@code CIRCUIT_BREAKER}</td><td>Prevents calls to failing services</td></tr>
 *   <tr><td>{@code RETRY}</td><td>Retries failed operations with backoff</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.RESILIENCE)
 * @EipResilience(
 *     pattern = ResiliencePattern.DEAD_LETTER_CHANNEL,
 *     maxRetries = 3,
 *     retryPolicy = "exponential-backoff",
 *     description = "Dead letter channel for failed telemetry messages"
 * )
 * class DeadLetterHandler {
 *     private final List<DeadLetterEntry> entries = new CopyOnWriteArrayList<>();
 *
 *     void capture(AtlasMsg msg, String reason) {
 *         entries.add(new DeadLetterEntry(msg, reason, System.nanoTime()));
 *     }
 *
 *     List<DeadLetterEntry> query() {
 *         return List.copyOf(entries);
 *     }
 * }
 * }</pre>
 *
 * @see EipPattern
 * @see DeadLetter
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EipResilience {

    /**
     * Resilience pattern types from Enterprise Integration Patterns.
     */
    enum ResiliencePattern {
        /** Captures failed messages for later analysis/replay. */
        DEAD_LETTER_CHANNEL,

        /** Routes malformed or invalid messages. */
        INVALID_MESSAGE_CHANNEL,

        /** Prevents cascading failures with rate limiting. */
        SUPERVISION_STORM,

        /** Runtime management and monitoring endpoint. */
        CONTROL_BUS,

        /** Prevents calls to failing services. */
        CIRCUIT_BREAKER,

        /** Retries failed operations with configurable backoff. */
        RETRY
    }

    /**
     * The specific resilience pattern.
     *
     * @return the resilience pattern type
     */
    ResiliencePattern pattern();

    /**
     * Maximum retry attempts before giving up.
     *
     * @return max retries (default: 3)
     */
    int maxRetries() default 3;

    /**
     * Retry policy name.
     *
     * <p>Common policies: "fixed", "linear-backoff", "exponential-backoff"
     *
     * @return retry policy name
     */
    String retryPolicy() default "exponential-backoff";

    /**
     * Human-readable description of this resilience logic.
     *
     * @return description text
     */
    String description() default "";
}
