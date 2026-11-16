package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Base marker annotation for Enterprise Integration Patterns (EIP).
 *
 * <p>Use this annotation to mark any class that implements an EIP pattern.
 * Specialized annotations ({@link EipRouting}, {@link EipOrchestration}, etc.)
 * extend this with pattern-specific attributes.
 *
 * <h2>Pattern Categories</h2>
 *
 * <ul>
 *   <li>{@link Category#ROUTING} — Message routing patterns</li>
 *   <li>{@link Category#ORCHESTRATION} — Process coordination patterns</li>
 *   <li>{@link Category#RESILIENCE} — Fault tolerance patterns</li>
 *   <li>{@link Category#TRANSFORMATION} — Message transformation patterns</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(
 *     category = Category.ROUTING,
 *     pattern = "Content-Based Router",
 *     reference = "https://www.enterpriseintegrationpatterns.com/ContentBasedRouter.html"
 * )
 * class AtlasMessageRouter {
 *     // Implementation
 * }
 * }</pre>
 *
 * @see EipRouting
 * @see EipOrchestration
 * @see EipResilience
 * @see EipTransformation
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EipPattern {

    /**
     * The category of EIP pattern.
     */
    enum Category {
        /** Message routing: Content-Based Router, Filter, Dynamic Router, Splitter */
        ROUTING,

        /** Process coordination: Process Manager, Scatter-Gather, Routing Slip */
        ORCHESTRATION,

        /** Fault tolerance: Dead Letter, Supervision Storm, Control Bus */
        RESILIENCE,

        /** Message transformation: Enricher, Translator, Wire Tap, Normalizer */
        TRANSFORMATION
    }

    /**
     * The category of this EIP pattern.
     *
     * @return the pattern category
     */
    Category category();

    /**
     * The specific EIP pattern name.
     *
     * @return pattern name (e.g., "Content-Based Router")
     */
    String pattern() default "";

    /**
     * Reference URL to the EIP catalog entry.
     *
     * @return URL to pattern documentation
     */
    String reference() default "";
}
