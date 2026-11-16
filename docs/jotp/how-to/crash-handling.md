# How-to: Handle Crashes Gracefully

**Problem:** Your processes crash and you need to recover without losing work.

---

## Solution Overview

1. **Supervise** all processes
2. **Persist** critical state externally
3. **Recover** state on restart
4. **Monitor** for cascade failures

---

## Pattern 1: Supervised Process with Recovery

```java
import org.acme.*;
import org.acme.Supervisor.Strategy;
import java.time.Duration;

// State that can be reconstructed
record WorkerState(String id, int processed, Instant lastUpdate) {
    static WorkerState initial(String id) {
        // Could load from database here
        return new WorkerState(id, 0, Instant.now());
    }
}

sealed interface WorkerMsg {
    record Process(String data) implements WorkerMsg {}
    record Checkpoint(CompletableFuture<WorkerState> reply) implements WorkerMsg {}
}

class RecoverableWorker {
    private final Map<String, WorkerState> checkpoints = new ConcurrentHashMap<>();

    WorkerState handler(WorkerState state, WorkerMsg msg) {
        return switch (msg) {
            case WorkerMsg.Process(String data) -> {
                // Process data
                process(data);
                yield new WorkerState(state.id(), state.processed() + 1, Instant.now());
            }
            case WorkerMsg.Checkpoint(var reply) -> {
                checkpoints.put(state.id(), state);
                reply.complete(state);
                yield state;
            }
        };
    }

    private void process(String data) {
        if (data.equals("poison")) {
            throw new RuntimeException("Deliberate crash!");
        }
        // Normal processing
    }
}

// Usage
var supervisor = new Supervisor("workers", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(1));
var worker = supervisor.supervise("worker-1", WorkerState.initial("worker-1"), worker::handler);

// Process with crash potential
worker.tell(new WorkerMsg.Process("task-1"));
worker.tell(new WorkerMsg.Process("poison"));  // Crashes, auto-restarts

// After restart, fetch checkpoint
var future = new CompletableFuture<WorkerState>();
worker.tell(new WorkerMsg.Checkpoint(future));
WorkerState recovered = future.get(5, TimeUnit.SECONDS);
```

---

## Pattern 2: Dead Letter Channel

Capture failed messages for later retry:

```java
import org.acme.EventManager;

record DeadLetter(Object message, String reason, long timestamp, String processName) {}

class DeadLetterHandler {
    private final EventManager<DeadLetter> deadLetterBus = EventManager.start();
    private final List<DeadLetter> deadLetters = new CopyOnWriteArrayList<>();

    DeadLetterHandler() {
        deadLetterBus.addHandler(this::store);
    }

    void store(DeadLetter dl) {
        deadLetters.add(dl);
        System.err.println("[DEAD-LETTER] " + dl.reason() + ": " + dl.message());
    }

    void capture(String processName, Object message, String reason) {
        deadLetterBus.notify(new DeadLetter(message, reason, System.currentTimeMillis(), processName));
    }

    List<DeadLetter> getDeadLetters() {
        return List.copyOf(deadLetters);
    }
}

// Wrap handler with dead letter capture
DeadLetterHandler dlh = new DeadLetterHandler();

WorkerState safeHandler(WorkerState state, WorkerMsg msg) {
    try {
        return unsafeHandler(state, msg);
    } catch (Exception e) {
        dlh.capture("worker-1", msg, e.getMessage());
        throw e;  // Re-throw to trigger restart
    }
}
```

---

## Pattern 3: Circuit Breaker

Stop sending to failing services:

```java
import org.acme.CircuitBreaker;
import org.acme.Result;

var breaker = CircuitBreaker.builder("external-service")
    .failureThreshold(5)
    .timeout(Duration.ofSeconds(30))
    .resetTimeout(Duration.ofSeconds(60))
    .halfOpenRequests(3)
    .build();

// Use circuit breaker
Result<String, CircuitBreaker.CircuitError> result = breaker.execute(() -> {
    // Call external service
    return callExternalService();
});

if (result.isSuccess()) {
    System.out.println("Success: " + result.orElseThrow());
} else {
    System.err.println("Circuit open or failed: " + result);
}
```

---

## Pattern 4: Exponential Backoff Retry

```java
import java.time.Duration;

class RetryHandler {
    private static final int MAX_RETRIES = 5;
    private static final Duration INITIAL_DELAY = Duration.ofMillis(100);

    <T> T withRetry(Supplier<T> action) {
        Duration delay = INITIAL_DELAY;
        Exception lastException = null;

        for (int i = 0; i < MAX_RETRIES; i++) {
            try {
                return action.get();
            } catch (Exception e) {
                lastException = e;
                try {
                    Thread.sleep(delay.toMillis());
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted during retry", ie);
                }
                delay = delay.multipliedBy(2);  // Exponential backoff
            }
        }
        throw new RuntimeException("All retries exhausted", lastException);
    }
}
```

---

## Pattern 5: Supervisor Tree with Isolation

```java
// Top-level supervisor (never crashes)
var rootSupervisor = new Supervisor("root", Strategy.ONE_FOR_ONE, 100, Duration.ofHours(1));

// Domain supervisors (isolated domains)
var userSupervisor = new Supervisor("users", Strategy.ONE_FOR_ALL, 10, Duration.ofMinutes(5));
var orderSupervisor = new Supervisor("orders", Strategy.ONE_FOR_ONE, 20, Duration.ofMinutes(5));

rootSupervisor.supervise("users-sup", userSupervisor);
rootSupervisor.supervise("orders-sup", orderSupervisor);

// User domain workers
userSupervisor.supervise("user-auth", AuthState.initial(), authHandler);
userSupervisor.supervise("user-profile", ProfileState.initial(), profileHandler);

// Order domain workers
orderSupervisor.supervise("order-processor", OrderState.initial(), orderHandler);
orderSupervisor.supervise("order-notifier", NotifyState.initial(), notifyHandler);

// If user domain crashes, order domain unaffected
```

---

## Monitoring Crashes

```java
import org.acme.ProcessMonitor;

var proc = new Proc<>(State.initial(), handler);

// Monitor for crashes
ProcessMonitor.monitor(proc, (down) -> {
    System.err.println("Process crashed: " + down.pid());
    System.err.println("Reason: " + down.reason());

    // Alert operations team
    alertService.notify("Process crash: " + down.pid() + " - " + down.reason());
});
```

---

## Best Practices

1. **Always supervise** — Never let processes run unsupervised
2. **Checkpoint state** — Persist to external store periodically
3. **Use dead letters** — Capture failed messages for analysis
4. **Isolate domains** — Separate supervisors per domain
5. **Monitor everything** — Track crash rates and recovery times
6. **Limit restart intensity** — Prevent infinite restart loops
7. **Log with context** — Include process ID and state in logs

---

## Checklist

- [ ] All processes have a supervisor
- [ ] Critical state is persisted externally
- [ ] Dead letter channel captures failed messages
- [ ] Circuit breakers protect external calls
- [ ] Monitoring alerts on crash patterns
- [ ] Restart intensity is configured appropriately
