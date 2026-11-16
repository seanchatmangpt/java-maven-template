/**
 * Annotations for Enterprise Integration Patterns (EIP) in reactive messaging systems.
 *
 * <p>These annotations document the mapping between Java 26 reactive code and
 * Enterprise Integration Patterns as implemented in McLaren's Atlas telemetry system.
 *
 * <h2>EIP Pattern Categories</h2>
 *
 * <table border="1">
 *   <caption>EIP Pattern Categories</caption>
 *   <tr><th>Category</th><th>Patterns</th><th>Annotation</th></tr>
 *   <tr><td>Routing</td><td>Content-Based Router, Filter, Dynamic Router, Splitter</td><td>{@link EipRouting}</td></tr>
 *   <tr><td>Orchestration</td><td>Process Manager, Scatter-Gather, Routing Slip</td><td>{@link EipOrchestration}</td></tr>
 *   <tr><td>Resilience</td><td>Dead Letter, Supervision Storm, Control Bus</td><td>{@link EipResilience}</td></tr>
 *   <tr><td>Transformation</td><td>Enricher, Translator, Wire Tap, Normalizer</td><td>{@link EipTransformation}</td></tr>
 * </table>
 *
 * <h2>Core Annotations</h2>
 *
 * <ul>
 *   <li>{@link EipPattern} — Base marker for any EIP pattern</li>
 *   <li>{@link MessageHandler} — Marks methods that handle messages</li>
 *   <li>{@link MessageChannel} — Defines message channels</li>
 *   <li>{@link CorrelationId} — Marks correlation ID fields</li>
 *   <li>{@link DeadLetter} — Marks dead letter configurations</li>
 * </ul>
 *
 * <h2>Example Usage</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.ROUTING)
 * @EipRouting(
 *     pattern = RoutingPattern.CONTENT_BASED_ROUTER,
 *     routesTo = {"samples-channel", "events-channel", "commands-channel"},
 *     description = "Routes Atlas messages by type"
 * )
 * class AtlasRouter {
 *     @MessageHandler(messageType = AtlasMsg.SampleMsg.class, priority = 1)
 *     void handleSample(AtlasMsg.SampleMsg msg) {
 *         samplesChannel.send(msg);
 *     }
 *
 *     @MessageHandler(messageType = AtlasMsg.SessionEventMsg.class, priority = 2)
 *     void handleSessionEvent(AtlasMsg.SessionEventMsg msg) {
 *         eventsChannel.send(msg);
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.annotation.otp.OtpProcess
 * @see org.acme.Proc
 */
package org.acme.annotation.messaging;
