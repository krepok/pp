package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MachineServiceTest {
    private Path directory;
    private MachineService service;

    @BeforeEach
    void setUp() throws Exception {
        directory = Files.createTempDirectory("service");
        File log = File.createTempFile("service", ".log");
        log.deleteOnExit();
        Log.file = log.getAbsolutePath();

        DataStore.getInstance().setDirectory(directory);
        DataStore.getInstance().connect();
        service = new MachineService();
    }

    @AfterEach
    void tearDown() {
        DataStore.getInstance().setDirectory(Path.of(""));
    }

    WashingMachine machine(int id, String model) {
        return WashingMachine.parse(id + ";Фронтальная;" + model + ";7.0;1200;10.05.2023;45000.0");
    }

    @Test
    void addSnapshotAndDelete() {
        assertTrue(service.add(machine(1, "LG")));
        assertFalse(service.add(machine(1, "Другая")));
        assertEquals(1, service.snapshot().size());
        assertEquals("LG", service.get(1).getModel());
        assertTrue(service.delete(1));
        assertTrue(service.snapshot().isEmpty());
        assertNull(service.get(1));
    }

    @Test
    void updateChangesRecord() {
        service.add(machine(1, "LG"));
        assertTrue(service.update(machine(1, "Bosch")));
        assertEquals("Bosch", service.get(1).getModel());
        assertFalse(service.update(machine(5, "Haier")));
    }

    @Test
    void replaceAllSkipsDuplicateIds() {
        service.replaceAll(List.of(machine(1, "A"), machine(1, "B"), machine(2, "C")));
        assertEquals(2, service.snapshot().size());
        assertEquals("A", service.get(1).getModel());
    }

    @Test
    void saveAndLoadJsonRoundTrip() throws Exception {
        service.add(machine(1, "LG"));
        service.add(machine(2, "Haier"));
        service.save("json", service.snapshot());

        assertTrue(Files.exists(directory.resolve("data.json")));
        List<WashingMachine> loaded = service.load("json");
        assertEquals(2, loaded.size());
        assertEquals("LG", loaded.get(0).getModel());
        assertEquals(service.snapshot().get(1).toLine(), loaded.get(1).toLine());
    }

    @Test
    void saveAndLoadXmlRoundTrip() throws Exception {
        service.add(machine(1, "LG"));
        service.save("xml", service.snapshot());

        assertTrue(Files.exists(directory.resolve("data.xml")));
        List<WashingMachine> loaded = service.load("xml");
        assertEquals(1, loaded.size());
        assertEquals("LG", loaded.get(0).getModel());
    }

    @Test
    void saveAndLoadEncRoundTrip() throws Exception {
        service.add(machine(1, "LG"));
        service.save("enc", service.snapshot());

        assertEquals(1, service.load("enc").size());
        assertFalse(Files.readString(directory.resolve("data.enc")).contains("Фронтальная"));
    }

    @Test
    void unknownFormatRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.load("csv"));
        assertFalse(service.hasFormat("csv"));
    }

    @Test
    void formatsContainEveryHandler() {
        assertTrue(service.formats().containsAll(List.of("txt", "xml", "json", "enc", "sax")));
    }

    @Test
    void switchStorageCopiesItems() {
        service.add(machine(1, "LG"));
        String first = service.storageName();
        service.switchStorage();

        assertNotEquals(first, service.storageName());
        assertEquals(1, service.snapshot().size());
        assertEquals(1, service.get(1).getId());

        service.switchStorage();
        assertEquals(first, service.storageName());
        assertEquals(1, service.snapshot().size());
    }
}
