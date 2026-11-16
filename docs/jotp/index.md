# JOTP Documentation

**JOTP** — Erlang/OTP primitives implemented in pure Java 26 with virtual threads.

This documentation follows the [Diátaxis](https://diataxis.fr/) framework, organizing content by user needs:

---

## Documentation Map

| | **Practical Steps** | **Theoretical Knowledge** |
|---|---|---|
| **Learning** | [Tutorials](tutorials/) | [Explanation](explanation/) |
| *"How do I..."* | Step-by-step lessons | Concepts and context |
| **Working** | [How-to Guides](how-to/) | [Reference](reference/) |
| *"I need to..."* | Problem-solving recipes | Technical specifications |

---

## Quick Navigation

### 🎓 Tutorials — Learn JOTP

Start here if you're new to JOTP or OTP concepts.

1. [Your First Process](tutorials/first-process.md) — Spawn a virtual-thread actor
2. [Message Passing](tutorials/message-passing.md) — Send and receive messages
3. [Supervision Trees](tutorials/supervision.md) — Build fault-tolerant systems
4. [State Machines](tutorials/state-machines.md) — Implement gen_statem
5. [Event Handling](tutorials/event-handling.md) — Use EventManager (gen_event)

### 📋 How-to Guides — Solve Problems

Task-oriented guides for specific scenarios.

- [How to handle crashes gracefully](how-to/crash-handling.md)
- [How to implement request-reply patterns](how-to/request-reply.md)
- [How to build a saga orchestrator](how-to/saga-orchestrator.md)
- [How to add health checks](how-to/health-checks.md)
- [How to collect metrics](how-to/metrics.md)
- [How to trace distributed flows](how-to/distributed-tracing.md)
- [How to rate-limit API calls](how-to/rate-limiting.md)
- [How to implement CQRS](how-to/cqrs.md)

### 📖 Reference — Technical Specs

Comprehensive API documentation.

- [Proc — Lightweight Process](reference/proc.md)
- [ProcRef — Stable Pid](reference/procref.md)
- [Supervisor](reference/supervisor.md)
- [EventManager](reference/eventmanager.md)
- [StateMachine](reference/statemachine.md)
- [ProcessRegistry](reference/process-registry.md)
- [ProcessLink](reference/process-link.md)
- [ProcessMonitor](reference/process-monitor.md)
- [Result<T,E>](reference/result.md)
- [Application](reference/application.md)

### 💡 Explanation — Understand Concepts

Deep dives into design decisions and patterns.

- [Why Virtual Threads?](explanation/why-virtual-threads.md)
- [OTP Equivalence Mapping](explanation/otp-equivalence.md)
- [Fault Tolerance Philosophy](explanation/fault-tolerance.md)
- [Message Ordering Guarantees](explanation/message-ordering.md)
- [Supervision Strategies](explanation/supervision-strategies.md)
- [Railway-Oriented Programming](explanation/railway-programming.md)

---

## OTP Primitive Mapping

| Erlang/OTP | JOTP | Purpose |
|------------|------|---------|
| `spawn/3` | `Proc<S,M>` | Lightweight process with mailbox |
| `pid/0` | `ProcRef<S,M>` | Stable process identifier |
| `supervisor` | `Supervisor` | Supervision tree |
| `gen_server` | `Proc` + `ask()` | Request-response server |
| `gen_statem` | `StateMachine<S,E,D>` | Finite state machine |
| `gen_event` | `EventManager<E>` | Event handler manager |
| `link/1` | `ProcessLink` | Bidirectional crash propagation |
| `monitor/2` | `ProcessMonitor` | Unilateral DOWN notifications |
| `register/2` | `ProcessRegistry` | Global name registry |
| `timer:send_after/3` | `ProcTimer` | Delayed message delivery |

---

## Installation

```xml
<dependency>
    <groupId>org.acme</groupId>
    <artifactId>jotp</artifactId>
    <version>1.0.0</version>
</dependency>
```

**Requirements:**
- Java 26 (GraalVM CE 25.0.2 or later)
- `--enable-preview` for virtual threads and structured concurrency

---

## 30-Second Example

```java
import org.acme.Proc;
import org.acme.Supervisor;
import org.acme.Supervisor.Strategy;

// Define a process state
record CounterState(int value) {
    static CounterState initial() { return new CounterState(0); }
}

// Define messages
sealed interface CounterMsg permits CounterMsg.Incr, CounterMsg.Get {
    record Incr(int by) implements CounterMsg {}
    record Get(java.util.concurrent.CompletableFuture<Integer> reply) implements CounterMsg {}
}

// Create supervised process
var supervisor = new Supervisor("counter-sup", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(5));
var counter = supervisor.supervise("counter", CounterState.initial(), (state, msg) -> {
    return switch (msg) {
        case CounterMsg.Incr(int by) -> new CounterState(state.value() + by);
        case CounterMsg.Get(var reply) -> {
            reply.complete(state.value());
            yield state;
        }
    };
});

// Use it
counter.tell(new CounterMsg.Incr(42));
int result = counter.ask(new CounterMsg.Get(new CompletableFuture<>()))
    .get(5, TimeUnit.SECONDS);
// result == 42
```

---

## Philosophy

JOTP implements Joe Armstrong's three principles:

1. **Share nothing** — Each process has isolated state
2. **Pure message passing** — Communication only via mailboxes
3. **Let it crash** — Supervisors restart failed processes

See [Fault Tolerance Philosophy](explanation/fault-tolerance.md) for details.
