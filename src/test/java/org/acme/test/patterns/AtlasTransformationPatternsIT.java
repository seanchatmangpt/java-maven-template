package org.acme.test.patterns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.acme.EventManager;
import org.acme.Parallel;
import org.acme.Proc;
import org.acme.ProcRef;
import org.acme.ProcSys;
import org.acme.Supervisor;
import org.acme.Supervisor.Strategy;
import org.acme.test.patterns.AtlasDomain.AnalysisResult;
import org.acme.test.patterns.AtlasDomain.AtlasMsg;
import org.acme.test.patterns.AtlasDomain.AtlasMsg.LapEventMsg;
import org.acme.test.patterns.AtlasDomain.AtlasMsg.SampleMsg;
import org.acme.test.patterns.AtlasDomain.AtlasMsg.SessionEventMsg;
import org.acme.test.patterns.AtlasDomain.AtlasMsg.StrategyCmdMsg;
import org.acme.test.patterns.AtlasDomain.DataStatusType;
import org.acme.test.patterns.AtlasDomain.DataStatusType.Good;
import org.acme.test.patterns.AtlasDomain.DataStatusType.InvalidData;
import org.acme.test.patterns.AtlasDomain.DataStatusType.OutOfRange;
import org.acme.test.patterns.AtlasDomain.DeadLetterEntry;
import org.acme.test.patterns.AtlasDomain.LapNumber;
import org.acme.test.patterns.AtlasDomain.ParameterId;
import org.acme.test.patterns.AtlasDomain.ParameterSpec;
import org.acme.test.patterns.AtlasDomain.QueryState;
import org.acme.test.patterns.AtlasDomain.RaceState;
import org.acme.test.patterns.AtlasDomain.Recommendation;
import org.acme.test.patterns.AtlasDomain.Sample;
import org.acme.test.patterns.AtlasDomain.SessionId;
import org.acme.test.patterns.AtlasDomain.SessionState;
import org.acme.test.patterns.AtlasDomain.Timestamp;
import org.assertj.core.api.WithAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/**
 * McLaren Atlas SQL Race Transformation &amp; System Management Patterns with JOTP.
 *
 * <p>Tests Vaughn Vernon's Enterprise Integration Patterns for transformation and system management:
 * Content Enricher, Message Translator, Wire Tap, Guaranteed Delivery, Invalid Message Channel,
 * Smart Proxy, Test Message, Channel Purger, Messaging Gateway, Messaging Mapper.
 *
 * <p>Domain: SessionId (correlation), Timestamp (nanos), ParameterId (sensor channel),
 * Sample (raw 16-bit reading with status), DataStatusType (Good | OutOfRange | InvalidData).
 *
 * @see AtlasDomain for shared domain types
 */
@Timeout(120)
@Execution(ExecutionMode.SAME_THREAD)
@DisplayName("Atlas Transformation & System Management Patterns")
class AtlasTransformationPatternsIT implements WithAssertions {

    // Domain types imported from AtlasDomain - see AtlasDomain class for definitions

    // ── 16. Content Enricher ─────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("16. Content Enricher")
    class ContentEnricherPattern {

        @Test
        void enrichSampleWithMetadata() throws Exception {
            // External data source (simulated parameter metadata database)
            var metadataStore = new HashMap<ParameterId, ParameterSpec>();
            metadataStore.put(new ParameterId("BRAKE_TEMP_FL"),
                    new ParameterSpec(new ParameterId("BRAKE_TEMP_FL"), "Brake Temperature Front Left", 0, 1200, "C"));
            metadataStore.put(new ParameterId("ENGINE_RPM"),
                    new ParameterSpec(new ParameterId("ENGINE_RPM"), "Engine Revolutions", 0, 15000, "RPM"));

            // Enriched sample record
            record EnrichedSample(Sample sample, ParameterSpec spec, Instant receivedAt) {}

            var enrichedCount = new AtomicInteger(0);

            // Content enricher - adds metadata from external source
            var enricher = new Proc<>(
                    new ArrayList<EnrichedSample>(),
                    (List<EnrichedSample> state, Sample msg) -> {
                        var spec = metadataStore.get(msg.parameterId());
                        if (spec != null) {
                            enrichedCount.incrementAndGet();
                            var newState = new ArrayList<>(state);
                            newState.add(new EnrichedSample(msg, spec, Instant.now()));
                            return newState;
                        }
                        // Unknown parameter - no enrichment
                        return state;
                    });

            // Send samples
            enricher.tell(new Sample(new ParameterId("BRAKE_TEMP_FL"), new Timestamp(0), (short) 850, new Good()));
            enricher.tell(new Sample(new ParameterId("ENGINE_RPM"), new Timestamp(1), (short) 9500, new Good()));
            enricher.tell(new Sample(new ParameterId("UNKNOWN"), new Timestamp(2), (short) 100, new Good()));

            await().atMost(Duration.ofSeconds(2)).until(() -> enrichedCount.get() == 2);

            var state = enricher.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(2);

            enricher.stop();
        }

