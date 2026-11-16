# Tutorial: Supervision Trees

**Duration:** 20 minutes
**Prerequisites:** [Message Passing](message-passing.md)
**Goal:** Build fault-tolerant systems with automatic restart

---

## What You'll Learn

- What is supervision?
- The "Let it crash" philosophy
- Supervision strategies (ONE_FOR_ONE, ONE_FOR_ALL, REST_FOR_ONE)
- Building supervision trees
- Restart intensity limits

---

## The Problem: Processes Crash

Without supervision, a crashed process is dead forever:

```java
var proc = new Proc<>(0, (Integer s, String msg) -> {
    if (msg.equals("boom")) throw new RuntimeException("Crash!");
    return s + 1;
});

proc.tell("boom");  // Process dies
proc.tell("hello"); // Message goes to dead mailbox
```

---

## The Solution: Supervisors

A supervisor monitors child processes and restarts them on crash:

```
┌─────────────────────────────────────┐
│           Supervisor                │
│  ┌─────────┐ ┌─────────┐ ┌────────┐ │
│  │ Child 1 │ │ Child 2 │ │ Child 3│ │
│  └────┬────┘ └────┬────┘ └───┬────┘ │
│       │           │           │      │
│       └───────────┴──────────┘      │
│            Restart on crash          │
└─────────────────────────────────────┘
```

---

## Creating a Supervisor

```java
import org.acme.Supervisor;
import org.acme.Supervisor.Strategy;
import java.time.Duration;

var supervisor = new Supervisor(
    "my-supervisor",           // Name
    Strategy.ONE_FOR_ONE,      // Restart strategy
    10,                        // Max restarts
    Duration.ofMinutes(1)      // Time window
);
```

---

## Supervision Strategies

### ONE_FOR_ONE

Only the crashed child restarts. Others unaffected.

```
Before crash:    [A] [B] [C] [D]
After crash:      A   B  [X]  D    (C crashed, X is new C)
```

**Use when:** Children are independent.

```java
var supervisor = new Supervisor("independent", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(1));

var child1 = supervisor.supervise("child-1", State.initial(), this::handler);
var child2 = supervisor.supervise("child-2", State.initial(), this::handler);

// If child1 crashes, child2 keeps running
```

### ONE_FOR_ALL

All children restart when any crashes.

```
Before crash:    [A] [B] [C] [D]
After crash:     [X] [Y] [Z] [W]   (All new instances)
```

**Use when:** Children depend on each other's state.

```java
var supervisor = new Supervisor("dependent", Strategy.ONE_FOR_ALL, 5, Duration.ofMinutes(1));
```

### REST_FOR_ONE

Crashed child and all started after it restart.

```
Start order:     A → B → C → D
C crashes:       A   B  [X][Y]    (C and D restart)
```

**Use when:** Later children depend on earlier ones.

```java
var supervisor = new Supervisor("cascading", Strategy.REST_FOR_ONE, 5, Duration.ofMinutes(1));
```

---

## Supervising Processes

```java
sealed interface WorkerMsg {
    record Process(String data) implements WorkerMsg {}
    record Crash() implements WorkerMsg {}
}

record WorkerState(int processed, List<String> items) {
    static WorkerState initial() { return new WorkerState(0, new ArrayList<>()); }
}

// Create supervisor
var supervisor = new Supervisor("worker-sup", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(1));

// Supervise a process
var worker = supervisor.supervise(
    "worker-1",                      // Child name
    WorkerState.initial(),           // Initial state
    (WorkerState state, WorkerMsg msg) -> {
        return switch (msg) {
            case WorkerMsg.Process(String data) -> {
                var newItems = new ArrayList<>(state.items());
                newItems.add(data);
                yield new WorkerState(state.processed() + 1, newItems);
            }
            case WorkerMsg.Crash _ -> {
                throw new RuntimeException("Deliberate crash!");
            }
        };
    }
);

// Use the supervised process
worker.tell(new WorkerMsg.Process("task-1"));
worker.tell(new WorkerMsg.Crash());  // Process crashes and restarts

// After restart, state is fresh
worker.tell(new WorkerMsg.Process("task-2"));
```

---

## ProcRef: Stable References

When a process restarts, you need a stable reference. `ProcRef` survives restarts:

```java
// DON'T: Direct Proc reference becomes stale on restart
Proc<State, Msg> proc = supervisor.supervise("worker", State.initial(), handler);
proc.tell(msg);  // If restarted, this might fail

// DO: ProcRef survives restarts
ProcRef<State, Msg> ref = supervisor.supervise("worker", State.initial(), handler);
ref.tell(msg);  // Always works, even after restart
```

---

## Restart Intensity

Prevent infinite restart loops with intensity limits:

