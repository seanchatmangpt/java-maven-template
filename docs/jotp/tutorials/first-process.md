# Tutorial: Your First Process

**Duration:** 10 minutes
**Prerequisites:** Java 26, basic Java knowledge
**Goal:** Spawn a virtual-thread process and exchange messages

---

## What You'll Learn

- How to create a `Proc` (lightweight process)
- How to define process state and messages
- How to send messages (`tell`)
- How to request-response (`ask`)
- How to use pattern matching in handlers

---

## Step 1: Define Process State

Every JOTP process has immutable state. Define it as a record:

```java
record GreetingState(String lastGreeted, int count) {
    static GreetingState initial() {
        return new GreetingState("", 0);
    }
}
```

**Why immutable?** State changes create new instances, making crashes recoverable.

---

## Step 2: Define Messages

Use a sealed interface for exhaustive pattern matching:

```java
sealed interface GreetingMsg permits GreetingMsg.Greet, GreetingMsg.GetCount {
    record Greet(String name) implements GreetingMsg {}
    record GetCount(java.util.concurrent.CompletableFuture<Integer> reply) implements GreetingMsg {}
}
```

**Why sealed?** The compiler ensures you handle all message types.

---

## Step 3: Write the Handler

The handler is a pure function: `(State, Message) -> State`

```java
private static GreetingState handle(GreetingState state, GreetingMsg msg) {
    return switch (msg) {
        case GreetingMsg.Greet(String name) -> {
            System.out.println("Hello, " + name + "!");
            yield new GreetingState(name, state.count() + 1);
        }
        case GreetingMsg.GetCount(var reply) -> {
            reply.complete(state.count());
            yield state;  // No state change
        }
    };
}
```

**Key points:**
- `yield` returns the new state
- Pattern matching extracts message fields
- Side effects (printing) are allowed but don't affect purity

---

## Step 4: Spawn the Process

Create a process with initial state and handler:

```java
var greeter = new Proc<>(GreetingState.initial(), GreetingTutorial::handle);
```

That's it! A virtual thread is now running, waiting for messages.

---

## Step 5: Send Messages

### Fire-and-forget (tell)

```java
greeter.tell(new GreetingMsg.Greet("Alice"));
greeter.tell(new GreetingMsg.Greet("Bob"));
```

Messages queue in the mailbox; the handler processes them sequentially.

### Request-response (ask)

```java
var future = new CompletableFuture<Integer>();
greeter.tell(new GreetingMsg.GetCount(future));

int count = future.get(5, TimeUnit.SECONDS);
System.out.println("Greeted " + count + " people");  // "Greeted 2 people"
```

---

## Step 6: Stop the Process

When done, stop the process to free resources:

```java
greeter.stop();
```

---

## Complete Example

```java
import org.acme.Proc;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class GreetingTutorial {

    // Step 1: State
    record GreetingState(String lastGreeted, int count) {
        static GreetingState initial() { return new GreetingState("", 0); }
    }

    // Step 2: Messages
    sealed interface GreetingMsg permits GreetingMsg.Greet, GreetingMsg.GetCount {
        record Greet(String name) implements GreetingMsg {}
        record GetCount(CompletableFuture<Integer> reply) implements GreetingMsg {}
    }

    // Step 3: Handler
    private static GreetingState handle(GreetingState state, GreetingMsg msg) {
        return switch (msg) {
            case GreetingMsg.Greet(String name) -> {
                System.out.println("Hello, " + name + "!");
                yield new GreetingState(name, state.count() + 1);
            }
            case GreetingMsg.GetCount(var reply) -> {
                reply.complete(state.count());
                yield state;
            }
        };
    }

    public static void main(String[] args) throws Exception {
        // Step 4: Spawn
        var greeter = new Proc<>(GreetingState.initial(), GreetingTutorial::handle);

        // Step 5: Send messages
        greeter.tell(new GreetingMsg.Greet("Alice"));
        greeter.tell(new GreetingMsg.Greet("Bob"));

        var future = new CompletableFuture<Integer>();
        greeter.tell(new GreetingMsg.GetCount(future));
        int count = future.get(5, TimeUnit.SECONDS);
        System.out.println("Total: " + count);

        // Step 6: Stop
        greeter.stop();
    }
}
```

---

## What's Next?

- [Message Passing](message-passing.md) — Learn about mailboxes and ordering
- [Supervision Trees](supervision.md) — Add fault tolerance
- [Process Registry](../reference/process-registry.md) — Name your processes

---

## Common Mistakes

### ❌ Blocking in handler

```java
// DON'T: Blocks the virtual thread
case GreetingMsg.SlowOp(var reply) -> {
    Thread.sleep(10000);  // Bad!
    reply.complete("done");
    yield state;
}
```

### ✅ Use ask with timeout

```java
// DO: Let caller handle timeout
case GreetingMsg.SlowOp(var reply) -> {
    // Do async work, reply later
    CompletableFuture.runAsync(() -> {
        // ... work ...
        reply.complete("done");
    });
    yield state;
}
```

### ❌ Mutable state

```java
// DON'T: Shared mutable state
List<String> names = new ArrayList<>();  // Bad!
```

### ✅ Immutable records

```java
// DO: Return new state
case GreetingMsg.AddName(String name) -> {
    var newList = new ArrayList<>(state.names());
    newList.add(name);
    yield new GreetingState(newList, state.count());
}
```

---

## Summary

| Concept | JOTP | Erlang equivalent |
|---------|------|-------------------|
| Spawn process | `new Proc<>(state, handler)` | `spawn/3` |
| Send message | `proc.tell(msg)` | `Pid ! Msg` |
| Request-response | `proc.ask(msg)` | `gen_server:call/2` |
| Stop process | `proc.stop()` | `exit(Pid, normal)` |

You've learned the fundamentals of JOTP processes. Next, learn about [message passing](message-passing.md).
