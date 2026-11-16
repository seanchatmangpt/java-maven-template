# Tutorial: State Machines

**Duration:** 15 minutes
**Prerequisites:** [Supervision Trees](supervision.md)
**Goal:** Implement gen_statem-style finite state machines

---

## What You'll Learn

- What is gen_statem?
- Defining states, events, and data
- Transition functions
- State enter/exit callbacks
- Common patterns

---

## What is gen_statem?

`gen_statem` is Erlang's generic state machine behavior. JOTP implements it as `StateMachine<S, E, D>`:

- **S** — State type (sealed interface for exhaustive matching)
- **E** — Event type (incoming messages)
- **D** — Data type (persistent across transitions)

```
┌─────────────────────────────────────────────────┐
│              State Machine                       │
│                                                  │
│   ┌─────────┐  Event   ┌─────────┐  Event       │
│   │ State A │ ───────► │ State B │ ───────► ... │
│   └─────────┘          └─────────┘               │
│       │                     │                    │
│   Data: {x,y}          Data: {x,y,z}             │
└─────────────────────────────────────────────────┘
```

---

## Defining States

Use a sealed interface for compile-time exhaustiveness:

```java
public sealed interface SessionState permits
    SessionState.Initialized,
    SessionState.Configured,
    SessionState.Live,
    SessionState.Closed {

    record Initialized() implements SessionState {}
    record Configured(List<String> parameters) implements SessionState {}
    record Live(List<String> parameters, long sampleCount) implements SessionState {}
    record Closed(String reason) implements SessionState {}
}
```

---

## Defining Events

```java
public sealed interface SessionEvent permits
    SessionEvent.Configure,
    SessionEvent.GoLive,
    SessionEvent.AddSample,
    SessionEvent.Close {

    record Configure(List<String> parameters) implements SessionEvent {}
    record GoLive() implements SessionEvent {}
    record AddSample(String param, double value) implements SessionEvent {}
    record Close(String reason) implements SessionEvent {}
}
```

---

## Defining Data

Data persists across state transitions:

```java
public record SessionData(
    String sessionId,
    Instant createdAt,
    Map<String, List<Double>> samples
) {
    public static SessionData initial(String sessionId) {
        return new SessionData(sessionId, Instant.now(), new HashMap<>());
    }

    public SessionData addSample(String param, double value) {
        var newSamples = new HashMap<>(samples);
        newSamples.computeIfAbsent(param, k -> new ArrayList<>()).add(value);
        return new SessionData(sessionId, createdAt, newSamples);
    }
}
```

---

## Creating a StateMachine

```java
import org.acme.StateMachine;
import org.acme.StateMachine.Transition;

var sm = new StateMachine<SessionState, SessionEvent, SessionData>(
    "telemetry-session",
    new SessionState.Initialized(),
    SessionData.initial("session-001"),
    (SessionState state, SessionEvent event, SessionData data) -> {
        // Transition function
    }
);
```

---

## The Transition Function

Returns a `Transition` indicating what happens next:

```java
private static Transition<SessionState, SessionData> handleTransition(
        SessionState state,
        SessionEvent event,
        SessionData data) {

    return switch (state) {
        case SessionState.Initialized _ -> switch (event) {
            case SessionEvent.Configure(List<String> params) -> {
                var newState = new SessionState.Configured(params);
                yield Transition.to(newState, data);
            }
            default -> Transition.stay(data);
        };

        case SessionState.Configured(List<String> params) -> switch (event) {
            case SessionEvent.GoLive _ -> {
                var newState = new SessionState.Live(params, 0);
                yield Transition.to(newState, data);
            }
            default -> Transition.stay(data);
        };

        case SessionState.Live(List<String> params, long count) -> switch (event) {
            case SessionEvent.AddSample(String param, double value) -> {
                var newData = data.addSample(param, value);
                var newState = new SessionState.Live(params, count + 1);
                yield Transition.to(newState, newData);
            }
            case SessionEvent.Close(String reason) -> {
                yield Transition.to(new SessionState.Closed(reason), data);
            }
            default -> Transition.stay(data);
        };

        case SessionState.Closed _ -> Transition.stay(data);  // Terminal state
    };
}
```

---

## Transition Types

```java
// Move to new state with updated data
Transition.to(newState, newData);

// Stay in current state with updated data
Transition.stay(newData);

// Stay with same state and data (ignore event)
Transition.stay(data);

// Crash with error
Transition.crash("Invalid event in state " + state);
```

---

## Sending Events

```java
// Fire-and-forget
sm.send(new SessionEvent.Configure(List.of("BRAKE_PRESSURE", "ENGINE_RPM")));

// Request-response (returns updated data)
SessionData data = sm.call(new SessionEvent.GoLive()).get(5, TimeUnit.SECONDS);
```

---

## State Enter/Exit Callbacks

