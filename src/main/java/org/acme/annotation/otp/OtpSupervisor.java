package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a supervisor configuration — OTP supervision tree node.
 *
 * <p>Supervisors are the key to Erlang's fault tolerance. They:
 * <ul>
 *   <li>Start and monitor child processes</li>
 *   <li>Restart children when they crash (according to strategy)</li>
 *   <li>Form hierarchical trees for fault isolation</li>
 * </ul>
 *
 * <h2>Restart Strategies</h2>
 *
 * <table border="1">
 *   <caption>Supervisor Strategies</caption>
 *   <tr><th>Strategy</th><th>Behavior</th></tr>
 *   <tr><td>{@code ONE_FOR_ONE}</td><td>Only the crashed child is restarted</td></tr>
 *   <tr><td>{@code ONE_FOR_ALL}</td><td>All children are restarted when any crashes</td></tr>
 *   <tr><td>{@code REST_FOR_ONE}</td><td>Crashed child and all started after it are restarted</td></tr>
 * </table>
 *
 * <h2>Restart Intensity</h2>
 *
 * <p>If a child crashes more than {@code maxRestarts} times within {@code restartWindowSeconds},
 * the supervisor gives up and terminates itself (and its entire subtree).
 * This prevents infinite restart loops.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.SUPERVISOR)
 * @OtpSupervisor(
 *     strategy = Strategy.ONE_FOR_ONE,
 *     maxRestarts = 5,
 *     restartWindowSeconds = 60,
 *     description = "Top-level application supervisor"
 * )
 * class ApplicationSupervisor {
 *     private final Supervisor supervisor;
 *
 *     ApplicationSupervisor() {
 *         this.supervisor = new Supervisor(
 *             Supervisor.Strategy.ONE_FOR_ONE,
 *             5,
 *             Duration.ofSeconds(60)
 *         );
 *     }
 *
 *     ProcRef<State, Msg> addChild(String id, State initial, BiFunction<State, Msg, State> handler) {
 *         return supervisor.supervise(id, initial, handler);
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.Supervisor
 * @see OtpSupervised
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpSupervisor {

    /**
     * The restart strategy for supervised children.
     */
    enum Strategy {
        /** Only the crashed child is restarted. Other children are unaffected. */
        ONE_FOR_ONE,

        /** All children are restarted when any child crashes. */
        ONE_FOR_ALL,

        /** The crashed child and all children started after it are restarted. */
        REST_FOR_ONE
    }

    /**
     * The restart strategy for this supervisor.
     *
     * @return the strategy (default: {@code ONE_FOR_ONE})
     */
    Strategy strategy() default Strategy.ONE_FOR_ONE;

    /**
     * Maximum number of restarts allowed within the window.
     *
     * <p>If exceeded, the supervisor terminates itself and its subtree.
     *
     * @return max restarts (default: 5)
     */
    int maxRestarts() default 5;

    /**
     * Time window in seconds for counting restarts.
     *
     * <p>Older restarts are pruned from the count.
     *
     * @return window in seconds (default: 60)
     */
    int restartWindowSeconds() default 60;

    /**
     * Human-readable description of this supervisor's responsibility.
     *
     * @return description text
     */
    String description() default "";
}
