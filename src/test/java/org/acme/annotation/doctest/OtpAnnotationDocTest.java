package org.acme.annotation.doctest;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.ElementType;
import java.util.Arrays;
import java.util.List;

import org.acme.annotation.otp.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DocTest for the OTP annotation suite.
 *
 * <p>Documents all 20 OTP annotations with their attributes, retention policies,
 * and usage examples.
 */
@DisplayName("OTP Annotation Documentation Tests")
class OtpAnnotationDocTest extends AnnotationDocTester {

    private static final List<Class<? extends java.lang.annotation.Annotation>> OTP_ANNOTATIONS = List.of(
            OtpPrimitive.class,
            OtpProcess.class,
            OtpProcessState.class,
            OtpMessage.class,
            OtpSupervisor.class,
            OtpSupervised.class,
            OtpStateMachine.class,
            OtpState.class,
            OtpEvent.class,
            OtpTransition.class,
            OtpLinked.class,
            OtpMonitored.class,
            OtpMonitor.class,
            OtpRegistered.class,
            OtpTimer.class,
            OtpGenEvent.class,
            OtpEventHandler.class,
            OtpCrashRecovery.class,
            OtpParallel.class,
            OtpResult.class);

    @AfterAll
    static void generateDocs() {
        // Documentation is generated per-test
    }

