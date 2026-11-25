package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.SimpleDateFormat;
import org.junit.jupiter.api.Test;

class WashingMachineTest {
    @Test
    void parseValidLine() {
        WashingMachine m = WashingMachine.parse("1;Фронтальная;LG F2;7.0;1200;10.05.2023;45000.0");
        assertEquals(1, m.getId());
        assertEquals("LG F2", m.getModel());
        assertEquals(1200, m.getSpinSpeed());
        assertEquals(45000.0, m.getPrice());
    }

    @Test
    void parseBadNumber() {
        assertThrows(IllegalArgumentException.class, () -> WashingMachine.parse("x;a;b;7;1200;10.05.2023;100"));
    }

    @Test
    void parseBadDate() {
        assertThrows(IllegalArgumentException.class, () -> WashingMachine.parse("1;a;b;7;1200;32.13.2023;100"));
    }

    @Test
    void parseOldDateFormatRejected() {
        assertThrows(IllegalArgumentException.class, () -> WashingMachine.parse("1;a;b;7;1200;2023-05-10;100"));
    }

    @Test
    void parseWrongFieldCount() {
        assertThrows(IllegalArgumentException.class, () -> WashingMachine.parse("1;a;b"));
    }

    @Test
    void parseNegativePrice() {
        assertThrows(IllegalArgumentException.class, () -> WashingMachine.parse("1;a;b;7;1200;10.05.2023;-5"));
    }

    @Test
    void toLineRoundTrip() {
        String line = "1;a;b;7.0;1200;10.05.2023;100.0";
        assertEquals(line, WashingMachine.parse(line).toLine());
    }

    @Test
    void toStringContainsModelAndDate() {
        String text = WashingMachine.parse("1;a;Bosch;7;1200;10.05.2023;100").toString();
        assertTrue(text.contains("Bosch"));
        assertTrue(text.contains("10.05.2023"));
    }

    @Test
    void settersChangeFields() {
        WashingMachine m = WashingMachine.parse("1;a;b;7;1200;10.05.2023;100");
        m.setModel("New");
        m.setPrice(500);
        assertEquals("New", m.getModel());
        assertEquals(500.0, m.getPrice());
    }

    @Test
    void builderAssemblesAllSteps() {
        LineMachineBuilder builder = new LineMachineBuilder();
        builder.buildId("9");
        builder.buildType("Фронтальная");
        builder.buildModel("LG");
        builder.buildCapacity("7.5");
        builder.buildSpinSpeed("800");
        builder.buildReleaseDate("01.02.2020");
        builder.buildPrice("100.5");

        WashingMachine m = builder.build();
        assertEquals(9, m.getId());
        assertEquals("Фронтальная", m.getType());
        assertEquals("LG", m.getModel());
        assertEquals(7.5, m.getCapacity());
        assertEquals(800, m.getSpinSpeed());
        assertEquals("01.02.2020", new SimpleDateFormat("dd.MM.yyyy").format(m.getReleaseDate()));
        assertEquals(100.5, m.getPrice());
    }

    @Test
    void builderRejectsBadId() {
        LineMachineBuilder builder = new LineMachineBuilder();
        assertThrows(IllegalArgumentException.class, () -> builder.buildId("0"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildId("x"));
    }

    @Test
    void builderRejectsEmptyTypeAndModel() {
        LineMachineBuilder builder = new LineMachineBuilder();
        assertThrows(IllegalArgumentException.class, () -> builder.buildType("  "));
        assertThrows(IllegalArgumentException.class, () -> builder.buildModel(""));
    }

    @Test
    void builderRejectsBadCapacityAndSpinSpeed() {
        LineMachineBuilder builder = new LineMachineBuilder();
        assertThrows(IllegalArgumentException.class, () -> builder.buildCapacity("0"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildCapacity("x"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildSpinSpeed("-1"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildSpinSpeed("y"));
    }

    @Test
    void builderRejectsBadDateAndPrice() {
        LineMachineBuilder builder = new LineMachineBuilder();
        assertThrows(IllegalArgumentException.class, () -> builder.buildReleaseDate("2020-02-01"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildReleaseDate("32.13.2020"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildPrice("-1"));
        assertThrows(IllegalArgumentException.class, () -> builder.buildPrice("z"));
    }

    @Test
    void parseStillDelegatesToBuilder() {
        WashingMachine m = WashingMachine.parse("3;Вертикальная;Haier;6.5;1000;03.11.2022;30000.0");
        assertEquals(3, m.getId());
        assertEquals("Haier", m.getModel());
        assertEquals("03.11.2022", new SimpleDateFormat("dd.MM.yyyy").format(m.getReleaseDate()));
    }
}
