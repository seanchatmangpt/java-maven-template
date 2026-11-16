package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents a railway-oriented result type — OTP's {@code {ok, V} | {error, E}}.
 *
 * <p>In OTP, operations return tagged tuples rather than throwing exceptions.
 * This forces callers to handle both success and failure explicitly.
 *
 * <h2>Railway-Oriented Programming</h2>
 *
 * <p>Think of success and failure as two parallel tracks. Operations on the
 * success track ({@code map}, {@code flatMap}) are skipped if already on
 * the failure track.
 *
 * <h2>OTP Mapping</h2>
 *
 * <pre>{@code
 * Erlang                        Java 26
 * ──────────────────────────    ──────────────────────────────────────
 * {ok, Value}               →   Result.ok(value) / Result.success(value)
 * {error, Reason}           →   Result.err(reason) / Result.failure(reason)
 * case {ok, V} -> ...       →   case Result.Ok(v) -> ...
 * case {error, E} -> ...    →   case Result.Err(e) -> ...
 * }</pre>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpPrimitive(Primitive.RESULT)
 * @OtpResult(
 *     successType = Order.class,
 *     failureType = OrderError.class,
 *     description = "Order processing result with typed errors"
 * )
 * sealed interface OrderResult permits OrderResult.Ok, OrderResult.Err {
 *     record Ok(Order order) implements OrderResult {}
 *     record Err(OrderError error) implements OrderResult {}
 * }
 *
 * // Railway-oriented processing
 * Result<Order, OrderError> result = Result.of(() -> validate(request))
 *     .flatMap(valid -> Result.of(() -> calculatePrice(valid)))
 *     .flatMap(order -> Result.of(() -> reserveInventory(order)))
 *     .peek(order -> auditLog.add(order))
 *     .recover(error -> {
 *         metrics.recordFailure(error);
 *         return Result.failure(error);
 *     });
 * }</pre>
 *
 * @see org.acme.Result
 * @see OtpProcess
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpResult {

    /**
     * The type carried on success.
     *
     * @return the success type
     */
    Class<?> successType();

    /**
     * The type carried on failure.
     *
     * <p>Often an exception type or sealed error hierarchy.
     *
     * @return the failure type
     */
    Class<?> failureType();

    /**
     * Human-readable description of this result type's purpose.
     *
     * @return description text
     */
    String description() default "";
}
