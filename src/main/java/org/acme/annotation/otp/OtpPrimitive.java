package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Base marker annotation indicating which OTP primitive this type represents.
 *
 * <p>Use this annotation to document the mapping between a Java class and its Erlang/OTP
 * equivalent. This enables tooling to visualize supervision trees, trace message flows,
 * and validate OTP pattern usage.
 *
 * <h2>The 15 OTP Primitives</h2>
 *
 * <table border="1">
 *   <caption>Primitive Types and Their OTP Equivalents</caption>
 *   <tr><th>Primitive</th><th>OTP Equivalent</th><th>Java 26 Implementation</th></tr>
 *   <tr><td>{@link Primitive#PROC}</td><td>{@code spawn/3}</td><td>{@link org.acme.Proc}</td></tr>
 *   <tr><td>{@link Primitive#SUPERVISOR}</td><td>{@code supervisor:start_link/2}</td><td>{@link org.acme.Supervisor}</td></tr>
 *   <tr><td>{@link Primitive#STATE_MACHINE}</td><td>{@code gen_statem}</td><td>{@link org.acme.StateMachine}</td></tr>
 *   <tr><td>{@link Primitive#EVENT_MANAGER}</td><td>{@code gen_event}</td><td>{@link org.acme.EventManager}</td></tr>
 *   <tr><td>{@link Primitive#PROCESS_LINK}</td><td>{@code link/1}</td><td>{@link org.acme.ProcessLink}</td></tr>
 *   <tr><td>{@link Primitive#PROCESS_MONITOR}</td><td>{@code monitor/2}</td><td>{@link org.acme.ProcessMonitor}</td></tr>
 *   <tr><td>{@link Primitive#PROCESS_REGISTRY}</td><td>{@code register/2}</td><td>{@link org.acme.ProcessRegistry}</td></tr>
 *   <tr><td>{@link Primitive#PROC_TIMER}</td><td>{@code timer:send_after/3}</td><td>{@link org.acme.ProcTimer}</td></tr>
 *   <tr><td>{@link Primitive#CRASH_RECOVERY}</td><td>"let it crash"</td><td>{@link org.acme.CrashRecovery}</td></tr>
 *   <tr><td>{@link Primitive#PARALLEL}</td><td>{@code pmap}</td><td>{@link org.acme.Parallel}</td></tr>
 *   <tr><td>{@link Primitive#RESULT}</td><td>{@code {ok, V} | {error, E}}</td><td>{@link org.acme.Result}</td></tr>
 *   <tr><td>{@link Primitive#PROC_REF}</td><td>Stable Pid</td><td>{@link org.acme.ProcRef}</td></tr>
 *   <tr><td>{@link Primitive#EXIT_SIGNAL}</td><td>EXIT signal</td><td>{@link org.acme.ExitSignal}</td></tr>
 *   <tr><td>{@link Primitive#PROC_SYS}</td><td>{@code sys module}</td><td>{@link org.acme.ProcSys}</td></tr>
 *   <tr><td>{@link Primitive#PROC_LIB}</td><td>{@code proc_lib}</td><td>{@link org.acme.ProcLib}</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * record MyProcess(State state) {}
 * }</pre>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpPrimitive {

    /**
     * The OTP primitive this type represents.
     *
     * @return the primitive type
     */
    Primitive value();

    /**
     * Optional description of how this type implements the OTP pattern.
     *
     * @return implementation notes
     */
    String description() default "";

    /**
     * Enumeration of the 15 OTP primitives implemented in Java 26.
     */
    enum Primitive {
        /** Lightweight process with virtual-thread mailbox — OTP: {@code spawn/3}. */
        PROC,

        /** Supervision tree node — OTP: {@code supervisor:start_link/2}. */
        SUPERVISOR,

        /** State machine behavior — OTP: {@code gen_statem}. */
        STATE_MACHINE,

        /** Event manager — OTP: {@code gen_event}. */
        EVENT_MANAGER,

        /** Bilateral crash propagation — OTP: {@code link/1}. */
        PROCESS_LINK,

        /** Unilateral DOWN notifications — OTP: {@code monitor/2}. */
        PROCESS_MONITOR,

        /** Global name registry — OTP: {@code register/2}, {@code whereis/1}. */
        PROCESS_REGISTRY,

        /** Timed message delivery — OTP: {@code timer:send_after/3}, {@code timer:send_interval/3}. */
        PROC_TIMER,

        /** Supervised retry with isolated threads — OTP: "let it crash". */
        CRASH_RECOVERY,

        /** Structured concurrency fan-out — OTP: {@code pmap}. */
        PARALLEL,

        /** Railway-oriented result type — OTP: {@code {ok, V} | {error, E}}. */
        RESULT,

        /** Stable process reference surviving supervisor restarts. */
        PROC_REF,

        /** Exit signal delivered when a process terminates. */
        EXIT_SIGNAL,

        /** Process introspection — OTP: {@code sys module}. */
        PROC_SYS,

        /** Process library startup handshake — OTP: {@code proc_lib}. */
        PROC_LIB
    }
}
