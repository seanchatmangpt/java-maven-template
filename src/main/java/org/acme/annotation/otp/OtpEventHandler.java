package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as an event handler for an OTP event manager.
 *
 * <p>Event handlers implement {@link org.acme.EventManager.Handler} and
 * receive events when they are broadcast to the manager.
 *
 * <h2>Fault Isolation</h2>
 *
 * <p>A handler that throws an exception is automatically removed from
 * the manager. The manager itself continues serving other handlers.
 * This mirrors OTP's fault-isolation guarantee.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpEventHandler(
 *     eventType = TelemetryEvent.class,
 *     subscribesTo = "telemetry-events",
 *     description = "Logs all telemetry events to audit log"
 * )
 * class AuditLogHandler implements EventManager.Handler<TelemetryEvent> {
 *
 *     private final Logger log = LoggerFactory.getLogger(AuditLogHandler.class);
 *
 *     @Override
 *     public void handleEvent(TelemetryEvent event) {
 *         log.info("Telemetry event: {}", event);
 *     }
 *
 *     @Override
 *     public void terminate(Throwable reason) {
 *         if (reason != null) {
 *             log.error("Handler terminated due to error", reason);
 *         }
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.EventManager.Handler
 * @see OtpGenEvent
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpEventHandler {

    /**
     * The event type this handler processes.
     *
     * @return the event class
     */
    Class<?> eventType();

    /**
     * Name of the event manager this handler subscribes to.
     *
     * <p>Should match a {@link OtpGenEvent} or {@link OtpRegistered#name()}.
     *
     * @return the event manager name
     */
    String subscribesTo();

    /**
     * Human-readable description of this handler's purpose.
     *
     * @return description text
     */
    String description() default "";
}
