package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as a state transition handler in an OTP state machine.
 *
 * <p>Transition handlers implement the pure function:
 * {@code (state, event, data) -> Transition}
 *
 * <p>The handler should be side-effect free — all effects should be
 * encoded in the returned Transition object.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * class CodeLockHandler implements StateMachine.TransitionFn<LockState, LockEvent, LockData> {
 *
 *     @OtpTransition(
 *         from = "Locked",
 *         to = "Open",
 *         event = "PushButton",
 *         description = "Correct code opens lock"
 *     )
 *     public Transition<LockState, LockData> openOnCorrectCode(LockState state, LockEvent event, LockData data) {
 *         if (event instanceof PushButton(var button)) {
 *             var entered = data.entered() + button;
 *             if (entered.equals(data.code())) {
 *                 return Transition.nextState(new Open(), data.withEntered(""));
 *             }
 *             return Transition.keepState(data.withEntered(entered));
 *         }
 *         return Transition.keepState(data);
 *     }
 *
 *     @OtpTransition(
 *         from = "Open",
 *         to = "Locked",
 *         event = "Lock",
 *         description = "Lock command closes lock"
 *     )
 *     public Transition<LockState, LockData> lockFromOpen(LockState state, LockEvent event, LockData data) {
 *         return Transition.nextState(new Locked(), data.withEntered(""));
 *     }
 *
 *     @Override
 *     public Transition<LockState, LockData> apply(LockState state, LockEvent event, LockData data) {
 *         return switch (state) {
 *             case Locked() -> openOnCorrectCode(state, event, data);
 *             case Open() -> switch (event) {
 *                 case Lock() -> lockFromOpen(state, event, data);
 *                 default -> Transition.keepState(data);
 *             };
 *         };
 *     }
 * }
 * }</pre>
 *
 * @see OtpStateMachine
 * @see OtpState
 * @see OtpEvent
 * @see org.acme.StateMachine.Transition
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OtpTransition {

    /**
     * The source state for this transition.
     *
     * @return source state name
     */
    String from();

    /**
     * The target state for this transition.
     *
     * <p>Use the same name as {@code from} for self-transitions (KeepState).
     *
     * @return target state name
     */
    String to();

    /**
     * The event that triggers this transition.
     *
     * @return event type name
     */
    String event();

    /**
     * Whether this transition keeps the current state.
     *
     * <p>If {@code true}, the state remains unchanged (only data may be updated).
     * Corresponds to OTP's {@code {keep_state, NewData}}.
     *
     * @return {@code true} if keeping state (default: {@code false})
     */
    boolean keepState() default false;

    /**
     * Whether this transition stops the state machine.
     *
     * <p>If {@code true}, the state machine terminates after this transition.
     * Corresponds to OTP's {@code {stop, Reason}}.
     *
     * @return {@code true} if stopping (default: {@code false})
     */
    boolean stop() default false;

    /**
     * Human-readable description of this transition's purpose.
     *
     * @return description text
     */
    String description() default "";
}
