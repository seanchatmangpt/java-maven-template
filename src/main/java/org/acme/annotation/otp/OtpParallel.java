package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a parallel fan-out operation — structured concurrency.
 *
 * <p>Mirrors Erlang's {@code pmap}: parallel map with fail-fast semantics.
 * If any task fails, all remaining tasks are cancelled immediately.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.PARALLEL)
 * @OtpParallel(
 *     failFast = true,
 *     maxConcurrency = 10,
 *     description = "Parallel parameter analysis with fail-fast"
 * )
 * class ParameterAnalyzer {
 *
 *     Result<List<AnalysisResult>, Exception> analyzeAll(List<ParameterId> params) {
 *         var tasks = params.stream()
 *             .<Supplier<AnalysisResult>>map(p -> () -> analyze(p))
 *             .toList();
 *         return Parallel.all(tasks);
 *     }
 *
 *     private AnalysisResult analyze(ParameterId param) {
 *         // Runs in virtual thread
 *         return analysisEngine.analyze(param);
 *     }
 * }
 * }</pre>
 *
 * @see org.acme.Parallel
 * @see OtpResult
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpParallel {

    /**
     * Whether to fail fast on the first error.
     *
     * <p>If {@code true}, cancels all remaining tasks when any task fails.
     * If {@code false}, waits for all tasks to complete.
     *
     * @return {@code true} for fail-fast (default: {@code true})
     */
    boolean failFast() default true;

    /**
     * Maximum concurrent tasks.
     *
     * <p>Virtual threads are lightweight, but limiting concurrency can help
     * with resource-bound operations (e.g., database connections).
     *
     * @return max concurrency (default: unlimited = Integer.MAX_VALUE)
     */
    int maxConcurrency() default Integer.MAX_VALUE;

    /**
     * Human-readable description of this parallel operation.
     *
     * @return description text
     */
    String description() default "";
}
