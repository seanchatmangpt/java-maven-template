package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a process as linked to another process — bilateral crash propagation.
 *
 * <p>OTP links are bidirectional: when either linked process terminates with
 * a non-normal exit reason, the other receives an exit signal and is terminated
 * too (unless it is trapping exits).
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                          Java 26
 * ────────────────────────────    ─────────────────────────────────────
 * link(Pid)                   →   ProcessLink.link(a, b)
 * spawn_link(Fun)             →   ProcessLink.spawnLink(parent, init, handler)
 * unlink(Pid)                 →   (not directly supported — use separate processes)
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(stateType = WorkerState.class, messageType = WorkerMsg.class)
 * @OtpLinked(
 *     to = "connection-manager",
 *     bidirectional = true,
 *     description = "Worker crashes if connection manager crashes"
 * )
 * record WorkerState(Connection conn, int processed) {}
 * }</pre>
 *
 * @see org.acme.ProcessLink
 * @see OtpProcess
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpLinked {

    /**
     * Name or ID of the linked process.
     *
     * <p>Should match a {@link OtpRegistered#name()} or {@link OtpSupervised#id()}.
     *
     * @return the linked process identifier
     */
    String to();

    /**
     * Whether the link is bidirectional.
     *
     * <p>Bidirectional links (the default) propagate crashes in both directions.
     * Unidirectional links only propagate crashes from {@code to} to this process.
     *
     * @return {@code true} if bidirectional (default: {@code true})
     */
    boolean bidirectional() default true;

    /**
     * Human-readable description of the link relationship.
     *
     * @return description text
     */
    String description() default "";
}
