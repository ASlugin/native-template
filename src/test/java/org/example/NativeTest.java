package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");
    private static final boolean MAC = System.getProperty("os.name").startsWith("Mac");
    private static final String SYSTEM = "/usr/lib/libSystem.B.dylib";

    interface Example extends Main.Example {
        long identity64(long value);
        float half(float value);

        @NativeName("store_value")
        void store(int value);

        @NativeName("read_value")
        int read();
    }

    interface MathLibrary {
        double sqrt(double x);
        double pow(double x, double y);
    }

    interface StandardLibrary {
        int abs(int value);

        @NativeName("getpid")
        int pid();
    }

    @Test
    void passesMixedArgumentsAndPreservesWidth() {
        var example = Native.load(EXAMPLE, Example.class);
        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(Long.MIN_VALUE, example.identity64(Long.MIN_VALUE));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void callsVoidAndZeroArgumentFunctionsByAlias() {
        var example = Native.load(EXAMPLE, Example.class);
        for (int value : new int[]{42, Integer.MIN_VALUE, 0}) {
            example.store(value);
            assertEquals(value, example.read());
        }
    }

    @Test
    void interleavesCallsToMultipleLibraries() {
        var math = Native.load(MAC ? SYSTEM : "libm.so.6", MathLibrary.class);
        var libc = Native.load(MAC ? SYSTEM : "libc.so.6", StandardLibrary.class);
        var example = Native.load(EXAMPLE, Example.class);
        assertEquals(4.0, math.sqrt(16));
        assertEquals(42, libc.abs(-42));
        assertEquals(3.0f, example.half(6));
        assertEquals(1024.0, math.pow(2, 10));
        assertEquals(ProcessHandle.current().pid(), libc.pid());
    }

    @Test
    void reportsMissingLibrary() {
        String path = EXAMPLE + ".missing";
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(path, Example.class));
        assertTrue(error.getMessage().contains(path));
    }

    interface Missing {
        @NativeName("missing_symbol")
        int read();
    }

    @Test
    void reportsMissingSymbolAtLoadTime() {
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, Missing.class));
        assertTrue(error.getMessage().contains("missing_symbol"));
        assertTrue(error.getMessage().contains(EXAMPLE));
    }

    @Test
    void passesAsciiStrings() {
        var strings = Native.load(EXAMPLE, Main.StringLibrary.class);
        assertEquals(5L, strings.length("Hello"));
        assertEquals(0L, strings.length(""));
    }

    @Test
    void rejectsInvalidStrings() {
        var strings = Native.load(EXAMPLE, Main.StringLibrary.class);
        assertThrows(IllegalArgumentException.class, () -> strings.length("a\0b"));
        assertThrows(IllegalArgumentException.class, () -> strings.length("caf\u00e9"));
        assertThrows(IllegalArgumentException.class, () -> strings.length(null));
    }

    interface BadParameter {
        long ascii_length(boolean text);
    }

    interface BadResult {
        String read_value();
    }

    @Test
    void rejectsUnsupportedParameterAndReturnTypes() {
        var parameter = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, BadParameter.class));
        assertTrue(parameter.getMessage().contains("boolean"));
        var result = assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, BadResult.class));
        assertTrue(result.getMessage().contains("String"));
    }

    @Test
    void rejectsConcreteClasses() {
        assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, Main.class));
    }
}
