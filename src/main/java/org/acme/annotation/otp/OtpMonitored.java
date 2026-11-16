package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a process as monitoring another process — unilateral DOWN notifications.
 *
 * <p>Unlike links (which kill the monitoring process on crash), monitors are
 * unidirectional: when the monitored process terminates for any reason —
 * normal or abnormal — the monitoring side receives a DOWN notification.
 * The monitoring process itself is never killed.
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                          Java 26
 * ────────────────────────────    ─────────────────────────────────────
 * monitor(process, Pid)       →   ProcessMonitor.monitor(target, downHandler)
 * demonitor(Ref)              →   ProcessMonitor.demonitor(ref)
 * {'DOWN', Ref, process, Pid, Reason} → Consumer<Throwable> callback
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(stateType = ClientState.class, messageType = ClientMsg.class)
 * @OtpMonitored(
 *     target = "remote-service",
 *     downHandler = "handleDown",
 *     description = "Client monitors remote service availability"
 * )
 * record ClientState(ServiceStatus status, MonitorRef monitorRef) {
 *     void handleDown(Throwable reason) {
 *         // Called when remote-service terminates
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.ProcessMonitor
 * @see OtpMonitor
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpMonitored {

    /**
     * Name or ID of the monitored process.
     *
     * <p>Should match a {@link OtpRegistered#name()} or {@link OtpSupervised#id()}.
     *
     * @return the monitored process identifier
     */
    String target();

    /**
     * Name of the method to call when the monitored process terminates.
     *
     * <p>The method should accept a {@link Throwable} (null for normal exit).
     *
     * @return down handler method name
     */
    String downHandler();

    /**
     * Human-readable description of the monitoring relationship.
     *
     * @return description text
     */
    String description() default "";
}
