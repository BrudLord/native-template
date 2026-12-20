package org.example;

import org.example.fixtures.ExampleLibrary;
import org.example.fixtures.MissingFunctionLibrary;
import org.example.fixtures.SystemLibrary;
import org.example.fixtures.UnsupportedArgumentLibrary;
import org.example.fixtures.UnsupportedResultLibrary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeTest {
    private final Path path = Path.of(System.getProperty("example.library"));

    @Test
    void callsNumericFunctions() {
        var library = Native.load(path, ExampleLibrary.class);

        assertEquals(16.0, library.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, library.identity64(5_000_000_000L));
        assertEquals(-1.25f, library.half(-2.5f));
    }

    @Test
    void callsAnnotatedVoidAndNoArgumentFunctions() {
        var library = Native.load(path, ExampleLibrary.class);
        library.storeValue(42);

        assertEquals(42, library.readValue());
    }

    @Test
    void callsTwoLibrariesRepeatedly() {
        String systemLibrary;
        if (System.getProperty("os.name").startsWith("Mac")) {
            systemLibrary = "/usr/lib/libSystem.B.dylib";
        } else {
            systemLibrary = "libc.so.6";
        }

        var library = Native.load(path, ExampleLibrary.class);
        var system = Native.load(systemLibrary, SystemLibrary.class);

        for (int value = 1; value <= 10; value++) {
            assertEquals((long) value, library.identity64(value));
            assertEquals(value, system.abs(-value));
        }
    }

    @Test
    void rejectsMissingLibrary(@TempDir Path directory) {
        assertThrows(IllegalArgumentException.class,
                () -> Native.load(directory.resolve("missing-library"), ExampleLibrary.class));
        assertThrows(IllegalArgumentException.class,
                () -> Native.load(directory.resolve("missing-library").toString(), ExampleLibrary.class));
    }

    @Test
    void reportsMissingFunction() {
        var error = assertThrows(RuntimeException.class,
                () -> Native.load(path, MissingFunctionLibrary.class));

        assertTrue(error.getMessage().contains("Не найдена функция missingFunction"));
    }

    @Test
    void rejectsUnsupportedTypes() {
        assertThrows(IllegalArgumentException.class,
                () -> Native.load(path, UnsupportedArgumentLibrary.class));
        assertThrows(IllegalArgumentException.class,
                () -> Native.load(path, UnsupportedResultLibrary.class));
    }
}
