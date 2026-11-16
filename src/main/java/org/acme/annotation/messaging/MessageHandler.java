package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as a message handler in an EIP pattern.
 *
 * <p>Message handlers process incoming messages. Multiple handlers can be
 * defined in a single class, differentiated by message type and priority.
 *
 * <h2>Handler Properties</h2>
 *
 * <ul>
 *   <li>{@code messageType} — The type of message this handler processes</li>
 *   <li>{@code priority} — Order of handler execution (lower = earlier)</li>
 *   <li>{@code async} — Whether handler runs asynchronously</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.ROUTING)
 * @EipRouting(pattern = RoutingPattern.CONTENT_BASED_ROUTER)
 * class AtlasMessageDispatcher {
 *
 *     @MessageHandler(
 *         messageType = AtlasMsg.SampleMsg.class,
 *         priority = 1,
 *         async = true,
 *         description = "Process telemetry samples"
 *     )
 *     void handleSample(AtlasMsg.SampleMsg msg) {
 *         sampleProcessor.process(msg.sample());
 *     }
 *
 *     @MessageHandler(
 *         messageType = AtlasMsg.SessionEventMsg.class,
 *         priority = 2,
 *         description = "Process session state changes"
 *     )
 *     void handleSessionEvent(AtlasMsg.SessionEventMsg msg) {
 *         sessionManager.applyState(msg.state());
 *     }
 *
 *     @MessageHandler(
 *         messageType = AtlasMsg.LapEventMsg.class,
 *         priority = 3,
 *         description = "Process lap completion events"
 *     )
 *     void handleLapEvent(AtlasMsg.LapEventMsg msg) {
 *         lapAnalyzer.record(msg.lap(), msg.beaconTs());
 *     }
 * }
 * }</pre>
 *
 * @see EipPattern
 * @see MessageChannel
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface MessageHandler {

    /**
     * The type of message this handler processes.
     *
     * @return the message class
     */
    Class<?> messageType();

    /**
     * Priority for handler ordering.
     *
     * <p>Lower values execute first. Handlers with the same priority
     * may execute in any order.
     *
     * @return priority (default: 0)
     */
    int priority() default 0;

    /**
     * Whether this handler runs asynchronously.
     *
     * <p>Async handlers return immediately; processing continues in
     * a separate thread. Non-async handlers block until complete.
     *
     * @return {@code true} if async (default: {@code false})
     */
    boolean async() default false;

    /**
     * Human-readable description of this handler's purpose.
     *
     * @return description text
     */
    String description() default "";
}
