package org.acme.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Standalone test for annotation suite - can run without full project compilation.
 * Verifies all annotations have correct retention, documentation, and targets.
 *
 * Run with: java StandaloneAnnotationTest.java
 */
public class StandaloneAnnotationTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("═══════════════════════════════════════════════════════════════════════════════");
        System.out.println("JOTP & Reactive Messaging Annotation Suite - Standalone Verification");
        System.out.println("═══════════════════════════════════════════════════════════════════════════════\n");

        testOtpAnnotations();
        testMessagingAnnotations();
        testEnumValues();

        System.out.println("\n═══════════════════════════════════════════════════════════════════════════════");
        System.out.printf("Results: %d passed, %d failed%n", passed, failed);
        System.out.println("═══════════════════════════════════════════════════════════════════════════════");

        if (failed > 0) {
            System.exit(1);
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // OTP ANNOTATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    private static void testOtpAnnotations() throws Exception {
        System.out.println("\n─── OTP Annotations Tests ───\n");

        Class<?>[] otpAnnotations = {
            Class.forName("org.acme.annotation.otp.OtpPrimitive"),
            Class.forName("org.acme.annotation.otp.OtpProcess"),
            Class.forName("org.acme.annotation.otp.OtpProcessState"),
            Class.forName("org.acme.annotation.otp.OtpMessage"),
            Class.forName("org.acme.annotation.otp.OtpSupervisor"),
            Class.forName("org.acme.annotation.otp.OtpSupervised"),
            Class.forName("org.acme.annotation.otp.OtpStateMachine"),
            Class.forName("org.acme.annotation.otp.OtpState"),
            Class.forName("org.acme.annotation.otp.OtpEvent"),
            Class.forName("org.acme.annotation.otp.OtpTransition"),
            Class.forName("org.acme.annotation.otp.OtpLinked"),
            Class.forName("org.acme.annotation.otp.OtpMonitored"),
            Class.forName("org.acme.annotation.otp.OtpMonitor"),
            Class.forName("org.acme.annotation.otp.OtpRegistered"),
            Class.forName("org.acme.annotation.otp.OtpTimer"),
            Class.forName("org.acme.annotation.otp.OtpGenEvent"),
            Class.forName("org.acme.annotation.otp.OtpEventHandler"),
            Class.forName("org.acme.annotation.otp.OtpCrashRecovery"),
            Class.forName("org.acme.annotation.otp.OtpParallel"),
            Class.forName("org.acme.annotation.otp.OtpResult")
        };

        for (Class<?> anno : otpAnnotations) {
            testRuntimeRetention(anno);
            testIsDocumented(anno);
        }

        // Test OtpTransition targets methods
        testTargetElementType(
            Class.forName("org.acme.annotation.otp.OtpTransition"),
            ElementType.METHOD,
            "OtpTransition"
        );

        // Test type annotations target TYPE
        Class<?>[] typeAnnotations = {
            Class.forName("org.acme.annotation.otp.OtpPrimitive"),
            Class.forName("org.acme.annotation.otp.OtpProcess"),
            Class.forName("org.acme.annotation.otp.OtpProcessState"),
            Class.forName("org.acme.annotation.otp.OtpMessage"),
            Class.forName("org.acme.annotation.otp.OtpSupervisor"),
            Class.forName("org.acme.annotation.otp.OtpStateMachine"),
            Class.forName("org.acme.annotation.otp.OtpState"),
            Class.forName("org.acme.annotation.otp.OtpEvent"),
            Class.forName("org.acme.annotation.otp.OtpTimer"),
            Class.forName("org.acme.annotation.otp.OtpGenEvent"),
            Class.forName("org.acme.annotation.otp.OtpEventHandler"),
            Class.forName("org.acme.annotation.otp.OtpCrashRecovery"),
            Class.forName("org.acme.annotation.otp.OtpParallel"),
            Class.forName("org.acme.annotation.otp.OtpResult"),
        };
        for (Class<?> anno : typeAnnotations) {
            testTargetElementType(anno, ElementType.TYPE, anno.getSimpleName());
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // MESSAGING ANNOTATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    private static void testMessagingAnnotations() throws Exception {
        System.out.println("\n─── Messaging Annotations Tests ───\n");

        Class<?>[] messagingAnnotations = {
            Class.forName("org.acme.annotation.messaging.EipPattern"),
            Class.forName("org.acme.annotation.messaging.EipRouting"),
            Class.forName("org.acme.annotation.messaging.EipOrchestration"),
            Class.forName("org.acme.annotation.messaging.EipResilience"),
            Class.forName("org.acme.annotation.messaging.EipTransformation"),
            Class.forName("org.acme.annotation.messaging.MessageHandler"),
            Class.forName("org.acme.annotation.messaging.MessageChannel"),
            Class.forName("org.acme.annotation.messaging.CorrelationId"),
            Class.forName("org.acme.annotation.messaging.DeadLetter")
        };

        for (Class<?> anno : messagingAnnotations) {
            testRuntimeRetention(anno);
            testIsDocumented(anno);
        }

        // Test MessageHandler targets methods
        testTargetElementType(
            Class.forName("org.acme.annotation.messaging.MessageHandler"),
            ElementType.METHOD,
            "MessageHandler"
        );

        // Test CorrelationId targets fields/record components
        testTargetElementType(
            Class.forName("org.acme.annotation.messaging.CorrelationId"),
            ElementType.FIELD,
            "CorrelationId"
        );

        // Test type annotations
        Class<?>[] typeAnnotations = {
            Class.forName("org.acme.annotation.messaging.EipPattern"),
            Class.forName("org.acme.annotation.messaging.EipRouting"),
            Class.forName("org.acme.annotation.messaging.EipOrchestration"),
            Class.forName("org.acme.annotation.messaging.EipResilience"),
            Class.forName("org.acme.annotation.messaging.EipTransformation"),
            Class.forName("org.acme.annotation.messaging.MessageChannel"),
            Class.forName("org.acme.annotation.messaging.DeadLetter"),
        };
        for (Class<?> anno : typeAnnotations) {
            testTargetElementType(anno, ElementType.TYPE, anno.getSimpleName());
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ENUM VALUE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════

    private static void testEnumValues() throws Exception {
        System.out.println("\n─── Enum Values Tests ───\n");

        // OtpPrimitive.Primitive - 15 values
        testEnumCount("org.acme.annotation.otp.OtpPrimitive$Primitive", 15, "OtpPrimitive.Primitive");
        testEnumContains("org.acme.annotation.otp.OtpPrimitive$Primitive",
            "PROC", "SUPERVISOR", "STATE_MACHINE", "EVENT_MANAGER",
            "PROCESS_LINK", "PROCESS_MONITOR", "PROCESS_REGISTRY", "PROC_TIMER",
            "CRASH_RECOVERY", "PARALLEL", "RESULT", "PROC_REF",
            "EXIT_SIGNAL", "PROC_SYS", "PROC_LIB");

        // OtpSupervisor.Strategy - 3 values
        testEnumCount("org.acme.annotation.otp.OtpSupervisor$Strategy", 3, "OtpSupervisor.Strategy");
        testEnumContains("org.acme.annotation.otp.OtpSupervisor$Strategy",
            "ONE_FOR_ONE", "ONE_FOR_ALL", "REST_FOR_ONE");

        // OtpTimer.TimerType - 2 values
        testEnumCount("org.acme.annotation.otp.OtpTimer$TimerType", 2, "OtpTimer.TimerType");
        testEnumContains("org.acme.annotation.otp.OtpTimer$TimerType",
            "SEND_AFTER", "SEND_INTERVAL");

        // EipPattern.Category - 4 values
        testEnumCount("org.acme.annotation.messaging.EipPattern$Category", 4, "EipPattern.Category");
        testEnumContains("org.acme.annotation.messaging.EipPattern$Category",
            "ROUTING", "ORCHESTRATION", "RESILIENCE", "TRANSFORMATION");

        // EipRouting.RoutingPattern - 8 values
        testEnumCount("org.acme.annotation.messaging.EipRouting$RoutingPattern", 8, "EipRouting.RoutingPattern");
        testEnumContains("org.acme.annotation.messaging.EipRouting$RoutingPattern",
            "CONTENT_BASED_ROUTER", "MESSAGE_FILTER", "DYNAMIC_ROUTER",
            "RECIPIENT_LIST", "SPLITTER", "AGGREGATOR", "RESEQUENCER",
            "COMPOSED_MESSAGE_PROCESSOR");

        // EipOrchestration.OrchestrationPattern - 4 values
        testEnumCount("org.acme.annotation.messaging.EipOrchestration$OrchestrationPattern", 4, "EipOrchestration.OrchestrationPattern");
        testEnumContains("org.acme.annotation.messaging.EipOrchestration$OrchestrationPattern",
            "PROCESS_MANAGER", "SCATTER_GATHER", "ROUTING_SLIP", "SAGA");

        // EipResilience.ResiliencePattern - 6 values
        testEnumCount("org.acme.annotation.messaging.EipResilience$ResiliencePattern", 6, "EipResilience.ResiliencePattern");
        testEnumContains("org.acme.annotation.messaging.EipResilience$ResiliencePattern",
            "DEAD_LETTER_CHANNEL", "INVALID_MESSAGE_CHANNEL", "SUPERVISION_STORM",
            "CONTROL_BUS", "CIRCUIT_BREAKER", "RETRY");

        // EipTransformation.TransformationPattern - 6 values
        testEnumCount("org.acme.annotation.messaging.EipTransformation$TransformationPattern", 6, "EipTransformation.TransformationPattern");
        testEnumContains("org.acme.annotation.messaging.EipTransformation$TransformationPattern",
            "CONTENT_ENRICHER", "CONTENT_FILTER", "MESSAGE_TRANSLATOR",
            "WIRE_TAP", "NORMALIZER", "CLAIM_CHECK");

        // MessageChannel.ChannelType - 4 values
        testEnumCount("org.acme.annotation.messaging.MessageChannel$ChannelType", 4, "MessageChannel.ChannelType");
        testEnumContains("org.acme.annotation.messaging.MessageChannel$ChannelType",
            "POINT_TO_POINT", "PUB_SUB", "REQUEST_REPLY", "DATATYPE");
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // TEST HELPERS
    // ═══════════════════════════════════════════════════════════════════════════════

    private static void testRuntimeRetention(Class<?> annoClass) {
        String name = annoClass.getSimpleName();
        try {
            Retention retention = annoClass.getAnnotation(Retention.class);
            if (retention == null) {
                fail(name + " is missing @Retention annotation");
            } else if (retention.value() != RetentionPolicy.RUNTIME) {
                fail(name + " has retention " + retention.value() + " but should be RUNTIME");
            } else {
                pass(name + " has RUNTIME retention");
            }
        } catch (Exception e) {
            fail(name + " retention test failed: " + e.getMessage());
        }
    }

    private static void testIsDocumented(Class<?> annoClass) {
        String name = annoClass.getSimpleName();
        try {
            Documented documented = annoClass.getAnnotation(Documented.class);
            if (documented == null) {
                fail(name + " is missing @Documented annotation");
            } else {
                pass(name + " is @Documented");
            }
        } catch (Exception e) {
            fail(name + " documented test failed: " + e.getMessage());
        }
    }

    private static void testTargetElementType(Class<?> annoClass, ElementType expected, String name) {
        try {
            Target target = annoClass.getAnnotation(Target.class);
            if (target == null) {
                fail(name + " is missing @Target annotation");
                return;
            }
            boolean found = false;
            for (ElementType et : target.value()) {
                if (et == expected) {
                    found = true;
                    break;
                }
            }
            if (found) {
                pass(name + " targets " + expected);
            } else {
                fail(name + " does not target " + expected + " (targets: " + Arrays.toString(target.value()) + ")");
            }
        } catch (Exception e) {
            fail(name + " target test failed: " + e.getMessage());
        }
    }

    private static void testEnumCount(String className, int expected, String name) {
        try {
            Class<?> enumClass = Class.forName(className);
            Object[] values = (Object[]) enumClass.getMethod("values").invoke(null);
            if (values.length == expected) {
                pass(name + " has " + expected + " enum values");
            } else {
                fail(name + " has " + values.length + " enum values but expected " + expected);
            }
        } catch (Exception e) {
            fail(name + " enum count test failed: " + e.getMessage());
        }
    }

    private static void testEnumContains(String className, String... expectedNames) {
        try {
            Class<?> enumClass = Class.forName(className);
            String name = enumClass.getSimpleName();
            Object[] values = (Object[]) enumClass.getMethod("values").invoke(null);
            Set<String> actualNames = new HashSet<>();
            for (Object v : values) {
                actualNames.add(((Enum<?>) v).name());
            }
            Set<String> expectedSet = new HashSet<>(Arrays.asList(expectedNames));
            if (actualNames.equals(expectedSet)) {
                pass(name + " contains all expected values");
            } else {
                Set<String> missing = new HashSet<>(expectedSet);
                missing.removeAll(actualNames);
                Set<String> extra = new HashSet<>(actualNames);
                extra.removeAll(expectedSet);
                StringBuilder msg = new StringBuilder(name + " enum mismatch");
                if (!missing.isEmpty()) msg.append(" - missing: ").append(missing);
                if (!extra.isEmpty()) msg.append(" - extra: ").append(extra);
                fail(msg.toString());
            }
        } catch (Exception e) {
            fail("Enum contains test failed for " + className + ": " + e.getMessage());
        }
    }

    private static void pass(String message) {
        System.out.println("  ✓ " + message);
        passed++;
    }

    private static void fail(String message) {
        System.out.println("  ✗ " + message);
        failed++;
    }
}
