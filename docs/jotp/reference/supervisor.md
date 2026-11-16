# Reference: Supervisor

**OTP Equivalent:** `supervisor`
**Java Class:** `org.acme.Supervisor`

---

## Overview

OTP supervision tree node with hierarchical process supervision and restart strategies.

Joe Armstrong: "Supervisors are the key to Erlang's fault tolerance. A supervisor's job is to start, stop, and monitor its children. When a child crashes, the supervisor decides what to do — restart it, restart all children, or give up."

---

## Type Signature

```java
public final class Supervisor
```

---

## Constructors

### Supervisor(Strategy strategy, int maxRestarts, Duration window)

Create a supervisor with the given strategy and restart limits.

**Parameters:**
- `strategy` — Restart strategy (`ONE_FOR_ONE`, `ONE_FOR_ALL`, `REST_FOR_ONE`)
- `maxRestarts` — Maximum restarts allowed within the window
- `window` — Time window for counting restarts

```java
var supervisor = new Supervisor(
    Supervisor.Strategy.ONE_FOR_ONE,
    5,  // max 5 restarts
    Duration.ofMinutes(1)  // within 1 minute
);
```

### Supervisor(String name, Strategy strategy, int maxRestarts, Duration window)

Create a named supervisor (used for thread naming).

```java
var supervisor = new Supervisor(
    "order-service",
    Supervisor.Strategy.ONE_FOR_ALL,
    10,
    Duration.ofMinutes(5)
);
```

---

## Methods

### supervise(String id, S initialState, BiFunction<S, M, S> handler)

**OTP Equivalent:** `supervisor:start_child/2`

Supervise a child process with the given ID and handler.

**Returns:** `ProcRef<S, M>` — Stable reference to the supervised process

```java
ProcRef<OrderState, OrderMsg> orders = supervisor.supervise(
    "order-processor",
    OrderState.initial(),
    (state, msg) -> handleOrder(state, msg)
);
```

### shutdown()

**OTP Equivalent:** `supervisor:stop/1`

Gracefully shut down the supervisor and all its children. Children are stopped in reverse order of creation.

```java
supervisor.shutdown();
```

### isRunning()

Returns `true` if the supervisor is still running.

### fatalError()

Returns the fatal error that caused the supervisor to terminate (if restart limit exceeded).

---

## Restart Strategies

### ONE_FOR_ONE

Only the crashed child is restarted. Other children are unaffected.

```
Child A crashes → Only Child A restarts
Child B continues running unchanged
```

**Use when:** Independent workers that don't depend on each other.

### ONE_FOR_ALL
All children are restarted when any child crashes.

```
Child A crashes → All children (A, B, C) restart
```

**Use when:** Workers that must be in sync (e.g., sharded state).

### REST_FOR_ONE
The crashed child and all children started after it are restarted.

```
Children started in order: A, B, C, D
Child B crashes → B, C, D restart (A unaffected)
```

**Use when:** Dependent workers where later workers depend on earlier ones.

---

## Usage Example

```java
import org.acme.Supervisor;
import org.acme.Supervisor.Strategy;
import org.acme.ProcRef;
import java.time.Duration;

// Create supervisor
var supervisor = new Supervisor(
    "payment-service",
    Strategy.ONE_FOR_ONE,
    10,
    Duration.ofMinutes(5)
);

// Supervise multiple workers
ProcRef<PaymentState, PaymentMsg> payments = supervisor.supervise(
    "payment-processor",
    PaymentState.initial(),
    PaymentHandler::handle
);

ProcRef<NotificationState, NotificationMsg> notifications = supervisor.supervise(
    "notification-sender",
    NotificationState.initial(),
    NotificationHandler::handle
);

// Use the workers
payments.tell(new PaymentMsg.Process(orderId));

// Shutdown entire supervision tree
supervisor.shutdown();
```

---

## OTP Semantics

| Erlang/OTP | JOTP | Description |
|------------|------|-------------|
| `supervisor:start_link/2` | `new Supervisor(...)` | Create supervisor |
| `supervisor:start_child/2` | `supervisor.supervise(...)` | Add supervised child |
| `supervisor:terminate_child/2` | `procRef.stop()` | Stop specific child |
| `supervisor:stop/1` | `supervisor.shutdown()` | Stop entire tree |

---

## Thread Safety

- **Event loop:** Runs in dedicated virtual thread
- **Child management:** Synchronized access to child list
- **Restart atomicity:** Swap operation is atomic

---

## See Also

- [Proc](proc.md) — Lightweight process
- [ProcRef](procref.md) — Stable process reference
- [CrashRecovery](crashrecovery.md) — Crash recovery utilities
- [ProcessLink](process-link.md) — Process linking
