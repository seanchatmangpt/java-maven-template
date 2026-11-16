package org.acme.annotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

import org.acme.*;
import org.acme.annotation.messaging.*;
import org.acme.annotation.otp.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Integration tests demonstrating the annotation suite with actual OTP primitives.
 *
 * <p>These tests show how annotations document real OTP and EIP patterns
 * without affecting runtime behavior.
 */
@DisplayName("Annotation Integration Tests")
class AnnotationIntegrationTest {

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED DOMAIN TYPES
    // ═══════════════════════════════════════════════════════════════════════════════

    /** Session ID with correlation tracking. */
    record SessionId(@CorrelationId UUID id) {
        static SessionId generate() { return new SessionId(UUID.randomUUID()); }
    }

    /** Session lifecycle states. */
    sealed interface SessionState permits SessionState.Initialized, SessionState.Recording, SessionState.Closed {
        record Initialized() implements SessionState {}
        record Recording() implements SessionState {}
        record Closed() implements SessionState {}
    }

    /** Canonical message model. */
    @OtpMessage(sealed = true, correlationId = "sessionId", pattern = "Atlas telemetry messages")
    sealed interface AtlasMsg permits AtlasMsg.SampleMsg, AtlasMsg.StateChangeMsg {
        SessionId sessionId();
        record SampleMsg(SessionId sessionId, double value) implements AtlasMsg {}
        record StateChangeMsg(SessionId sessionId, SessionState newState) implements AtlasMsg {}
    }

