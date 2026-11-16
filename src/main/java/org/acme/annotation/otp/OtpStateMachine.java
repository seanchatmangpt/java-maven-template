package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a state machine — OTP {@code gen_statem} behavior.
 *
 * <p>OTP's {@code gen_statem} separates three concerns:
 * <ol>
 *   <li><b>State</b> — which "mode" the machine is in (e.g., {@code locked}, {@code open})</li>
 *   <li><b>Event</b> — external stimulus (e.g., {@code push_button}, {@code lock})</li>
 *   <li><b>Data</b> — mutable context carried across all states (e.g., entered digits)</li>
 * </ol>
 *
 * <h2>Transition Types</h2>
 *
 * <table border="1">
 *   <caption>State Machine Transitions</caption>
 *   <tr><th>Transition</th><th>OTP Equivalent</th><th>Behavior</th></tr>
 *   <tr><td>{@code NextState}</td><td>{@code {next_state, S2, D2}}</td><td>Move to new state with new data</td></tr>
 *   <tr><td>{@code KeepState}</td><td>{@code {keep_state, D2}}</td><td>Stay in current state, update data</td></tr>
 *   <tr><td>{@code Stop}</td><td>{@code {stop, Reason}}</td><td>Terminate the state machine</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.STATE_MACHINE)
 * @OtpStateMachine(
 *     stateType = LockState.class,
 *     eventType = LockEvent.class,
 *     dataType = LockData.class,
 *     initialState = "Locked"
 * )
 * class CodeLock {
 *     // State type (sealed hierarchy)
 *     sealed interface LockState permits Locked, Open {}
 *     record Locked() implements LockState {}
 *     record Open() implements LockState {}
 *
 *     // Event type (sealed hierarchy)
 *     sealed interface LockEvent permits PushButton, Lock {}
 *     record PushButton(char button) implements LockEvent {}
 *     record Lock() implements LockEvent {}
 *
 *     // Data type (carried across transitions)
 *     record LockData(String entered, String code) {}
 * }
 * }</pre>
 *
 * @see org.acme.StateMachine
 * @see OtpState
 * @see OtpEvent
 * @see OtpTransition
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpStateMachine {

    /**
     * The state type for this state machine.
     *
     * <p>Should be a sealed interface hierarchy of records for exhaustive
     * pattern matching in the transition function.
     *
     * @return the state class
     */
    Class<?> stateType();

    /**
     * The event type for this state machine.
     *
     * <p>Should be a sealed interface hierarchy of records.
     *
     * @return the event class
     */
    Class<?> eventType();

    /**
     * The data type carried across state transitions.
     *
     * <p>Should be an immutable record.
     *
     * @return the data class
     */
    Class<?> dataType();

    /**
     * The name of the initial state.
     *
     * @return initial state name
     */
    String initialState();

    /**
     * Human-readable description of this state machine's purpose.
     *
     * @return description text
     */
    String description() default "";
}
