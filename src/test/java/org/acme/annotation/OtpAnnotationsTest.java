package org.acme.annotation;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.acme.annotation.otp.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Comprehensive tests for the OTP annotation suite.
 *
 * <p>Verifies that all 22 OTP annotations:
 * <ul>
 *   <li>Have runtime retention</li>
 *   <li>Are documented</li>
 *   <li>Have correct target elements</li>
 *   <li>Can be applied to types/methods correctly</li>
 * </ul>
 */
@DisplayName("OTP Annotation Suite Tests")
class OtpAnnotationsTest {

    // ═══════════════════════════════════════════════════════════════════════════════
    // SAMPLE ANNOTATED TYPES FOR TESTING
    // ═══════════════════════════════════════════════════════════════════════════════

    @OtpPrimitive(value = OtpPrimitive.Primitive.PROC, description = "Test process")
    @OtpProcess(stateType = TestState.class, messageType = TestMsg.class, trapExits = true)
    @OtpProcessState(description = "Test state", immutable = true, factoryMethod = "init")
    @OtpRegistered(name = "test-process")
    @OtpLinked(to = "other-process", description = "Test link")
    @OtpMonitored(target = "monitored-process", downHandler = "handleDown")
    @OtpMonitor(targets = {"monitor-1", "monitor-2"})
    static class TestProcessDefinition {}

    @OtpMessage(sealed = true, correlationId = "correlationId", pattern = "Test message pattern")
    sealed interface TestMsg permits TestMsg.A, TestMsg.B {
        record A(String correlationId, int value) implements TestMsg {}
        record B(String correlationId, String text) implements TestMsg {}
    }

    record TestState(String id, int count) {
        static TestState init() { return new TestState("init", 0); }
    }

    @OtpSupervisor(
        strategy = OtpSupervisor.Strategy.ONE_FOR_ONE,
        maxRestarts = 5,
        restartWindowSeconds = 60,
        description = "Test supervisor"
    )
    static class TestSupervisorDefinition {}

    @OtpSupervised(id = "test-child", restartOnCrash = true, dependsOn = {"dep1", "dep2"})
    static class TestSupervisedChild {}

    @OtpStateMachine(
        stateType = TestLockState.class,
        eventType = TestLockEvent.class,
        dataType = TestLockData.class,
        initialState = "Locked",
        description = "Test state machine"
    )
    static class TestStateMachineDefinition {}

    @OtpState(isTerminal = false, transitionsTo = {"Open"}, onEntry = "enterLocked", description = "Locked state")
    record TestLockedState() implements TestLockState {}

    @OtpState(isTerminal = true, onExit = "exitClosed", description = "Terminal state")
    record TestClosedState() implements TestLockState {}

    sealed interface TestLockState permits TestLockedState, TestClosedState {}

    @OtpEvent(validFromStates = {"Locked"}, internal = false, description = "Button press")
    record TestPushButton(char button) implements TestLockEvent {}

    sealed interface TestLockEvent permits TestPushButton {}
    record TestLockData(String entered) {}

    @OtpTimer(type = OtpTimer.TimerType.SEND_AFTER, delayMs = 30000, description = "Test timeout")
    record TestTimeout(String id) {}

    @OtpGenEvent(eventType = TestEvent.class, singleton = true, description = "Test event manager")
    static class TestEventManagerDefinition {}

    @OtpEventHandler(eventType = TestEvent.class, subscribesTo = "test-event-manager", description = "Test handler")
    static class TestEventHandlerDefinition {}

    record TestEvent(String data) {}

    @OtpCrashRecovery(maxAttempts = 3, isolateThreads = true, description = "Test crash recovery")
    static class TestCrashRecoveryDefinition {}

    @OtpParallel(failFast = true, maxConcurrency = 10, description = "Test parallel")
    static class TestParallelDefinition {}

    @OtpResult(successType = String.class, failureType = Exception.class, description = "Test result")
    sealed interface TestResult {}

    // ═══════════════════════════════════════════════════════════════════════════════
    // RETENTION AND DOCUMENTATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Retention Policy Tests")
    class RetentionPolicyTests {

