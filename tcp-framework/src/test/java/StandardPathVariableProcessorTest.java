import core.processors.StandardPathVariableProcessor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandardPathVariableProcessorTest {
    @Test
    void parsesStandardTypes() {
        assertEquals(42, StandardPathVariableProcessor.INTEGER.parse("42"));
        assertEquals(42L, StandardPathVariableProcessor.LONG.parse("42"));
        assertEquals(1.25d, StandardPathVariableProcessor.DOUBLE.parse("1.25"));
        assertEquals(1.25f, StandardPathVariableProcessor.FLOAT.parse("1.25"));
        assertEquals("value", StandardPathVariableProcessor.STRING.parse("value"));

        for (StandardPathVariableProcessor processor : StandardPathVariableProcessor.values())
            assertTrue(processor.matches(processor == StandardPathVariableProcessor.STRING ? "value" : "42"));
    }

    @Test
    void rejectsInvalidValuesAndIntegerOverflow() {
        assertFalse(StandardPathVariableProcessor.INTEGER.matches("999999999999999999"));
        assertFalse(StandardPathVariableProcessor.LONG.matches("999999999999999999999999"));
        assertFalse(StandardPathVariableProcessor.DOUBLE.matches("invalid"));
        assertFalse(StandardPathVariableProcessor.FLOAT.matches("invalid"));
        assertFalse(StandardPathVariableProcessor.DOUBLE.matches("1e9999"));
        assertFalse(StandardPathVariableProcessor.FLOAT.matches("1e9999"));
        assertTrue(StandardPathVariableProcessor.DOUBLE.matches("Infinity"));
        assertTrue(StandardPathVariableProcessor.FLOAT.matches("NaN"));
        assertFalse(StandardPathVariableProcessor.STRING.matches(""));
        assertFalse(StandardPathVariableProcessor.STRING.matches("a/b"));
    }

    @Test
    void findsPrimitiveAndWrapperProcessors() {
        assertSame(StandardPathVariableProcessor.INTEGER, StandardPathVariableProcessor.getIfStandard(int.class));
        assertSame(StandardPathVariableProcessor.INTEGER, StandardPathVariableProcessor.getIfStandard(Integer.class));
        assertSame(StandardPathVariableProcessor.LONG, StandardPathVariableProcessor.getIfStandard(long.class));
        assertSame(StandardPathVariableProcessor.LONG, StandardPathVariableProcessor.getIfStandard(Long.class));
        assertSame(StandardPathVariableProcessor.DOUBLE, StandardPathVariableProcessor.getIfStandard(double.class));
        assertSame(StandardPathVariableProcessor.DOUBLE, StandardPathVariableProcessor.getIfStandard(Double.class));
        assertSame(StandardPathVariableProcessor.FLOAT, StandardPathVariableProcessor.getIfStandard(float.class));
        assertSame(StandardPathVariableProcessor.FLOAT, StandardPathVariableProcessor.getIfStandard(Float.class));
    }
}
