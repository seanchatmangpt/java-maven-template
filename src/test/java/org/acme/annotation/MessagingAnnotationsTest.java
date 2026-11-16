package org.acme.annotation;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import java.util.List;

import org.acme.annotation.messaging.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Comprehensive tests for the EIP Messaging annotation suite.
 *
 * <p>Verifies that all 10 messaging annotations:
 * <ul>
 *   <li>Have runtime retention</li>
 *   <li>Are documented</li>
 *   <li>Have correct target elements</li>
 *   <li>Can be applied to types/methods correctly</li>
 * </ul>
 */
@DisplayName("EIP Messaging Annotation Suite Tests")
class MessagingAnnotationsTest {

    // ═══════════════════════════════════════════════════════════════════════════════
    // SAMPLE ANNOTATED TYPES FOR TESTING
    // ═══════════════════════════════════════════════════════════════════════════════

    @EipPattern(
        category = EipPattern.Category.ROUTING,
        pattern = "Content-Based Router",
        reference = "https://www.enterpriseintegrationpatterns.com/ContentBasedRouter.html"
    )
    @EipRouting(
        pattern = EipRouting.RoutingPattern.CONTENT_BASED_ROUTER,
        routesTo = {"samples", "events", "commands"},
        defaultRoute = "dead-letter",
        description = "Test router"
    )
    static class TestRouterDefinition {}

    @EipPattern(category = EipPattern.Category.ORCHESTRATION)
    @EipOrchestration(
        pattern = EipOrchestration.OrchestrationPattern.PROCESS_MANAGER,
        sagaStates = {"INIT", "RUNNING", "COMPLETE"},
        correlationId = "processId",
        description = "Test process manager"
    )
    static class TestProcessManagerDefinition {}

    @EipPattern(category = EipPattern.Category.RESILIENCE)
    @EipResilience(
        pattern = EipResilience.ResiliencePattern.DEAD_LETTER_CHANNEL,
        maxRetries = 3,
        retryPolicy = "exponential-backoff",
        description = "Test dead letter"
    )
    @DeadLetter(
        reasons = {"DESERIALIZATION_ERROR", "VALIDATION_ERROR"},
        persist = true,
        maxEntries = 5000,
        description = "Test dead letter channel"
    )
    static class TestDeadLetterChannelDefinition {}

    @EipPattern(category = EipPattern.Category.TRANSFORMATION)
    @EipTransformation(
        pattern = EipTransformation.TransformationPattern.CONTENT_ENRICHER,
        sourceFormat = "raw",
        targetFormat = "enriched",
        description = "Test enricher"
    )
    static class TestEnricherDefinition {}

    @MessageChannel(
        name = "test-channel",
        type = MessageChannel.ChannelType.POINT_TO_POINT,
        capacity = 1000,
        description = "Test channel"
    )
    static class TestChannelDefinition {}

    static class TestHandlerClass {
        @MessageHandler(
            messageType = String.class,
            priority = 1,
            async = true,
            description = "Test handler"
        )
        void handleString(String msg) {}

        @MessageHandler(
            messageType = Integer.class,
            priority = 2,
            async = false
        )
        void handleInteger(Integer msg) {}
    }

    record TestMessageWithCorrelationId(@CorrelationId String traceId, String payload) {}

    // ═══════════════════════════════════════════════════════════════════════════════
    // RETENTION AND DOCUMENTATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Retention Policy Tests")
    class RetentionPolicyTests {

