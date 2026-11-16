package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a transformation pattern — EIP message transformation.
 *
 * <p>Transformation patterns modify message content, structure, or format
 * to enable interoperability between different systems.
 *
 * <h2>Transformation Patterns</h2>
 *
 * <table border="1">
 *   <caption>Transformation Pattern Types</caption>
 *   <tr><th>Pattern</th><th>Description</th></tr>
 *   <tr><td>{@code CONTENT_ENRICHER}</td><td>Adds data to messages from external source</td></tr>
 *   <tr><td>{@code CONTENT_FILTER}</td><td>Removes sensitive/unnecessary data</td></tr>
 *   <tr><td>{@code MESSAGE_TRANSLATOR}</td><th>Converts between message formats</td></tr>
 *   <tr><td>{@code WIRE_TAP}</td><td>Inspects messages without affecting flow</td></tr>
 *   <tr><td>{@code NORMALIZER}</td><td>Converts heterogeneous formats to canonical</td></tr>
 *   <tr><td>{@code CLAIM_CHECK}</td><td>Stores large payload, passes reference</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.TRANSFORMATION)
 * @EipTransformation(
 *     pattern = TransformationPattern.CONTENT_ENRICHER,
 *     sourceFormat = "raw-sample",
 *     targetFormat = "enriched-sample",
 *     description = "Enriches raw samples with parameter metadata"
 * )
 * class SampleEnricher {
 *     private final Map<ParameterId, ParameterSpec> specs;
 *
 *     EnrichedSample enrich(Sample raw) {
 *         var spec = specs.get(raw.parameterId());
 *         return new EnrichedSample(
 *             raw,
 *             spec.name(),
 *             spec.unit(),
 *             computePhysicalValue(raw, spec)
 *         );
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
public @interface EipTransformation {

    /**
     * Transformation pattern types from Enterprise Integration Patterns.
     */
    enum TransformationPattern {
        /** Adds data to messages from an external source. */
        CONTENT_ENRICHER,

        /** Removes sensitive or unnecessary data from messages. */
        CONTENT_FILTER,

        /** Converts messages between different formats. */
        MESSAGE_TRANSLATOR,

        /** Inspects messages without affecting the main flow. */
        WIRE_TAP,

        /** Converts heterogeneous formats to a canonical format. */
        NORMALIZER,

        /** Stores large payload and passes a reference (claim check). */
        CLAIM_CHECK
    }

    /**
     * The specific transformation pattern.
     *
     * @return the transformation pattern type
     */
    TransformationPattern pattern();

    /**
     * Source format description.
     *
     * @return source format name
     */
    String sourceFormat() default "";

    /**
     * Target format description.
     *
     * @return target format name
     */
    String targetFormat() default "";

    /**
     * Human-readable description of this transformation logic.
     *
     * @return description text
     */
    String description() default "";
}
