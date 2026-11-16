package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a type as a state in an OTP state machine.
 *
 * <p>Each state in a {@code gen_statem} can have:
 * <ul>
 *   <li>Entry actions — executed when entering the state</li>
 *   <li>Exit actions — executed when leaving the state</li>
 *   <li>Valid transitions — which states can be reached from this one</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * sealed interface SessionState permits SessionState.Initialized, SessionState.Recording, SessionState.Closed {
 * }
 *
 * @OtpState(
 *     isTerminal = false,
 *     transitionsTo = {"Configured", "Closed"},
 *     description = "Initial session state"
 * )
 * record Initialized() implements SessionState {}
 *
 * @OtpState(
 *     isTerminal = false,
 *     transitionsTo = {"Saving", "Closed"},
 *     onEntry = "startRecording",
 *     description = "Actively recording telemetry"
 * )
 * record Recording() implements SessionState {}
 *
 * @OtpState(
 *     isTerminal = true,
 *     onExit = "cleanup",
 *     description = "Session closed, no further transitions"
 * )
 * record Closed() implements SessionState {}
 * }</pre>
 *
 * @see OtpStateMachine
 * @see OtpTransition
 * @see org.acme.StateMachine
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpState {

    /**
     * Whether this is a terminal (final) state.
     *
     * <p>Terminal states have no outgoing transitions. Once reached,
     * the state machine cannot transition further.
     *
     * @return {@code true} if terminal (default: {@code false})
     */
    boolean isTerminal() default false;

    /**
     * Names of states this state can transition to.
     *
     * <p>Used for documentation and validation by tooling.
     *
     * @return array of target state names
     */
    String[] transitionsTo() default {};

    /**
     * Name of the method to call when entering this state.
     *
     * <p>OTP: {@code {next_state, State, Data, [{next_event, internal, enter}]}}
     *
     * @return entry action method name (empty if none)
     */
    String onEntry() default "";

    /**
     * Name of the method to call when exiting this state.
     *
     * <p>OTP: state exit callback
     *
     * @return exit action method name (empty if none)
     */
    String onExit() default "";

    /**
     * Human-readable description of this state's purpose.
     *
     * @return description text
     */
    String description() default "";
}
