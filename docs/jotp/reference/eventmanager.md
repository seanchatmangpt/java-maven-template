# Reference: EventManager

**OTP Equivalent:** `gen_event`
**Java Class:** `org.acme.EventManager<E>`

---

## Overview
OTP `gen_event` — event manager that decouples event producers from consumers.

Joe Armstrong: "gen_event is how OTP decouples event sources from event sinks. The error logger, alarm handler, and SASL all use gen_event. Without it, you hardcode your event routing."

---

## Type Signature

```java
public final class EventManager<E>
```

- `E` — Event type (use a `Record` or sealed interface of Records)

---

## Handler Interface

```java
public interface Handler<E> {
    void handleEvent(E event);
    default void terminate(Throwable reason) {}
}
```

Implement `handleEvent` to process events. Override `terminate` for cleanup.

---

## Factory Methods

### EventManager.start()

Create and start a new event manager.

```java
EventManager<MyEvent> manager = EventManager.start();
```

---

## Methods

### addHandler(Handler<E> handler)

**OTP Equivalent:** `gen_event:add_handler/3`

Register an event handler.

```java
manager.addHandler(new LoggingHandler());
manager.addHandler(new MetricsHandler());
```

### notify(E event)

**OTP Equivalent:** `gen_event:notify/2`

Broadcast event to all handlers asynchronously.

```java
manager.notify(new UserCreatedEvent(userId, timestamp));
```

### syncNotify(E event)

**OTP Equivalent:** `gen_event:sync_notify/2`

Broadcast event and wait until all handlers have processed it.

```java
manager.syncNotify(new SystemShutdownEvent());
```

### deleteHandler(Handler<E> handler)

**OTP Equivalent:** `gen_event:delete_handler/3`

Remove a handler. Calls `terminate(null)` on the removed handler.

```java
manager.deleteHandler(loggingHandler);
```

### call(Handler<E> handler, E event)

**OTP Equivalent:** `gen_event:call/4`

Synchronously call a specific handler with an event. Other handlers are not notified.

```java
manager.call(specificHandler, new QueryEvent());
```

### stop()

**OTP Equivalent:** `gen_event:stop/1`

Shut down the event manager. Calls `terminate(null)` on all handlers.

```java
manager.stop();
```

---

## Usage Example

```java
import org.acme.EventManager;
import org.acme.EventManager.Handler;

// Define events
record UserEvent(String userId, String action, long timestamp) {}

// Define handlers
class LoggingHandler implements Handler<UserEvent> {
    @Override
    public void handleEvent(UserEvent event) {
        System.out.println("[LOG] " + event.action() + " by " + event.userId());
    }

    @Override
    public void terminate(Throwable reason) {
        System.out.println("LoggingHandler terminated: " + reason);
    }
}

class MetricsHandler implements Handler<UserEvent> {
    private final Counter counter = new Counter();

    @Override
    public void handleEvent(UserEvent event) {
        counter.increment(event.action());
    }

    @Override
    public void terminate(Throwable reason) {
        counter.flush();
    }
}

// Create and use manager
EventManager<UserEvent> manager = EventManager.start();
manager.addHandler(new LoggingHandler());
manager.addHandler(new MetricsHandler());

// Broadcast events
manager.notify(new UserEvent("user-123", "login", System.currentTimeMillis()));
manager.notify(new UserEvent("user-456", "purchase", System.currentTimeMillis()));

// Cleanup
manager.stop();
```

---

## Fault Isolation

**Key OTP property:** A crashing handler is removed from the list but does not kill the event manager. The manager isolates handler failures.

```java
class CrashingHandler implements Handler<UserEvent> {
    @Override
    public void handleEvent(UserEvent event) {
        if (event.action().equals("explode")) {
            throw new RuntimeException("Handler crashed!");
        }
        // Normal processing
    }
}

// Even if CrashingHandler crashes, the manager continues
manager.addHandler(new CrashingHandler());
manager.notify(new UserEvent("user-1", "explode", 0));  // Handler crashes, is removed
manager.notify(new UserEvent("user-2", "normal", 0));  // Manager still works
```

---

## OTP Semantics

| Erlang/OTP | JOTP | Description |
|------------|------|-------------|
| `gen_event:start_link/1` | `EventManager.start()` | Start manager |
| `gen_event:add_handler/3` | `addHandler(handler)` | Add handler |
| `gen_event:notify/2` | `notify(event)` | Async broadcast |
| `gen_event:sync_notify/2` | `syncNotify(event)` | Sync broadcast |
| `gen_event:delete_handler/3` | `deleteHandler(handler)` | Remove handler |
| `gen_event:call/4` | `call(handler, event)` | Call specific handler |
| `gen_event:stop/1` | `stop()` | Stop manager |

---

## Thread Safety

- **Handler list:** `CopyOnWriteArrayList` for safe iteration during broadcast
- **Manager process:** Runs in its own virtual thread
- **Fault isolation:** Handler exceptions are caught and handled

---

## See Also

- [Proc](proc.md) — Lightweight process
- [StateMachine](statemachine.md) — State machine behavior
- [Supervisor](supervisor.md) — Supervision
