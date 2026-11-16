package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class or field as a dead letter configuration.
 *
 * <p>Dead letter channels capture messages that cannot be processed, enabling:
 *
 * <ul>
 *   <li>Failure analysis — understand why messages fail</li>
 *   <li>Replay capability — retry failed messages after fixes</li>
 *   <li>Audit trail — maintain history of processing failures</li>
 * </ul>
 *
 * <h2>Dead Letter Entry</h2>
 *
 * <p>Each dead letter entry typically contains:
 * <ul>
 *   <li>Original message</li>
 *   <li>Failure reason</li>
 *   <li>Timestamp</li>
 *   <li>Stack trace (if applicable)</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.RESILIENCE)
 * @EipResilience(pattern = ResiliencePattern.DEAD_LETTER_CHANNEL)
 * @DeadLetter(
 *     reasons = {"DESERIALIZATION_ERROR", "VALIDATION_ERROR", "TIMEOUT", "UNKNOWN"},
 *     persist = true,
 *     maxEntries = 10000,
 *     description = "Captures failed Atlas messages for analysis"
 * )
 * class AtlasDeadLetterChannel {
 *     private final List<DeadLetterEntry> entries = new CopyOnWriteArrayList<>();
 *
 *     void capture(AtlasMsg msg, String reason) {
 *         if (entries.size() < maxEntries) {
 *             entries.add(new DeadLetterEntry(msg, reason, System.nanoTime()));
 *         }
 *     }
 *
 *     List<DeadLetterEntry> query() {
 *         return List.copyOf(entries);
 *     }
 *
 *     void replay(DeadLetterEntry entry) {
 *         // Attempt to reprocess the message
 *         router.route(entry.msg());
 *         entries.remove(entry);
 *     }
 * }
 *
 * // Dead letter entry record
 * record DeadLetterEntry(AtlasMsg msg, String reason, long timestamp) {}
 * }</pre>
 *
 * @see EipResilience
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface DeadLetter {

    /**
     * Known failure reason categories.
     *
     * <p>Standardizes failure reasons for analysis and filtering.
     *
     * @return array of reason codes
     */
    String[] reasons() default {};

    /**
     * Whether dead letter entries are persisted.
     *
     * <p>Persisted entries survive application restarts.
     *
     * @return {@code true} if persisted (default: {@code true})
     */
    boolean persist() default true;

    /**
     * Maximum number of entries to retain.
     *
     * <p>When exceeded, oldest entries are evicted (FIFO).
     *
     * @return max entries (default: 10000)
     */
    int maxEntries() default 10000;

    /**
     * Human-readable description of this dead letter configuration.
     *
     * @return description text
     */
    String description() default "";
}