    /** Session manager process state. */
    @OtpProcessState(description = "Session manager state", immutable = true, factoryMethod = "init")
    record SessionManagerState(
        @CorrelationId SessionId sessionId,
        SessionState state,
        List<Double> samples
    ) {
        static SessionManagerState init(SessionId sid) {
            return new SessionManagerState(sid, new SessionState.Initialized(), List.of());
        }

        SessionManagerState withState(SessionState newState) {
            return new SessionManagerState(sessionId, newState, samples);
        }

        SessionManagerState withSample(double sample) {
            var newSamples = new ArrayList<>(samples);
            newSamples.add(sample);
            return new SessionManagerState(sessionId, state, List.copyOf(newSamples));
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED PROCESS IMPLEMENTATION
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Session manager process with full OTP and EIP annotations.
     */
    @OtpPrimitive(value = OtpPrimitive.Primitive.PROC, description = "Manages telemetry session lifecycle")
    @OtpProcess(stateType = SessionManagerState.class, messageType = AtlasMsg.class, trapExits = true)
    @OtpRegistered(name = "session-manager")
    @EipOrchestration(
        pattern = EipOrchestration.OrchestrationPattern.PROCESS_MANAGER,
        sagaStates = {"Initialized", "Recording", "Closed"},
        correlationId = "sessionId"
    )
    static class SessionManagerProcess {

        private Proc<SessionManagerState, AtlasMsg> proc;

        void start(SessionId sessionId) {
            BiFunction<SessionManagerState, AtlasMsg, SessionManagerState> handler = (state, msg) -> {
                return switch (msg) {
                    case AtlasMsg.SampleMsg(var sid, var value) -> {
                        yield state.withSample(value);
                    }
                    case AtlasMsg.StateChangeMsg(var sid, var newState) -> {
                        yield state.withState(newState);
                    }
                };
            };

            proc = new Proc<>(SessionManagerState.init(sessionId), handler);
            proc.trapExits(true);
            ProcessRegistry.register("session-manager", proc);
        }

        void tell(AtlasMsg msg) {
            proc.tell(msg);
        }

        CompletableFuture<SessionManagerState> ask(AtlasMsg msg) {
            return proc.ask(msg);
        }

        void stop() throws InterruptedException {
            ProcessRegistry.unregister("session-manager");
            proc.stop();
        }

        SessionManagerState state() {
            try {
                return proc.ask(new AtlasMsg.StateChangeMsg(null, null)).get(1, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED SUPERVISOR IMPLEMENTATION
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Application supervisor with annotations.
     */
    @OtpPrimitive(Primitive.SUPERVISOR)
    @OtpSupervisor(
        strategy = OtpSupervisor.Strategy.ONE_FOR_ONE,
        maxRestarts = 5,
        restartWindowSeconds = 60,
        description = "Top-level application supervisor"
    )
    static class ApplicationSupervisor {

        private final Supervisor supervisor;

        ApplicationSupervisor() {
            this.supervisor = new Supervisor(
                Supervisor.Strategy.ONE_FOR_ONE,
                5,
                Duration.ofSeconds(60)
            );
        }

        <S, M> ProcRef<S, M> supervise(String id, S initial, BiFunction<S, M, S> handler) {
            return supervisor.supervise(id, initial, handler);
        }

        void shutdown() throws InterruptedException {
            supervisor.shutdown();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED STATE MACHINE IMPLEMENTATION
    // ═══════════════════════════════════════════════════════════════════════════════

    /** Lock state for state machine test. */
    @OtpState(isTerminal = false, transitionsTo = {"Open"}, description = "Locked state")
    record Locked() implements LockState {}

    @OtpState(isTerminal = false, transitionsTo = {"Locked"}, description = "Open state")
    record Open() implements LockState {}

    sealed interface LockState permits Locked, Open {}

    /** Lock events. */
    @OtpEvent(validFromStates = {"Locked"}, description = "Push button event")
    record PushButton(char button) implements LockEvent {}

    @OtpEvent(validFromStates = {"Open"}, description = "Lock event")
    record Lock() implements LockEvent {}

    sealed interface LockEvent permits PushButton, Lock {}

    /** Lock data. */
    record LockData(String entered, String code) {
        LockData withEntered(String e) { return new LockData(e, code); }
    }

    /**
     * Code lock state machine with full annotations.
     */
    @OtpPrimitive(Primitive.STATE_MACHINE)
    @OtpStateMachine(
        stateType = LockState.class,
        eventType = LockEvent.class,
        dataType = LockData.class,
        initialState = "Locked",
        description = "Code lock state machine"
    )
    static class CodeLockStateMachine {

        private final StateMachine<LockState, LockEvent, LockData> sm;

        CodeLockStateMachine(String code) {
            sm = new StateMachine<>(
                new Locked(),
                new LockData("", code),
                this::transition
            );
        }

        @OtpTransition(from = "Locked", to = "Open", event = "PushButton", description = "Correct code opens lock")
        StateMachine.Transition<LockState, LockData> openLock(LockState state, LockEvent event, LockData data) {
            if (event instanceof PushButton(var button)) {
                var entered = data.entered() + button;
                if (entered.equals(data.code())) {
                    return StateMachine.Transition.nextState(new Open(), data.withEntered(""));
                }
                return StateMachine.Transition.keepState(data.withEntered(entered));
            }
            return StateMachine.Transition.keepState(data);
        }

        StateMachine.Transition<LockState, LockData> transition(LockState state, LockEvent event, LockData data) {
            return switch (state) {
                case Locked() -> openLock(state, event, data);
                case Open() -> switch (event) {
                    case Lock() -> StateMachine.Transition.nextState(new Locked(), data.withEntered(""));
                    case PushButton() -> StateMachine.Transition.keepState(data);
                };
            };
        }

        void send(LockEvent event) {
            sm.send(event);
        }

        CompletableFuture<LockData> call(LockEvent event) {
            return sm.call(event);
        }

        LockState state() {
            return sm.state();
        }

        void stop() throws InterruptedException {
            sm.stop();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED EVENT MANAGER IMPLEMENTATION
    // ═══════════════════════════════════════════════════════════════════════════════

    /** Telemetry event type. */
    record TelemetryEvent(SessionId sessionId, String type, Object payload) {}

    /**
     * Telemetry event bus with full annotations.
     */
    @OtpPrimitive(Primitive.EVENT_MANAGER)
    @OtpGenEvent(eventType = TelemetryEvent.class, singleton = true, description = "Telemetry event bus")
    @OtpRegistered(name = "telemetry-events")
    @EipPattern(category = EipPattern.Category.ROUTING)
    @EipRouting(pattern = EipRouting.RoutingPattern.RECIPIENT_LIST, routesTo = {"subscribers"}, description = "Broadcasts to all subscribers")
    static class TelemetryEventBus {

        private final EventManager<TelemetryEvent> manager = EventManager.start();

        void subscribe(EventManager.Handler<TelemetryEvent> handler) {
            manager.addHandler(handler);
        }

        void publish(TelemetryEvent event) {
            manager.notify(event);
        }

        void stop() {
            manager.stop();
        }
    }

    /**
     * Audit log handler with annotations.
     */
    @OtpEventHandler(eventType = TelemetryEvent.class, subscribesTo = "telemetry-events", description = "Audit log handler")
    static class AuditLogHandler implements EventManager.Handler<TelemetryEvent> {

        final List<TelemetryEvent> events = new ArrayList<>();

        @Override
        public void handleEvent(TelemetryEvent event) {
            events.add(event);
        }

        @Override
        public void terminate(Throwable reason) {
            // Cleanup
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED DEAD LETTER CHANNEL
    // ═══════════════════════════════════════════════════════════════════════════════

    /** Dead letter entry. */
    record DeadLetterEntry(AtlasMsg msg, String reason, long timestamp) {}

    /**
     * Dead letter channel with full annotations.
     */
    @EipPattern(category = EipPattern.Category.RESILIENCE)
    @EipResilience(pattern = EipResilience.ResiliencePattern.DEAD_LETTER_CHANNEL, maxRetries = 3, description = "Captures failed messages")
    @DeadLetter(reasons = {"DESERIALIZATION_ERROR", "VALIDATION_ERROR", "TIMEOUT"}, persist = true, maxEntries = 1000)
    static class DeadLetterChannel {

        private final List<DeadLetterEntry> entries = new ArrayList<>();

        void capture(AtlasMsg msg, String reason) {
            entries.add(new DeadLetterEntry(msg, reason, System.nanoTime()));
        }

        List<DeadLetterEntry> query() {
            return List.copyOf(entries);
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATED MESSAGE CHANNEL
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Samples channel with full annotations.
     */
    @MessageChannel(name = "samples-channel", type = MessageChannel.ChannelType.POINT_TO_POINT, capacity = 10000, description = "High-throughput samples channel")
    static class SamplesChannel {

        private final java.util.concurrent.TransferQueue<AtlasMsg.SampleMsg> queue =
            new java.util.concurrent.LinkedTransferQueue<>();

        void send(AtlasMsg.SampleMsg msg) throws InterruptedException {
            queue.put(msg);
        }

        AtlasMsg.SampleMsg receive() throws InterruptedException {
            return queue.take();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Process with Annotations")
    class ProcessWithAnnotationsTests {

        private SessionManagerProcess sessionManager;

        @BeforeEach
        void setUp() {
            ProcessRegistry.reset();
            sessionManager = new SessionManagerProcess();
        }

        @AfterEach
        void tearDown() throws InterruptedException {
            if (sessionManager != null) {
                sessionManager.stop();
            }
        }

        @Test
        @DisplayName("Annotated process handles messages correctly")
        void annotatedProcessHandlesMessages() {
            var sessionId = SessionId.generate();
            sessionManager.start(sessionId);

            sessionManager.tell(new AtlasMsg.SampleMsg(sessionId, 42.0));
            sessionManager.tell(new AtlasMsg.SampleMsg(sessionId, 100.0));

            await().atMost(Duration.ofSeconds(2)).untilAsserted(() -> {
                var state = sessionManager.state();
                assertThat(state.samples()).hasSize(2);
                assertThat(state.samples()).containsExactly(42.0, 100.0);
            });
        }

        @Test
        @DisplayName("Process annotations are readable via reflection")
        void processAnnotationsAreReadable() {
            OtpPrimitive primitive = SessionManagerProcess.class.getAnnotation(OtpPrimitive.class);
            assertThat(primitive).isNotNull();
            assertThat(primitive.value()).isEqualTo(OtpPrimitive.Primitive.PROC);

            OtpProcess process = SessionManagerProcess.class.getAnnotation(OtpProcess.class);
            assertThat(process).isNotNull();
            assertThat(process.stateType()).isEqualTo(SessionManagerState.class);
            assertThat(process.trapExits()).isTrue();

            EipOrchestration orchestration = SessionManagerProcess.class.getAnnotation(EipOrchestration.class);
            assertThat(orchestration).isNotNull();
            assertThat(orchestration.pattern()).isEqualTo(EipOrchestration.OrchestrationPattern.PROCESS_MANAGER);
        }
    }

    @Nested
    @DisplayName("Supervisor with Annotations")
    class SupervisorWithAnnotationsTests {

        @Test
        @DisplayName("Supervisor annotations are readable")
        void supervisorAnnotationsAreReadable() {
            OtpSupervisor supervisor = ApplicationSupervisor.class.getAnnotation(OtpSupervisor.class);
            assertThat(supervisor).isNotNull();
            assertThat(supervisor.strategy()).isEqualTo(OtpSupervisor.Strategy.ONE_FOR_ONE);
            assertThat(supervisor.maxRestarts()).isEqualTo(5);
            assertThat(supervisor.restartWindowSeconds()).isEqualTo(60);
        }
    }

    @Nested
    @DisplayName("State Machine with Annotations")
    class StateMachineWithAnnotationsTests {

        private CodeLockStateMachine lock;

        @BeforeEach
        void setUp() {
            lock = new CodeLockStateMachine("1234");
        }

        @AfterEach
        void tearDown() throws InterruptedException {
            if (lock != null) {
                lock.stop();
            }
        }

        @Test
        @DisplayName("Annotated state machine transitions correctly")
        void annotatedStateMachineTransitions() throws Exception {
            assertThat(lock.state()).isInstanceOf(Locked.class);

            lock.send(new PushButton('1'));
            lock.send(new PushButton('2'));
            lock.send(new PushButton('3'));
            lock.send(new PushButton('4'));

            await().atMost(Duration.ofSeconds(2)).untilAsserted(() -> {
                assertThat(lock.state()).isInstanceOf(Open.class);
            });
        }

        @Test
        @DisplayName("State machine annotations are readable")
        void stateMachineAnnotationsAreReadable() {
            OtpStateMachine sm = CodeLockStateMachine.class.getAnnotation(OtpStateMachine.class);
            assertThat(sm).isNotNull();
            assertThat(sm.stateType()).isEqualTo(LockState.class);
            assertThat(sm.eventType()).isEqualTo(LockEvent.class);
            assertThat(sm.initialState()).isEqualTo("Locked");

            OtpState lockedState = Locked.class.getAnnotation(OtpState.class);
            assertThat(lockedState).isNotNull();
            assertThat(lockedState.isTerminal()).isFalse();
            assertThat(lockedState.transitionsTo()).containsExactly("Open");

            OtpEvent pushButtonEvent = PushButton.class.getAnnotation(OtpEvent.class);
            assertThat(pushButtonEvent).isNotNull();
            assertThat(pushButtonEvent.validFromStates()).containsExactly("Locked");
        }
    }

    @Nested
    @DisplayName("Event Manager with Annotations")
    class EventManagerWithAnnotationsTests {

        private TelemetryEventBus eventBus;
        private AuditLogHandler handler;

        @BeforeEach
        void setUp() {
            eventBus = new TelemetryEventBus();
            handler = new AuditLogHandler();
            eventBus.subscribe(handler);
        }

        @AfterEach
        void tearDown() {
            if (eventBus != null) {
                eventBus.stop();
            }
        }

        @Test
        @DisplayName("Annotated event bus broadcasts to handlers")
        void annotatedEventBusBroadcasts() throws Exception {
            var sessionId = SessionId.generate();
            eventBus.publish(new TelemetryEvent(sessionId, "sample", 42.0));
            eventBus.publish(new TelemetryEvent(sessionId, "session", "started"));

            Thread.sleep(100); // Allow async processing

            assertThat(handler.events).hasSize(2);
        }

        @Test
        @DisplayName("Event bus annotations are readable")
        void eventBusAnnotationsAreReadable() {
            OtpGenEvent genEvent = TelemetryEventBus.class.getAnnotation(OtpGenEvent.class);
            assertThat(genEvent).isNotNull();
            assertThat(genEvent.eventType()).isEqualTo(TelemetryEvent.class);
            assertThat(genEvent.singleton()).isTrue();

            EipRouting routing = TelemetryEventBus.class.getAnnotation(EipRouting.class);
            assertThat(routing).isNotNull();
            assertThat(routing.pattern()).isEqualTo(EipRouting.RoutingPattern.RECIPIENT_LIST);

            OtpEventHandler handlerAnno = AuditLogHandler.class.getAnnotation(OtpEventHandler.class);
            assertThat(handlerAnno).isNotNull();
            assertThat(handlerAnno.eventType()).isEqualTo(TelemetryEvent.class);
            assertThat(handlerAnno.subscribesTo()).isEqualTo("telemetry-events");
        }
    }

    @Nested
    @DisplayName("Dead Letter Channel with Annotations")
    class DeadLetterChannelWithAnnotationsTests {

        @Test
        @DisplayName("Dead letter annotations are readable")
        void deadLetterAnnotationsAreReadable() {
            EipResilience resilience = DeadLetterChannel.class.getAnnotation(EipResilience.class);
            assertThat(resilience).isNotNull();
            assertThat(resilience.pattern()).isEqualTo(EipResilience.ResiliencePattern.DEAD_LETTER_CHANNEL);
            assertThat(resilience.maxRetries()).isEqualTo(3);

            DeadLetter deadLetter = DeadLetterChannel.class.getAnnotation(DeadLetter.class);
            assertThat(deadLetter).isNotNull();
            assertThat(deadLetter.reasons()).containsExactly("DESERIALIZATION_ERROR", "VALIDATION_ERROR", "TIMEOUT");
            assertThat(deadLetter.persist()).isTrue();
            assertThat(deadLetter.maxEntries()).isEqualTo(1000);
        }

        @Test
        @DisplayName("Dead letter channel captures failed messages")
        void deadLetterChannelCapturesMessages() {
            var channel = new DeadLetterChannel();
            var sessionId = SessionId.generate();

            channel.capture(new AtlasMsg.SampleMsg(sessionId, 42.0), "VALIDATION_ERROR");
            channel.capture(new AtlasMsg.StateChangeMsg(sessionId, new SessionState.Closed()), "TIMEOUT");

            assertThat(channel.query()).hasSize(2);
            assertThat(channel.query().get(0).reason()).isEqualTo("VALIDATION_ERROR");
            assertThat(channel.query().get(1).reason()).isEqualTo("TIMEOUT");
        }
    }

    @Nested
    @DisplayName("Message Channel with Annotations")
    class MessageChannelWithAnnotationsTests {

        @Test
        @DisplayName("Message channel annotations are readable")
        void messageChannelAnnotationsAreReadable() {
            MessageChannel channel = SamplesChannel.class.getAnnotation(MessageChannel.class);
            assertThat(channel).isNotNull();
            assertThat(channel.name()).isEqualTo("samples-channel");
            assertThat(channel.type()).isEqualTo(MessageChannel.ChannelType.POINT_TO_POINT);
            assertThat(channel.capacity()).isEqualTo(10000);
        }
    }

    @Nested
    @DisplayName("Combined OTP + EIP Annotations")
    class CombinedAnnotationsTests {

        @Test
        @DisplayName("Session manager has both OTP and EIP annotations")
        void sessionManagerHasBothAnnotationTypes() {
            // OTP annotations
            assertThat(SessionManagerProcess.class.getAnnotation(OtpPrimitive.class)).isNotNull();
            assertThat(SessionManagerProcess.class.getAnnotation(OtpProcess.class)).isNotNull();
            assertThat(SessionManagerProcess.class.getAnnotation(OtpRegistered.class)).isNotNull();

            // EIP annotations
            assertThat(SessionManagerProcess.class.getAnnotation(EipOrchestration.class)).isNotNull();

            // Cross-verify correlation ID
            OtpMessage msgAnno = AtlasMsg.class.getAnnotation(OtpMessage.class);
            EipOrchestration orchAnno = SessionManagerProcess.class.getAnnotation(EipOrchestration.class);
            assertThat(msgAnno.correlationId()).isEqualTo("sessionId");
            assertThat(orchAnno.correlationId()).isEqualTo("sessionId");
        }

        @Test
        @DisplayName("Event bus has both OTP and EIP annotations")
        void eventBusHasBothAnnotationTypes() {
            // OTP annotations
            assertThat(TelemetryEventBus.class.getAnnotation(OtpPrimitive.class)).isNotNull();
            assertThat(TelemetryEventBus.class.getAnnotation(OtpGenEvent.class)).isNotNull();
            assertThat(TelemetryEventBus.class.getAnnotation(OtpRegistered.class)).isNotNull();

            // EIP annotations
            assertThat(TelemetryEventBus.class.getAnnotation(EipPattern.class)).isNotNull();
            assertThat(TelemetryEventBus.class.getAnnotation(EipRouting.class)).isNotNull();
        }
    }
}
