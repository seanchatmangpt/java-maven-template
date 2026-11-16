package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents an event manager — OTP {@code gen_event} behavior.
 *
 * <p>OTP's {@code gen_event} decouples event producers from consumers.
 * It manages a list of event handlers that receive notifications
 * when events are broadcast.
 *
 * <h2>Key Properties</h2>
 *
 * <ul>
 *   <li><b>Fault isolation</b> — A crashing handler is removed but doesn't kill the manager</li>
 *   <li><b>Dynamic handlers</b> — Handlers can be added/removed at runtime</li>
 *   <li><b>Broadcast</b> — All handlers receive each event</li>
 * </ul>
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                          Java 26
 * ────────────────────────────    ─────────────────────────────────────
 * gen_event:start_link()      →   EventManager.start()
 * gen_event:add_handler/3     →   manager.addHandler(handler)
 * gen_event:notify/2          →   manager.notify(event)
 * gen_event:sync_notify/2     →   manager.syncNotify(event)
 * gen_event:delete_handler/3  →   manager.deleteHandler(handler)
 * gen_event:call/4            →   manager.call(handler, event)
 * gen_event:stop/1            →   manager.stop()
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.EVENT_MANAGER)
 * @OtpGenEvent(
 *     eventType = TelemetryEvent.class,
 *     singleton = true,
 *     description = "Central telemetry event bus"
 * )
 * @OtpRegistered(name = "telemetry-events")
 * class TelemetryEventBus {
 *     private final EventManager<TelemetryEvent> manager = EventManager.start();
 *
 *     void subscribe(Handler<TelemetryEvent> handler) {
 *         manager.addHandler(handler);
 *     }
 *
 *     void publish(TelemetryEvent event) {
 *         manager.notify(event);
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.EventManager
 * @see OtpEventHandler
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpGenEvent {

    /**
     * The event type this manager handles.
     *
     * @return the event class
     */
    Class<?> eventType();

    /**
     * Whether this is a singleton manager.
     *
     * <p>Singleton managers should be registered with {@link OtpRegistered}.
     *
     * @return {@code true} if singleton (default: {@code false})
     */
    boolean singleton() default false;

    /**
     * Human-readable description of this event manager's purpose.
     *
     * @return description text
     */
    String description() default "";
}
