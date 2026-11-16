package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a process as providing monitor services to other processes.
 *
 * <p>This is the inverse of {@link OtpMonitored} — use on the process that
 * is being monitored by others.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(stateType = ServiceState.class, messageType = ServiceMsg.class)
 * @OtpMonitor(
 *     targets = {"client-1", "client-2", "client-3"},
 *     description = "Service that clients monitor for availability"
 * )
 * @OtpRegistered(name = "remote-service")
 * record ServiceState(List<MonitorRef> clients, Instant started) {}
 * }</pre>
 *
 * @see org.acme.ProcessMonitor
 * @see OtpMonitored
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpMonitor {

    /**
     * Names or IDs of processes that monitor this one.
     *
     * <p>For documentation purposes — lists which clients may receive
     * DOWN notifications when this process terminates.
     *
     * @return array of monitoring process identifiers
     */
    String[] targets() default {};

    /**
     * Human-readable description of the monitoring service.
     *
     * @return description text
     */
    String description() default "";
}
