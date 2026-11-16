# Reference: Proc

**OTP Equivalent:** `spawn/3`
**Java Class:** `org.acme.Proc`

---

## Overview

A lightweight process with a virtual-thread mailbox and Joe Armstrong: "Processes share nothing, communicate only by message passing. A process is the unit of concurrency."

---

## Type Signature

```java
public final class Proc<S, M>
```

- `S` — process state (immutable value type recommended)
- `M` — message type (use a `Record` or sealed interface of Records)

---

## Constructors

### Proc(S initial, BiFunction<S, M, S> handler)

Create and start a process with initial state and message handler.

**Parameters:**
- `initial` — initial state value
- `handler` — pure function `(state, message) -> nextState`

---

## Methods

### tell(M msg)

**OTP Equivalent:** `Pid ! Msg`

Fire-and-forget: enqueue `msg` without waiting for processing. Messages queue in the mailbox; the handler processes them sequentially.

```java
proc.tell(new MyMessage.Data("hello"));
```

### ask(M msg)

**OTP Equivalent:** `gen_server:call/2`

Request-reply: send `msg` and return a future that completes with the process's state after the message is processed.

```java
CompletableFuture<MyState> future = proc.ask(new MyMessage.Request());
future.thenAccept(state -> System.out.println("New state: + state);
```

### ask(M msg, Duration timeout)

**OTP Equivalent:** `gen_server:call/2, Timeout`

Timed request-reply with explicit timeout.

```java
CompletableFuture<MyState> future = proc.ask(
    new MyMessage.Request(),
    Duration.ofSeconds(5)
);
```

### trapExits(boolean trap)

**OTP Equivalent:** `process_flag(trap_exit, Flag)`

Enable or disable exit signal trapping. When `true`, EXIT signals from linked processes are delivered as `ExitSignal` messages to this process's mailbox instead of interrupting it.

### stop()

**OTP Equivalent:** `exit(Pid, normal)`

Graceful shutdown: signal the process to stop after draining remaining messages.

```java
proc.stop();
```

### addCrashCallback(Runnable cb)

Register a callback for abnormal termination (unhandled exception).

### thread()

Returns the underlying virtual thread (for joining, etc.)

---

## Usage Example

```java
import org.acme.Proc;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

// Define state
record CounterState(int value) {
    static CounterState initial() { return new CounterState(0); }
}

// Define messages
sealed interface CounterMsg permits CounterMsg.Incr, CounterMsg.Get {
    record Incr(int by) implements CounterMsg {}
    record Get(CompletableFuture<Integer> reply) implements CounterMsg {}
}

// Create process
var counter = new Proc<>(CounterState.initial(), (state, msg) -> {
    return switch (msg) {
        case CounterMsg.Incr(int by) -> new CounterState(state.value() + by);
        case CounterMsg.Get(var reply) -> {
            reply.complete(state.value());
            yield state;
        }
    };
});

// Send messages
counter.tell(new CounterMsg.Incr(42));

// Request-reply
int value = counter.ask(new CounterMsg.Get(new CompletableFuture<>()))
    .get(5, TimeUnit.SECONDS)
    .value();
// Stop
counter.stop();
```

---

## OTP Semantics

| Erlang/OTP | JOTP | Description |
|------------|------|-------------|
| `spawn/3` | `new Proc<>(initial, handler)` | Create lightweight process |
| `Pid ! Msg` | `proc.tell(msg)` | Asynchronous send |
| `gen_server:call/2` | `proc.ask(msg)` | Synchronous call |
| `gen_server:call/3` | `proc.ask(msg, timeout)` | Timed call |
| `process_flag(trap_exit, true)` | `proc.trapExits(true)` | Exit trapping |
| `exit(Pid, normal)` | `proc.stop()` | Normal termination |

---

## Thread Safety

- **Mailbox:** Lock-free `LinkedTransferQueue` (MPMC-safe)
- **State transitions:** Atomic volatile reads/writes via the process loop
- **External access:** All methods are thread-safe; `tell` and `ask` never block

---

## See Also

- [ProcRef](procref.md) — Stable process reference
- [Supervisor](supervisor.md) — Supervision tree
- [ProcessLink](process-link.md) — Process linking
- [ExitSignal](exitsignal.md) — Exit signals
