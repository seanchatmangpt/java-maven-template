# Reference: ProcRef

**OTP Equivalent:** `pid/0`
**Java Class:** `org.acme.ProcRef`

---

## Overview

Stable opaque handle to a supervised process that survives supervisor restarts.

Joe Armstrong: "A process identifier should be opaque. Callers must not know or care whether the process has restarted."

---

## Type Signature

```java
public final class ProcRef<S, M>
```

- `S` — process state type
- `M` — message type

---

## Constructors

### ProcRef(Proc<S, M> initial)

Package-private constructor used by `Supervisor`. Use `Supervisor.supervise()` to obtain a `ProcRef`.

```java
// Created internally by Supervisor
var ref = supervisor.supervise("worker", initialState, handler);
```

---

## Methods

### tell(M msg)

**OTP Equivalent:** `Pid ! Msg`

Fire-and-forget: enqueue `msg` without blocking. If the process is mid-restart, the message may go to the stale process.

```java
ref.tell(new WorkerMsg.Process("data"));
```

### ask(M msg)

**OTP Equivalent:** `gen_server:call/2`

Request-reply: returns a `CompletableFuture` that completes with the process's state.

```java
CompletableFuture<WorkerState> future = ref.ask(new WorkerMsg.GetStatus());
WorkerState state = future.get(5, TimeUnit.SECONDS);
```

### stop()

Gracefully stop this process. Does not notify the supervisor.

```java
ref.stop();
```

---

## Usage Example

```java
import org.acme.ProcRef;
import org.acme.Supervisor;
import org.acme.Supervisor.Strategy;
import java.time.Duration;

var supervisor = new Supervisor("my-sup", Strategy.ONE_FOR_ONE, 5, Duration.ofMinutes(1));

// Supervised process returns ProcRef
ProcRef<MyState, MyMsg> ref = supervisor.supervise(
    "worker",
    MyState.initial(),
    (state, msg) -> switch (msg) {
        case MyMsg.Work w -> handleWork(state, w);
        case MyMsg.Get g -> handleGet(state, g);
    }
);

// Use the ref transparently (restarts are handled internally)
ref.tell(new MyMsg.Work("task"));
```

---

## OTP Semantics

| Erlang/OTP | JOTP | Description |
|------------|------|-------------|
| `pid/0` | `ProcRef<S, M>` | Opaque process identifier |
| `register/2` | `ProcessRegistry.register()` | Name registration |
| `whereis/1` | `ProcessRegistry.whereis()` | Name lookup |

**Key difference:** `ProcRef` is a stable handle to a specific process instance that survives restarts. Use `ProcessRegistry` for global name-based lookup.

---

## Thread Safety

- **Delegate swap:** Atomic volatile reference update
- **Method calls:** Thread-safe delegation to underlying `Proc`
- **Restart transparency:** All existing refs work after restart

---

## See Also

- [Proc](proc.md) — Lightweight process
- [Supervisor](supervisor.md) — Supervision tree
- [ProcessRegistry](process-registry.md) — Global name registry
