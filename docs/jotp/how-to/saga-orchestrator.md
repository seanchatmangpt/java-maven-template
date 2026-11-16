# How-to: Build a Saga Orchestrator

**Problem:** You need to coordinate distributed transactions with compensation.

---

## What is a Saga?

A saga breaks a distributed transaction into sequential steps, each with a compensation action:

```
Step 1: Reserve Inventory → [Compensate: Release Inventory]
Step 2: Process Payment   → [Compensate: Refund Payment]
Step 3: Ship Order        → [Compensate: Cancel Shipment]
```

If any step fails, compensations run in reverse order.

---

## Solution: SagaOrchestrator

```java
import org.acme.SagaOrchestrator;
import org.acme.SagaOrchestrator.*;
import java.util.concurrent.CompletableFuture;

// Define saga steps
var steps = List.of(
    SagaStep.of("reserve-inventory", this::reserveInventory, this::releaseInventory),
    SagaStep.of("process-payment", this::processPayment, this::refundPayment),
    SagaStep.of("ship-order", this::shipOrder, this::cancelShipment)
);

// Create orchestrator
var saga = SagaOrchestrator.create("order-saga", steps);

// Execute saga
SagaResult result = saga.execute(orderId).join();

if (result.status() == SagaStatus.COMPLETED) {
    System.out.println("Order completed: " + orderId);
} else {
    System.err.println("Order failed, compensations run: " + result.failedStep());
}
```

---

## Step Implementation

Each step returns a `CompletableFuture` for async execution:

```java
private CompletableFuture<StepResult> reserveInventory(String orderId) {
    return CompletableFuture.supplyAsync(() -> {
        boolean success = inventoryService.reserve(orderId);
        if (success) {
            return StepResult.success(Map.of("reservationId", "RES-" + orderId));
        } else {
            return StepResult.failure("Insufficient inventory");
        }
    });
}

private CompletableFuture<Void> releaseInventory(String orderId, StepResult result) {
    return CompletableFuture.runAsync(() -> {
        String reservationId = result.context().get("reservationId");
        inventoryService.release(reservationId);
    });
}
```

---

## Pattern: Saga State Machine

Track saga progress with a state machine:

```java
sealed interface SagaState permits SagaState.Started, SagaState.InProgress, SagaState.Completed, SagaState.Compensating, SagaState.Failed {
}
record Started(String sagaId, Instant startedAt) implements SagaState {}
record InProgress(String sagaId, int currentStep, Map<String, Object> context) implements SagaState {}
record Completed(String sagaId, Instant completedAt) implements SagaState {}
record Compensating(String sagaId, int failedAtStep, String reason) implements SagaState {}
record Failed(String sagaId, String reason, Instant failedAt) implements SagaState {}
```

---

## Pattern: Saga Persistence

Store saga state for recovery:

```java
class PersistentSaga {
    private final SagaOrchestrator orchestrator;
    private final SagaStore store;

    CompletableFuture<SagaResult> execute(String sagaId, List<SagaStep> steps) {
        // Persist initial state
        store.save(sagaId, new SagaState.Started(sagaId, Instant.now()));

        return orchestrator.execute(sagaId, steps)
            .thenApply(result -> {
                store.save(sagaId, toState(result));
                return result;
            })
            .exceptionally(e -> {
                store.save(sagaId, new SagaState.Failed(sagaId, e.getMessage(), Instant.now()));
                throw new CompletionException(e);
            });
    }

    // Recover incomplete sagas on restart
    void recoverIncomplete() {
        store.findIncomplete().forEach(sagaId -> {
            // Resume saga from last checkpoint
        });
    }
}
```

---

## Pattern: Parallel Sagas

Run independent sagas in parallel:

```java
import org.acme.Parallel;

class ParallelSagaExecutor {
    private final List<SagaOrchestrator> sagas;

    CompletableFuture<List<SagaResult>> executeAll(List<String> orderIds) {
        return Parallel.map(orderIds, orderId ->
            sagas.get(0).execute(orderId)
        );
    }
}
```

