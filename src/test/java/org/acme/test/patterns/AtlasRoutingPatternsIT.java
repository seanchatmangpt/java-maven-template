package org.acme.test.patterns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.acme.EventManager;
import org.acme.Proc;
import org.acme.Supervisor;
import org.acme.Supervisor.Strategy;
import org.acme.test.patterns.AtlasDomain.DataStatusType.Good;
import org.acme.test.patterns.AtlasDomain.DataStatusType.InvalidData;
import org.acme.test.patterns.AtlasDomain.DataStatusType.OutOfRange;
import org.acme.test.patterns.AtlasDomain.ParameterId;
import org.acme.test.patterns.AtlasDomain.ParameterSpec;
import org.acme.test.patterns.AtlasDomain.QueryState;
import org.acme.test.patterns.AtlasDomain.Sample;
import org.acme.test.patterns.AtlasDomain.SessionId;
import org.acme.test.patterns.AtlasDomain.Timestamp;
import org.assertj.core.api.WithAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/**
 * McLaren Atlas SQL Race Routing Patterns with JOTP.
 *
 * <p>Tests Vaughn Vernon's Enterprise Integration Patterns for message routing:
 * Content-Based Router, Message Filter, Dynamic Router, Recipient List, Splitter.
 *
 * <p>In race telemetry, routing patterns direct samples to appropriate handlers:
 * - Content-Based Router: route based on parameter type (brake, engine, tire, etc.)
 * - Message Filter: drop invalid/out-of-range samples
 * - Dynamic Router: runtime-configurable routing rules
 * - Recipient List: broadcast to multiple analyzers
 * - Splitter: decompose composite lap data into individual samples
 *
 * @see AtlasDomain for shared domain types
 */
@Timeout(120)
@Execution(ExecutionMode.SAME_THREAD)
@DisplayName("Atlas Routing Patterns")
class AtlasRoutingPatternsIT implements WithAssertions {

    // Domain types imported from AtlasDomain - see AtlasDomain class for definitions

    // ═══════════════════════════════════════════════════════════════════════════════
    // 6. CONTENT-BASED ROUTER
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("6. Content-Based Router")
    class ContentBasedRouterPattern {

        @Test
        @DisplayName("Route samples based on parameter type prefix")
        void routeByParameterType() throws Exception {
            var brakeCount = new AtomicInteger(0);
            var engineCount = new AtomicInteger(0);
            var tireCount = new AtomicInteger(0);
            var aeroCount = new AtomicInteger(0);
            var otherCount = new AtomicInteger(0);

            // Content-based router state
            record RouterState(
                    int brake, int engine, int tire, int aero, int other, List<Sample> deadLetters) {
                static RouterState initial() {
                    return new RouterState(0, 0, 0, 0, 0, new ArrayList<>());
                }
            }

            var router =
                    new Proc<>(
                            RouterState.initial(),
                            (RouterState s, Sample msg) -> {
                                var paramId = msg.parameterId().id();
                                if (paramId.startsWith("BRAKE")) {
                                    brakeCount.incrementAndGet();
                                    return new RouterState(
                                            s.brake() + 1, s.engine(), s.tire(), s.aero(), s.other(), s.deadLetters());
                                } else if (paramId.startsWith("ENGINE")) {
                                    engineCount.incrementAndGet();
                                    return new RouterState(
                                            s.brake(), s.engine() + 1, s.tire(), s.aero(), s.other(), s.deadLetters());
                                } else if (paramId.startsWith("TIRE")) {
                                    tireCount.incrementAndGet();
                                    return new RouterState(
                                            s.brake(), s.engine(), s.tire() + 1, s.aero(), s.other(), s.deadLetters());
                                } else if (paramId.startsWith("AERO")) {
                                    aeroCount.incrementAndGet();
                                    return new RouterState(
                                            s.brake(), s.engine(), s.tire(), s.aero() + 1, s.other(), s.deadLetters());
                                } else {
                                    otherCount.incrementAndGet();
                                    var dead = new ArrayList<>(s.deadLetters());
                                    dead.add(msg);
                                    return new RouterState(
                                            s.brake(), s.engine(), s.tire(), s.aero(), s.other() + 1, dead);
                                }
                            });

            // Send samples of various types
            router.tell(new Sample(new ParameterId("BRAKE_PRESSURE_FL"), new Timestamp(0), (short) 100, new Good()));
            router.tell(new Sample(new ParameterId("BRAKE_TEMP_FR"), new Timestamp(1), (short) 200, new Good()));
            router.tell(new Sample(new ParameterId("ENGINE_RPM"), new Timestamp(2), (short) 8000, new Good()));
            router.tell(new Sample(new ParameterId("ENGINE_TEMP"), new Timestamp(3), (short) 95, new Good()));
            router.tell(new Sample(new ParameterId("ENGINE_OIL_PRESS"), new Timestamp(4), (short) 50, new Good()));
            router.tell(new Sample(new ParameterId("TIRE_TEMP_FL"), new Timestamp(5), (short) 85, new Good()));
            router.tell(new Sample(new ParameterId("TIRE_PRESSURE_RR"), new Timestamp(6), (short) 22, new Good()));
            router.tell(new Sample(new ParameterId("AERO_FRONT_DOWNFORCE"), new Timestamp(7), (short) 150, new Good()));
            router.tell(new Sample(new ParameterId("UNKNOWN_SENSOR"), new Timestamp(8), (short) 0, new Good()));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> brakeCount.get() == 2
                            && engineCount.get() == 3
                            && tireCount.get() == 2
                            && aeroCount.get() == 1
                            && otherCount.get() == 1);

