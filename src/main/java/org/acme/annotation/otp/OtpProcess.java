package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a process definition — Java 26 equivalent of OTP's {@code spawn/3}.
 *
 * <p>A process is the fundamental unit of concurrency in OTP. It has:
 * <ul>
 *   <li>A mailbox for receiving messages</li>
 *   <li>Private state that no other process can access</li>
 *   <li>A pure state transition function: {@code (state, message) -> newState}</li>
 * </ul>
 *
 * <p>In Java 26, this maps to a virtual thread with a lock-free mailbox.
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                          Java 26
 * ────────────────────────────    ─────────────────────────────────────
 * spawn(Fun)                  →   new Proc<>(initialState, handler)
 * Pid ! Msg                   →   proc.tell(msg)
 * receive Msg -> ... end      →   handler.apply(state, msg)
 * process_flag(trap_exit, B)  →   proc.trapExits(B)
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(
 *     stateType = SessionData.class,
 *     messageType = AtlasMsg.class,
 *     trapExits = true,
 *     description = "Manages telemetry session lifecycle"
 * )
 * @OtpRegistered(name = "session-manager")
 * record SessionData(@CorrelationId SessionId id, SessionPhase phase, List<Sample> buffer) {
 *     static SessionData init(SessionId sid) {
 *         return new SessionData(sid, SessionPhase.INIT, List.of());
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.Proc
 * @see OtpProcessState
 * @see OtpMessage
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpProcess {

    /**
     * The state type for this process.
     *
     * <p>Should be an immutable record or sealed hierarchy. The state is never
     * shared between processes — each process has its own private copy.
     *
     * @return the state class
     */
    Class<?> stateType();

    /**
     * The message type for this process.
     *
     * <p>Should be a sealed interface hierarchy of records for exhaustive
     * pattern matching in the handler function.
     *
     * @return the message class
     */
    Class<?> messageType();

    /**
     * Whether this process traps exit signals.
     *
     * <p>OTP: {@code process_flag(trap_exit, true)}. When enabled, EXIT signals
     * from linked processes are delivered as {@link org.acme.ExitSignal} messages
     * to the mailbox instead of interrupting the process.
     *
     * @return {@code true} if exit signals are trapped (default: {@code false})
     */
    boolean trapExits() default false;

    /**
     * Human-readable description of this process's responsibility.
     *
     * @return description text
     */
    String description() default "";
}
