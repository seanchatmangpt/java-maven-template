package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a type as being used as OTP process state.
 *
 * <p>In OTP, process state is private to the process — no other process can
 * access it directly. State should be immutable to prevent accidental sharing
 * and enable safe supervisor restarts.
 *
 * <h2>Design Principles</h2>
 *
 * <ul>
 *   <li><b>Immutable</b> — State should be a record or sealed hierarchy of records</li>
 *   <li><b>Private</b> — Never return state by reference from the handler</li>
 *   <li><b>Factory method</b> — Provide an {@code init()} method for supervisor restarts</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpProcessState(
 *     description = "Session manager state",
 *     immutable = true,
 *     factoryMethod = "init"
 * )
 * record SessionData(
 *     @CorrelationId SessionId id,
 *     SessionPhase phase,
 *     List<Sample> buffer
 * ) {
 *     // Factory method for initial state and supervisor restarts
 *     static SessionData init(SessionId sid) {
 *         return new SessionData(sid, SessionPhase.INIT, List.of());
 *     }
 *
 *     // Transition methods return new immutable instances
 *     SessionData withPhase(SessionPhase newPhase) {
 *         return new SessionData(id, newPhase, buffer);
 *     }
 *
 *     SessionData withSample(Sample s) {
 *         var newBuffer = new ArrayList<>(buffer);
 *         newBuffer.add(s);
 *         return new SessionData(id, phase, List.copyOf(newBuffer));
 *     }
 * }
 * }</pre>
 *
 * @see OtpProcess
 * @see org.acme.Proc
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpProcessState {

    /**
     * Human-readable description of this state's purpose.
     *
     * @return description text
     */
    String description() default "";

    /**
     * Whether this state type is immutable.
     *
     * <p>Should always be {@code true} for OTP process state. Immutable state
     * ensures:
     * <ul>
     *   <li>No accidental sharing between processes</li>
     *   <li>Safe supervisor restarts with fresh state</li>
     *   <li>Thread-safety without locks</li>
     * </ul>
     *
     * @return {@code true} if immutable (default: {@code true})
     */
    boolean immutable() default true;

    /**
     * Name of the factory method for creating initial state.
     *
     * <p>Used by supervisors to create fresh state when restarting a child.
     * Convention: {@code static StateType init(...args...)}
     *
     * @return the factory method name (default: "init")
     */
    String factoryMethod() default "init";
}