Override for side effects on state changes:

```java
var sm = new StateMachine<SessionState, SessionEvent, SessionData>(
    "session",
    new SessionState.Initialized(),
    SessionData.initial("session-001"),
    MyStateMachine::handleTransition
) {
    @Override
    protected void onEnter(SessionState state, SessionData data) {
        System.out.println("Entering state: " + state);
    }

    @Override
    protected void onExit(SessionState state, SessionData data) {
        System.out.println("Exiting state: " + state);
    }
};
```

---

## Complete Example: Order State Machine

```java
import org.acme.StateMachine;
import org.acme.StateMachine.Transition;
import java.time.Instant;
import java.util.*;

public class OrderStateMachine {

    // States
    sealed interface OrderState permits
        OrderState.Created,
        OrderState.Paid,
        OrderState.Shipped,
        OrderState.Delivered,
        OrderState.Cancelled {
    }
    record Created(Instant createdAt) implements OrderState {}
    record Paid(Instant paidAt, String paymentRef) implements OrderState {}
    record Shipped(Instant shippedAt, String trackingNumber) implements OrderState {}
    record Delivered(Instant deliveredAt) implements OrderState {}
    record Cancelled(Instant cancelledAt, String reason) implements OrderState {}

    // Events
    sealed interface OrderEvent permits
        OrderEvent.Pay,
        OrderEvent.Ship,
        OrderEvent.Deliver,
        OrderEvent.Cancel {
    }
    record Pay(String paymentRef) implements OrderEvent {}
    record Ship(String trackingNumber) implements OrderEvent {}
    record Deliver() implements OrderEvent {}
    record Cancel(String reason) implements OrderEvent {}

    // Data
    record OrderData(String orderId, String customerId, List<String> items) {}

    // Transition function
    static Transition<OrderState, OrderData> transition(
            OrderState state, OrderEvent event, OrderData data) {
        return switch (state) {
            case Created _ -> switch (event) {
                case Pay(String ref) -> Transition.to(
                    new Paid(Instant.now(), ref), data);
                case Cancel(String reason) -> Transition.to(
                    new Cancelled(Instant.now(), reason), data);
                default -> Transition.stay(data);
            };

            case Paid _ -> switch (event) {
                case Ship(String tracking) -> Transition.to(
                    new Shipped(Instant.now(), tracking), data);
                case Cancel(String reason) -> Transition.to(
                    new Cancelled(Instant.now(), reason), data);
                default -> Transition.stay(data);
            };

            case Shipped _ -> switch (event) {
                case Deliver _ -> Transition.to(
                    new Delivered(Instant.now()), data);
                default -> Transition.stay(data);
            };

            case Delivered _ -> Transition.stay(data);  // Terminal
            case Cancelled _ -> Transition.stay(data);  // Terminal
        };
    }

    public static void main(String[] args) throws Exception {
        var order = new StateMachine<OrderState, OrderEvent, OrderData>(
            "order-12345",
            new Created(Instant.now()),
            new OrderData("order-12345", "customer-1", List.of("item-1", "item-2")),
            OrderStateMachine::transition
        );

        // Process order lifecycle
        order.send(new Pay("PAYMENT-REF-001"));
        order.send(new Ship("TRACK-123456"));
        order.send(new Deliver());

        System.out.println("Final state: " + order.state());
        order.stop();
    }
}
```

---

## Pattern: Self-Transitions (Timers)

```java
case SessionState.Live _ -> switch (event) {
    case SessionEvent.Tick _ -> {
        // Periodic heartbeat
        heartbeat();
        yield Transition.stay(data);  // Stay in Live, same data
    }
    // ... other events
};

// Start timer (in your application code)
Executors.newSingleThreadScheduledExecutor()
    .scheduleAtFixedRate(
        () -> sm.send(new SessionEvent.Tick()),
        0, 1, TimeUnit.SECONDS
    );
```

---

## Pattern: Deferred Events

Queue events for processing in next state:

```java
case SessionState.Initialized _ -> switch (event) {
    // Can't process samples until configured
    case SessionEvent.AddSample _ -> {
        // Defer: queue event for next state
        yield Transition.defer(data);
    }
    case SessionEvent.Configure _ -> {
        // ... configure
        yield Transition.to(newState, data);
    }
};
```

---

## Summary

| Concept | JOTP | Erlang equivalent |
|---------|------|-------------------|
| State machine | `StateMachine<S,E,D>` | `gen_statem` |
| Transition | `Transition.to(state, data)` | `{next_state, State, Data}` |
| Stay | `Transition.stay(data)` | `{keep_state, Data}` |
| Event | `sm.send(event)` | `gen_statem:cast/2` |
| Call | `sm.call(event)` | `gen_statem:call/2` |

**Next:** [Event Handling](event-handling.md) — Use EventManager (gen_event).
