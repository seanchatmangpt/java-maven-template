package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a routing pattern — EIP message routing.
 *
 * <p>Routing patterns determine where messages are sent based on their content,
 * headers, or external configuration.
 *
 * <h2>Routing Patterns</h2>
 *
 * <table border="1">
 *   <caption>Routing Pattern Types</caption>
 *   <tr><th>Pattern</th><th>Description</th></tr>
 *   <tr><td>{@code CONTENT_BASED_ROUTER}</td><td>Routes based on message content</td></tr>
 *   <tr><td>{@code MESSAGE_FILTER}</td><td>Drops messages that don't match criteria</td></tr>
 *   <tr><td>{@code DYNAMIC_ROUTER}</td><td>Routes based on configurable rules</td></tr>
 *   <tr><td>{@code RECIPIENT_LIST}</td><td>Sends to multiple recipients</td></tr>
 *   <tr><td>{@code SPLITTER}</td><td>Splits message into multiple parts</td></tr>
 *   <tr><td>{@code AGGREGATOR}</td><td>Combines multiple messages into one</td></tr>
 *   <tr><td>{@code RESQUENCER}</td><td>Reorders messages by sequence</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.ROUTING)
 * @EipRouting(
 *     pattern = RoutingPattern.CONTENT_BASED_ROUTER,
 *     routesTo = {"samples", "events", "commands"},
 *     defaultRoute = "dead-letter",
 *     description = "Routes Atlas messages by payload type"
 * )
 * class AtlasRouter {
 *     MessageChannel route(AtlasMsg msg) {
 *         return switch (msg) {
 *             case AtlasMsg.SampleMsg s -> samplesChannel;
 *             case AtlasMsg.SessionEventMsg e -> eventsChannel;
 *             case AtlasMsg.StrategyCmdMsg c -> commandsChannel;
 *         };
 *     }
 * }
 * }</pre>
 *
 * @see EipPattern
 * @see MessageChannel
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EipRouting {

    /**
     * Routing pattern types from Enterprise Integration Patterns.
     */
    enum RoutingPattern {
        /** Routes messages based on content evaluation. */
        CONTENT_BASED_ROUTER,

        /** Drops messages that don't match filter criteria. */
        MESSAGE_FILTER,

        /** Routes based on externally configurable rules. */
        DYNAMIC_ROUTER,

        /** Sends to a list of recipients. */
        RECIPIENT_LIST,

        /** Splits a message into multiple messages. */
        SPLITTER,

        /** Combines multiple messages into one. */
        AGGREGATOR,

        /** Reorders messages based on sequence number. */
        RESEQUENCER,

        /** Composes messages into a single message. */
        COMPOSED_MESSAGE_PROCESSOR
    }

    /**
     * The specific routing pattern.
     *
     * @return the routing pattern type
     */
    RoutingPattern pattern();

    /**
     * Names of channels this router can send to.
     *
     * @return array of destination channel names
     */
    String[] routesTo() default {};

    /**
     * Default channel for unmatched messages.
     *
     * @return default channel name (empty = drop unmatched)
     */
    String defaultRoute() default "";

    /**
     * Human-readable description of this routing logic.
     *
     * @return description text
     */
    String description() default "";
}
