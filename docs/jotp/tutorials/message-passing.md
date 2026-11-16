# Tutorial: Message Passing

**Duration:** 15 minutes
**Prerequisites:** [Your First Process](first-process.md)
**Goal:** Understand mailboxes, message ordering, and patterns

---

## What You'll Learn

- How mailboxes work
- Message ordering guarantees
- Fire-and-forget vs request-reply
- Handling timeouts
- Pattern: Request Correlation

---

## The Mailbox Model

Every `Proc` has a `LinkedTransferQueue` mailbox:

```
┌─────────────────────────────────────────────────────┐
│                      Mailbox                         │
│  ┌───────┬───────┬───────┬───────┬───────┬───────┐  │
│  │ Msg1  │ Msg2  │ Msg3  │ Msg4  │ Msg5  │ Msg6  │  │
│  └───────┴───────┴───────┴───────┴───────┴───────┘  │
│     ↓                                               │
│  Handler processes one at a time (FIFO)             │
└─────────────────────────────────────────────────────┘
```

**Guarantees:**
- **FIFO ordering** — Messages processed in send order (per sender)
- **No loss** — All messages eventually processed (unless crash)
- **Unbounded** — Grows as needed (watch for memory!)

---

## Fire-and-Forget (tell)

Use `tell()` when you don't need a response:

```java
sealed interface SensorMsg {
    record Reading(double value, long timestamp) implements SensorMsg {}
    record Calibrate() implements SensorMsg {}
}

var sensor = new Proc<>(0.0, (Double state, SensorMsg msg) -> {
    return switch (msg) {
        case SensorMsg.Reading(double value, long ts) -> value;  // Store latest
        case SensorMsg.Calibrate _ -> 0.0;  // Reset
    };
});

// Fire-and-forget
sensor.tell(new SensorMsg.Reading(23.5, System.nanoTime()));
sensor.tell(new SensorMsg.Calibrate());
```