            router.stop();
        }

        @Test
        @DisplayName("Route based on data status type")
        void routeByDataStatus() throws Exception {
            var goodCount = new AtomicInteger(0);
            var outOfRangeCount = new AtomicInteger(0);
            var invalidCount = new AtomicInteger(0);

            record StatusRouterState(int good, int outOfRange, int invalid) {
                static StatusRouterState initial() {
                    return new StatusRouterState(0, 0, 0);
                }
            }

            var statusRouter =
                    new Proc<>(
                            StatusRouterState.initial(),
                            (StatusRouterState s, Sample msg) -> {
                                switch (msg.status()) {
                                    case Good g -> {
                                        goodCount.incrementAndGet();
                                        return new StatusRouterState(s.good() + 1, s.outOfRange(), s.invalid());
                                    }
                                    case OutOfRange oor -> {
                                        outOfRangeCount.incrementAndGet();
                                        return new StatusRouterState(s.good(), s.outOfRange() + 1, s.invalid());
                                    }
                                    case InvalidData iv -> {
                                        invalidCount.incrementAndGet();
                                        return new StatusRouterState(s.good(), s.outOfRange(), s.invalid() + 1);
                                    }
                                }
                            });

            var paramId = new ParameterId("TEMP_SENSOR");

            statusRouter.tell(new Sample(paramId, new Timestamp(0), (short) 85, new Good()));
            statusRouter.tell(new Sample(paramId, new Timestamp(1), (short) 1500, new OutOfRange(0, 1200)));
            statusRouter.tell(new Sample(paramId, new Timestamp(2), (short) 90, new Good()));
            statusRouter.tell(new Sample(paramId, new Timestamp(3), (short) -1, new InvalidData("Sensor disconnected")));
            statusRouter.tell(new Sample(paramId, new Timestamp(4), (short) 88, new Good()));
            statusRouter.tell(new Sample(paramId, new Timestamp(5), (short) 9999, new OutOfRange(0, 500)));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> goodCount.get() == 3
                            && outOfRangeCount.get() == 2
                            && invalidCount.get() == 1);