        @Test
        @DisplayName("All messaging annotations have RUNTIME retention")
        void allMessagingAnnotationsHaveRuntimeRetention() {
            List<Class<? extends java.lang.annotation.Annotation>> annotations = List.of(
                EipPattern.class, EipRouting.class, EipOrchestration.class,
                EipResilience.class, EipTransformation.class,
                MessageHandler.class, MessageChannel.class,
                CorrelationId.class, DeadLetter.class
            );

            for (Class<? extends java.lang.annotation.Annotation> anno : annotations) {
                Retention retention = anno.getAnnotation(Retention.class);
                assertThat(retention)
                    .as("%s should have @Retention", anno.getSimpleName())
                    .isNotNull();
                assertThat(retention.value())
                    .as("%s should have RUNTIME retention", anno.getSimpleName())
                    .isEqualTo(java.lang.annotation.RetentionPolicy.RUNTIME);
            }
        }

        @Test
        @DisplayName("All messaging annotations are documented")
        void allMessagingAnnotationsAreDocumented() {
            List<Class<? extends java.lang.annotation.Annotation>> annotations = List.of(
                EipPattern.class, EipRouting.class, EipOrchestration.class,
                EipResilience.class, EipTransformation.class,
                MessageHandler.class, MessageChannel.class,
                CorrelationId.class, DeadLetter.class
            );

            for (Class<? extends java.lang.annotation.Annotation> anno : annotations) {
                Documented documented = anno.getAnnotation(Documented.class);
                assertThat(documented)
                    .as("%s should have @Documented", anno.getSimpleName())
                    .isNotNull();
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TARGET TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Target Element Tests")
    class TargetElementTests {

        @Test
        @DisplayName("MessageHandler targets methods")
        void messageHandlerTargetsMethods() {
            Target target = MessageHandler.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).contains(ElementType.METHOD);
        }

        @Test
        @DisplayName("CorrelationId targets fields and record components")
        void correlationIdTargetsFieldsAndRecords() {
            Target target = CorrelationId.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value())
                .containsAnyOf(ElementType.FIELD, ElementType.RECORD_COMPONENT);
        }

        @Test
        @DisplayName("Type annotations target types")
        void typeAnnotationsTargetTypes() {
            List<Class<? extends java.lang.annotation.Annotation>> typeAnnotations = List.of(
                EipPattern.class, EipRouting.class, EipOrchestration.class,
                EipResilience.class, EipTransformation.class,
                MessageChannel.class, DeadLetter.class
            );

            for (Class<? extends java.lang.annotation.Annotation> anno : typeAnnotations) {
                Target target = anno.getAnnotation(Target.class);
                assertThat(target)
                    .as("%s should have @Target", anno.getSimpleName())
                    .isNotNull();
                assertThat(target.value())
                    .as("%s should target TYPE", anno.getSimpleName())
                    .contains(ElementType.TYPE);
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ENUM TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Enum Tests")
    class EnumTests {

        @Test
        @DisplayName("EipPattern.Category has 4 categories")
        void eipPatternCategoryHas4Values() {
            EipPattern.Category[] categories = EipPattern.Category.values();
            assertThat(categories).hasSize(4);
            assertThat(categories).extracting(Enum::name)
                .containsExactlyInAnyOrder("ROUTING", "ORCHESTRATION", "RESILIENCE", "TRANSFORMATION");
        }

        @Test
        @DisplayName("EipRouting.RoutingPattern has all routing patterns")
        void routingPatternHasAllValues() {
            EipRouting.RoutingPattern[] patterns = EipRouting.RoutingPattern.values();
            assertThat(patterns).hasSize(8);
            assertThat(patterns).extracting(Enum::name)
                .containsExactlyInAnyOrder(
                    "CONTENT_BASED_ROUTER", "MESSAGE_FILTER", "DYNAMIC_ROUTER",
                    "RECIPIENT_LIST", "SPLITTER", "AGGREGATOR", "RESEQUENCER",
                    "COMPOSED_MESSAGE_PROCESSOR"
                );
        }

        @Test
        @DisplayName("EipOrchestration.OrchestrationPattern has all orchestration patterns")
        void orchestrationPatternHasAllValues() {
            EipOrchestration.OrchestrationPattern[] patterns = EipOrchestration.OrchestrationPattern.values();
            assertThat(patterns).hasSize(4);
            assertThat(patterns).extracting(Enum::name)
                .containsExactlyInAnyOrder(
                    "PROCESS_MANAGER", "SCATTER_GATHER", "ROUTING_SLIP", "SAGA"
                );
        }

        @Test
        @DisplayName("EipResilience.ResiliencePattern has all resilience patterns")
        void resiliencePatternHasAllValues() {
            EipResilience.ResiliencePattern[] patterns = EipResilience.ResiliencePattern.values();
            assertThat(patterns).hasSize(6);
            assertThat(patterns).extracting(Enum::name)
                .containsExactlyInAnyOrder(
                    "DEAD_LETTER_CHANNEL", "INVALID_MESSAGE_CHANNEL", "SUPERVISION_STORM",
                    "CONTROL_BUS", "CIRCUIT_BREAKER", "RETRY"
                );
        }

        @Test
        @DisplayName("EipTransformation.TransformationPattern has all transformation patterns")
        void transformationPatternHasAllValues() {
            EipTransformation.TransformationPattern[] patterns = EipTransformation.TransformationPattern.values();
            assertThat(patterns).hasSize(6);
            assertThat(patterns).extracting(Enum::name)
                .containsExactlyInAnyOrder(
                    "CONTENT_ENRICHER", "CONTENT_FILTER", "MESSAGE_TRANSLATOR",
                    "WIRE_TAP", "NORMALIZER", "CLAIM_CHECK"
                );
        }

        @Test
        @DisplayName("MessageChannel.ChannelType has all channel types")
        void channelTypeHasAllValues() {
            MessageChannel.ChannelType[] types = MessageChannel.ChannelType.values();
            assertThat(types).hasSize(4);
            assertThat(types).extracting(Enum::name)
                .containsExactlyInAnyOrder(
                    "POINT_TO_POINT", "PUB_SUB", "REQUEST_REPLY", "DATATYPE"
                );
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATION ATTRIBUTE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Annotation Attribute Tests")
    class AnnotationAttributeTests {

        @Test
        @DisplayName("Can read EipPattern attributes")
        void canReadEipPatternAttributes() {
            EipPattern pattern = TestRouterDefinition.class.getAnnotation(EipPattern.class);
            assertThat(pattern).isNotNull();
            assertThat(pattern.category()).isEqualTo(EipPattern.Category.ROUTING);
            assertThat(pattern.pattern()).isEqualTo("Content-Based Router");
            assertThat(pattern.reference()).contains("enterpriseintegrationpatterns.com");
        }

        @Test
        @DisplayName("Can read EipRouting attributes")
        void canReadEipRoutingAttributes() {
            EipRouting routing = TestRouterDefinition.class.getAnnotation(EipRouting.class);
            assertThat(routing).isNotNull();
            assertThat(routing.pattern()).isEqualTo(EipRouting.RoutingPattern.CONTENT_BASED_ROUTER);
            assertThat(routing.routesTo()).containsExactly("samples", "events", "commands");
            assertThat(routing.defaultRoute()).isEqualTo("dead-letter");
        }

        @Test
        @DisplayName("Can read EipOrchestration attributes")
        void canReadEipOrchestrationAttributes() {
            EipOrchestration orchestration = TestProcessManagerDefinition.class.getAnnotation(EipOrchestration.class);
            assertThat(orchestration).isNotNull();
            assertThat(orchestration.pattern()).isEqualTo(EipOrchestration.OrchestrationPattern.PROCESS_MANAGER);
            assertThat(orchestration.sagaStates()).containsExactly("INIT", "RUNNING", "COMPLETE");
            assertThat(orchestration.correlationId()).isEqualTo("processId");
        }

        @Test
        @DisplayName("Can read EipResilience attributes")
        void canReadEipResilienceAttributes() {
            EipResilience resilience = TestDeadLetterChannelDefinition.class.getAnnotation(EipResilience.class);
            assertThat(resilience).isNotNull();
            assertThat(resilience.pattern()).isEqualTo(EipResilience.ResiliencePattern.DEAD_LETTER_CHANNEL);
            assertThat(resilience.maxRetries()).isEqualTo(3);
            assertThat(resilience.retryPolicy()).isEqualTo("exponential-backoff");
        }

        @Test
        @DisplayName("Can read DeadLetter attributes")
        void canReadDeadLetterAttributes() {
            DeadLetter deadLetter = TestDeadLetterChannelDefinition.class.getAnnotation(DeadLetter.class);
            assertThat(deadLetter).isNotNull();
            assertThat(deadLetter.reasons()).containsExactly("DESERIALIZATION_ERROR", "VALIDATION_ERROR");
            assertThat(deadLetter.persist()).isTrue();
            assertThat(deadLetter.maxEntries()).isEqualTo(5000);
        }

        @Test
        @DisplayName("Can read MessageChannel attributes")
        void canReadMessageChannelAttributes() {
            MessageChannel channel = TestChannelDefinition.class.getAnnotation(MessageChannel.class);
            assertThat(channel).isNotNull();
            assertThat(channel.name()).isEqualTo("test-channel");
            assertThat(channel.type()).isEqualTo(MessageChannel.ChannelType.POINT_TO_POINT);
            assertThat(channel.capacity()).isEqualTo(1000);
        }

        @Test
        @DisplayName("Can read MessageHandler attributes from methods")
        void canReadMessageHandlerAttributes() throws NoSuchMethodException {
            var method = TestHandlerClass.class.getMethod("handleString", String.class);
            MessageHandler handler = method.getAnnotation(MessageHandler.class);
            assertThat(handler).isNotNull();
            assertThat(handler.messageType()).isEqualTo(String.class);
            assertThat(handler.priority()).isEqualTo(1);
            assertThat(handler.async()).isTrue();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // DEFAULT VALUE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Default Value Tests")
    class DefaultValueTests {

        @Test
        @DisplayName("EipRouting has correct defaults")
        void eipRoutingHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(EipRouting.class.getMethod("routesTo").getDefaultValue())
                .isEqualTo(new String[]{});
            assertThat(EipRouting.class.getMethod("defaultRoute").getDefaultValue())
                .isEqualTo("");
        }

        @Test
        @DisplayName("EipResilience has correct defaults")
        void eipResilienceHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(EipResilience.class.getMethod("maxRetries").getDefaultValue())
                .isEqualTo(3);
            assertThat(EipResilience.class.getMethod("retryPolicy").getDefaultValue())
                .isEqualTo("exponential-backoff");
        }

        @Test
        @DisplayName("MessageHandler has correct defaults")
        void messageHandlerHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(MessageHandler.class.getMethod("priority").getDefaultValue())
                .isEqualTo(0);
            assertThat(MessageHandler.class.getMethod("async").getDefaultValue())
                .isEqualTo(false);
        }

        @Test
        @DisplayName("MessageChannel has correct defaults")
        void messageChannelHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(MessageChannel.class.getMethod("type").getDefaultValue())
                .isEqualTo(MessageChannel.ChannelType.POINT_TO_POINT);
            assertThat(MessageChannel.class.getMethod("capacity").getDefaultValue())
                .isEqualTo(10000);
        }

        @Test
        @DisplayName("DeadLetter has correct defaults")
        void deadLetterHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(DeadLetter.class.getMethod("persist").getDefaultValue())
                .isEqualTo(true);
            assertThat(DeadLetter.class.getMethod("maxEntries").getDefaultValue())
                .isEqualTo(10000);
        }

        @Test
        @DisplayName("CorrelationId has correct defaults")
        void correlationIdHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(CorrelationId.class.getMethod("generated").getDefaultValue())
                .isEqualTo(false);
        }
    }
}