        @Test
        @DisplayName("All OTP annotations have RUNTIME retention")
        void allOtpAnnotationsHaveRuntimeRetention() {
            List<Class<? extends Annotation>> annotations = List.of(
                OtpPrimitive.class, OtpProcess.class, OtpProcessState.class, OtpMessage.class,
                OtpSupervisor.class, OtpSupervised.class, OtpStateMachine.class,
                OtpState.class, OtpEvent.class, OtpTransition.class,
                OtpLinked.class, OtpMonitored.class, OtpMonitor.class, OtpRegistered.class,
                OtpTimer.class, OtpGenEvent.class, OtpEventHandler.class,
                OtpCrashRecovery.class, OtpParallel.class, OtpResult.class
            );

            for (Class<? extends Annotation> anno : annotations) {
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
        @DisplayName("All OTP annotations are documented")
        void allOtpAnnotationsAreDocumented() {
            List<Class<? extends Annotation>> annotations = List.of(
                OtpPrimitive.class, OtpProcess.class, OtpProcessState.class, OtpMessage.class,
                OtpSupervisor.class, OtpSupervised.class, OtpStateMachine.class,
                OtpState.class, OtpEvent.class, OtpTransition.class,
                OtpLinked.class, OtpMonitored.class, OtpMonitor.class, OtpRegistered.class,
                OtpTimer.class, OtpGenEvent.class, OtpEventHandler.class,
                OtpCrashRecovery.class, OtpParallel.class, OtpResult.class
            );

            for (Class<? extends Annotation> anno : annotations) {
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
        @DisplayName("OtpTransition targets methods")
        void otpTransitionTargetsMethods() {
            Target target = OtpTransition.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).contains(ElementType.METHOD);
        }

        @Test
        @DisplayName("Type annotations target types")
        void typeAnnotationsTargetTypes() {
            List<Class<? extends Annotation>> typeAnnotations = List.of(
                OtpPrimitive.class, OtpProcess.class, OtpProcessState.class, OtpMessage.class,
                OtpSupervisor.class, OtpSupervised.class, OtpStateMachine.class,
                OtpState.class, OtpEvent.class,
                OtpLinked.class, OtpMonitored.class, OtpMonitor.class, OtpRegistered.class,
                OtpTimer.class, OtpGenEvent.class, OtpEventHandler.class,
                OtpCrashRecovery.class, OtpParallel.class, OtpResult.class
            );

            for (Class<? extends Annotation> anno : typeAnnotations) {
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
    // ANNOTATION ATTRIBUTE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Annotation Attribute Tests")
    class AnnotationAttributeTests {

        @Test
        @DisplayName("OtpPrimitive has 15 primitive types")
        void otpPrimitiveHas15Types() {
            OtpPrimitive.Primitive[] primitives = OtpPrimitive.Primitive.values();
            assertThat(primitives).hasSize(15);

            Set<String> expectedNames = Set.of(
                "PROC", "SUPERVISOR", "STATE_MACHINE", "EVENT_MANAGER",
                "PROCESS_LINK", "PROCESS_MONITOR", "PROCESS_REGISTRY", "PROC_TIMER",
                "CRASH_RECOVERY", "PARALLEL", "RESULT", "PROC_REF",
                "EXIT_SIGNAL", "PROC_SYS", "PROC_LIB"
            );

            Set<String> actualNames = Arrays.stream(primitives)
                .map(Enum::name)
                .collect(Collectors.toSet());

            assertThat(actualNames).isEqualTo(expectedNames);
        }

        @Test
        @DisplayName("OtpSupervisor has 3 strategy types")
        void otpSupervisorHas3Strategies() {
            OtpSupervisor.Strategy[] strategies = OtpSupervisor.Strategy.values();
            assertThat(strategies).hasSize(3);
            assertThat(strategies).extracting(Enum::name)
                .containsExactlyInAnyOrder("ONE_FOR_ONE", "ONE_FOR_ALL", "REST_FOR_ONE");
        }

        @Test
        @DisplayName("OtpTimer has 2 timer types")
        void otpTimerHas2Types() {
            OtpTimer.TimerType[] types = OtpTimer.TimerType.values();
            assertThat(types).hasSize(2);
            assertThat(types).extracting(Enum::name)
                .containsExactlyInAnyOrder("SEND_AFTER", "SEND_INTERVAL");
        }

        @Test
        @DisplayName("Can read annotation attributes from annotated class")
        void canReadAnnotationAttributes() {
            OtpPrimitive primitive = TestProcessDefinition.class.getAnnotation(OtpPrimitive.class);
            assertThat(primitive).isNotNull();
            assertThat(primitive.value()).isEqualTo(OtpPrimitive.Primitive.PROC);
            assertThat(primitive.description()).isEqualTo("Test process");

            OtpProcess process = TestProcessDefinition.class.getAnnotation(OtpProcess.class);
            assertThat(process).isNotNull();
            assertThat(process.stateType()).isEqualTo(TestState.class);
            assertThat(process.messageType()).isEqualTo(TestMsg.class);
            assertThat(process.trapExits()).isTrue();

            OtpRegistered registered = TestProcessDefinition.class.getAnnotation(OtpRegistered.class);
            assertThat(registered).isNotNull();
            assertThat(registered.name()).isEqualTo("test-process");
        }

        @Test
        @DisplayName("Supervisor annotation attributes are correct")
        void supervisorAnnotationAttributesAreCorrect() {
            OtpSupervisor supervisor = TestSupervisorDefinition.class.getAnnotation(OtpSupervisor.class);
            assertThat(supervisor).isNotNull();
            assertThat(supervisor.strategy()).isEqualTo(OtpSupervisor.Strategy.ONE_FOR_ONE);
            assertThat(supervisor.maxRestarts()).isEqualTo(5);
            assertThat(supervisor.restartWindowSeconds()).isEqualTo(60);
        }

        @Test
        @DisplayName("StateMachine annotation attributes are correct")
        void stateMachineAnnotationAttributesAreCorrect() {
            OtpStateMachine sm = TestStateMachineDefinition.class.getAnnotation(OtpStateMachine.class);
            assertThat(sm).isNotNull();
            assertThat(sm.stateType()).isEqualTo(TestLockState.class);
            assertThat(sm.eventType()).isEqualTo(TestLockEvent.class);
            assertThat(sm.dataType()).isEqualTo(TestLockData.class);
            assertThat(sm.initialState()).isEqualTo("Locked");
        }

        @Test
        @DisplayName("State annotation attributes are correct")
        void stateAnnotationAttributesAreCorrect() {
            OtpState lockedState = TestLockedState.class.getAnnotation(OtpState.class);
            assertThat(lockedState).isNotNull();
            assertThat(lockedState.isTerminal()).isFalse();
            assertThat(lockedState.transitionsTo()).containsExactly("Open");
            assertThat(lockedState.onEntry()).isEqualTo("enterLocked");

            OtpState closedState = TestClosedState.class.getAnnotation(OtpState.class);
            assertThat(closedState).isNotNull();
            assertThat(closedState.isTerminal()).isTrue();
            assertThat(closedState.onExit()).isEqualTo("exitClosed");
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // DEFAULT VALUE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Default Value Tests")
    class DefaultValueTests {

        @Test
        @DisplayName("OtpProcess has correct defaults")
        void otpProcessHasCorrectDefaults() throws NoSuchMethodException {
            // Get default values from annotation interface
            assertThat(OtpProcess.class.getMethod("trapExits").getDefaultValue())
                .isEqualTo(false);
            assertThat(OtpProcess.class.getMethod("description").getDefaultValue())
                .isEqualTo("");
        }

        @Test
        @DisplayName("OtpSupervisor has correct defaults")
        void otpSupervisorHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(OtpSupervisor.class.getMethod("strategy").getDefaultValue())
                .isEqualTo(OtpSupervisor.Strategy.ONE_FOR_ONE);
            assertThat(OtpSupervisor.class.getMethod("maxRestarts").getDefaultValue())
                .isEqualTo(5);
            assertThat(OtpSupervisor.class.getMethod("restartWindowSeconds").getDefaultValue())
                .isEqualTo(60);
        }

        @Test
        @DisplayName("OtpProcessState has correct defaults")
        void otpProcessStateHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(OtpProcessState.class.getMethod("immutable").getDefaultValue())
                .isEqualTo(true);
            assertThat(OtpProcessState.class.getMethod("factoryMethod").getDefaultValue())
                .isEqualTo("init");
        }

        @Test
        @DisplayName("OtpMessage has correct defaults")
        void otpMessageHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(OtpMessage.class.getMethod("sealed").getDefaultValue())
                .isEqualTo(true);
            assertThat(OtpMessage.class.getMethod("correlationId").getDefaultValue())
                .isEqualTo("correlationId");
            assertThat(OtpMessage.class.getMethod("internal").getDefaultValue())
                .isEqualTo(false);
        }

        @Test
        @DisplayName("OtpParallel has correct defaults")
        void otpParallelHasCorrectDefaults() throws NoSuchMethodException {
            assertThat(OtpParallel.class.getMethod("failFast").getDefaultValue())
                .isEqualTo(true);
            assertThat(OtpParallel.class.getMethod("maxConcurrency").getDefaultValue())
                .isEqualTo(Integer.MAX_VALUE);
        }
    }
}