    @Test
    @DisplayName("Document OTP annotation suite overview")
    void documentOtpSuiteOverview() {
        sayNextSection("JOTP Annotation Suite Overview");

        say("The JOTP (Java OTP) annotation suite provides 20 annotations for documenting "
                + "Erlang/OTP primitives implemented in Java 26. These annotations are purely "
                + "documentary and do not affect runtime behavior.");

        say("All annotations follow these conventions:");
        sayRaw("<ul>"
                + "<li><strong>Runtime retention</strong> - Available via reflection at runtime</li>"
                + "<li><strong>Documented</strong> - Included in Javadoc generation</li>"
                + "<li><strong>Type or Method targets</strong> - Applied to classes, interfaces, records, or methods</li>"
                + "</ul>");

        sayAndAssertThat("All 20 OTP annotations are available", OTP_ANNOTATIONS.size() == 20);

        // Summary table
        String[][] rows = OTP_ANNOTATIONS.stream()
                .map(anno -> new String[] {
                    "@" + anno.getSimpleName(),
                    hasRuntimeRetention(anno) ? "RUNTIME" : "CLASS",
                    isDocumented(anno) ? "Yes" : "No",
                    targetsElementType(anno, ElementType.TYPE) ? "TYPE" : "METHOD"
                })
                .toArray(String[][]::new);

        sayTable(new String[] {"Annotation", "Retention", "Documented", "Primary Target"}, rows);

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpPrimitive annotation")
    void documentOtpPrimitive() {
        sayNextSection("OtpPrimitive - Base OTP Marker");

        say("The OtpPrimitive annotation is the base marker for all OTP primitive types. "
                + "It categorizes a class as implementing one of the 15 OTP behaviors.");

        sayAndAssertThat("OtpPrimitive has RUNTIME retention", hasRuntimeRetention(OtpPrimitive.class));
        sayAndAssertThat("OtpPrimitive is documented", isDocumented(OtpPrimitive.class));
        sayAndAssertThat("OtpPrimitive targets TYPE", targetsElementType(OtpPrimitive.class, ElementType.TYPE));

        sayAnnotation(OtpPrimitive.class);

        say("The Primitive enum defines 15 OTP primitive types:");
        sayEnum(OtpPrimitive.Primitive.class);

        sayCode(
                """
                // Example usage
                @OtpPrimitive(value = OtpPrimitive.Primitive.PROC, description = "Session process")
                record SessionProcess(SessionState state) {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpProcess annotation")
    void documentOtpProcess() {
        sayNextSection("OtpProcess - Process Definition");

        say("The OtpProcess annotation marks a type as an OTP process (gen_server equivalent). "
                + "It specifies the state type, message type, and exit trapping behavior.");

        sayAndAssertThat("OtpProcess has RUNTIME retention", hasRuntimeRetention(OtpProcess.class));
        sayAndAssertThat("OtpProcess is documented", isDocumented(OtpProcess.class));

        sayAnnotation(OtpProcess.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>stateType</strong> - The class holding process state</li>"
                + "<li><strong>messageType</strong> - The sealed interface for messages</li>"
                + "<li><strong>trapExits</strong> - Whether to convert exit signals to messages (default: false)</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Session manager process
                @OtpPrimitive(Primitive.PROC)
                @OtpProcess(
                    stateType = SessionData.class,
                    messageType = SessionMsg.class,
                    trapExits = true
                )
                @OtpRegistered(name = "session-manager")
                record SessionData(SessionId id, SessionPhase phase) {
                    static SessionData init(SessionId sid) {
                        return new SessionData(sid, SessionPhase.INIT);
                    }
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpSupervisor annotation")
    void documentOtpSupervisor() {
        sayNextSection("OtpSupervisor - Supervision Tree");

        say("The OtpSupervisor annotation configures OTP supervision trees. "
                + "It defines restart strategies and intensity limits.");

        sayAndAssertThat("OtpSupervisor has RUNTIME retention", hasRuntimeRetention(OtpSupervisor.class));
        sayAndAssertThat("OtpSupervisor is documented", isDocumented(OtpSupervisor.class));

        sayAnnotation(OtpSupervisor.class);

        say("The Strategy enum defines three restart strategies:");
        sayEnum(OtpSupervisor.Strategy.class);

        say("Strategy semantics:");
        sayRaw("<ul>"
                + "<li><strong>ONE_FOR_ONE</strong> - Only the crashed child is restarted</li>"
                + "<li><strong>ONE_FOR_ALL</strong> - All children are restarted when any crashes</li>"
                + "<li><strong>REST_FOR_ONE</strong> - The crashed child and all started after it are restarted</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Top-level supervisor
                @OtpPrimitive(Primitive.SUPERVISOR)
                @OtpSupervisor(
                    strategy = OtpSupervisor.Strategy.ONE_FOR_ONE,
                    maxRestarts = 5,
                    restartWindowSeconds = 60,
                    description = "Application supervisor"
                )
                class AppSupervisor extends Supervisor {
                    // Child specs defined via @OtpSupervised
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpStateMachine annotation")
    void documentOtpStateMachine() {
        sayNextSection("OtpStateMachine - gen_statem Behavior");

        say("The OtpStateMachine annotation marks types implementing OTP's gen_statem behavior. "
                + "It separates state, event, and data types for type-safe state machines.");

        sayAndAssertThat("OtpStateMachine has RUNTIME retention", hasRuntimeRetention(OtpStateMachine.class));
        sayAndAssertThat("OtpStateMachine is documented", isDocumented(OtpStateMachine.class));

        sayAnnotation(OtpStateMachine.class);

        say("Related annotations:");
        sayRaw("<ul>"
                + "<li><strong>@OtpState</strong> - Marks state types with transition info</li>"
                + "<li><strong>@OtpEvent</strong> - Marks event types with valid source states</li>"
                + "<li><strong>@OtpTransition</strong> - Marks transition handler methods</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Turnstile state machine
                @OtpPrimitive(Primitive.STATE_MACHINE)
                @OtpStateMachine(
                    stateType = TurnstileState.class,
                    eventType = TurnstileEvent.class,
                    dataType = TurnstileData.class,
                    initialState = "Locked"
                )
                class Turnstile {}

                @OtpState(isTerminal = false, transitionsTo = {"Unlocked"})
                record LockedState() implements TurnstileState {}

                @OtpEvent(validFromStates = {"Locked"})
                record CoinEvent(int amount) implements TurnstileEvent {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document process relationship annotations")
    void documentProcessRelationships() {
        sayNextSection("Process Relationships");

        say("OTP provides several mechanisms for process relationships. "
                + "These annotations document linking, monitoring, and registration.");

        say("<strong>@OtpLinked</strong> - Bilateral crash propagation");
        sayAnnotation(OtpLinked.class);
        say("When linked processes crash, exit signals propagate bidirectionally. "
                + "Use trapExits to convert these to mailbox messages.");

        say("<strong>@OtpMonitored</strong> - Unilateral monitoring");
        sayAnnotation(OtpMonitored.class);
        say("Monitoring provides one-way DOWN notifications without crash propagation.");

        say("<strong>@OtpMonitor</strong> - Monitor provider");
        sayAnnotation(OtpMonitor.class);

        say("<strong>@OtpRegistered</strong> - Process registry");
        sayAnnotation(OtpRegistered.class);
        say("Registers the process with a global name for discovery via ProcessRegistry.whereis().");

        sayCode(
                """
                // Example: Linked processes
                @OtpLinked(to = "database-pool", bidirectional = true)
                @OtpMonitored(target = "config-server", downHandler = "handleConfigDown")
                @OtpRegistered(name = "worker-1", failIfExists = false)
                class WorkerProcess {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document event and timer annotations")
    void documentEventAndTimer() {
        sayNextSection("Event Handling & Timers");

        say("<strong>@OtpGenEvent</strong> - Event manager behavior");
        sayAnnotation(OtpGenEvent.class);
        say("Implements OTP's gen_event pattern for publish-subscribe event distribution.");

        say("<strong>@OtpEventHandler</strong> - Event handler");
        sayAnnotation(OtpEventHandler.class);

        say("<strong>@OtpTimer</strong> - Timer messages");
        sayAnnotation(OtpTimer.class);
        say("Marks message types delivered via ProcTimer.sendAfter() or sendInterval().");

        say("TimerType enum values:");
        sayEnum(OtpTimer.TimerType.class);

        sayCode(
                """
                // Example: Event manager with handlers
                @OtpPrimitive(Primitive.EVENT_MANAGER)
                @OtpGenEvent(eventType = TelemetryEvent.class, singleton = true)
                @OtpRegistered(name = "telemetry-bus")
                class TelemetryEventBus {}

                @OtpEventHandler(eventType = TelemetryEvent.class, subscribesTo = "telemetry-bus")
                class MetricsHandler {}

                @OtpTimer(type = TimerType.SEND_INTERVAL, delayMs = 5000)
                record HeartbeatTick(long timestamp) {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document concurrency annotations")
    void documentConcurrencyAnnotations() {
        sayNextSection("Concurrency & Result Types");

        say("<strong>@OtpParallel</strong> - Structured concurrency");
        sayAnnotation(OtpParallel.class);
        say("Marks code using Java 26's StructuredTaskScope for parallel execution with fail-fast semantics.");

        say("<strong>@OtpCrashRecovery</strong> - Let it crash pattern");
        sayAnnotation(OtpCrashRecovery.class);
        say("Documents supervised retry logic with thread isolation.");

        say("<strong>@OtpResult</strong> - Railway-oriented result");
        sayAnnotation(OtpResult.class);
        say("Marks sealed result types with success/failure variants.");

        sayCode(
                """
                // Example: Parallel processing with result
                @OtpPrimitive(Primitive.PARALLEL)
                @OtpParallel(failFast = true, maxConcurrency = 10)
                class BatchProcessor {
                    List<Result<Item, Error>> processAll(List<Input> inputs) {
                        // Uses StructuredTaskScope internally
                    }
                }

                @OtpResult(successType = Session.class, failureType = AuthError.class)
                sealed interface AuthResult permits AuthSuccess, AuthFailure {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpMessage annotation")
    void documentOtpMessage() {
        sayNextSection("OtpMessage - Message Type Marker");

        say("The OtpMessage annotation marks sealed interfaces that define process message protocols.");

        sayAnnotation(OtpMessage.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>sealed</strong> - Whether the hierarchy should be sealed (default: true)</li>"
                + "<li><strong>correlationId</strong> - Field name for request correlation (default: \"correlationId\")</li>"
                + "<li><strong>pattern</strong> - Pattern name for documentation</li>"
                + "<li><strong>internal</strong> - Whether messages are internal-only (default: false)</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Sealed message hierarchy
                @OtpMessage(
                    sealed = true,
                    correlationId = "traceId",
                    pattern = "Atlas telemetry messages"
                )
                sealed interface AtlasMsg permits AtlasMsg.Command, AtlasMsg.Query, AtlasMsg.Event {
                    String traceId();

                    record Command(String traceId, String action) implements AtlasMsg {}
                    record Query(String traceId, String query) implements AtlasMsg {}
                    record Event(String traceId, String type) implements AtlasMsg {}
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpProcessState annotation")
    void documentOtpProcessState() {
        sayNextSection("OtpProcessState - State Type Marker");

        say("The OtpProcessState annotation marks record types that hold process state.");

        sayAnnotation(OtpProcessState.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>description</strong> - Human-readable description</li>"
                + "<li><strong>immutable</strong> - Whether state is immutable (default: true)</li>"
                + "<li><strong>factoryMethod</strong> - Static factory method name (default: \"init\")</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Immutable process state
                @OtpProcessState(description = "Session manager state", immutable = true)
                record SessionState(
                    Map<SessionId, SessionData> sessions,
                    Instant lastCleanup
                ) {
                    static SessionState init() {
                        return new SessionState(Map.of(), Instant.now());
                    }
                }
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpSupervised annotation")
    void documentOtpSupervised() {
        sayNextSection("OtpSupervised - Supervised Child Marker");

        say("The OtpSupervised annotation marks classes that are supervised children in a supervision tree.");

        sayAnnotation(OtpSupervised.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>id</strong> - Unique identifier for this child</li>"
                + "<li><strong>restartOnCrash</strong> - Whether to restart on crash (default: true)</li>"
                + "<li><strong>dependsOn</strong> - IDs of children this one depends on</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Supervised children with dependencies
                @OtpSupervised(id = "database-pool", restartOnCrash = true)
                class DatabasePool {}

                @OtpSupervised(id = "cache", restartOnCrash = true, dependsOn = {"database-pool"})
                class CacheLayer {}

                @OtpSupervised(id = "api-server", dependsOn = {"database-pool", "cache"})
                class ApiServer {}
                """,
                "java");

        generateDocumentation();
    }

    @Test
    @DisplayName("Document OtpTransition annotation")
    void documentOtpTransition() {
        sayNextSection("OtpTransition - Transition Handler Marker");

        say("The OtpTransition annotation marks methods that handle state machine transitions.");

        sayAndAssertThat("OtpTransition targets METHOD", targetsElementType(OtpTransition.class, ElementType.METHOD));

        sayAnnotation(OtpTransition.class);

        say("Key attributes:");
        sayRaw("<ul>"
                + "<li><strong>from</strong> - Source state name</li>"
                + "<li><strong>to</strong> - Target state name</li>"
                + "<li><strong>event</strong> - Event class that triggers this transition</li>"
                + "<li><strong>keepState</strong> - Whether to keep current state (default: false)</li>"
                + "<li><strong>stop</strong> - Whether to stop the state machine (default: false)</li>"
                + "</ul>");

        sayCode(
                """
                // Example: Transition handlers
                class TurnstileHandler {
                    @OtpTransition(from = "Locked", to = "Unlocked", event = CoinEvent.class)
                    Transition handleCoin(CoinEvent event, TurnstileData data) {
                        return Transition.toState(new UnlockedState(), data.withCredit(event.amount()));
                    }

                    @OtpTransition(from = "Unlocked", to = "Locked", event = PushEvent.class)
                    Transition handlePush(PushEvent event, TurnstileData data) {
                        return Transition.toState(new LockedState(), data);
                    }
                }
                """,
                "java");

        generateDocumentation();
    }
}