**When to use:**
- Events (something happened)
- Commands (do this, don't care about result)
- High-throughput logging

---

## Request-Reply (ask)

Use `ask()` when you need a response:

```java
sealed interface CounterMsg {
    record Increment(int by, CompletableFuture<Integer> reply) implements CounterMsg {}
    record GetValue(CompletableFuture<Integer> reply) implements CounterMsg {}
}

var counter = new Proc<>(0, (Integer state, CounterMsg msg) -> {
    return switch (msg) {
        case CounterMsg.Increment(int by, var reply) -> {
            int newValue = state + by;
            reply.complete(newValue);
            yield newValue;
        }
        case CounterMsg.GetValue(var reply) -> {
            reply.complete(state);
            yield state;
        }
    };
});

// Synchronous call with timeout
int result = counter.<Integer>ask(
    new CounterMsg.GetValue(new CompletableFuture<>())
).get(5, TimeUnit.SECONDS);
```

### ask() with Duration

```java
// Built-in timeout support
int result = counter.<Integer>ask(
    new CounterMsg.GetValue(new CompletableFuture<>()),
    Duration.ofSeconds(2)
).join();  // Throws TimeoutException if slow
```

---

## Pattern: Request Correlation

Track requests with correlation IDs:

```java
import java.util.UUID;

sealed interface OrderMsg {
    record CreateOrder(
        UUID correlationId,
        String itemId,
        CompletableFuture<OrderResult> reply
    ) implements OrderMsg {}
}

record OrderResult(UUID correlationId, String orderId, String status) {}

var orderService = new Proc<>(new HashMap<UUID, String>(), (Map<UUID, String> orders, OrderMsg msg) -> {
    return switch (msg) {
        case OrderMsg.CreateOrder(UUID corrId, String itemId, var reply) -> {
            String orderId = "ORD-" + System.currentTimeMillis();
            var newOrders = new HashMap<>(orders);
            newOrders.put(corrId, orderId);
            reply.complete(new OrderResult(corrId, orderId, "CREATED"));
            yield newOrders;
        }
    };
});

// Correlate request with response
UUID correlationId = UUID.randomUUID();
var future = new CompletableFuture<OrderResult>();
orderService.tell(new OrderMsg.CreateOrder(correlationId, "ITEM-123", future));

OrderResult result = future.get(5, TimeUnit.SECONDS);
assert result.correlationId().equals(correlationId);  // Matches!
```

---

## Handling Timeouts

### Timeout Pattern

```java
sealed interface SlowMsg {
    record SlowOperation(CompletableFuture<String> reply) implements SlowMsg {}
}

var slowService = new Proc<>("idle", (String state, SlowMsg msg) -> {
    return switch (msg) {
        case SlowMsg.SlowOperation(var reply) -> {
            try {
                Thread.sleep(10000);  // Simulate slow work
                reply.complete("done");
            } catch (InterruptedException e) {
                reply.completeExceptionally(e);
            }
            yield "working";
        }
    };
});

try {
    String result = slowService.<String>ask(
        new SlowMsg.SlowOperation(new CompletableFuture<>()),
        Duration.ofMillis(500)  // 500ms timeout
    ).join();
} catch (CompletionException e) {
    if (e.getCause() instanceof TimeoutException) {
        System.out.println("Operation timed out!");
    }
}
```

---

## Message Patterns

### Pipeline (Chain of Processes)

```java
record ParseResult(String parsed) {}
record ValidateResult(String parsed, boolean valid) {}
record EnrichResult(String parsed, boolean valid, Map<String, String> metadata) {}

var parser = new Proc<>(null, (Object s, String msg) -> new ParseResult(msg.toUpperCase()));
var validator = new Proc<>(null, (Object s, ParseResult msg) -> new ValidateResult(msg.parsed(), true));
var enricher = new Proc<>(null, (Object s, ValidateResult msg) ->
    new EnrichResult(msg.parsed(), msg.valid(), Map.of("source", "tutorial")));

// Chain: parser → validator → enricher
parser.tell("hello");  // Start the pipeline
```

### Scatter-Gather

```java
// Scatter work to multiple workers
var workers = IntStream.range(0, 3)
    .mapToObj(i -> new Proc<>(0, (Integer s, Integer work) -> s + work))
    .toList();

var results = new CompletableFuture<Integer>[3];
for (int i = 0; i < workers.size(); i++) {
    results[i] = workers.get(i).ask(i * 10);
}

// Gather results
int total = CompletableFuture.allOf(results)
    .thenApply(_ -> Arrays.stream(results).map(CompletableFuture::join).reduce(0, Integer::sum))
    .join();
```

---

## Inspecting Process State

Use `ProcSys.statistics()` for observability:

```java
import org.acme.ProcSys;

var stats = ProcSys.statistics(counter);
System.out.println("Messages in: " + stats.messagesIn());
System.out.println("Messages out: " + stats.messagesOut());
System.out.println("Uptime: " + stats.uptime());
```

---

## Common Mistakes

### ❌ Forgetting to complete futures

```java
case CounterMsg.GetValue(var reply) -> {
    // Forgot reply.complete()!
    yield state;  // Caller hangs forever
}
```

### ✅ Always complete futures

```java
case CounterMsg.GetValue(var reply) -> {
    reply.complete(state);  // Always respond
    yield state;
}
```

### ❌ Blocking on ask from same process

```java
// DON'T: Deadlock!
counter.tell(new CounterMsg.SelfAsk(counter));  // Asks itself
```

---

## Summary

| Pattern | Method | Use Case |
|---------|--------|----------|
| Fire-and-forget | `tell(msg)` | Events, commands, logging |
| Request-reply | `ask(msg)` | Queries, commands needing confirmation |
| With timeout | `ask(msg, Duration)` | Unreliable services |

**Next:** [Supervision Trees](supervision.md) — Build fault-tolerant systems.
