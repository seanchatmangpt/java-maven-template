package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines a message channel for EIP messaging.
 *
 * <p>Channels are the pipes in pipes-and-filters architecture. They decouple
 * producers from consumers and can provide buffering, persistence, or
 * message ordering guarantees.
 *
 * <h2>Channel Types</h2>
 *
 * <table border="1">
 *   <caption>Channel Types</caption>
 *   <tr><th>Type</th><th>Description</th></tr>
 *   <tr><td>{@code POINT_TO_POINT}</td><td>One consumer receives each message</td></tr>
 *   <tr><td>{@code PUB_SUB}</td><td>All subscribers receive each message</td></tr>
 *   <tr><td>{@code REQUEST_REPLY}</td><td>Synchronous request-response</td></tr>
 *   <tr><td>{@code DATATYPE}</td><td>Typed channel for specific message types</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @MessageChannel(
 *     name = "samples-channel",
 *     type = ChannelType.POINT_TO_POINT,
 *     capacity = 10000,
 *     description = "High-throughput channel for telemetry samples"
 * )
 * class SamplesChannel {
 *     private final TransferQueue<AtlasMsg.SampleMsg> queue = new LinkedTransferQueue<>();
 *
 *     void send(AtlasMsg.SampleMsg msg) {
 *         queue.put(msg);
 *     }
 *
 *     AtlasMsg.SampleMsg receive() throws InterruptedException {
 *         return queue.take();
 *     }
 * }
 *
 * @MessageChannel(
 *     name = "events-bus",
 *     type = ChannelType.PUB_SUB,
 *     description = "Publish-subscribe channel for session events"
 * )
 * class EventsBus {
 *     private final List<Consumer<AtlasMsg.SessionEventMsg>> subscribers = new CopyOnWriteArrayList<>();
 *
 *     void subscribe(Consumer<AtlasMsg.SessionEventMsg> handler) {
 *         subscribers.add(handler);
 *     }
 *
 *     void publish(AtlasMsg.SessionEventMsg event) {
 *         subscribers.forEach(h -> h.accept(event));
 *     }
 * }
 * }</pre>
 *
 * @see EipPattern
 * @see MessageHandler
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface MessageChannel {

    /**
     * Message channel types.
     */
    enum ChannelType {
        /** Point-to-point: one consumer receives each message. */
        POINT_TO_POINT,

        /** Publish-subscribe: all subscribers receive each message. */
        PUB_SUB,

        /** Request-reply: synchronous request-response pattern. */
        REQUEST_REPLY,

        /** Datatype channel: typed for specific message types. */
        DATATYPE
    }

    /**
     * The name of this channel.
     *
     * <p>Used by routers and handlers to reference the channel.
     *
     * @return channel name
     */
    String name();

    /**
     * The type of this channel.
     *
     * @return channel type (default: {@code POINT_TO_POINT})
     */
    ChannelType type() default ChannelType.POINT_TO_POINT;

    /**
     * Maximum capacity for buffered channels.
     *
     * <p>Use {@code -1} for unbounded capacity (not recommended for production).
     *
     * @return max capacity (default: 10000)
     */
    int capacity() default 10000;

    /**
     * Human-readable description of this channel's purpose.
     *
     * @return description text
     */
    String description() default "";
}
