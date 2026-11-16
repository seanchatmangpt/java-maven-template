# How-to: Collect Metrics

**Problem:** You need to monitor application performance and behavior.

---

## Solution: MetricsCollector

```java
import org.acme.MetricsCollector;

var metrics = MetricsCollector.create("my-application");

// Counter: Monotonically increasing
var requestCounter = metrics.counter("requests.total");
requestCounter.increment();
requestCounter.increment(5);

// Gauge: Point-in-time value
var queueDepth = new AtomicInteger(0);
metrics.gauge("queue.depth", () -> queueDepth.get());

// Histogram: Distribution
var latencyHistogram = metrics.histogram("request.latency_ms");
latencyHistogram.record(45);
latencyHistogram.record(120);
latencyHistogram.record(85);

// Timer: Duration measurement
var timer = metrics.timer("operation.duration");
try (var ctx = timer.start()) {
    doExpensiveOperation();
}  // Automatically records duration
```

---

## Pattern: Request Metrics Middleware

```java
class MetricsMiddleware {
    private final MetricsCollector metrics;

    void recordRequest(String endpoint, Duration duration, int status) {
        metrics.counter("requests.total")
            .withTag("endpoint", endpoint)
            .withTag("status", String.valueOf(status))
            .increment();

        metrics.histogram("request.duration_ms")
            .withTag("endpoint", endpoint)
            .record(duration.toMillis());
    }
}
```

---

## Pattern: Process Metrics

```java
import org.acme.ProcSys;

class ProcessMetrics {
    private final MetricsCollector metrics;

    void recordProcessMetrics(Proc<?, ?> proc) {
        var stats = ProcSys.statistics(proc);

        metrics.gauge("process.messages_in", () -> stats.messagesIn());
        metrics.gauge("process.messages_out", () -> stats.messagesOut());
        metrics.gauge("process.uptime_seconds", () -> stats.uptime().toSeconds());
    }
}
```

---

## Pattern: Supervisor Metrics

```java
class SupervisorMetrics {
    private final MetricsCollector metrics;

    void recordSupervisorMetrics(Supervisor sup) {
        metrics.gauge("supervisor.children", () -> sup.children().size());
        metrics.gauge("supervisor.restart_count", () -> sup.restartCount());
        metrics.gauge("supervisor.running", () -> sup.isRunning() ? 1.0 : 0.0);
    }
}
```

---

## Pattern: Histogram Percentiles

```java
var latency = metrics.histogram("api.latency_ms");

// Record samples
for (var sample : samples) {
    latency.record(sample);
}

// Query percentiles
double p50 = latency.percentile(50);
double p95 = latency.percentile(95);
double p99 = latency.percentile(99);

System.out.printf("P50: %.2fms, P95: %.2fms, P99: %.2fms%n", p50, p95, p99);
```

---

## Pattern: Timer with Percentiles

```java
var timer = metrics.timer("database.query");

// Time multiple operations
for (int i = 0; i < 100; i++) {
    try (var ctx = timer.start()) {
        database.query("SELECT ...");
    }
}

// Get statistics
System.out.println("Count: " + timer.count());
System.out.println("Mean: " + timer.mean().toMillis() + "ms");
System.out.println("Min: " + timer.min().toMillis() + "ms");
System.out.println("Max: " + timer.max().toMillis() + "ms");
System.out.println("P99: " + timer.percentile(99).toMillis() + "ms");
```

---

## Pattern: Metrics Export

```java
import java.util.Map;

class MetricsExporter {
    private final MetricsCollector metrics;

    Map<String, Object> export() {
        return metrics.snapshot();
    }

    String prometheusFormat() {
        var sb = new StringBuilder();
        var snapshot = metrics.snapshot();

        snapshot.forEach((name, value) -> {
            if (value instanceof Number n) {
                sb.append(name).append(" ").append(n.doubleValue()).append("\n");
            }
        });

        return sb.toString();
    }
}
```

---

## Pattern: Metrics HTTP Endpoint

```java
import com.sun.net.httpserver.HttpServer;

class MetricsEndpoint {
    private final MetricsCollector metrics;

    void start(int port) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/metrics", exchange -> {
            String body = prometheusFormat();

            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, body.length());
            exchange.getResponseBody().write(body.getBytes());
            exchange.close();
        });

        server.start();
    }

    private String prometheusFormat() {
        var sb = new StringBuilder();
        metrics.snapshot().forEach((name, value) -> {
            if (value instanceof Number n) {
                sb.append("# TYPE ").append(name).append(" gauge\n");
                sb.append(name).append(" ").append(n.doubleValue()).append("\n");
            }
        });
        return sb.toString();
    }
}
```

---

## Pattern: Custom Metrics

```java
class BusinessMetrics {
    private final MetricsCollector metrics;

    void recordOrderCreated(String region, double amount) {
        metrics.counter("orders.created")
            .withTag("region", region)
            .increment();

        metrics.histogram("order.amount")
            .withTag("region", region)
            .record(amount);
    }

    void recordUserSignup(String source) {
        metrics.counter("users.signups")
            .withTag("source", source)
            .increment();
    }
}
```

---

## Pattern: Rate Calculation

```java
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

class RateMetric {
    private final AtomicLong count = new AtomicLong(0);
    private final AtomicLong lastCount = new AtomicLong(0);
    private final AtomicLong lastTime = new AtomicLong(System.nanoTime());
    private volatile double rate = 0.0;

    RateMetric() {
        Executors.newSingleThreadScheduledExecutor()
            .scheduleAtFixedRate(this::calculateRate, 1, 1, TimeUnit.SECONDS);
    }

    void record() {
        count.incrementAndGet();
    }

    double rate() {
        return rate;
    }

    private void calculateRate() {
        long now = System.nanoTime();
        long currentCount = count.get();
        long countDiff = currentCount - lastCount.get();
        long timeDiff = now - lastTime.get();

        rate = (countDiff * 1_000_000_000.0) / timeDiff;

        lastCount.set(currentCount);
        lastTime.set(now);
    }
}
```

---

## Best Practices

1. **Use consistent naming** — `component.metric_unit`
2. **Add tags for dimensions** — Region, endpoint, status
3. **Track percentiles** — P50, P95, P99 for latency
4. **Export regularly** — Scrape endpoint every 15-60s
5. **Alert on anomalies** — Not just thresholds
6. **Include business metrics** — Orders, users, revenue

---

## Common Metrics

| Metric | Type | Description |
|--------|------|-------------|
| `requests.total` | Counter | Total request count |
| `request.latency_ms` | Histogram | Request duration |
| `errors.total` | Counter | Error count by type |
| `queue.depth` | Gauge | Current queue size |
| `process.uptime` | Gauge | Process uptime |
| `db.connections` | Gauge | Active DB connections |
| `cache.hits` | Counter | Cache hit count |
| `cache.misses` | Counter | Cache miss count |

---

## Checklist

- [ ] Request counters by endpoint
- [ ] Latency histograms with percentiles
- [ ] Error counters by type
- [ ] Resource gauges (connections, queues)
- [ ] Business metrics
- [ ] Export endpoint configured
- [ ] Alerts configured
