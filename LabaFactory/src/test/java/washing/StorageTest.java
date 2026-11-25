package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class StorageTest {
    WashingMachine machine(int id, String model, double price) {
        return WashingMachine.parse(id + ";Фронтальная;" + model + ";7.0;1200;10.05.2023;" + price);
    }

    @Test
    void listAddAndGet() {
        Storage s = new ListStorage();
        assertTrue(s.add(machine(1, "A", 100)));
        assertEquals("A", s.get(1).getModel());
    }

    @Test
    void listDuplicateRejected() {
        Storage s = new ListStorage();
        s.add(machine(1, "A", 100));
        assertFalse(s.add(machine(1, "B", 200)));
        assertEquals(1, s.getAll().size());
    }

    @Test
    void listUpdate() {
        Storage s = new ListStorage();
        s.add(machine(1, "A", 100));
        assertTrue(s.update(machine(1, "B", 200)));
        assertEquals("B", s.get(1).getModel());
        assertFalse(s.update(machine(5, "C", 1)));
    }

    @Test
    void listDelete() {
        Storage s = new ListStorage();
        s.add(machine(1, "A", 100));
        assertTrue(s.delete(1));
        assertNull(s.get(1));
        assertFalse(s.delete(1));
    }

    @Test
    void listSortedByPrice() {
        Storage s = new ListStorage();
        s.add(machine(1, "A", 300));
        s.add(machine(2, "B", 100));
        s.add(machine(3, "C", 200));
        List<WashingMachine> result = s.sorted((a, b) -> Double.compare(a.getPrice(), b.getPrice()));
        assertEquals(2, result.get(0).getId());
        assertEquals(3, result.get(1).getId());
        assertEquals(1, result.get(2).getId());
    }

    @Test
    void mapAddAndGet() {
        Storage s = new MapStorage();
        assertTrue(s.add(machine(1, "A", 100)));
        assertEquals("A", s.get(1).getModel());
    }

    @Test
    void mapDuplicateRejected() {
        Storage s = new MapStorage();
        s.add(machine(1, "A", 100));
        assertFalse(s.add(machine(1, "B", 200)));
        assertEquals(1, s.getAll().size());
    }

    @Test
    void mapUpdate() {
        Storage s = new MapStorage();
        s.add(machine(1, "A", 100));
        assertTrue(s.update(machine(1, "B", 200)));
        assertEquals("B", s.get(1).getModel());
        assertFalse(s.update(machine(5, "C", 1)));
    }

    @Test
    void mapDelete() {
        Storage s = new MapStorage();
        s.add(machine(1, "A", 100));
        assertTrue(s.delete(1));
        assertNull(s.get(1));
        assertFalse(s.delete(1));
    }

    @Test
    void mapKeepsOrderById() {
        Storage s = new MapStorage();
        s.add(machine(3, "C", 100));
        s.add(machine(1, "A", 100));
        s.add(machine(2, "B", 100));
        List<WashingMachine> result = List.copyOf(s.getAll());
        assertEquals(1, result.get(0).getId());
        assertEquals(3, result.get(2).getId());
    }

    @Test
    void clearRemovesAll() {
        Storage s = new ListStorage();
        s.add(machine(1, "A", 100));
        s.clear();
        assertTrue(s.getAll().isEmpty());
    }
}
