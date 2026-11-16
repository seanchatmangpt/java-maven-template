package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a "let it crash" retry pattern — supervised retry with isolated threads.
 *
 * <p>Joe Armstrong: "The key to building reliable systems is to design for failure,
 * not to try to prevent it. If you can crash and recover, you're reliable."
 *
 * <p>Each retry attempt runs in an isolated virtual thread with no shared state
 * from previous attempts — mirroring Erlang's lightweight process model.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.CRASH_RECOVERY)
 * @OtpCrashRecovery(
 *     maxAttempts = 3,
 *     isolateThreads = true,
 *     description = "Retries flaky network operations with fresh threads"
 * )
 * class NetworkOperation {
 *
 *     Result<Data, Exception> fetchWithRetry(String url) {
 *         return CrashRecovery.retry(3, () -> {
 *             // Each attempt runs in isolated virtual thread
 *             return httpClient.fetch(url);
 *         });
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.CrashRecovery
 * @see OtpSupervisor
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpCrashRecovery {

    /**
     * Maximum number of retry attempts.
     *
     * <p>After this many failures, the operation returns the last exception.
     *
     * @return max attempts (default: 3)
     */
    int maxAttempts() default 3;

    /**
     * Whether each attempt runs in an isolated thread.
     *
     * <p>Isolated threads have no shared state with previous attempts,
     * ensuring clean restart semantics.
     *
     * @return {@code true} if isolated (default: {@code true})
     */
    boolean isolateThreads() default true;

    /**
     * Human-readable description of this recovery pattern.
     *
     * @return description text
     */
    String description() default "";
}
