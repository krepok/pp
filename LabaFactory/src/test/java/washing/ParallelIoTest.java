package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class ParallelIoTest {
    private Path directory;
    private MachineService service;

    @BeforeEach
    void setUp() throws Exception {
        directory = Files.createTempDirectory("parallel");
        DataStore.getInstance().setDirectory(directory);
        DataStore.getInstance().connect();
        service = new MachineService();
        service.add(machine(1, "LG"));
        service.add(machine(2, "Haier"));
    }

    @AfterEach
    void tearDown() {
        DataStore.getInstance().setDirectory(Path.of(""));
    }

    WashingMachine machine(int id, String model) {
        return WashingMachine.parse(id + ";Фронтальная;" + model + ";7.0;1200;10.05.2023;45000.0");
    }

    @Test
    @Timeout(20)
    void writesJsonAndXmlConcurrently() throws Exception {
        List<WashingMachine> snapshot = service.snapshot();
        CyclicBarrier barrier = new CyclicBarrier(2);
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        BackgroundTask<Integer> json = new BackgroundTask<>("write-json",
                () -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    service.save("json", snapshot);
                    return snapshot.size();
                },
                count -> {
                },
                error::set);
        BackgroundTask<Integer> xml = new BackgroundTask<>("write-xml",
                () -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    service.save("xml", snapshot);
                    return snapshot.size();
                },
                count -> {
                },
                error::set);

        ParallelIo.runAll("parallel-write", List.of(json, xml), done::countDown);

        assertTrue(done.await(10, TimeUnit.SECONDS), "координатор не завершился");
        assertNull(error.get(), "одна из записей завершилась ошибкой");
        assertEquals(2, new JsonFile().read(directory.resolve("data.json").toString()).size());
        assertEquals(2, new XmlFile().read(directory.resolve("data.xml").toString()).size());
    }

    @Test
    @Timeout(20)
    void readsJsonAndXmlConcurrently() throws Exception {
        service.save("json", service.snapshot());
        service.save("xml", service.snapshot());

        CyclicBarrier barrier = new CyclicBarrier(2);
        Map<String, Integer> counts = new ConcurrentHashMap<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        BackgroundTask<Integer> json = new BackgroundTask<>("read-json",
                () -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return service.load("json").size();
                },
                count -> counts.put("json", count),
                error::set);
        BackgroundTask<Integer> xml = new BackgroundTask<>("read-xml",
                () -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return service.load("xml").size();
                },
                count -> counts.put("xml", count),
                error::set);

        ParallelIo.runAll("parallel-read", List.of(json, xml), done::countDown);

        assertTrue(done.await(10, TimeUnit.SECONDS), "координатор не завершился");
        assertNull(error.get());
        assertEquals(2, counts.get("json").intValue());
        assertEquals(2, counts.get("xml").intValue());
    }

    @Test
    @Timeout(20)
    void failingTaskDoesNotStopOtherTask() throws Exception {
        service.save("json", service.snapshot());

        Map<String, Integer> counts = new ConcurrentHashMap<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        BackgroundTask<Integer> json = new BackgroundTask<>("read-json",
                () -> service.load("json").size(),
                count -> counts.put("json", count),
                error::set);
        BackgroundTask<Integer> xml = new BackgroundTask<>("read-xml",
                () -> service.load("xml").size(),
                count -> counts.put("xml", count),
                error::set);

        ParallelIo.runAll("parallel-read", List.of(json, xml), done::countDown);

        assertTrue(done.await(10, TimeUnit.SECONDS), "координатор не завершился");
        assertEquals(2, counts.get("json").intValue());
        assertNotNull(error.get(), "чтение отсутствующего XML должно вернуть ошибку");
        assertFalse(counts.containsKey("xml"));
    }
}
