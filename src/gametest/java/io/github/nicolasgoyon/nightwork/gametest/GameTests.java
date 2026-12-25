package io.github.nicolasgoyon.nightwork.gametest;

import io.github.nicolasgoyon.nightwork.Nightwork;
import java.lang.annotation.ElementType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Registers the GameTests of the mod: each method with {@link GameTest} gives a test function and a test instance. The
 * name of a test is {@code nightwork:<class>/<method>}, in snake case. Each batch is a test environment with no change to
 * the level.
 */
@EventBusSubscriber(modid = Nightwork.MOD_ID)
public final class GameTests {
    private GameTests() {
    }

    /** A test method with its name. */
    private record Test(Identifier id, Method method, GameTest settings) {
    }

    /** Registers the test functions. */
    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (Test test : tests()) {
                helper.register(test.id(), function(test.method()));
            }
        });
    }

    /** Registers one environment for each batch and the test instances. */
    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Map<String, Holder<TestEnvironmentDefinition<?>>> environments = new HashMap<>();
        for (Test test : tests()) {
            Holder<TestEnvironmentDefinition<?>> environment = environments.computeIfAbsent(test.settings().batch(),
                    batch -> event.registerEnvironment(id(batch), new TestEnvironmentDefinition.AllOf(List.of())));
            event.registerTest(test.id(), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, test.id()),
                    new TestData<>(environment, id(test.settings().template()), test.settings().timeoutTicks(), 0,
                            true)));
        }
    }

    /** The test methods of the mod, in a stable order. */
    private static List<Test> tests() {
        List<Test> tests = new ArrayList<>();
        ModList.get().getModFileById(Nightwork.MOD_ID).getFile().getScanResult()
                .getAnnotatedBy(GameTest.class, ElementType.METHOD)
                .map(annotation -> annotation.clazz().getClassName()).distinct()
                .forEach(name -> addTests(load(name), tests));
        tests.sort(Comparator.comparing(test -> test.id().toString()));
        return tests;
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("No GameTest class " + name, e);
        }
    }

    private static void addTests(Class<?> type, List<Test> tests) {
        for (Method method : type.getDeclaredMethods()) {
            GameTest settings = method.getAnnotation(GameTest.class);
            if (settings == null) {
                continue;
            }
            if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1
                    || method.getParameterTypes()[0] != GameTestHelper.class) {
                throw new IllegalStateException("A GameTest must be static with one GameTestHelper: " + method);
            }
            tests.add(new Test(id(snake(type.getSimpleName()) + "/" + snake(method.getName())), method, settings));
        }
    }

    private static Consumer<GameTestHelper> function(Method method) {
        return helper -> {
            try {
                method.invoke(null, helper);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new IllegalStateException(e.getCause());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        };
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Nightwork.MOD_ID, path);
    }

    /** A name in camel case to snake case, for example {@code modIsLoaded} to {@code mod_is_loaded}. */
    private static String snake(String name) {
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
