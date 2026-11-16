# How-to: Add Health Checks

**Problem:** You need to monitor application health and alert on failures.

---

## Solution: HealthChecker

```java
import org.acme.HealthChecker;
import java.time.Duration;

var healthChecker = HealthChecker.builder()
    .name("my-application")
    .check("database", () -> database.isAlive(), Duration.ofSeconds(5))
    .check("cache", () -> cache.isConnected(), Duration.ofSeconds(2))
    .check("external-api", () -> externalApi.ping(), Duration.ofSeconds(10))
    .build();

// Run health checks
HealthChecker.Status status = healthChecker.checkStatus();

if (status.overall() == HealthChecker.HealthStatus.HEALTHY) {
    System.out.println("All systems healthy");
} else {
    status.checks().forEach((name, check) -> {
        if (check.status() != HealthChecker.HealthStatus.HEALTHY) {
            System.err.println(name + ": " + check.error());
        }
    });
}
```

---

## Pattern: HTTP Health Endpoint

```java
import com.sun.net.httpserver.HttpServer;

class HealthEndpoint {
    private final HealthChecker healthChecker;

    void start(int port) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/health", exchange -> {
            var status = healthChecker.checkStatus();

            int code = status.overall() == HealthChecker.HealthStatus.HEALTHY ? 200 : 503;
            String body = toJson(status);

            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, body.length());
            exchange.getResponseBody().write(body.getBytes());
            exchange.close();
        });

        server.start();
    }
}
```

---

## Pattern: Liveness vs Readiness

```java
// Liveness: Is the process running?
var livenessChecker = HealthChecker.builder()
    .name("liveness")
    .check("self", () -> true, Duration.ofSeconds(1))  // Always healthy if running
    .build();

// Readiness: Can the process handle requests?
var readinessChecker = HealthChecker.builder()
    .name("readiness")
    .check("database", () -> db.isReady(), Duration.ofSeconds(5))
    .check("cache", () -> cache.isReady(), Duration.ofSeconds(2))
    .check("dependencies", () -> allDependenciesReady(), Duration.ofSeconds(10))
    .build();

// Kubernetes probes
// Liveness: /health/live → 200 if process alive
// Readiness: /health/ready → 200 if can serve traffic
```

---

## Pattern: Custom Health Checks

```java
class DatabaseHealthCheck implements HealthChecker.Check {
    private final DatabaseClient db;

    @Override
    public HealthChecker.CheckResult check() {
        try {
            var result = db.query("SELECT 1");
            if (result.success()) {
                return HealthChecker.CheckResult.healthy(
                    Map.of("latency_ms", result.latency())
                );
            }
            return HealthChecker.CheckResult.unhealthy(result.error());
        } catch (Exception e) {
            return HealthChecker.CheckResult.unhealthy(e.getMessage());
        }
    }

    @Override
    public String name() {
        return "database";
    }

    @Override
    public Duration timeout() {
        return Duration.ofSeconds(5);
    }
}

// Register custom check
var healthChecker = HealthChecker.builder()
    .name("app")
    .check(new DatabaseHealthCheck(db))
    .build();
```

---

## Pattern: Startup Health Check

```java
class StartupHealthCheck implements HealthChecker.Check {
    private volatile boolean started = false;

    void markStarted() {
        started = true;
    }

    @Override
    public HealthChecker.CheckResult check() {
        return started
            ? HealthChecker.CheckResult.healthy()
            : HealthChecker.CheckResult.unhealthy("Application not started");
    }

    @Override
    public String name() { return "startup"; }
}

// Usage
var startupCheck = new StartupHealthCheck();
var healthChecker = HealthChecker.builder()
    .name("app")
    .check(startupCheck)
    .build();

// After app initialization
startupCheck.markStarted();
```

---

## Pattern: Health Check Aggregation

```java
class AggregatedHealthChecker {
    private final List<HealthChecker> checkers;

    AggregatedHealthChecker(List<HealthChecker> checkers) {
        this.checkers = checkers;
    }

    HealthChecker.Status checkAll() {
        var allChecks = new LinkedHashMap<String, HealthChecker.CheckStatus>();
        var overall = HealthChecker.HealthStatus.HEALTHY;

        for (var checker : checkers) {
            var status = checker.checkStatus();
            status.checks().forEach((name, check) -> {
                allChecks.put(checker.name() + ":" + name, check);
                if (check.status() != HealthChecker.HealthStatus.HEALTHY) {
                    overall = HealthChecker.HealthStatus.UNHEALTHY;
                }
            });
        }

        return new HealthChecker.Status(overall, allChecks);
    }
}
```

---

## Pattern: Health Metrics

```java
import org.acme.MetricsCollector;

class HealthMetrics {
    private final MetricsCollector metrics;
    private final HealthChecker healthChecker;

    void recordHealthMetrics() {
        var status = healthChecker.checkStatus();

        status.checks().forEach((name, check) -> {
            metrics.gauge("health." + name,
                () -> check.status() == HealthChecker.HealthStatus.HEALTHY ? 1.0 : 0.0);
        });

        metrics.gauge("health.overall",
            () -> status.overall() == HealthChecker.HealthStatus.HEALTHY ? 1.0 : 0.0);
    }
}
```

---

## Pattern: Periodic Health Checks

```java
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

class PeriodicHealthChecker {
    private final HealthChecker healthChecker;
    private final EventManager<HealthEvent> eventBus;

    void start(Duration interval) {
        Executors.newSingleThreadScheduledExecutor()
            .scheduleAtFixedRate(
                this::checkAndNotify,
                0,
                interval.toSeconds(),
                TimeUnit.SECONDS
            );
    }

    private void checkAndNotify() {
        var status = healthChecker.checkStatus();

        if (status.overall() != HealthChecker.HealthStatus.HEALTHY) {
            eventBus.notify(new HealthEvent.Unhealthy(status));
        }
    }
}
```

---

## Best Practices

1. **Separate liveness/readiness** — Different semantics for orchestration
2. **Set appropriate timeouts** — Health checks should be fast
3. **Include details** — Provide context for debugging
4. **Don't over-check** — Focus on critical dependencies
5. **Cache results** — Avoid hammering dependencies
6. **Alert on degradation** — Notify before failure

---

## Checklist

- [ ] Database connectivity checked
- [ ] Cache connectivity checked
- [ ] External dependencies checked
- [ ] Liveness probe separate from readiness
- [ ] Timeouts configured
- [ ] Metrics exported
- [ ] Alerts configured
