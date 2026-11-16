/**
 * Annotations for documenting JOTP (Java OTP) patterns — 15 Erlang/OTP primitives in Java 26.
 *
 * <p>These annotations document the mapping between Java 26 concurrency primitives and Erlang/OTP
 * patterns without affecting runtime behavior. They serve as:
 *
 * <ul>
 *   <li>Documentation — explain the OTP semantics of Java code
 *   <li>Tooling hints — static analysis, IDE support, code generation
 *   <li>Architecture documentation — visualize supervision trees and message flows
 * </ul>
 *
 * <h2>The 15 OTP Primitives</h2>
 *
 * <table border="1">
 *   <caption>OTP Primitive Mapping</caption>
 *   <tr><th>OTP Primitive</th><th>Java 26 Class</th><th>Annotation</th></tr>
 *   <tr><td>spawn/3</td><td>{@link org.acme.Proc}</td><td>{@link OtpProcess}</td></tr>
 *   <tr><td>supervisor</td><td>{@link org.acme.Supervisor}</td><td>{@link OtpSupervisor}</td></tr>
 *   <tr><td>gen_statem</td><td>{@link org.acme.StateMachine}</td><td>{@link OtpStateMachine}</td></tr>
 *   <tr><td>gen_event</td><td>{@link org.acme.EventManager}</td><td>{@link OtpGenEvent}</td></tr>
 *   <tr><td>link/1</td><td>{@link org.acme.ProcessLink}</td><td>{@link OtpLinked}</td></tr>
 *   <tr><td>monitor/2</td><td>{@link org.acme.ProcessMonitor}</td><td>{@link OtpMonitored}, {@link OtpMonitor}</td></tr>
 *   <tr><td>register/2</td><td>{@link org.acme.ProcessRegistry}</td><td>{@link OtpRegistered}</td></tr>
 *   <tr><td>timer:send_after/3</td><td>{@link org.acme.ProcTimer}</td><td>{@link OtpTimer}</td></tr>
 *   <tr><td>let it crash</td><td>{@link org.acme.CrashRecovery}</td><td>{@link OtpCrashRecovery}</td></tr>
 *   <tr><td>pmap</td><td>{@link org.acme.Parallel}</td><td>{@link OtpParallel}</td></tr>
 *   <tr><td>{ok, V} | {error, E}</td><td>{@link org.acme.Result}</td><td>{@link OtpResult}</td></tr>
 * </table>
 *
 * <h2>Example Usage</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PROC)
 * @OtpProcess(stateType = SessionData.class, messageType = AtlasMsg.class, trapExits = true)
 * @OtpRegistered(name = "session-manager")
 * record SessionData(SessionId id, SessionPhase phase) {
 *     static SessionData init(SessionId sid) { return new SessionData(sid, SessionPhase.INIT); }
 * }
 * }</pre>
 *
 * @see org.acme.Proc
 * @see org.acme.Supervisor
 * @see org.acme.StateMachine
 */
package org.acme.annotation.otp;
