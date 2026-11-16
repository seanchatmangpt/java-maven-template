package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a process as registered under a global name.
 *
 * <p>OTP's process registry allows processes to find each other by name
 * without passing Pids explicitly. Names are automatically de-registered
 * when the process terminates.
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                          Java 26
 * ────────────────────────────    ─────────────────────────────────────
 * register(Name, Pid)         →   ProcessRegistry.register(name, proc)
 * whereis(Name)               →   ProcessRegistry.whereis(name)
 * unregister(Name)            →   ProcessRegistry.unregister(name)
 * registered()                →   ProcessRegistry.registered()
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(stateType = ManagerState.class, messageType = ManagerMsg.class)
 * @OtpRegistered(
 *     name = "session-manager",
 *     failIfExists = true,
 *     description = "Global singleton session manager"
 * )
 * record ManagerState(Map<SessionId, Session> sessions) {}
 * }</pre>
 *
 * @see org.acme.ProcessRegistry
 * @see OtpProcess
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpRegistered {

    /**
     * The global name for this process.
     *
     * <p>Must be unique within the JVM. Other processes can look up
     * this process using {@code ProcessRegistry.whereis(name)}.
     *
     * @return the registered name
     */
    String name();

    /**
     * Whether to fail if the name is already registered.
     *
     * <p>If {@code true} and the name exists, registration throws
     * {@link IllegalStateException}. If {@code false}, replaces
     * the existing registration.
     *
     * @return {@code true} to fail on duplicate (default: {@code true})
     */
    boolean failIfExists() default true;

    /**
     * Human-readable description of this registration.
     *
     * @return description text
     */
    String description() default "";
}
