# Reference: StateMachine

**OTP Equivalent:** `gen_statem`
**Java Class:** `org.acme.StateMachine<S, E, D>`

---

## Overview
Java 26 equivalent of Erlang/OTP's `gen_statem` behavior with state/event/data separation.

OTP `gen_statem` separates three concerns:
1. **State** — Which "mode" the machine is in (e.g., `locked` / `open`)
2. **Event** — External stimulus (e.g., `push_button`, `lock`)
3. **Data** — Mutable context carried across all states (e.g., entered digits)

---

## Type Signature

```java
public final class StateMachine<S, E, D>
```

- `S` — State type (use a `sealed interface` of records)
- `E` — Event type (use a `sealed interface` of records)
- `D` — Data type carried across transitions (immutable record recommended)

---

## Transition Type

```java
public sealed interface Transition<S, D>
```

### Transition.nextState(S state, D data)
Move to a new state and optionally update data.

```java
Transition.nextState(new Open(), data.withEntered(""));
```

### Transition.keepState(D data)
Stay in current state, optionally update data.

```java
Transition.keepState(data.withEntered(entered + button));
```

### Transition.stop(String reason)
Terminate the state machine.

```java
Transition.stop("shutdown_requested");
```

---

## Constructors

### StateMachine(S initialState, D initialData, TransitionFn<S, E, D> fn)

Create and immediately start the state machine.

```java
var sm = new StateMachine<>(
    new Locked(),
    new LockData("", "1234"),
    (state, event, data) -> switch (state) {
        case Locked() -> handleLocked(state, event, data);
        case Open() -> handleOpen(state, event, data);
    }
);
```

---

## Methods

### send(E event)

**OTP Equivalent:** `gen_statem:cast(Pid, Event)`

Fire-and-forget event delivery.

```java
sm.send(new LockEvent.PushButton('1'));
```

### call(E event)

**OTP Equivalent:** `gen_statem:call(Pid, Event)`

Request-reply event delivery. Returns a future that completes with the machine's data after the event is processed.

```java
CompletableFuture<LockData> future = sm.call(new LockEvent.Lock());
LockData data = future.get(5, TimeUnit.SECONDS);
```

### state()

Returns the current state. Thread-safe (volatile read).

### data()

Returns the current data. Thread-safe (volatile read).

### isRunning()

Returns `true` if the machine is still running.

### stopReason()

Returns the stop reason if the machine has stopped, `null` if still running.

### stop()

**OTP Equivalent:** `gen_statem:stop(Pid)`

Graceful shutdown.

```java
sm.stop();
```

---

## Usage Example — Code Lock

```java
import org.acme.StateMachine;
import org.acme.StateMachine.Transition;

// Define states
sealed interface LockState permits Locked, Open {}
record Locked() implements LockState {}
record Open() implements LockState {}

// Define events
sealed interface LockEvent permits PushButton, Lock {}
record PushButton(char button) implements LockEvent {}
record Lock() implements LockEvent {}

// Define data
record LockData(String entered, String code) {
    LockData withEntered(String e) { return new LockData(e, code); }
}

// Create state machine
var lock = new StateMachine<LockState, LockEvent, LockData>(
    new Locked(),
    new LockData("", "1234"),
    (state, event, data) -> switch (state) {
        case Locked() -> switch (event) {
            case PushButton(var b) -> {
                var entered = data.entered() + b;
                yield entered.equals(data.code())
                    ? Transition.nextState(new Open(), data.withEntered(""))
                    : Transition.keepState(data.withEntered(entered));
            }
            default -> Transition.keepState(data);
        };
        case Open() -> switch (event) {
            case Lock() -> Transition.nextState(new Locked(), data.withEntered(""));
            default -> Transition.keepState(data);
        };
    }
);

// Use the lock
lock.send(new PushButton('1'));
lock.send(new PushButton('2'));
lock.send(new PushButton('3'));
lock.send(new PushButton('4'));

// Check state
assert lock.state() instanceof Open;
```

---

## OTP Semantics

| Erlang/OTP | JOTP | Description |
|------------|------|-------------|
| `{next_state, S, D}` | `Transition.nextState(s, d)` | Move to new state |
| `{keep_state, D}` | `Transition.keepState(d)` | Stay in current state |
| `keep_state_and_data` | `Transition.keepState(data)` | No change |
| `{stop, Reason}` | `Transition.stop(reason)` | Terminate |
| `gen_statem:cast/2` | `sm.send(event)` | Asynchronous event |
| `gen_statem:call/2` | `sm.call(event)` | Synchronous call |

---

## Thread Safety

- **State/data:** Volatile reads, atomic updates in loop
- **Mailbox:** Lock-free `LinkedTransferQueue`
- **Transitions:** Sequential processing guarantees consistency

---

## See Also

- [Proc](proc.md) — Lightweight process
- [EventManager](eventmanager.md) — Event handling
- [Supervisor](supervisor.md) — Supervision
