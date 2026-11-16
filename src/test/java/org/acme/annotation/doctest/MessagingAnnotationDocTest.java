package org.acme.annotation.doctest;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.ElementType;
import java.util.Arrays;
import java.util.List;

import org.acme.annotation.messaging.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DocTest for the EIP Messaging annotation suite.
 *
 * <p>Documents all 9 messaging annotations with their attributes, enum values,
 * and usage examples for Enterprise Integration Patterns.
 */
@DisplayName("EIP Messaging Annotation Documentation Tests")
class MessagingAnnotationDocTest extends AnnotationDocTester {

    private static final List<Class<? extends java.lang.annotation.Annotation>> MESSAGING_ANNOTATIONS =
            List.of(
                    EipPattern.class,
                    EipRouting.class,
                    EipOrchestration.class,
                    EipResilience.class,
                    EipTransformation.class,
                    MessageHandler.class,
                    MessageChannel.class,
                    CorrelationId.class,
                    DeadLetter.class);

    @Test
    @DisplayName("Document messaging annotation suite overview")
    void documentMessagingSuiteOverview() {
        sayNextSection("EIP Messaging Annotation Suite Overview");

        say("The Enterprise Integration Patterns (EIP) messaging annotation suite provides 9 annotations "
                + "for documenting reactive messaging patterns in the Atlas telemetry system.");

        say("The annotations are organized into four categories:");
        sayRaw("<ul>"
                + "<li><strong>ROUTING</strong> - Content-based routing, filters, splitters, aggregators</li>"
                + "<li><strong>ORCHESTRATION</strong> - Process managers, scatter-gather, sagas</li>"
                + "<li><strong>RESILIENCE</strong> - Dead letter channels, circuit breakers, retry</li>"
                + "<li><strong>TRANSFORMATION</strong> - Content enrichment, translation, wire taps</li>"
                + "</ul>");

        sayAndAssertThat("All 9 messaging annotations are available", MESSAGING_ANNOTATIONS.size() == 9);

        // Summary table
        String[][] rows = MESSAGING_ANNOTATIONS.stream()
                .map(anno -> new String[] {
                    "@" + anno.getSimpleName(),
                    hasRuntimeRetention(anno) ? "RUNTIME" : "CLASS",
                    isDocumented(anno) ? "Yes" : "No",
                    anno == MessageHandler.class ? "METHOD"
                            : (anno == CorrelationId.class ? "FIELD" : "TYPE")
                })
                .toArray(String[][]::new);

        sayTable(new String[] {"Annotation", "Retention", "Documented", "Primary Target"}, rows);

        generateDocumentation();
    }