---

## Pattern: Saga Monitoring

```java
import org.acme.EventManager;

class SagaMonitor {
    private final EventManager<SagaEvent> eventBus = EventManager.start();

    SagaMonitor() {
        eventBus.addHandler(event -> {
            switch (event) {
                case SagaEvent.Started s -> metrics.counter("saga.started").increment();
                case SagaEvent.StepCompleted s -> metrics.histogram("saga.step.duration").record(s.durationMs());
                case SagaEvent.Compensated s -> metrics.counter("saga.compensated").increment();
                case SagaEvent.Failed s -> {
                    metrics.counter("saga.failed").increment();
                    alertService.notify("Saga failed: " + s.sagaId());
                }
            }
        });
    }

    void record(SagaEvent event) {
        eventBus.notify(event);
    }
}
```

---

## Complete Example: Order Fulfillment Saga

```java
import org.acme.SagaOrchestrator;
import org.acme.SagaOrchestrator.*;
import java.util.concurrent.*;

public class OrderFulfillmentSaga {

    sealed interface SagaEvent permits SagaEvent.Started, SagaEvent.StepCompleted, SagaEvent.Compensated, SagaEvent.Failed {
    }
    record Started(String sagaId) implements SagaEvent {}
    record StepCompleted(String sagaId, String step, long durationMs) implements SagaEvent {}
    record Compensated(String sagaId, String step) implements SagaEvent {}
    record Failed(String sagaId, String step, String reason) implements SagaEvent {}

    private final InventoryService inventory;
    private final PaymentService payment;
    private final ShippingService shipping;
    private final EventManager<SagaEvent> eventBus;

    public CompletableFuture<SagaResult> fulfillOrder(String orderId) {
        var steps = List.of(
            SagaStep.of("reserve-inventory",
                (ctx) -> reserveInventory(orderId, ctx),
                (ctx) -> releaseInventory(orderId, ctx)),
            SagaStep.of("charge-payment",
                (ctx) -> chargePayment(orderId, ctx),
                (ctx) -> refundPayment(orderId, ctx)),
            SagaStep.of("create-shipment",
                (ctx) -> createShipment(orderId, ctx),
                (ctx) -> cancelShipment(orderId, ctx))
        );

        var saga = SagaOrchestrator.create("order-" + orderId, steps);
        eventBus.notify(new Started(orderId));

        return saga.execute(orderId)
            .thenApply(result -> {
                if (result.status() == SagaStatus.COMPLETED) {
                    eventBus.notify(new StepCompleted(orderId, "completed", 0));
                } else {
                    eventBus.notify(new Failed(orderId, result.failedStep(), result.error()));
                }
                return result;
            });
    }

    private CompletableFuture<StepResult> reserveInventory(String orderId, Map<String, Object> ctx) {
        return CompletableFuture.supplyAsync(() -> {
            var result = inventory.reserve(orderId);
            if (result.success()) {
                ctx.put("reservationId", result.id());
                return StepResult.success(ctx);
            }
            return StepResult.failure(result.error());
        });
    }

    private CompletableFuture<Void> releaseInventory(String orderId, Map<String, Object> ctx) {
        return CompletableFuture.runAsync(() -> {
            String reservationId = (String) ctx.get("reservationId");
            inventory.release(reservationId);
            eventBus.notify(new Compensated(orderId, "reserve-inventory"));
        });
    }

    // ... other step implementations
}
```

---

## Best Practices

1. **Idempotent steps** — Steps may run multiple times
2. **Compensating transactions** — Every step needs undo logic
3. **Persist state** — Store saga progress for recovery
4. **Monitor sagas** — Track completion rates and failures
5. **Timeout steps** — Prevent hanging sagas
6. **Log context** — Include saga ID in all logs

---

## Checklist

- [ ] Each step has a compensation action
- [ ] Steps are idempotent
- [ ] Saga state is persisted
- [ ] Timeouts are configured
- [ ] Monitoring is in place
- [ ] Recovery logic handles incomplete sagas