```java
var supervisor = new Supervisor(
    "rate-limited",
    Strategy.ONE_FOR_ONE,
    5,                          // Max 5 restarts
    Duration.ofSeconds(10)      // Within 10 seconds
);

// If process crashes 6 times in 10 seconds → fatalError()
```

### Checking Supervisor Health

```java
if (supervisor.fatalError() != null) {
    System.err.println("Supervisor gave up: " + supervisor.fatalError());
}

if (supervisor.isRunning()) {
    System.out.println("Supervisor is healthy");
}
```

---

## Building Supervision Trees

Supervisors can supervise other supervisors:

```java
// Top-level supervisor
var rootSupervisor = new Supervisor("root", Strategy.ONE_FOR_ONE, 10, Duration.ofMinutes(5));

// First-level supervisor
var appSupervisor = new Supervisor("app", Strategy.ONE_FOR_ALL, 5, Duration.ofMinutes(1));

// Register as child of root
rootSupervisor.supervise("app-sup", appSupervisor);

// Workers under app supervisor
appSupervisor.supervise("http-handler", HttpState.initial(), httpHandler);
appSupervisor.supervise("db-pool", DbState.initial(), dbHandler);
```

```
root (ONE_FOR_ONE)
└── app (ONE_FOR_ALL)
    ├── http-handler
    └── db-pool
```

---

## Pattern: Worker Pool

```java
var poolSupervisor = new Supervisor("pool", Strategy.ONE_FOR_ONE, 100, Duration.ofMinutes(5));

var workers = new ArrayList<ProcRef<WorkerState, WorkMsg>>();
for (int i = 0; i < 10; i++) {
    workers.add(poolSupervisor.supervise(
        "worker-" + i,
        WorkerState.initial(),
        this::workerHandler
    ));
}

// Round-robin dispatch
int nextWorker = 0;
void dispatch(WorkMsg work) {
    workers.get(nextWorker % workers.size()).tell(work);
    nextWorker++;
}
```

---

## Graceful Shutdown

```java
// Stop all children
supervisor.shutdown();

// Check if running
if (!supervisor.isRunning()) {
    System.out.println("All children stopped");
}
```

---

## Complete Example: Telemetry Pipeline

```java
import org.acme.*;
import org.acme.Supervisor.Strategy;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public class TelemetryPipeline {

    sealed interface TelemetryMsg {
        record Sample(String sensor, double value, long ts) implements TelemetryMsg {}
        record Flush() implements TelemetryMsg {}
    }

    record SensorState(String id, List<TelemetryMsg.Sample> buffer) {
        static SensorState initial(String id) {
            return new SensorState(id, new ArrayList<>());
        }
    }

    static SensorState sensorHandler(SensorState state, TelemetryMsg msg) {
        return switch (msg) {
            case TelemetryMsg.Sample s when s.sensor().equals(state.id()) -> {
                var newBuffer = new ArrayList<>(state.buffer());
                newBuffer.add(s);
                if (newBuffer.size() > 1000) {
                    throw new RuntimeException("Buffer overflow!");  // Crash!
                }
                yield new SensorState(state.id(), newBuffer);
            }
            case TelemetryMsg.Flush _ -> {
                System.out.println("Flushing " + state.buffer().size() + " samples");
                yield new SensorState(state.id(), new ArrayList<>());
            }
            default -> state;
        };
    }

    public static void main(String[] args) throws Exception {
        var supervisor = new Supervisor("telemetry", Strategy.ONE_FOR_ONE, 100, Duration.ofMinutes(5));

        var brakePressure = supervisor.supervise(
            "brake-pressure",
            SensorState.initial("BRAKE_PRESSURE"),
            TelemetryPipeline::sensorHandler
        );

        var engineRpm = supervisor.supervise(
            "engine-rpm",
            SensorState.initial("ENGINE_RPM"),
            TelemetryPipeline::sensorHandler
        );

        // Send telemetry
        for (int i = 0; i < 500; i++) {
            brakePressure.tell(new TelemetryMsg.Sample("BRAKE_PRESSURE", 50.0 + i, System.nanoTime()));
            engineRpm.tell(new TelemetryMsg.Sample("ENGINE_RPM", 8000.0 + i * 10, System.nanoTime()));
        }

        // Flush
        brakePressure.tell(new TelemetryMsg.Flush());
        engineRpm.tell(new TelemetryMsg.Flush());

        Thread.sleep(1000);
        supervisor.shutdown();
    }
}
```

---

## Summary

| Concept | JOTP | Erlang equivalent |
|---------|------|-------------------|
| Supervisor | `Supervisor` | `supervisor` |
| Strategy | `Strategy.ONE_FOR_ONE` | `one_for_one` |
| Restart limit | `maxRestarts, window` | `Intensity, Period` |
| Stable reference | `ProcRef` | `pid()` via registry |
| Shutdown | `supervisor.shutdown()` | `supervisor:terminate/2` |

**Next:** [State Machines](state-machines.md) — Implement gen_statem.