    @Test
    @DisplayName("Document EipPattern annotation")
    void documentEipPattern() {
        sayNextSection("EipPattern - Base EIP Marker");

        say("The EipPattern annotation is the base marker for all Enterprise Integration Patterns. "
                + "It categorizes a type as implementing an EIP pattern.");

        sayAndAssertThat("EipPattern has RUNTIME retention", hasRuntimeRetention(EipPattern.class));
        sayAndAssertThat("EipPattern is documented", isDocumented(EipPattern.class));
        sayAndAssertThat("EipPattern targets TYPE", targetsElementType(EipPattern.class, ElementType.TYPE));

        sayAnnotation(EipPattern.class);

        say("The Category enum defines four pattern categories:");
        sayEnum(EipPattern.Category.class);

        sayCode(
                """
                // Example: Marking a content-based router
                @EipPattern(
                    category = EipPattern.Category.ROUTING,
                    pattern = "Content-Based Router",
                    reference = "https://www.enterpriseintegrationpatterns.com/ContentBasedRouter.html"
                )
                class TelemetryRouter {
                    // Routes telemetry based on message type
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document EipRouting annotation")
    void documentEipRouting() {
        sayNextSection("EipRouting - Routing Patterns");

        say("The EipRouting annotation documents routing patterns from the EIP catalog. "
                + "These patterns control how messages flow between components.");

        sayAnnotation(EipRouting.class);

        say("The RoutingPattern enum defines 8 routing patterns:");
        sayEnum(EipRouting.RoutingPattern.class);

        say("Pattern descriptions:");
        sayRaw("<ul>"
                + "<li><strong>CONTENT_BASED_ROUTER</strong> - Routes based on message content</li>"
                + "<li><strong>MESSAGE_FILTER</strong> - Drops messages that don't match criteria</li>"
                + "<li><strong>DYNAMIC_ROUTER</strong> - Self-configuring route table</li>"
                + "<li><strong>RECIPIENT_LIST</strong> - Sends to multiple recipients</li>"
                + "<li><strong>SPLITTER</strong> - Splits composite messages</li>"
                + "<li><strong>AGGREGATOR</strong> - Combines related messages</li>"
                + "<li><strong>RESEQUENCER</strong> - Reorders messages</li>"
                + "<li><strong>COMPOSED_MESSAGE_PROCESSOR</strong> - Splitter + router + aggregator</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Content-based router
                @EipPattern(category = Category.ROUTING)
                @EipRouting(
                    pattern = RoutingPattern.CONTENT_BASED_ROUTER,
                    routesTo = {"telemetry", "commands", "events"},
                    defaultRoute = "dead-letter",
                    description = "Routes Atlas messages by type"
                )
                class AtlasMessageRouter {
                    String route(AtlasMsg msg) {
                        return switch (msg) {
                            case AtlasMsg.Telemetry t -> "telemetry";
                            case AtlasMsg.Command c -> "commands";
                            case AtlasMsg.Event e -> "events";
                        };
                    }
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document EipOrchestration annotation")
    void documentEipOrchestration() {
        sayNextSection("EipOrchestration - Orchestration Patterns");

        say("The EipOrchestration annotation documents patterns that coordinate multiple "
                + "processing steps to fulfill a business goal.");

        sayAnnotation(EipOrchestration.class);

        say("The OrchestrationPattern enum defines 4 patterns:");
        sayEnum(EipOrchestration.OrchestrationPattern.class);

        say("Pattern descriptions:");
        sayRaw("<ul>"
                + "<li><strong>PROCESS_MANAGER</strong> - Central coordinator for multi-step processes</li>"
                + "<li><strong>SCATTER_GATHER</strong> - Broadcasts to multiple recipients and aggregates responses</li>"
                + "<li><strong>ROUTING_SLIP</strong> - Attaches itinerary to message for sequential processing</li>"
                + "<li><strong>SAGA</strong> - Manages distributed transactions with compensating actions</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Saga for order processing
                @EipPattern(category = Category.ORCHESTRATION)
                @EipOrchestration(
                    pattern = OrchestrationPattern.SAGA,
                    sagaStates = {"PENDING", "RESERVED", "CHARGED", "COMPLETED", "COMPENSATING"},
                    correlationId = "orderId",
                    description = "Order processing saga with compensation"
                )
                class OrderSaga {
                    // Implements saga state machine with compensating transactions
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document EipResilience annotation")
    void documentEipResilience() {
        sayNextSection("EipResilience - Resilience Patterns");

        say("The EipResilience annotation documents patterns that handle failures gracefully "
                + "and maintain system stability.");

        sayAnnotation(EipResilience.class);

        say("The ResiliencePattern enum defines 6 patterns:");
        sayEnum(EipResilience.ResiliencePattern.class);

        say("Pattern descriptions:");
        sayRaw("<ul>"
                + "<li><strong>DEAD_LETTER_CHANNEL</strong> - Stores messages that cannot be processed</li>"
                + "<li><strong>INVALID_MESSAGE_CHANNEL</strong> - Routes malformed messages</li>"
                + "<li><strong>SUPERVISION_STORM</strong> - OTP-style supervision with restart strategies</li>"
                + "<li><strong>CONTROL_BUS</strong> - Centralized management and monitoring</li>"
                + "<li><strong>CIRCUIT_BREAKER</strong> - Prevents cascading failures</li>"
                + "<li><strong>RETRY</strong> - Automatic retry with backoff</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Circuit breaker
                @EipPattern(category = Category.RESILIENCE)
                @EipResilience(
                    pattern = ResiliencePattern.CIRCUIT_BREAKER,
                    maxRetries = 3,
                    retryPolicy = "exponential-backoff",
                    description = "External API circuit breaker"
                )
                class ExternalApiCircuitBreaker {
                    // Opens circuit after 5 failures, half-opens after 30s
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document EipTransformation annotation")
    void documentEipTransformation() {
        sayNextSection("EipTransformation - Transformation Patterns");

        say("The EipTransformation annotation documents patterns that modify message content "
                + "or structure during processing.");

        sayAnnotation(EipTransformation.class);

        say("The TransformationPattern enum defines 6 patterns:");
        sayEnum(EipTransformation.TransformationPattern.class);

        say("Pattern descriptions:");
        sayRaw("<ul>"
                + "<li><strong>CONTENT_ENRICHER</strong> - Adds missing information to messages</li>"
                + "<li><strong>CONTENT_FILTER</strong> - Removes sensitive or unnecessary data</li>"
                + "<li><strong>MESSAGE_TRANSLATOR</strong> - Converts between data formats</li>"
                + "<li><strong>WIRE_TAP</strong> - Inspects messages without affecting flow</li>"
                + "<li><strong>NORMALIZER</strong> - Standardizes different formats to common model</li>"
                + "<li><strong>CLAIM_CHECK</strong> - Stores large payloads and passes reference</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Content enricher
                @EipPattern(category = Category.TRANSFORMATION)
                @EipTransformation(
                    pattern = TransformationPattern.CONTENT_ENRICHER,
                    sourceFormat = "raw-telemetry",
                    targetFormat = "enriched-telemetry",
                    description = "Enriches telemetry with metadata"
                )
                class TelemetryEnricher {
                    EnrichedTelemetry enrich(RawTelemetry raw) {
                        // Add timestamp, source, correlation info
                    }
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document MessageHandler annotation")
    void documentMessageHandler() {
        sayNextSection("MessageHandler - Handler Method Marker");

        say("The MessageHandler annotation marks methods that process messages from channels.");

        sayAndAssertThat("MessageHandler targets METHOD", targetsElementType(MessageHandler.class, ElementType.METHOD));

        sayAnnotation(MessageHandler.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>messageType</strong> - The message class this handler accepts</li>"
                + "<li><strong>priority</strong> - Handler priority for ordering (default: 0)</li>"
                + "<li><strong>async</strong> - Whether to process asynchronously (default: false)</li>"
                + "<li><strong>description</strong> - Human-readable description</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Message handlers
                class TelemetryHandlers {
                    @MessageHandler(
                        messageType = TelemetryMsg.class,
                        priority = 1,
                        async = true,
                        description = "Processes telemetry events"
                    )
                    void handleTelemetry(TelemetryMsg msg) {
                        // Process telemetry
                    }

                    @MessageHandler(
                        messageType = CommandMsg.class,
                        priority = 2,
                        async = false
                    )
                    Result<Void, CommandError> handleCommand(CommandMsg cmd) {
                        // Process command synchronously
                    }
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document MessageChannel annotation")
    void documentMessageChannel() {
        sayNextSection("MessageChannel - Channel Definition");

        say("The MessageChannel annotation documents message channels that connect producers and consumers.");

        sayAnnotation(MessageChannel.class);

        say("The ChannelType enum defines 4 channel types:");
        sayEnum(MessageChannel.ChannelType.class);

        say("Channel type descriptions:");
        sayRaw("<ul>"
                + "<li><strong>POINT_TO_POINT</strong> - One consumer receives each message</li>"
                + "<li><strong>PUB_SUB</strong> - All subscribers receive each message</li>"
                + "<li><strong>REQUEST_REPLY</strong> - Expects a response for each request</li>"
                + "<li><strong>DATATYPE</strong> - Type-specific channel for data conversion</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Channel definitions
                @MessageChannel(
                    name = "telemetry-events",
                    type = ChannelType.PUB_SUB,
                    capacity = 10000,
                    description = "Broadcast telemetry events to all subscribers"
                )
                interface TelemetryEventChannel {}

                @MessageChannel(
                    name = "command-requests",
                    type = ChannelType.REQUEST_REPLY,
                    capacity = 100
                )
                interface CommandRequestChannel {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document CorrelationId annotation")
    void documentCorrelationId() {
        sayNextSection("CorrelationId - Correlation Field Marker");

        say("The CorrelationId annotation marks fields that hold correlation identifiers "
                + "for tracking messages across the system.");

        sayAndAssertThat(
                "CorrelationId targets FIELD",
                targetsElementType(CorrelationId.class, ElementType.FIELD)
                        || targetsElementType(CorrelationId.class, ElementType.RECORD_COMPONENT));

        sayAnnotation(CorrelationId.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>generated</strong> - Whether the ID is auto-generated (default: false)</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Correlation ID in messages
                record TelemetryEvent(
                    @CorrelationId String traceId,
                    String source,
                    Map<String, Object> payload
                ) {}

                record CommandRequest(
                    @CorrelationId(generated = true) String commandId,
                    String target,
                    String action
                ) {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document DeadLetter annotation")
    void documentDeadLetter() {
        sayNextSection("DeadLetter - Dead Letter Channel Marker");

        say("The DeadLetter annotation marks types that represent dead letter channels "
                + "for storing undeliverable messages.");

        sayAnnotation(DeadLetter.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>reasons</strong> - Array of reasons messages end up here</li>"
                + "<li><strong>persist</strong> - Whether to persist dead letters (default: true)</li>"
                + "<li><strong>maxEntries</strong> - Maximum entries to store (default: 10000)</li>"
                + "<li><strong>description</strong> - Human-readable description</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Dead letter channel
                @EipPattern(category = Category.RESILIENCE)
                @EipResilience(pattern = ResiliencePattern.DEAD_LETTER_CHANNEL)
                @DeadLetter(
                    reasons = {
                        "DESERIALIZATION_ERROR",
                        "VALIDATION_ERROR",
                        "PROCESSING_TIMEOUT",
                        "CIRCUIT_OPEN"
                    },
                    persist = true,
                    maxEntries = 5000,
                    description = "Stores failed Atlas messages for analysis"
                )
                class AtlasDeadLetterChannel {
                    void store(DeadLetterEntry entry) {
                        // Persist to database
                    }
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document combined pattern example")
    void documentCombinedPattern() {
        sayNextSection("Combined Pattern Example - Atlas Session Manager");

        say("This example shows how multiple annotations combine to document a complete "
                + "process that uses both OTP and EIP patterns.");

        sayCode(
                """
                // Complete example: Session manager with OTP + EIP annotations
                @OtpPrimitive(value = OtpPrimitive.Primitive.PROC, description = "Session process")
                @OtpProcess(
                    stateType = SessionData.class,
                    messageType = SessionMsg.class,
                    trapExits = true
                )
                @OtpRegistered(name = "session-manager")
                @EipPattern(
                    category = EipPattern.Category.ORCHESTRATION,
                    pattern = "Process Manager",
                    reference = "https://www.enterpriseintegrationpatterns.com/ProcessManager.html"
                )
                @EipOrchestration(
                    pattern = EipOrchestration.OrchestrationPattern.PROCESS_MANAGER,
                    sagaStates = {"INIT", "ACTIVE", "EXPIRING", "TERMINATED"},
                    correlationId = "sessionId"
                )
                record SessionData(
                    @CorrelationId SessionId sessionId,
                    SessionPhase phase,
                    Instant createdAt,
                    Map<String, Object> context
                ) {
                    static SessionData init(SessionId id) {
                        return new SessionData(id, SessionPhase.INIT, Instant.now(), Map.of());
                    }
                }

                // Message hierarchy
                @OtpMessage(sealed = true, correlationId = "sessionId")
                sealed interface SessionMsg permits SessionMsg.Command, SessionMsg.Event {
                    @CorrelationId String sessionId();

                    record Command(@CorrelationId String sessionId, String action) implements SessionMsg {}
                    record Event(@CorrelationId String sessionId, String type) implements SessionMsg {}
                }

                // Dead letter for failed sessions
                @DeadLetter(
                    reasons = {"SESSION_EXPIRED", "VALIDATION_FAILED", "TIMEOUT"},
                    persist = true,
                    maxEntries = 1000
                )
                record FailedSessionEntry(
                    @CorrelationId String sessionId,
                    String reason,
                    Instant failedAt,
                    String payload
                ) {}
                """,
                "java");

        say("This demonstrates the annotation suite's ability to document:");
        sayRaw("<ul>"
                + "<li>OTP process definition with state and message types</li>"
                + "<li>Process registration for discovery</li>"
                + "<li>EIP process manager pattern</li>"
                + "<li>Saga orchestration with state machine</li>"
                + "<li>Correlation ID tracking across all messages</li>"
                + "<li>Dead letter channel for failed sessions</li>"
                + "</ul>");

        generateDocumentation();
    }
}
