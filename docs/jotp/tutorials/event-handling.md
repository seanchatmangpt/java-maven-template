# Tutorial: Event Handling

**Duration:** 10 minutes
**Prerequisites:** [Your First Process](first-process.md)
**Goal:** Use EventManager for pub/sub (gen_event pattern)

---

## What You'll Learn

- What is gen_event?
- Adding and removing handlers
- Async vs sync notifications
- Handler isolation (crashes don't kill manager)
- Common patterns

---

## What is gen_event?

`EventManager` is Erlang's event handler manager. Multiple handlers subscribe to events:

```
┌───────────────────────────────────────────────┐
│              EventManager                      │
│                                                │
│   notify(event) ──► [Handler1]                │
│                     [Handler2]                │
│                     [Handler3]                │
│                     ...                       │
└───────────────────────────────────────────────┘
```

**Key property:** If a handler crashes, it's removed but the manager survives.

---

## Creating an EventManager

```java
import org.acme.EventManager;

var bus = EventManager.<MyEvent>start();
```

The type parameter is your event type.

---

## Adding Handlers

```java
// Simple handler
bus.addHandler(event -> {
    System.out.println("Received: " + event);
});

// Handler with state
AtomicInteger count = new AtomicInteger(0);
bus.addHandler(event -> {
    count.incrementAndGet();
});
```

---

## Notifying Events

### Async (notify)

Fire-and-forget to all handlers:

```java
bus.notify(new MyEvent.UserCreated("user-123"));
bus.notify(new MyEvent.OrderPlaced("order-456"));
```

### Sync (syncNotify)

Block until all handlers process:

```java
bus.syncNotify(new MyEvent.SystemShutdown());
```

---

## Complete Example: Telemetry Bus

```java
import org.acme.EventManager;
import java.util.concurrent.atomic.AtomicLong;

public class TelemetryBus {

    sealed interface TelemetryEvent permits
        TelemetryEvent.SampleReceived,
        TelemetryEvent.ThresholdExceeded,
        TelemetryEvent.SensorOffline {
    }
    record SampleReceived(String sensor, double value) implements TelemetryEvent {}
    record ThresholdExceeded(String sensor, double value, double threshold) implements TelemetryEvent {}
    record SensorOffline(String sensor, String reason) implements TelemetryEvent {}

    public static void main(String[] args) throws Exception {
        var bus = EventManager.<TelemetryEvent>start();

        // Handler 1: Logger
        bus.addHandler(event -> {
            System.out.println("[LOG] " + event);
        });

        // Handler 2: Threshold monitor
        bus.addHandler(event -> {
            if (event instanceof SampleReceived(String sensor, double value) && value > 100.0) {
                bus.notify(new ThresholdExceeded(sensor, value, 100.0));
            }
        });

        // Handler 3: Alert counter
        var alertCount = new AtomicLong(0);
        bus.addHandler(event -> {
            if (event instanceof ThresholdExceeded) {
                alertCount.incrementAndGet();
            }
        });

        // Send telemetry
        bus.notify(new SampleReceived("BRAKE_TEMP", 85.0));
        bus.notify(new SampleReceived("BRAKE_TEMP", 150.0));  // Triggers threshold
        bus.notify(new SampleReceived("ENGINE_RPM", 12000.0));  // Triggers threshold
        bus.notify(new SensorOffline("FUEL_LEVEL", "Timeout"));

        Thread.sleep(100);  // Let async handlers process
        System.out.println("Total alerts: " + alertCount.get());  // 2

        bus.stop();
    }
}
```

---

## Handler Isolation

If a handler throws, it's removed but others continue:

```java
var bus = EventManager.<String>start();

bus.addHandler(event -> {
    if (event.equals("boom")) throw new RuntimeException("Handler crash!");
    System.out.println("Handler 1: " + event);
});

bus.addHandler(event -> {
    System.out.println("Handler 2: " + event);  // Still works after Handler 1 crashes
});

bus.notify("hello");    // Both handlers fire
bus.notify("boom");     // Handler 1 crashes, removed
bus.notify("goodbye");  // Only Handler 2 fires
```

---

## Removing Handlers

```java
var bus = EventManager.<String>start();

var handlerId = bus.addHandler(event -> {
    System.out.println(event);
});

// Later...
bus.deleteHandler(handlerId);
```

---

## Pattern: Typed Handlers

```java
sealed interface AppEvent permits UserEvent, OrderEvent {
}
sealed interface UserEvent extends AppEvent permits UserCreated, UserDeleted {
    record UserCreated(String id) implements UserEvent {}
    record UserDeleted(String id) implements UserEvent {}
}
sealed interface OrderEvent extends AppEvent permits OrderPlaced, OrderShipped {
    record OrderPlaced(String id) implements OrderEvent {}
    record OrderShipped(String id) implements OrderEvent {}
}

var bus = EventManager.<AppEvent>start();

// Handler only cares about user events
bus.addHandler(event -> {
    if (event instanceof UserEvent ue) {
        System.out.println("User event: " + ue);
    }
});

// Handler only cares about order events
bus.addHandler(event -> {
    if (event instanceof OrderEvent oe) {
        System.out.println("Order event: " + oe);
    }
});
```

---

## Pattern: Event Aggregation

```java
record AggregatedMetrics(long userCount, long orderCount) {}

var metrics = new AtomicReference<>(new AggregatedMetrics(0, 0));

bus.addHandler(event -> {
    metrics.updateAndGet(current -> switch (event) {
        case UserCreated _ -> new AggregatedMetrics(current.userCount() + 1, current.orderCount());
        case OrderPlaced _ -> new AggregatedMetrics(current.userCount(), current.orderCount() + 1);
        default -> current;
    });
});
```

---

## Pattern: Circuit Breaker via Handler

```java
class CircuitBreakerHandler implements Consumer<String> {
    private final int threshold;
    private int failures = 0;
    private boolean open = false;

    CircuitBreakerHandler(int threshold) {
        this.threshold = threshold;
    }

    @Override
    public void accept(String event) {
        if (open) {
            System.out.println("[OPEN] Rejecting: " + event);
            return;
        }

        if (event.contains("error")) {
            failures++;
            if (failures >= threshold) {
                open = true;
                System.out.println("[TRIP] Circuit opened after " + failures + " failures");
            }
        } else {
            failures = 0;  // Reset on success
        }
    }
}

var bus = EventManager.<String>start();
bus.addHandler(new CircuitBreakerHandler(3));
```

---

## vs. MessageBus

| Feature | EventManager | MessageBus |
|---------|--------------|------------|
| Type | Single event type | Topics with payloads |
| Routing | Broadcast to all | Topic-based |
| Use case | Event notifications | Pub/sub messaging |
| OTP | gen_event | Custom |

Use `EventManager` for typed events, `MessageBus` for topic-based routing.

---

## Summary

| Concept | JOTP | Erlang equivalent |
|---------|------|-------------------|
| Event manager | `EventManager.start()` | `gen_event:start/0` |
| Add handler | `addHandler(Consumer)` | `gen_event:add_handler/3` |
| Async notify | `notify(event)` | `gen_event:notify/2` |
| Sync notify | `syncNotify(event)` | `gen_event:sync_notify/2` |
| Remove handler | `deleteHandler(id)` | `gen_event:delete_handler/2` |

**Next:** [How-to Guides](../how-to/) — Solve specific problems.