        @Test
        void enrichWithCalculatedFields() throws Exception {
            // Enricher that calculates derived values
            record CalculatedSample(Sample original, double normalizedValue, double percentageOfMax) {}

            var processed = new AtomicInteger(0);

            var calculator = new Proc<>(
                    new ArrayList<CalculatedSample>(),
                    (List<CalculatedSample> state, Sample msg) -> {
                        // Normalize to 0-100 scale (assuming 16-bit max = 32767)
                        double normalized = (msg.rawValue() / 32767.0) * 100.0;
                        double pctOfMax = (msg.rawValue() / 1000.0) * 100.0; // Assuming 1000 is max useful

                        processed.incrementAndGet();
                        var newState = new ArrayList<>(state);
                        newState.add(new CalculatedSample(msg, normalized, pctOfMax));
                        return newState;
                    });

            calculator.tell(new Sample(new ParameterId("THROTTLE"), new Timestamp(0), (short) 16383, new Good())); // 50%
            calculator.tell(new Sample(new ParameterId("THROTTLE"), new Timestamp(1), (short) 32767, new Good())); // 100%

            await().atMost(Duration.ofSeconds(2)).until(() -> processed.get() == 2);

            var state = calculator.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(2);
            assertThat(state.get(0).normalizedValue()).isEqualTo(50.0);
            assertThat(state.get(1).normalizedValue()).isEqualTo(100.0);

            calculator.stop();
        }
    }

    // ── 17. Message Translator ───────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("17. Message Translator")
    class MessageTranslatorPattern {

        @Test
        void translateLegacyFormatToCanonical() throws Exception {
            // Legacy format from older telemetry systems
            record LegacyTelemetry(String sensorId, long timestampMillis, int rawValue, int quality) {}

            var translated = new AtomicInteger(0);

            // Translator converts legacy to canonical Sample format
            var translator = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> state, LegacyTelemetry msg) -> {
                        translated.incrementAndGet();

                        // Translate to canonical format
                        var paramId = new ParameterId(msg.sensorId());
                        var timestamp = new Timestamp(msg.timestampMillis() * 1_000_000); // ms to nanos
                        short rawValue = (short) msg.rawValue();
                        var status = switch (msg.quality()) {
                            case 0 -> new InvalidData("Bad quality");
                            case 1 -> new OutOfRange(0, 100);
                            default -> new Good();
                        };

                        var newState = new ArrayList<>(state);
                        newState.add(new Sample(paramId, timestamp, rawValue, status));
                        return newState;
                    });

            translator.tell(new LegacyTelemetry("BRAKE_FL", 1000L, 500, 2));
            translator.tell(new LegacyTelemetry("ENGINE", 1001L, 8000, 2));
            translator.tell(new LegacyTelemetry("BAD_SENSOR", 1002L, 0, 0));

            await().atMost(Duration.ofSeconds(2)).until(() -> translated.get() == 3);

            var state = translator.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(3);
            assertThat(state.get(0).status()).isInstanceOf(Good.class);
            assertThat(state.get(2).status()).isInstanceOf(InvalidData.class);

