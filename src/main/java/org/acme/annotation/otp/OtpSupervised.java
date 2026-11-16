package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a type as a supervised child process.
 *
 * <p>Supervised children are started and monitored by a {@link OtpSupervisor}.
 * When they crash, the supervisor applies its restart strategy.
 *
 * <h2>Child Properties</h2>
 *
 * <ul>
 *   <li>{@code id} — Unique identifier within the supervisor</li>
 *   <li>{@code restartOnCrash} — Whether to restart on abnormal termination</li>
 *   <li>{@code dependsOn} — IDs of other children this one depends on</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(stateType = WorkerState.class, messageType = WorkerMsg.class)
 * @OtpSupervised(
 *     id = "telemetry-processor",
 *     restartOnCrash = true,
 *     dependsOn = {"session-manager", "parameter-registry"}
 * )
 * record WorkerState(int processed, Instant lastMessage) {
 *     static WorkerState init() {
 *         return new WorkerState(0, Instant.EPOCH);
 *     }
 * }
 * }</pre>
 *
 * @see OtpSupervisor
 * @see org.acme.Supervisor
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpSupervised {

    /**
     * Unique identifier for this child within its supervisor.
     *
     * <p>Used in restart strategies (especially REST_FOR_ONE) to determine
     * ordering and dependencies.
     *
     * @return the child ID
     */
    String id();

    /**
     * Whether to restart this child when it crashes.
     *
     * <p>Set to {@code false} for transient workers that should not be
     * automatically restarted.
     *
     * @return {@code true} if should restart (default: {@code true})
     */
    boolean restartOnCrash() default true;

    /**
     * IDs of other children this one depends on.
     *
     * <p>Used to validate startup ordering and for documentation.
     * If a dependency crashes and is not restarted, this child may fail.
     *
     * @return array of dependency IDs
     */
    String[] dependsOn() default {};

    /**
     * Whether this is a significant child for shutdown ordering.
     *
     * <p>Significant children are shut down before non-significant ones.
     *
     * @return {@code true} if significant (default: {@code true})
     */
    boolean significant() default true;
}
