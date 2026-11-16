# How-to: Implement Request-Reply Patterns

**Problem:** You need synchronous request-response semantics with async processes.

---

## Solution: ask() with CompletableFuture

```java
import org.acme.Proc;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

sealed interface ServiceMsg {
    record Query(String key, CompletableFuture<String> reply) implements ServiceMsg {}
    record Command(String action, CompletableFuture<Boolean> reply) implements ServiceMsg {}
}

var service = new Proc<>(new HashMap<String, String>(), (Map<String, String> state, ServiceMsg msg) -> {
    return switch (msg) {
        case ServiceMsg.Query(String key, var reply) -> {
            reply.complete(state.getOrDefault(key, "not-found"));
            yield state;
        }
        case ServiceMsg.Command(String action, var reply) -> {
            // Execute command
            boolean success = executeCommand(action);
            reply.complete(success);
            yield state;
        }
    };
});

// Request-reply
var future = new CompletableFuture<String>();
service.tell(new ServiceMsg.Query("user:123", future));

String result = future.get(5, TimeUnit.SECONDS);
```

---

## Pattern 1: Timeout Handling

```java
import java.time.Duration;

// ask() with timeout
String result;
try {
    result = service.<String>ask(
        new ServiceMsg.Query("key", new CompletableFuture<>()),
        Duration.ofSeconds(2)
    ).join();
} catch (CompletionException e) {
    if (e.getCause() instanceof TimeoutException) {
        result = "timeout";
    } else {
        throw e;
    }
}
```

---

## Pattern 2: Correlation ID

```java
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

record PendingRequest(UUID correlationId, CompletableFuture<String> future, Instant sentAt) {}

class RequestReplyClient {
    private final ConcurrentHashMap<UUID, PendingRequest> pending = new ConcurrentHashMap<>();
    private final ProcRef<Map<String, String>, ServiceMsg> service;

    CompletableFuture<String> request(String key) {
        UUID correlationId = UUID.randomUUID();
        var future = new CompletableFuture<String>();

        pending.put(correlationId, new PendingRequest(correlationId, future, Instant.now()));

        service.tell(new ServiceMsg.CorrelatedQuery(correlationId, key));

        // Timeout cleanup
        future.orTimeout(5, TimeUnit.SECONDS)
            .whenComplete((r, e) -> pending.remove(correlationId));

        return future;
    }
}

sealed interface ServiceMsg {
    record CorrelatedQuery(UUID correlationId, String key) implements ServiceMsg {}
    record CorrelatedReply(UUID correlationId, String result) implements ServiceMsg {}
}
```

---

## Pattern 3: Request Aggregation

```java
class BatchRequester {
    private final ProcRef<List<Item>, BatchMsg> batchService;

    CompletableFuture<List<Item>> batchRequest(List<String> keys) {
        var future = new CompletableFuture<List<Item>>();
        batchService.tell(new BatchMsg.ProcessBatch(keys, future));
        return future;
    }
}

sealed interface BatchMsg {
    record ProcessBatch(List<String> keys, CompletableFuture<List<Item>> reply) implements BatchMsg {}
}
```

---

## Pattern 4: Scatter-Gather

```java
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

class ScatterGather {
    private final List<ProcRef<WorkerState, WorkMsg>> workers;

    CompletableFuture<List<Result>> scatterGather(List<WorkItem> items) {
        var futures = new ArrayList<CompletableFuture<Result>>();

        for (int i = 0; i < items.size(); i++) {
            var worker = workers.get(i % workers.size());
            var future = new CompletableFuture<Result>();
            worker.tell(new WorkMsg.Process(items.get(i), future));
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
            .thenApply(_ -> futures.stream()
                .map(CompletableFuture::join)
                .toList());
    }
}
```

---

## Pattern 5: Request Throttling

```java
import java.util.concurrent.Semaphore;

class ThrottledClient {
    private final Semaphore permits = new Semaphore(10);  // Max 10 concurrent

    <T> CompletableFuture<T> throttledRequest(Supplier<CompletableFuture<T>> request) {
        return CompletableFuture.supplyAsync(() -> {
            permits.acquireUninterruptibly();
            try {
                return request.get();
            } finally {
                permits.release();
            }
        }).thenCompose(f -> f);
    }
}
```

---

## Best Practices

1. **Always set timeouts** — Never block indefinitely
2. **Use correlation IDs** — Match requests to responses
3. **Clean up on completion** — Remove pending requests
4. **Handle exceptions** — Complete futures exceptionally on error
5. **Log slow requests** — Monitor response times

---

## Comparison

| Pattern | Use Case | Latency |
|---------|----------|---------|
| Simple ask | Single service | Low |
| Timeout ask | Unreliable service | Bounded |
| Scatter-gather | Parallel processing | Variable |
| Batch | Multiple items | Medium |
