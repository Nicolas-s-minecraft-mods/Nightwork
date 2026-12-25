package io.github.nicolasgoyon.nightwork.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A GameTest: a public static method with one {@link net.minecraft.gametest.framework.GameTestHelper} parameter.
 * {@link GameTests} finds and registers the tests.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GameTest {
    /** The path of the structure of the test, in the namespace of the mod. */
    String template();

    /** The number of ticks before the test fails. */
    int timeoutTicks() default 100;

    /** The batch of the test. The server runs the tests of one batch at the same time, and the batches in sequence. */
    String batch() default "default";
}