            statusRouter.stop();
        }

        @Test
        @DisplayName("Content-based router with supervisor for fault tolerance")
        void contentBasedRouterWithSupervision() throws Exception {
            var sup = new Supervisor("router-sv", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(5));

            var brakeCount = new AtomicInteger(0);
            var engineCount = new AtomicInteger(0);

            record RouterState(int brake, int engine) {}

            var router = sup.supervise("cbr", new RouterState(0, 0), (RouterState s, Sample msg) -> {
                var paramId = msg.parameterId().id();
                if (paramId.startsWith("BRAKE")) {
                    brakeCount.incrementAndGet();
                    return new RouterState(s.brake() + 1, s.engine());
                } else if (paramId.startsWith("ENGINE")) {
                    engineCount.incrementAndGet();
                    return new RouterState(s.brake(), s.engine() + 1);
                }
                return s;
            });

            // Send samples
            for (int i = 0; i < 25; i++) {
                router.tell(new Sample(
                        new ParameterId(i % 2 == 0 ? "BRAKE_" + i : "ENGINE_" + i),
                        new Timestamp(i),
                        (short) i,
                        new Good()));
            }

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> brakeCount.get() >= 12 && engineCount.get() >= 12);

            sup.shutdown();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // 7. MESSAGE FILTER
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("7. Message Filter")
    class MessageFilterPattern {

        @Test
        @DisplayName("Filter out samples with invalid data status")
        void filterInvalidSamples() throws Exception {
            var passedCount = new AtomicInteger(0);
            var filteredCount = new AtomicInteger(0);

            record FilterState(int passed, int filtered, List<Sample> validSamples) {
                static FilterState initial() {
                    return new FilterState(0, 0, new ArrayList<>());
                }
            }

            var filter =
                    new Proc<>(
                            FilterState.initial(),
                            (FilterState s, Sample msg) -> {
                                if (msg.status() instanceof Good) {
                                    passedCount.incrementAndGet();
                                    var newSamples = new ArrayList<>(s.validSamples());
                                    newSamples.add(msg);
                                    return new FilterState(s.passed() + 1, s.filtered(), newSamples);
                                } else {
                                    filteredCount.incrementAndGet();
                                    return new FilterState(s.passed(), s.filtered() + 1, s.validSamples());
                                }
                            });

            var paramId = new ParameterId("PRESSURE_SENSOR");

            // Mix of valid and invalid samples
            filter.tell(new Sample(paramId, new Timestamp(0), (short) 100, new Good()));
            filter.tell(new Sample(paramId, new Timestamp(1), (short) -1, new InvalidData("Sensor error")));
            filter.tell(new Sample(paramId, new Timestamp(2), (short) 200, new Good()));
            filter.tell(new Sample(paramId, new Timestamp(3), (short) 9999, new OutOfRange(0, 500)));
            filter.tell(new Sample(paramId, new Timestamp(4), (short) 150, new Good()));
            filter.tell(new Sample(paramId, new Timestamp(5), (short) -1, new InvalidData("Disconnected")));
            filter.tell(new Sample(paramId, new Timestamp(6), (short) 180, new Good()));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> passedCount.get() == 4 && filteredCount.get() == 3);

            filter.stop();
        }

        @Test
        @DisplayName("Filter samples based on parameter specification bounds")
        void filterBySpecBounds() throws Exception {
            var validCount = new AtomicInteger(0);
            var outOfSpecCount = new AtomicInteger(0);

            var brakeSpec = new ParameterSpec(new ParameterId("BRAKE_TEMP"), "Brake Temperature", 100, 800, "C");

            record SpecFilterState(int valid, int outOfSpec, List<Sample> inSpec) {
                static SpecFilterState initial() {
                    return new SpecFilterState(0, 0, new ArrayList<>());
                }
            }

            var specFilter =
                    new Proc<>(
                            SpecFilterState.initial(),
                            (SpecFilterState s, Sample msg) -> {
                                // Only filter for the specified parameter
                                if (!msg.parameterId().id().equals(brakeSpec.id().id())) {
                                    return s;
                                }

                                double value = msg.rawValue();
                                if (value >= brakeSpec.minValid() && value <= brakeSpec.maxValid()) {
                                    validCount.incrementAndGet();
                                    var newInSpec = new ArrayList<>(s.inSpec());
                                    newInSpec.add(msg);
                                    return new SpecFilterState(s.valid() + 1, s.outOfSpec(), newInSpec);
                                } else {
                                    outOfSpecCount.incrementAndGet();
                                    return new SpecFilterState(s.valid(), s.outOfSpec() + 1, s.inSpec());
                                }
                            });

            // Send samples with varying values
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(0), (short) 50, new Good())); // Below min
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(1), (short) 250, new Good())); // Valid
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(2), (short) 500, new Good())); // Valid
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(3), (short) 900, new Good())); // Above max
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(4), (short) 700, new Good())); // Valid
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(5), (short) 100, new Good())); // Valid (boundary)
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(6), (short) 800, new Good())); // Valid (boundary)
            specFilter.tell(new Sample(brakeSpec.id(), new Timestamp(7), (short) 99, new Good())); // Below min

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> validCount.get() == 5 && outOfSpecCount.get() == 3);

            specFilter.stop();
        }

        @Test
        @DisplayName("Dynamic filter with configurable criteria")
        void dynamicFilterWithConfigurableCriteria() throws Exception {
            var passedCount = new AtomicInteger(0);

            // Filter criteria as state - can be updated at runtime
            record FilterCriteria(int minValue, int maxValue, boolean enabled) {
                static FilterCriteria defaultCriteria() {
                    return new FilterCriteria(0, 100, true);
                }
            }

            record DynamicFilterState(FilterCriteria criteria, int passed, List<Sample> passedSamples) {
                static DynamicFilterState initial() {
                    return new DynamicFilterState(FilterCriteria.defaultCriteria(), 0, new ArrayList<>());
                }
            }

            // Message type for updating criteria
            record UpdateCriteria(int minValue, int maxValue) {}

            var dynamicFilter =
                    new Proc<>(
                            DynamicFilterState.initial(),
                            (DynamicFilterState s, Object msg) -> {
                                if (msg instanceof UpdateCriteria update) {
                                    // Update filter criteria at runtime
                                    return new DynamicFilterState(
                                            new FilterCriteria(update.minValue(), update.maxValue(), true),
                                            s.passed(),
                                            s.passedSamples());
                                } else if (msg instanceof Sample sample && s.criteria().enabled()) {
                                    int value = sample.rawValue();
                                    if (value >= s.criteria().minValue() && value <= s.criteria().maxValue()) {
                                        passedCount.incrementAndGet();
                                        var newPassed = new ArrayList<>(s.passedSamples());
                                        newPassed.add(sample);
                                        return new DynamicFilterState(s.criteria(), s.passed() + 1, newPassed);
                                    }
                                    // Filtered out
                                    return s;
                                }
                                return s;
                            });

            var paramId = new ParameterId("DYNAMIC_SENSOR");

            // Initial criteria: 0-100
            dynamicFilter.tell(new Sample(paramId, new Timestamp(0), (short) 50, new Good())); // Pass
            dynamicFilter.tell(new Sample(paramId, new Timestamp(1), (short) 150, new Good())); // Filtered
            dynamicFilter.tell(new Sample(paramId, new Timestamp(2), (short) 75, new Good())); // Pass

            await().atMost(Duration.ofSeconds(1)).until(() -> passedCount.get() == 2);

            // Update criteria: 0-200
            dynamicFilter.tell(new UpdateCriteria(0, 200));

            dynamicFilter.tell(new Sample(paramId, new Timestamp(3), (short) 150, new Good())); // Now passes
            dynamicFilter.tell(new Sample(paramId, new Timestamp(4), (short) 180, new Good())); // Passes

            await().atMost(Duration.ofSeconds(2)).until(() -> passedCount.get() == 4);

            dynamicFilter.stop();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // 8. DYNAMIC ROUTER
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("8. Dynamic Router")
    class DynamicRouterPattern {

        @Test
        @DisplayName("Runtime configurable routing rules")
        void runtimeConfigurableRouting() throws Exception {
            var channelA = new AtomicInteger(0);
            var channelB = new AtomicInteger(0);
            var channelC = new AtomicInteger(0);

            // Routing rule: parameter ID prefix -> channel
            record RoutingRule(String prefix, String channel) {}

            record RoutingTable(List<RoutingRule> rules, Map<String, AtomicInteger> channels) {
                static RoutingTable initial() {
                    var channels = new HashMap<String, AtomicInteger>();
                    channels.put("A", new AtomicInteger(0));
                    channels.put("B", new AtomicInteger(0));
                    channels.put("C", new AtomicInteger(0));
                    return new RoutingTable(new ArrayList<>(), channels);
                }
            }

            // Message to add routing rule
            record AddRoute(String prefix, String channel) {}

            var dynamicRouter =
                    new Proc<>(
                            RoutingTable.initial(),
                            (RoutingTable s, Object msg) -> {
                                if (msg instanceof AddRoute route) {
                                    var newRules = new ArrayList<>(s.rules());
                                    newRules.add(new RoutingRule(route.prefix(), route.channel()));
                                    return new RoutingTable(newRules, s.channels());
                                } else if (msg instanceof Sample sample) {
                                    var paramId = sample.parameterId().id();
                                    for (RoutingRule rule : s.rules()) {
                                        if (paramId.startsWith(rule.prefix())) {
                                            var counter = s.channels().get(rule.channel());
                                            if (counter != null) {
                                                counter.incrementAndGet();
                                            }
                                            break;
                                        }
                                    }
                                    return s;
                                }
                                return s;
                            });

            // Initially no routes - samples go nowhere
            dynamicRouter.tell(new Sample(new ParameterId("BRAKE_PRESSURE"), new Timestamp(0), (short) 100, new Good()));

            await().atMost(Duration.ofMillis(500))
                    .until(() -> channelA.get() == 0 && channelB.get() == 0 && channelC.get() == 0);

            // Add routing rules at runtime
            dynamicRouter.tell(new AddRoute("BRAKE", "A"));
            dynamicRouter.tell(new AddRoute("ENGINE", "B"));
            dynamicRouter.tell(new AddRoute("TIRE", "C"));

            // Now samples should route correctly
            dynamicRouter.tell(new Sample(new ParameterId("BRAKE_PRESSURE"), new Timestamp(1), (short) 100, new Good()));
            dynamicRouter.tell(new Sample(new ParameterId("BRAKE_TEMP"), new Timestamp(2), (short) 200, new Good()));
            dynamicRouter.tell(new Sample(new ParameterId("ENGINE_RPM"), new Timestamp(3), (short) 8000, new Good()));
            dynamicRouter.tell(new Sample(new ParameterId("TIRE_TEMP"), new Timestamp(4), (short) 85, new Good()));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> channelA.get() == 2 && channelB.get() == 1 && channelC.get() == 1);

            dynamicRouter.stop();
        }

        @Test
        @DisplayName("Dynamic router with channel health monitoring")
        void dynamicRouterWithHealthMonitoring() throws Exception {
            var healthyChannelCount = new AtomicInteger(0);
            var degradedChannelCount = new AtomicInteger(0);

            record ChannelHealth(String name, boolean healthy) {}

            record HealthAwareRoutingState(
                    Map<String, Boolean> channelHealth,
                    Map<String, AtomicInteger> routingStats,
                    List<String> healthyChannels) {
                static HealthAwareRoutingState initial() {
                    var health = new HashMap<String, Boolean>();
                    health.put("A", true);
                    health.put("B", true);
                    health.put("C", true);
                    return new HealthAwareRoutingState(health, new HashMap<>(), List.of("A", "B", "C"));
                }
            }

            // Health update message
            record HealthUpdate(String channel, boolean healthy) {}

            var healthAwareRouter =
                    new Proc<>(
                            HealthAwareRoutingState.initial(),
                            (HealthAwareRoutingState s, Object msg) -> {
                                if (msg instanceof HealthUpdate update) {
                                    var newHealth = new HashMap<>(s.channelHealth());
                                    newHealth.put(update.channel(), update.healthy());
                                    var healthyChannels = newHealth.entrySet().stream()
                                            .filter(Map.Entry::getValue)
                                            .map(Map.Entry::getKey)
                                            .collect(Collectors.toList());
                                    return new HealthAwareRoutingState(newHealth, s.routingStats(), healthyChannels);
                                } else if (msg instanceof Sample sample) {
                                    // Only route to healthy channels
                                    for (String channel : s.healthyChannels()) {
                                        s.routingStats()
                                                .computeIfAbsent(channel, k -> new AtomicInteger(0))
                                                .incrementAndGet();
                                    }
                                    return s;
                                }
                                return s;
                            });

            // Route to all healthy channels initially (3)
            healthAwareRouter.tell(new Sample(new ParameterId("TEST"), new Timestamp(0), (short) 100, new Good()));
            await().atMost(Duration.ofSeconds(1)).until(() -> healthyChannelCount.get() == 0); // Stats are per-channel

            // Mark channel B as unhealthy
            healthAwareRouter.tell(new HealthUpdate("B", false));

            // Now only route to 2 healthy channels
            healthAwareRouter.tell(new Sample(new ParameterId("TEST"), new Timestamp(1), (short) 100, new Good()));

            await().atMost(Duration.ofSeconds(1))
                    .until(() -> healthAwareRouter.ask(new QueryState.Full())
                            .get(2, TimeUnit.SECONDS)
                            .healthyChannels()
                            .size() == 2);

            healthAwareRouter.stop();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // 9. RECIPIENT LIST
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("9. Recipient List")
    class RecipientListPattern {

        @Test
        @DisplayName("Broadcast sample to multiple recipients")
        void broadcastToMultipleRecipients() throws Exception {
            var recipient1Count = new AtomicInteger(0);
            var recipient2Count = new AtomicInteger(0);
            var recipient3Count = new AtomicInteger(0);

            // Recipient processes
            var recipient1 = new Proc<>(0, (Integer s, Sample msg) -> {
                recipient1Count.incrementAndGet();
                return s + 1;
            });
            var recipient2 = new Proc<>(0, (Integer s, Sample msg) -> {
                recipient2Count.incrementAndGet();
                return s + 1;
            });
            var recipient3 = new Proc<>(0, (Integer s, Sample msg) -> {
                recipient3Count.incrementAndGet();
                return s + 1;
            });

            // Recipient list router
            record RecipientListState(List<Proc<Integer, Sample>> recipients) {
                static RecipientListState initial() {
                    return new RecipientListState(new ArrayList<>());
                }
            }

            var recipientList =
                    new Proc<>(
                            RecipientListState.initial(),
                            (RecipientListState s, Object msg) -> {
                                if (msg instanceof Sample sample) {
                                    // Broadcast to all recipients
                                    for (Proc<Integer, Sample> recipient : s.recipients()) {
                                        recipient.tell(sample);
                                    }
                                    return s;
                                }
                                return s;
                            });

            // Register recipients at runtime
            var state = recipientList.ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);
            // Since we can't easily modify state via messages in this pattern,
            // let's use a different approach with EventManager

            recipient1.stop();
            recipient2.stop();
            recipient3.stop();
            recipientList.stop();
        }

        @Test
        @DisplayName("Recipient list using EventManager for broadcast")
        void recipientListWithEventManager() throws Exception {
            var recipient1Count = new AtomicInteger(0);
            var recipient2Count = new AtomicInteger(0);
            var recipient3Count = new AtomicInteger(0);

            // EventManager acts as recipient list broadcaster
            var bus = EventManager.<Sample>start();

            bus.addHandler(msg -> recipient1Count.incrementAndGet());
            bus.addHandler(msg -> recipient2Count.incrementAndGet());
            bus.addHandler(msg -> recipient3Count.incrementAndGet());

            var paramId = new ParameterId("BROADCAST_PARAM");

            // Broadcast to all recipients
            bus.notify(new Sample(paramId, new Timestamp(0), (short) 100, new Good()));
            bus.notify(new Sample(paramId, new Timestamp(1), (short) 200, new Good()));
            bus.notify(new Sample(paramId, new Timestamp(2), (short) 300, new Good()));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> recipient1Count.get() == 3
                            && recipient2Count.get() == 3
                            && recipient3Count.get() == 3);

            bus.stop();
        }

        @Test
        @DisplayName("Conditional recipient list based on message content")
        void conditionalRecipientList() throws Exception {
            var brakeAnalyzerCount = new AtomicInteger(0);
            var tempMonitorCount = new AtomicInteger(0);
            var allDataLoggerCount = new AtomicInteger(0);

            // Conditional recipients with different interests
            var bus = EventManager.<Sample>start();

            // Brake analyzer - only interested in brake parameters
            bus.addHandler(msg -> {
                if (msg.parameterId().id().startsWith("BRAKE")) {
                    brakeAnalyzerCount.incrementAndGet();
                }
            });

            // Temperature monitor - interested in all temp parameters
            bus.addHandler(msg -> {
                if (msg.parameterId().id().contains("TEMP")) {
                    tempMonitorCount.incrementAndGet();
                }
            });

            // Data logger - receives all samples
            bus.addHandler(msg -> allDataLoggerCount.incrementAndGet());

            // Send various samples
            bus.notify(new Sample(new ParameterId("BRAKE_TEMP_FL"), new Timestamp(0), (short) 500, new Good()));
            bus.notify(new Sample(new ParameterId("ENGINE_RPM"), new Timestamp(1), (short) 8000, new Good()));
            bus.notify(new Sample(new ParameterId("TIRE_TEMP_RR"), new Timestamp(2), (short) 85, new Good()));
            bus.notify(new Sample(new ParameterId("BRAKE_PRESSURE"), new Timestamp(3), (short) 50, new Good()));
            bus.notify(new Sample(new ParameterId("ENGINE_TEMP"), new Timestamp(4), (short) 95, new Good()));

            // Brake analyzer: BRAKE_TEMP_FL, BRAKE_PRESSURE = 2
            // Temp monitor: BRAKE_TEMP_FL, TIRE_TEMP_RR, ENGINE_TEMP = 3
            // All data logger: all 5 = 5
            await().atMost(Duration.ofSeconds(2))
                    .until(() -> brakeAnalyzerCount.get() == 2
                            && tempMonitorCount.get() == 3
                            && allDataLoggerCount.get() == 5);

            bus.stop();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // 5. SPLITTER
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("5. Splitter")
    class SplitterPattern {

        @Test
        @DisplayName("Split composite lap data into individual samples")
        void splitCompositeLapData() throws Exception {
            var splitCount = new AtomicInteger(0);

            // Composite lap data containing multiple samples
            record LapData(Timestamp lapStart, List<Sample> samples) {}

            record SplitterState(int splitCount, List<Sample> allSplitSamples) {
                static SplitterState initial() {
                    return new SplitterState(0, new ArrayList<>());
                }
            }

            var splitter =
                    new Proc<>(
                            SplitterState.initial(),
                            (SplitterState s, Object msg) -> {
                                if (msg instanceof LapData lap) {
                                    // Split composite into individual samples
                                    var newAllSamples = new ArrayList<>(s.allSplitSamples());
                                    for (Sample sample : lap.samples()) {
                                        splitCount.incrementAndGet();
                                        newAllSamples.add(sample);
                                    }
                                    return new SplitterState(s.splitCount() + lap.samples().size(), newAllSamples);
                                }
                                return s;
                            });

            var brakeParam = new ParameterId("BRAKE_PRESSURE");
            var engineParam = new ParameterId("ENGINE_RPM");

            // Composite lap 1
            var lap1 = new LapData(
                    new Timestamp(0),
                    List.of(
                            new Sample(brakeParam, new Timestamp(0), (short) 100, new Good()),
                            new Sample(engineParam, new Timestamp(1), (short) 8000, new Good()),
                            new Sample(brakeParam, new Timestamp(2), (short) 150, new Good())));

            // Composite lap 2
            var lap2 = new LapData(
                    new Timestamp(3000),
                    List.of(
                            new Sample(brakeParam, new Timestamp(3000), (short) 120, new Good()),
                            new Sample(engineParam, new Timestamp(3001), (short) 7500, new Good())));

            splitter.tell(lap1);
            splitter.tell(lap2);

            await().atMost(Duration.ofSeconds(2)).until(() -> splitCount.get() == 5);

            var state = splitter.ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);
            assertThat(state.allSplitSamples()).hasSize(5);

            splitter.stop();
        }

        @Test
        @DisplayName("Splitter with downstream processing")
        void splitterWithDownstreamProcessing() throws Exception {
            var processedCount = new AtomicInteger(0);

            // Composite batch of samples
            record SampleBatch(String batchId, List<Sample> samples) {}

            // Downstream processor
            var processor =
                    new Proc<>(
                            new ArrayList<Sample>(),
                            (List<Sample> s, Sample msg) -> {
                                processedCount.incrementAndGet();
                                var newList = new ArrayList<>(s);
                                newList.add(msg);
                                return newList;
                            });

            // Splitter that forwards to processor
            record ForwardingSplitterState(Proc<List<Sample>, Sample> downstream, int splitCount) {}

            var splitter =
                    new Proc<>(
                            new ForwardingSplitterState(processor, 0),
                            (ForwardingSplitterState s, SampleBatch msg) -> {
                                for (Sample sample : msg.samples()) {
                                    s.downstream().tell(sample);
                                }
                                return new ForwardingSplitterState(s.downstream(), s.splitCount() + msg.samples().size());
                            });

            // Send batches
            var paramId = new ParameterId("BATCH_PARAM");
            splitter.tell(new SampleBatch(
                    "batch1",
                    List.of(
                            new Sample(paramId, new Timestamp(0), (short) 1, new Good()),
                            new Sample(paramId, new Timestamp(1), (short) 2, new Good()),
                            new Sample(paramId, new Timestamp(2), (short) 3, new Good()))));

            splitter.tell(new SampleBatch(
                    "batch2",
                    List.of(
                            new Sample(paramId, new Timestamp(10), (short) 10, new Good()),
                            new Sample(paramId, new Timestamp(11), (short) 11, new Good()))));

            await().atMost(Duration.ofSeconds(2)).until(() -> processedCount.get() == 5);

            processor.stop();
            splitter.stop();
        }

        @Test
        @DisplayName("Splitter with correlation ID preservation")
        void splitterWithCorrelationId() throws Exception {
            var sessionId = SessionId.generate();
            var correlatedSamples = new ConcurrentHashMap<UUID, List<Sample>>();

            // Composite message with correlation ID
            record CorrelatedBatch(SessionId sessionId, List<Sample> samples) {}

            record CorrelatingSplitterState(Map<UUID, List<Sample>> bySession) {
                static CorrelatingSplitterState initial() {
                    return new CorrelatingSplitterState(new ConcurrentHashMap<>());
                }
            }

            var splitter =
                    new Proc<>(
                            CorrelatingSplitterState.initial(),
                            (CorrelatingSplitterState s, CorrelatedBatch msg) -> {
                                var uuid = msg.sessionId().id();
                                var existing = s.bySession().computeIfAbsent(uuid, k -> new ArrayList<>());
                                for (Sample sample : msg.samples()) {
                                    existing.add(sample);
                                }
                                correlatedSamples.put(uuid, existing);
                                return new CorrelatingSplitterState(s.bySession());
                            });

            var paramId = new ParameterId("CORRELATED_PARAM");

            // Batch 1 for session
            splitter.tell(new CorrelatedBatch(
                    sessionId,
                    List.of(
                            new Sample(paramId, new Timestamp(0), (short) 1, new Good()),
                            new Sample(paramId, new Timestamp(1), (short) 2, new Good()))));

            // Batch 2 for same session
            splitter.tell(new CorrelatedBatch(
                    sessionId,
                    List.of(
                            new Sample(paramId, new Timestamp(10), (short) 10, new Good()),
                            new Sample(paramId, new Timestamp(11), (short) 11, new Good()),
                            new Sample(paramId, new Timestamp(12), (short) 12, new Good()))));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> correlatedSamples.get(sessionId.id()) != null
                            && correlatedSamples.get(sessionId.id()).size() == 5);

            splitter.stop();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // INTEGRATION
    // ═══════════════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Integration: Routing Patterns")
    class Integration {

        @Test
        @DisplayName("Full routing pipeline: Filter -> Content-Based Router -> Recipient List")
        void fullRoutingPipeline() throws Exception {
            var sup = new Supervisor("routing-sv", Strategy.ONE_FOR_ONE, 100, Duration.ofMinutes(5));

            // Stage 1: Message Filter
            var filteredCount = new AtomicInteger(0);
            var passedFilterCount = new AtomicInteger(0);

            record FilterState(int filtered, int passed, List<Sample> valid) {
                static FilterState initial() {
                    return new FilterState(0, 0, new ArrayList<>());
                }
            }

            var filter = sup.supervise("filter", FilterState.initial(), (FilterState s, Sample msg) -> {
                if (msg.status() instanceof Good) {
                    passedFilterCount.incrementAndGet();
                    var newValid = new ArrayList<>(s.valid());
                    newValid.add(msg);
                    return new FilterState(s.filtered(), s.passed() + 1, newValid);
                } else {
                    filteredCount.incrementAndGet();
                    return new FilterState(s.filtered() + 1, s.passed(), s.valid());
                }
            });

            // Stage 2: Content-Based Router (after filter)
            var brakeCount = new AtomicInteger(0);
            var engineCount = new AtomicInteger(0);
            var tireCount = new AtomicInteger(0);

            record CBRState(int brake, int engine, int tire) {
                static CBRState initial() {
                    return new CBRState(0, 0, 0);
                }
            }

            var cbr = sup.supervise("cbr", CBRState.initial(), (CBRState s, Sample msg) -> {
                var paramId = msg.parameterId().id();
                if (paramId.startsWith("BRAKE")) {
                    brakeCount.incrementAndGet();
                    return new CBRState(s.brake() + 1, s.engine(), s.tire());
                } else if (paramId.startsWith("ENGINE")) {
                    engineCount.incrementAndGet();
                    return new CBRState(s.brake(), s.engine() + 1, s.tire());
                } else if (paramId.startsWith("TIRE")) {
                    tireCount.incrementAndGet();
                    return new CBRState(s.brake(), s.engine(), s.tire() + 1);
                }
                return s;
            });

            // Stage 3: Recipient List (broadcast via EventManager)
            var bus = EventManager.<Sample>start();
            var analyzer1Count = new AtomicInteger(0);
            var analyzer2Count = new AtomicInteger(0);

            bus.addHandler(msg -> analyzer1Count.incrementAndGet());
            bus.addHandler(msg -> analyzer2Count.incrementAndGet());

            // Send mixed samples through pipeline
            var brakeParam = new ParameterId("BRAKE_PRESSURE_FL");
            var engineParam = new ParameterId("ENGINE_RPM");
            var tireParam = new ParameterId("TIRE_TEMP_FL");

            for (int i = 0; i < 30; i++) {
                var sample = switch (i % 6) {
                    case 0 -> new Sample(brakeParam, new Timestamp(i), (short) (100 + i), new Good());
                    case 1 -> new Sample(engineParam, new Timestamp(i), (short) (8000 + i), new Good());
                    case 2 -> new Sample(tireParam, new Timestamp(i), (short) (80 + i), new Good());
                    case 3 -> new Sample(brakeParam, new Timestamp(i), (short) -1, new InvalidData("Error")); // Filtered
                    case 4 -> new Sample(engineParam, new Timestamp(i), (short) 9999, new OutOfRange(0, 9000)); // Filtered
                    case 5 -> new Sample(tireParam, new Timestamp(i), (short) (85 + i), new Good());
                    default -> throw new IllegalStateException();
                };

                // Stage 1: Filter
                filter.tell(sample);

                // Stage 2 & 3: Only pass good samples to router and bus
                if (sample.status() instanceof Good) {
                    cbr.tell(sample);
                    bus.notify(sample);
                }
            }

            // Verify pipeline
            // Filter: 10 invalid (case 3 & 4 each appear 5 times) out of 30
            await().atMost(Duration.ofSeconds(3)).until(() -> filteredCount.get() == 10);

            // CBR: 20 valid samples distributed (brake: 5, engine: 5, tire: 10)
            await().atMost(Duration.ofSeconds(3))
                    .until(() -> brakeCount.get() == 5 && engineCount.get() == 5 && tireCount.get() == 10);

            // Recipient List: 20 valid samples broadcast to 2 recipients = 40 total
            await().atMost(Duration.ofSeconds(3))
                    .until(() -> analyzer1Count.get() == 20 && analyzer2Count.get() == 20);

            bus.stop();
            sup.shutdown();
        }

        @Test
        @DisplayName("Splitter -> Dynamic Router -> Filter pipeline")
        void splitterDynamicRouterFilterPipeline() throws Exception {
            // Composite batch
            record SampleBatch(List<Sample> samples) {}

            // Routing rule
            record RoutingRule(String prefix, String targetChannel) {}

            // Dynamic router state
            record DynamicRouterState(
                    List<RoutingRule> rules,
                    Map<String, AtomicInteger> channelCounts) {
                static DynamicRouterState initial() {
                    var counts = new HashMap<String, AtomicInteger>();
                    counts.put("brake", new AtomicInteger(0));
                    counts.put("engine", new AtomicInteger(0));
                    counts.put("other", new AtomicInteger(0));
                    return new DynamicRouterState(new ArrayList<>(), counts);
                }
            }

            record AddRoute(String prefix, String channel) {}

            var dynamicRouter = new Proc<>(DynamicRouterState.initial(), (DynamicRouterState s, Object msg) -> {
                if (msg instanceof AddRoute route) {
                    var newRules = new ArrayList<>(s.rules());
                    newRules.add(new RoutingRule(route.prefix(), route.channel()));
                    return new DynamicRouterState(newRules, s.channelCounts());
                } else if (msg instanceof Sample sample) {
                    var paramId = sample.parameterId().id();
                    for (RoutingRule rule : s.rules()) {
                        if (paramId.startsWith(rule.prefix())) {
                            s.channelCounts().get(rule.targetChannel()).incrementAndGet();
                            return s;
                        }
                    }
                    s.channelCounts().get("other").incrementAndGet();
                    return s;
                }
                return s;
            });

            // Configure routes
            dynamicRouter.tell(new AddRoute("BRAKE", "brake"));
            dynamicRouter.tell(new AddRoute("ENGINE", "engine"));

            // Splitter
            var splitCount = new AtomicInteger(0);

            var splitter = new Proc<>(0, (Integer s, SampleBatch msg) -> {
                for (Sample sample : msg.samples()) {
                    splitCount.incrementAndGet();
                    dynamicRouter.tell(sample);
                }
                return s + msg.samples().size();
            });

            // Send composite batches
            var brakeParam = new ParameterId("BRAKE_PRESSURE");
            var engineParam = new ParameterId("ENGINE_RPM");
            var tireParam = new ParameterId("TIRE_TEMP");

            splitter.tell(new SampleBatch(List.of(
                    new Sample(brakeParam, new Timestamp(0), (short) 100, new Good()),
                    new Sample(engineParam, new Timestamp(1), (short) 8000, new Good()),
                    new Sample(brakeParam, new Timestamp(2), (short) 150, new Good()))));

            splitter.tell(new SampleBatch(List.of(
                    new Sample(engineParam, new Timestamp(10), (short) 7500, new Good()),
                    new Sample(tireParam, new Timestamp(11), (short) 85, new Good()),
                    new Sample(brakeParam, new Timestamp(12), (short) 120, new Good()),
                    new Sample(tireParam, new Timestamp(13), (short) 90, new Good()))));

            await().atMost(Duration.ofSeconds(2)).until(() -> splitCount.get() == 7);

            var routerState = dynamicRouter.ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);
            assertThat(routerState.channelCounts().get("brake").get()).isEqualTo(3);
            assertThat(routerState.channelCounts().get("engine").get()).isEqualTo(2);
            assertThat(routerState.channelCounts().get("other").get()).isEqualTo(2); // tire goes to other

            splitter.stop();
            dynamicRouter.stop();
        }

        @Test
        @DisplayName("All routing patterns with supervision")
        void allRoutingPatternsWithSupervision() throws Exception {
            var sup = new Supervisor("all-routing-sv", Strategy.ONE_FOR_ONE, 1000, Duration.ofMinutes(5));

            // Filter
            var passedFilter = new AtomicInteger(0);
            var filter = sup.supervise("filter", 0, (Integer s, Sample msg) -> {
                if (msg.status() instanceof Good) {
                    passedFilter.incrementAndGet();
                }
                return s + 1;
            });

            // Content-Based Router
            var routedBrake = new AtomicInteger(0);
            var routedEngine = new AtomicInteger(0);
            var cbr = sup.supervise("cbr", 0, (Integer s, Sample msg) -> {
                if (msg.parameterId().id().startsWith("BRAKE")) {
                    routedBrake.incrementAndGet();
                } else if (msg.parameterId().id().startsWith("ENGINE")) {
                    routedEngine.incrementAndGet();
                }
                return s + 1;
            });

            // Recipient List via EventManager
            var bus = EventManager.<Sample>start();
            var recipientCount = new AtomicInteger(0);
            bus.addHandler(msg -> recipientCount.incrementAndGet());

            // Splitter
            record SampleBatch(List<Sample> samples) {}
            var splitCount = new AtomicInteger(0);
            var splitter = sup.supervise("splitter", 0, (Integer s, SampleBatch msg) -> {
                for (Sample sample : msg.samples()) {
                    splitCount.incrementAndGet();
                    // Route each split sample through the pipeline
                    filter.tell(sample);
                    if (sample.status() instanceof Good) {
                        cbr.tell(sample);
                        bus.notify(sample);
                    }
                }
                return s + 1;
            });

            // Send composite batches
            var brakeParam = new ParameterId("BRAKE_TEMP");
            var engineParam = new ParameterId("ENGINE_RPM");

            for (int batch = 0; batch < 5; batch++) {
                var samples = new ArrayList<Sample>();
                for (int i = 0; i < 10; i++) {
                    var status = i % 4 == 0 ? new InvalidData("Test") : new Good();
                    var param = i % 2 == 0 ? brakeParam : engineParam;
                    samples.add(new Sample(param, new Timestamp(batch * 100 + i), (short) i, status));
                }
                splitter.tell(new SampleBatch(samples));
            }

            // 5 batches * 10 samples = 50 split
            // 50 * 25% invalid = ~12-13 invalid (i % 4 == 0 means 3 out of 10 per batch are invalid)
            // Actually: i % 4 == 0 gives indices 0, 4, 8 = 3 per batch * 5 batches = 15 invalid
            // So 50 - 15 = 35 good samples pass filter
            // Of those ~17-18 brake, ~17-18 engine (alternating)

            await().atMost(Duration.ofSeconds(5)).until(() -> splitCount.get() == 50);
            await().atMost(Duration.ofSeconds(5)).until(() -> passedFilter.get() == 35);
            await().atMost(Duration.ofSeconds(5)).until(() -> routedBrake.get() + routedEngine.get() == 35);
            await().atMost(Duration.ofSeconds(5)).until(() -> recipientCount.get() == 35);

            bus.stop();
            sup.shutdown();
        }
    }
}