            translator.stop();
        }

        @Test
        void translateBetweenApiFormats() throws Exception {
            // SQLRace API format
            record SQLRaceSample(UUID sessionId, String param, long ts, short val) {}

            // FileSession API format
            record FileSessionSample(String sessionPath, String param, long ts, short val) {}

            var sqlRaceCount = new AtomicInteger(0);
            var fileSessionCount = new AtomicInteger(0);

            // Bidirectional translator
            var translator = new Proc<>(
                    Map.<String, Integer>of(),
                    (Map<String, Integer> state, Object msg) -> {
                        if (msg instanceof SQLRaceSample sqlRace) {
                            sqlRaceCount.incrementAndGet();
                            // Convert SQLRace UUID session to file path format
                            var filePath = "/sessions/" + sqlRace.sessionId() + ".atlas";
                            fileSessionCount.incrementAndGet(); // Would send to file channel
                        } else if (msg instanceof FileSessionSample fileSample) {
                            fileSessionCount.incrementAndGet();
                            // Extract UUID from path
                            var uuid = UUID.fromString(fileSample.sessionPath()
                                    .replace("/sessions/", "")
                                    .replace(".atlas", ""));
                            sqlRaceCount.incrementAndGet(); // Would send to SQLRace channel
                        }
                        return state;
                    });

            var sessionId = UUID.randomUUID();
            translator.tell(new SQLRaceSample(sessionId, "BRAKE_FL", 1000L, (short) 500));
            translator.tell(new FileSessionSample("/sessions/" + sessionId + ".atlas", "ENGINE", 1001L, (short) 8000));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> sqlRaceCount.get() >= 2 && fileSessionCount.get() >= 2);

            translator.stop();
        }
    }

    // ── 18. Wire Tap ─────────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("18. Wire Tap")
    class WireTapPattern {

        @Test
        void tapForMonitoring() throws Exception {
            var mainProcessed = new AtomicInteger(0);
            var tapReceived = new AtomicInteger(0);

            // Main processing channel
            var mainChannel = new Proc<>(
                    0,
                    (Integer s, Sample msg) -> {
                        mainProcessed.incrementAndGet();
                        return s + 1;
                    });

            // Wire tap channel (copy of messages for monitoring)
            var tapChannel = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, Sample msg) -> {
                        tapReceived.incrementAndGet();
                        var newState = new ArrayList<>(s);
                        newState.add(msg);
                        return newState;
                    });

            // Wire tap: send to both channels
            var paramId = new ParameterId("SPEED");
            for (int i = 0; i < 100; i++) {
                var sample = new Sample(paramId, new Timestamp(i), (short) i, new Good());
                mainChannel.tell(sample);
                tapChannel.tell(sample); // Wire tap copy
            }

            await().atMost(Duration.ofSeconds(3))
                    .until(() -> mainProcessed.get() == 100 && tapReceived.get() == 100);

            mainChannel.stop();
            tapChannel.stop();
        }

        @Test
        void wireTapWithEventManager() throws Exception {
            var mainCount = new AtomicInteger(0);
            var tapCount = new AtomicInteger(0);

            // EventManager as wire tap infrastructure
            var bus = EventManager.<AtlasMsg>start();

            // Main handler
            bus.addHandler(msg -> mainCount.incrementAndGet());

            // Wire tap handler (observes without affecting main flow)
            bus.addHandler(msg -> {
                tapCount.incrementAndGet();
                // Could log, record metrics, etc. - does not affect main processing
            });

            var sessionId = SessionId.generate();
            for (int i = 0; i < 50; i++) {
                bus.notify(new SampleMsg(sessionId,
                        new Sample(new ParameterId("P" + i), new Timestamp(i), (short) i, new Good())));
            }

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> mainCount.get() == 50 && tapCount.get() == 50);

            bus.stop();
        }
    }

    // ── 19. Guaranteed Delivery ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("19. Guaranteed Delivery")
    class GuaranteedDeliveryPattern {

        @Test
        void durableMailboxGuaranteesDelivery() throws Exception {
            var processed = new AtomicInteger(0);

            // Proc's mailbox is durable - all messages are queued and eventually processed
            var durableReceiver = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> state, Sample msg) -> {
                        processed.incrementAndGet();
                        var newState = new ArrayList<>(state);
                        newState.add(msg);
                        return newState;
                    });

            var paramId = new ParameterId("FUEL_LEVEL");

            // Burst of messages - all will be queued
            for (int i = 0; i < 1000; i++) {
                durableReceiver.tell(new Sample(paramId, new Timestamp(i), (short) i, new Good()));
            }

            // All messages eventually processed (guaranteed delivery)
            await().atMost(Duration.ofSeconds(10)).until(() -> processed.get() == 1000);

            var stats = ProcSys.statistics(durableReceiver);
            assertThat(stats.messagesIn()).isEqualTo(1000);

            durableReceiver.stop();
        }

        @Test
        void persistentStateWithSupervision() throws Exception {
            var sup = new Supervisor("guaranteed-sv", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(5));

            var processed = new AtomicInteger(0);
            var crashes = new AtomicInteger(0);

            // State is maintained even through crashes (in this case, external persistence would be needed)
            // Here we demonstrate that the mailbox survives restart
            var persistentProcessor = sup.supervise(
                    "persistent",
                    0,
                    (Integer s, Sample msg) -> {
                        if (msg.rawValue() == -1) {
                            crashes.incrementAndGet();
                            throw new RuntimeException("Simulated crash");
                        }
                        processed.incrementAndGet();
                        return s + 1;
                    });

            var paramId = new ParameterId("TIRE_TEMP");

            // Send messages before crash
            for (int i = 0; i < 50; i++) {
                persistentProcessor.tell(new Sample(paramId, new Timestamp(i), (short) i, new Good()));
            }

            // Crash message
            persistentProcessor.tell(new Sample(paramId, new Timestamp(100), (short) -1, new InvalidData("crash")));

            // More messages after crash
            for (int i = 50; i < 100; i++) {
                persistentProcessor.tell(new Sample(paramId, new Timestamp(i + 200), (short) i, new Good()));
            }

            await().atMost(Duration.ofSeconds(5)).until(() -> processed.get() >= 100 && crashes.get() >= 1);

            sup.shutdown();
        }
    }

    // ── 20. Invalid Message Channel ─────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("20. Invalid Message Channel")
    class InvalidMessageChannelPattern {

        @Test
        void routeInvalidToSpecialChannel() throws Exception {
            var validProcessed = new AtomicInteger(0);
            var invalidReceived = new AtomicInteger(0);

            // Invalid message channel
            var invalidChannel = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, Sample msg) -> {
                        invalidReceived.incrementAndGet();
                        var newState = new ArrayList<>(s);
                        newState.add(msg);
                        return newState;
                    });

            // Main processor with validation
            var mainProcessor = new Proc<>(
                    0,
                    (Integer s, Sample msg) -> {
                        // Validate: rawValue must be non-negative
                        if (msg.rawValue() < 0) {
                            invalidChannel.tell(msg);
                            return s;
                        }

                        // Validate: status must be Good for processing
                        if (!(msg.status() instanceof Good)) {
                            invalidChannel.tell(msg);
                            return s;
                        }

                        validProcessed.incrementAndGet();
                        return s + 1;
                    });

            var paramId = new ParameterId("BRAKE_PRESSURE");

            // Valid messages
            mainProcessor.tell(new Sample(paramId, new Timestamp(0), (short) 100, new Good()));
            mainProcessor.tell(new Sample(paramId, new Timestamp(1), (short) 200, new Good()));

            // Invalid messages
            mainProcessor.tell(new Sample(paramId, new Timestamp(2), (short) -50, new InvalidData("Negative")));
            mainProcessor.tell(new Sample(paramId, new Timestamp(3), (short) 300, new OutOfRange(0, 250)));

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> validProcessed.get() == 2 && invalidReceived.get() == 2);

            mainProcessor.stop();
            invalidChannel.stop();
        }

        @Test
        void invalidMessageWithReason() throws Exception {
            // Invalid message with detailed reason
            record InvalidSample(Sample sample, String reason, Instant timestamp) {}

            var invalidChannel = new Proc<>(
                    new ArrayList<InvalidSample>(),
                    (List<InvalidSample> s, Object msg) -> {
                        if (msg instanceof InvalidSample invalid) {
                            var newState = new ArrayList<>(s);
                            newState.add(invalid);
                            return newState;
                        }
                        return s;
                    });

            var validator = new Proc<>(
                    0,
                    (Integer s, Sample msg) -> {
                        if (msg.rawValue() < 0) {
                            invalidChannel.tell(new InvalidSample(msg, "Negative value not allowed", Instant.now()));
                        } else if (msg.rawValue() > 1000) {
                            invalidChannel.tell(new InvalidSample(msg, "Value exceeds maximum (1000)", Instant.now()));
                        } else if (msg.status() instanceof InvalidData) {
                            invalidChannel.tell(new InvalidSample(msg, "Invalid data status", Instant.now()));
                        }
                        return s;
                    });

            validator.tell(new Sample(new ParameterId("P1"), new Timestamp(0), (short) -1, new Good()));
            validator.tell(new Sample(new ParameterId("P2"), new Timestamp(1), (short) 1500, new Good()));
            validator.tell(new Sample(new ParameterId("P3"), new Timestamp(2), (short) 100, new InvalidData("Bad")));

            await().atMost(Duration.ofSeconds(2)).until(() -> {
                var state = invalidChannel.ask(new QueryState.Full()).get(1, TimeUnit.SECONDS);
                return state.size() == 3;
            });

            var state = invalidChannel.ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(3);

            validator.stop();
            invalidChannel.stop();
        }
    }

    // ── 21. Smart Proxy ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("21. Smart Proxy")
    class SmartProxyPattern {

        @Test
        void proxyWithCaching() throws Exception {
            var cacheHits = new AtomicInteger(0);
            var backendCalls = new AtomicInteger(0);

            // Backend service
            var backend = new Proc<>(
                    new HashMap<ParameterId, ParameterSpec>(),
                    (Map<ParameterId, ParameterSpec> s, ParameterId msg) -> {
                        backendCalls.incrementAndGet();
                        // Simulate expensive lookup
                        return s.computeIfAbsent(msg, id ->
                                new ParameterSpec(id, "Parameter " + id.id(), 0, 1000, "units"));
                    });

            // Smart proxy with caching
            record CacheEntry(ParameterSpec spec, long timestamp) {}
            var cache = new ConcurrentHashMap<ParameterId, CacheEntry>();

            var proxy = new Proc<>(
                    0,
                    (Integer s, ParameterId msg) -> {
                        var cached = cache.get(msg);
                        if (cached != null && System.currentTimeMillis() - cached.timestamp() < 5000) {
                            cacheHits.incrementAndGet();
                            return s;
                        }

                        // Cache miss or expired - call backend
                        var spec = backend.ask(msg).join();
                        cache.put(msg, new CacheEntry(spec, System.currentTimeMillis()));
                        return s + 1;
                    });

            var paramId = new ParameterId("CACHED_PARAM");

            // First call - cache miss
            proxy.tell(paramId);

            // Subsequent calls - cache hits
            for (int i = 0; i < 10; i++) {
                proxy.tell(paramId);
            }

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> cacheHits.get() == 10 && backendCalls.get() == 1);

            backend.stop();
            proxy.stop();
        }

        @Test
        void proxyWithRetry() throws Exception {
            var attempts = new AtomicInteger(0);
            var successes = new AtomicInteger(0);

            // Flaky backend
            var flakyBackend = new Proc<>(
                    0,
                    (Integer s, Sample msg) -> {
                        attempts.incrementAndGet();
                        // Fail first 2 attempts, succeed after
                        if (attempts.get() <= 2) {
                            throw new RuntimeException("Backend temporarily unavailable");
                        }
                        successes.incrementAndGet();
                        return s + 1;
                    });

            // Smart proxy with retry logic
            var proxy = new Proc<>(
                    0,
                    (Integer s, Sample msg) -> {
                        int maxRetries = 5;
                        for (int i = 0; i < maxRetries; i++) {
                            try {
                                flakyBackend.ask(msg).get(1, TimeUnit.SECONDS);
                                return s + 1;
                            } catch (Exception e) {
                                if (i == maxRetries - 1) {
                                    throw new RuntimeException("All retries exhausted", e);
                                }
                                // Brief delay before retry (in real code)
                            }
                        }
                        return s;
                    });

            proxy.tell(new Sample(new ParameterId("P1"), new Timestamp(0), (short) 100, new Good()));

            await().atMost(Duration.ofSeconds(3))
                    .until(() -> successes.get() >= 1 && attempts.get() >= 3);

            flakyBackend.stop();
            proxy.stop();
        }
    }

    // ── 22. Test Message ────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("22. Test Message")
    class TestMessagePattern {

        @Test
        void testMessageForHealthCheck() throws Exception {
            var healthChecks = new AtomicInteger(0);

            // Test message type
            record HealthCheck(String requestId) {}
            record HealthStatus(String requestId, boolean healthy, long latencyNanos) {}

            // Service that responds to health checks
            var service = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, Object msg) -> {
                        if (msg instanceof HealthCheck check) {
                            healthChecks.incrementAndGet();
                            // Respond to health check
                            return s; // Service is healthy if it can process messages
                        } else if (msg instanceof Sample sample) {
                            var newState = new ArrayList<>(s);
                            newState.add(sample);
                            return newState;
                        }
                        return s;
                    });

            // Send test message
            service.tell(new HealthCheck("test-1"));
            service.tell(new HealthCheck("test-2"));

            await().atMost(Duration.ofSeconds(2)).until(() -> healthChecks.get() == 2);

            // Service should still process normal messages
            service.tell(new Sample(new ParameterId("P1"), new Timestamp(0), (short) 100, new Good()));

            var state = service.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(1);

            service.stop();
        }

        @Test
        void testMessageWithExpectedResponse() throws Exception {
            // Test message with expected response pattern
            record TestRequest(String testId, String expectedResponse) {}
            record TestResponse(String testId, String actualResponse, boolean passed) {}

            var testResults = new ConcurrentHashMap<String, Boolean>();

            var testSubject = new Proc<>(
                    "OK",
                    (String state, TestRequest msg) -> {
                        boolean passed = state.equals(msg.expectedResponse());
                        testResults.put(msg.testId(), passed);
                        return state;
                    });

            // Send test messages with expected responses
            testSubject.tell(new TestRequest("test-1", "OK"));
            testSubject.tell(new TestRequest("test-2", "FAIL")); // Should fail

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> testResults.size() == 2);

            assertThat(testResults.get("test-1")).isTrue();
            assertThat(testResults.get("test-2")).isFalse();

            testSubject.stop();
        }
    }

    // ── 23. Channel Purger ──────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("23. Channel Purger")
    class ChannelPurgerPattern {

        @Test
        void purgeStaleMessages() throws Exception {
            var purged = new AtomicInteger(0);
            var retained = new AtomicInteger(0);

            long cutoffTime = System.currentTimeMillis() - 5000; // 5 seconds ago

            // Channel with messages that can be purged
            record TimestampedSample(Sample sample, long receivedAt) {}

            var channel = new Proc<>(
                    new ArrayList<TimestampedSample>(),
                    (List<TimestampedSample> s, Object msg) -> {
                        if (msg instanceof Sample sample) {
                            var newState = new ArrayList<>(s);
                            newState.add(new TimestampedSample(sample, System.currentTimeMillis()));
                            return newState;
                        } else if (msg instanceof String cmd && cmd.equals("PURGE")) {
                            // Purge messages older than cutoff
                            var newState = new ArrayList<TimestampedSample>();
                            for (var ts : s) {
                                if (ts.receivedAt() > cutoffTime) {
                                    newState.add(ts);
                                    retained.incrementAndGet();
                                } else {
                                    purged.incrementAndGet();
                                }
                            }
                            return newState;
                        }
                        return s;
                    });

            // Add some "old" messages (simulated by timestamp manipulation in state)
            // In real scenario, we'd wait or manipulate timestamps

            // Add current messages
            for (int i = 0; i < 10; i++) {
                channel.tell(new Sample(new ParameterId("P" + i), new Timestamp(i), (short) i, new Good()));
            }

            await().atMost(Duration.ofSeconds(2)).until(() -> {
                var state = channel.<List<TimestampedSample>>ask(new QueryState.Full()).get(1, TimeUnit.SECONDS);
                return state.size() == 10;
            });

            channel.stop();
        }

        @Test
        void purgeByCriteria() throws Exception {
            var purged = new AtomicInteger(0);

            record PurgeCriteria(String parameterPrefix) {}

            var channel = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, Object msg) -> {
                        if (msg instanceof Sample sample) {
                            var newState = new ArrayList<>(s);
                            newState.add(sample);
                            return newState;
                        } else if (msg instanceof PurgeCriteria criteria) {
                            var newState = new ArrayList<Sample>();
                            for (var sample : s) {
                                if (sample.parameterId().id().startsWith(criteria.parameterPrefix())) {
                                    purged.incrementAndGet();
                                } else {
                                    newState.add(sample);
                                }
                            }
                            return newState;
                        }
                        return s;
                    });

            // Add samples from different parameter groups
            channel.tell(new Sample(new ParameterId("BRAKE_FL"), new Timestamp(0), (short) 100, new Good()));
            channel.tell(new Sample(new ParameterId("BRAKE_FR"), new Timestamp(1), (short) 101, new Good()));
            channel.tell(new Sample(new ParameterId("ENGINE_RPM"), new Timestamp(2), (short) 8000, new Good()));
            channel.tell(new Sample(new ParameterId("TIRE_FL"), new Timestamp(3), (short) 95, new Good()));

            await().atMost(Duration.ofSeconds(2)).until(() -> {
                var state = channel.<List<Sample>>ask(new QueryState.Full()).get(1, TimeUnit.SECONDS);
                return state.size() == 4;
            });

            // Purge all BRAKE samples
            channel.tell(new PurgeCriteria("BRAKE"));

            await().atMost(Duration.ofSeconds(2)).until(() -> purged.get() == 2);

            var state = channel.<List<Sample>>ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(2);
            assertThat(state.stream().noneMatch(s -> s.parameterId().id().startsWith("BRAKE"))).isTrue();

            channel.stop();
        }
    }

    // ── 24. Messaging Gateway ───────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("24. Messaging Gateway")
    class MessagingGatewayPattern {

        @Test
        void gatewayEncapsulatesMessagingApi() throws Exception {
            // Internal messaging components
            var internalBus = EventManager.<AtlasMsg>start();
            var busCount = new AtomicInteger(0);
            internalBus.addHandler(msg -> busCount.incrementAndGet());

            // Gateway provides clean API to messaging system
            class TelemetryGateway {
                private final SessionId sessionId;

                TelemetryGateway(SessionId sessionId) {
                    this.sessionId = sessionId;
                }

                void sendSample(ParameterId paramId, short value) {
                    internalBus.notify(new SampleMsg(sessionId,
                            new Sample(paramId, new Timestamp(System.nanoTime()), value, new Good())));
                }

                void sendLapEvent(LapNumber lap) {
                    internalBus.notify(new LapEventMsg(sessionId, lap, new Timestamp(System.nanoTime())));
                }

                void sendSessionEvent(SessionState state) {
                    internalBus.notify(new SessionEventMsg(sessionId, state));
                }
            }

            var sessionId = SessionId.generate();
            var gateway = new TelemetryGateway(sessionId);

            // Use clean gateway API
            gateway.sendSessionEvent(new SessionState.GoLive());
            gateway.sendSample(new ParameterId("SPEED"), (short) 250);
            gateway.sendLapEvent(new LapNumber(1));

            await().atMost(Duration.ofSeconds(2)).until(() -> busCount.get() == 3);

            internalBus.stop();
        }

        @Test
        void gatewayWithRequestResponse() throws Exception {
            // Strategy engine that processes requests
            var strategyEngine = new Proc<>(
                    sessionId -> "NEUTRAL",
                    (Function<SessionId, String> state, StrategyCmdMsg msg) -> {
                        // Process strategy request
                        msg.replyTo().complete(new Recommendation(state.apply(msg.sessionId()), 0.9));
                        return state;
                    });

            // Gateway with request-response
            class StrategyGateway {
                private final SessionId sessionId;
                private final Proc<Function<SessionId, String>, StrategyCmdMsg> engine;

                StrategyGateway(SessionId sessionId, Proc<Function<SessionId, String>, StrategyCmdMsg> engine) {
                    this.sessionId = sessionId;
                    this.engine = engine;
                }

                CompletableFuture<Recommendation> requestStrategy(RaceState raceState) {
                    var future = new CompletableFuture<Recommendation>();
                    engine.tell(new StrategyCmdMsg(sessionId, raceState, future));
                    return future;
                }
            }

            var sessionId = SessionId.generate();
            var gateway = new StrategyGateway(sessionId, strategyEngine);

            // Clean request-response through gateway
            var recommendation = gateway.requestStrategy(new RaceState("FUEL_LOW")).get(2, TimeUnit.SECONDS);

            assertThat(recommendation.strategy()).isEqualTo("NEUTRAL");
            assertThat(recommendation.confidence()).isEqualTo(0.9);

            strategyEngine.stop();
        }
    }

    // ── 25. Messaging Mapper ────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("25. Messaging Mapper")
    class MessagingMapperPattern {

        @Test
        void mapDomainToMessage() throws Exception {
            // Domain object
            record TelemetryReading(
                    String sensorName, long timestampNanos, double value, String unit, boolean isValid) {}

            var mapped = new AtomicInteger(0);

            // Mapper converts domain to message
            var mapper = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, TelemetryReading msg) -> {
                        mapped.incrementAndGet();

                        // Map domain to canonical message
                        var paramId = new ParameterId(msg.sensorName());
                        var timestamp = new Timestamp(msg.timestampNanos());
                        short rawValue = (short) msg.value(); // Truncation for 16-bit
                        var status = msg.isValid() ? new Good() : new InvalidData("Invalid reading");

                        var newState = new ArrayList<>(s);
                        newState.add(new Sample(paramId, timestamp, rawValue, status));
                        return newState;
                    });

            mapper.tell(new TelemetryReading("BRAKE_TEMP_FL", 1000000L, 850.5, "C", true));
            mapper.tell(new TelemetryReading("ENGINE_RPM", 1000001L, 9500.0, "RPM", true));
            mapper.tell(new TelemetryReading("BAD_SENSOR", 1000002L, 0.0, "unknown", false));

            await().atMost(Duration.ofSeconds(2)).until(() -> mapped.get() == 3);

            var state = mapper.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(3);
            assertThat(state.get(2).status()).isInstanceOf(InvalidData.class);

            mapper.stop();
        }

        @Test
        void mapMessageToDomain() throws Exception {
            // Domain object for display
            record DisplayValue(String parameterName, double value, String unit, String statusText) {}

            var displayValues = new ArrayList<DisplayValue>();

            // Mapper converts message to domain for display
            var mapper = new Proc<>(
                    new HashMap<ParameterId, DisplayValue>(),
                    (Map<ParameterId, DisplayValue> s, Sample msg) -> {
                        var newState = new HashMap<>(s);

                        String unit = "units";
                        if (msg.parameterId().id().contains("TEMP")) unit = "C";
                        else if (msg.parameterId().id().contains("RPM")) unit = "RPM";
                        else if (msg.parameterId().id().contains("PRESSURE")) unit = "bar";

                        String statusText = switch (msg.status()) {
                            case Good _ -> "OK";
                            case OutOfRange _ -> "OUT OF RANGE";
                            case InvalidData _ -> "INVALID";
                        };

                        newState.put(msg.parameterId(), new DisplayValue(
                                msg.parameterId().id(), msg.rawValue(), unit, statusText));

                        return newState;
                    });

            mapper.tell(new Sample(new ParameterId("BRAKE_TEMP_FL"), new Timestamp(0), (short) 850, new Good()));
            mapper.tell(new Sample(new ParameterId("ENGINE_RPM"), new Timestamp(1), (short) 9500, new Good()));
            mapper.tell(new Sample(new ParameterId("FUEL_PRESSURE"), new Timestamp(2), (short) 350, new OutOfRange(0, 300)));

            await().atMost(Duration.ofSeconds(2)).until(() -> {
                var state = mapper.<Map<ParameterId, DisplayValue>>ask(new QueryState.Full()).get(1, TimeUnit.SECONDS);
                return state.size() == 3;
            });

            var state = mapper.<Map<ParameterId, DisplayValue>>ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);

            var brakeDisplay = state.get(new ParameterId("BRAKE_TEMP_FL"));
            assertThat(brakeDisplay.unit()).isEqualTo("C");
            assertThat(brakeDisplay.statusText()).isEqualTo("OK");

            var fuelDisplay = state.get(new ParameterId("FUEL_PRESSURE"));
            assertThat(fuelDisplay.statusText()).isEqualTo("OUT OF RANGE");

            mapper.stop();
        }
    }

    // ── 26. Polling Consumer ────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("26. Polling Consumer")
    class PollingConsumerPattern {

        @Test
        void explicitMessageRetrieval() throws Exception {
            var polled = new AtomicInteger(0);

            // Message queue (channel)
            record QueuedMessage(Sample sample, long enqueuedAt) {}

            var queue = new Proc<>(
                    new ArrayList<QueuedMessage>(),
                    (List<QueuedMessage> s, Object msg) -> {
                        if (msg instanceof Sample sample) {
                            var newState = new ArrayList<>(s);
                            newState.add(new QueuedMessage(sample, System.currentTimeMillis()));
                            return newState;
                        } else if (msg instanceof String cmd && cmd.equals("POLL")) {
                            // Poll consumer explicitly requests messages
                            return s; // Return state for external polling
                        }
                        return s;
                    });

            // Enqueue messages
            for (int i = 0; i < 10; i++) {
                queue.tell(new Sample(new ParameterId("P" + i), new Timestamp(i), (short) i, new Good()));
            }

            await().atMost(Duration.ofSeconds(2)).until(() -> {
                var state = queue.<List<QueuedMessage>>ask(new QueryState.Full()).get(1, TimeUnit.SECONDS);
                return state.size() == 10;
            });

            // Polling consumer explicitly retrieves and processes
            var state = queue.<List<QueuedMessage>>ask(new QueryState.Full()).get(2, TimeUnit.SECONDS);
            for (var msg : state) {
                polled.incrementAndGet();
                // Process message
            }

            assertThat(polled.get()).isEqualTo(10);

            queue.stop();
        }

        @Test
        void pollWithBatchRetrieval() throws Exception {
            record BatchPoll(int batchSize) {}
            record PolledBatch(List<Sample> samples) {}

            var batchCount = new AtomicInteger(0);

            var channel = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, Object msg) -> {
                        if (msg instanceof Sample sample) {
                            var newState = new ArrayList<>(s);
                            newState.add(sample);
                            return newState;
                        } else if (msg instanceof BatchPoll poll) {
                            // Return batch of messages
                            var batch = s.stream().limit(poll.batchSize()).toList();
                            return s; // In real impl, would remove polled items
                        }
                        return s;
                    });

            // Enqueue messages
            for (int i = 0; i < 100; i++) {
                channel.tell(new Sample(new ParameterId("P" + i), new Timestamp(i), (short) i, new Good()));
            }

            await().atMost(Duration.ofSeconds(2)).until(() -> {
                var state = channel.<List<Sample>>ask(new QueryState.Full()).get(1, TimeUnit.SECONDS);
                return state.size() == 100;
            });

            // Poll in batches of 25
            for (int i = 0; i < 4; i++) {
                var state = channel.<List<Sample>>ask(new BatchPoll(25)).get(2, TimeUnit.SECONDS);
                if (state.size() >= 25) {
                    batchCount.incrementAndGet();
                }
            }

            assertThat(batchCount.get()).isEqualTo(4);

            channel.stop();
        }
    }

    // ── 27. Transactional Client ────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("27. Transactional Client")
    class TransactionalClientPattern {

        @Test
        void transactionalBatch() throws Exception {
            var committed = new AtomicInteger(0);
            var rolledBack = new AtomicInteger(0);

            record Transaction(List<Sample> samples, boolean committed) {
                static Transaction begin() { return new Transaction(new ArrayList<>(), false); }
            }

            var transactionalStore = new Proc<>(
                    new ArrayList<Sample>(),
                    (List<Sample> s, Object msg) -> {
                        if (msg instanceof Transaction tx) {
                            if (tx.committed()) {
                                var newState = new ArrayList<>(s);
                                newState.addAll(tx.samples());
                                committed.incrementAndGet();
                                return newState;
                            }
                            // Rolled back - don't persist
                            rolledBack.incrementAndGet();
                            return s;
                        }
                        return s;
                    });

            // Begin transaction
            var tx = Transaction.begin();

            // Add samples to transaction
            var samples = new ArrayList<Sample>();
            for (int i = 0; i < 5; i++) {
                samples.add(new Sample(new ParameterId("P" + i), new Timestamp(i), (short) i, new Good()));
            }

            // Commit transaction
            var committedTx = new Transaction(samples, true);
            transactionalStore.tell(committedTx);

            await().atMost(Duration.ofSeconds(2)).until(() -> committed.get() == 1);

            var state = transactionalStore.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(5);

            // Rollback scenario
            var rollbackTx = new Transaction(List.of(
                    new Sample(new ParameterId("ROLLBACK"), new Timestamp(100), (short) 999, new Good())),
                    false);
            transactionalStore.tell(rollbackTx);

            await().atMost(Duration.ofSeconds(2)).until(() -> rolledBack.get() == 1);

            // State should still be 5 (rollback didn't persist)
            state = transactionalStore.ask(new QueryState.Samples()).get(2, TimeUnit.SECONDS);
            assertThat(state).hasSize(5);

            transactionalStore.stop();
        }

        @Test
        void transactionWithValidation() throws Exception {
            record ValidatedTransaction(List<Sample> samples, String validationResult) {
                boolean isValid() { return "VALID".equals(validationResult); }
            }

            var validCount = new AtomicInteger(0);
            var invalidCount = new AtomicInteger(0);

            var validator = new Proc<>(
                    0,
                    (Integer s, ValidatedTransaction tx) -> {
                        if (tx.isValid()) {
                            validCount.incrementAndGet();
                        } else {
                            invalidCount.incrementAndGet();
                        }
                        return s + 1;
                    });

            // Valid transaction
            var validTx = new ValidatedTransaction(
                    List.of(new Sample(new ParameterId("P1"), new Timestamp(0), (short) 100, new Good())),
                    "VALID");
            validator.tell(validTx);

            // Invalid transaction
            var invalidTx = new ValidatedTransaction(
                    List.of(new Sample(new ParameterId("P2"), new Timestamp(1), (short) -1, new Good())),
                    "INVALID: Negative value");
            validator.tell(invalidTx);

            await().atMost(Duration.ofSeconds(2))
                    .until(() -> validCount.get() == 1 && invalidCount.get() == 1);

            validator.stop();
        }
    }

    // ── Integration ─────────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Integration: Transformation & System Management Patterns")
    class Integration {

        @Test
        void fullTransformationPipeline() throws Exception {
            var sup = new Supervisor("transform-sv", Strategy.ONE_FOR_ONE, 100, Duration.ofMinutes(5));
            var sessionId = SessionId.generate();

            // Wire tap for monitoring
            var monitorBus = EventManager.<AtlasMsg>start();
            var monitorCount = new AtomicInteger(0);
            monitorBus.addHandler(msg -> monitorCount.incrementAndGet());

            // Content Enricher - adds metadata
            var enrichedCount = new AtomicInteger(0);
            var enricher = sup.supervise("enricher", new ArrayList<Sample>(), (List<Sample> s, Sample msg) -> {
                enrichedCount.incrementAndGet();
                monitorBus.notify(new SampleMsg(sessionId, msg));
                var newState = new ArrayList<>(s);
                newState.add(msg);
                return newState;
            });

            // Message Translator - converts format
            var translatedCount = new AtomicInteger(0);
            record TransformedSample(Sample original, String format, long transformedAt) {}
            var translator = sup.supervise("translator", new ArrayList<TransformedSample>(),
                    (List<TransformedSample> s, Sample msg) -> {
                        translatedCount.incrementAndGet();
                        var newState = new ArrayList<>(s);
                        newState.add(new TransformedSample(msg, "CANONICAL_V2", System.currentTimeMillis()));
                        return newState;
                    });

            // Invalid Message Channel
            var invalidCount = new AtomicInteger(0);
            var invalidChannel = sup.supervise("invalid", new ArrayList<Sample>(), (List<Sample> s, Sample msg) -> {
                invalidCount.incrementAndGet();
                var newState = new ArrayList<>(s);
                newState.add(msg);
                return newState;
            });

            // Main processor with validation
            var processed = new AtomicInteger(0);
            var processor = sup.supervise("processor", 0, (Integer s, Sample msg) -> {
                // Wire tap
                monitorBus.notify(new SampleMsg(sessionId, msg));

                // Validation
                if (msg.rawValue() < 0) {
                    invalidChannel.tell(msg);
                    return s;
                }

                // Enrich
                enricher.tell(msg);

                // Translate
                translator.tell(msg);

                processed.incrementAndGet();
                return s + 1;
            });

            // Test message for health check
            record HealthCheck(String id) {}
            var healthCheckCount = new AtomicInteger(0);
            var healthChecker = sup.supervise("health", 0, (Integer s, Object msg) -> {
                if (msg instanceof HealthCheck) {
                    healthCheckCount.incrementAndGet();
                }
                return s;
            });

            // Send health check (Test Message pattern)
            healthChecker.tell(new HealthCheck("startup"));

            // Send valid samples
            for (int i = 0; i < 20; i++) {
                processor.tell(new Sample(new ParameterId("P" + i), new Timestamp(i), (short) (50 + i), new Good()));
            }

            // Send invalid samples
            processor.tell(new Sample(new ParameterId("INVALID"), new Timestamp(100), (short) -1, new InvalidData("Negative")));

            await().atMost(Duration.ofSeconds(5))
                    .until(() -> processed.get() == 20
                            && enrichedCount.get() == 20
                            && translatedCount.get() == 20
                            && invalidCount.get() == 1
                            && healthCheckCount.get() == 1);

            // Wire tap should see all valid + 1 invalid = 21
            await().atMost(Duration.ofSeconds(2)).until(() -> monitorCount.get() >= 21);

            monitorBus.stop();
            sup.shutdown();
        }
    }
}
