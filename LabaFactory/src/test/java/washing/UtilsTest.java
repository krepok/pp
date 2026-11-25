package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

class CryptoTest {
    @Test
    void md5KnownValue() throws Exception {
        assertEquals("21232f297a57a5a743894a0e4a801fc3", Crypto.md5("admin"));
    }

    @Test
    void md5DifferentInputs() throws Exception {
        assertNotEquals(Crypto.md5("a"), Crypto.md5("b"));
    }

    @Test
    void encryptDecryptRoundTrip() throws Exception {
        String encrypted = Crypto.encrypt("Стиральная машина", "key");
        assertEquals("Стиральная машина", Crypto.decrypt(encrypted, "key"));
    }

    @Test
    void encryptedDiffersFromPlain() throws Exception {
        assertNotEquals("text", Crypto.encrypt("text", "key"));
    }
}

class ZipperTest {
    String tempFile(String suffix) throws Exception {
        File file = File.createTempFile("test", suffix);
        file.deleteOnExit();
        return file.getAbsolutePath();
    }

    @Test
    void zipContainsFile() throws Exception {
        String source = tempFile(".txt");
        Files.writeString(Path.of(source), "hello");
        String zip = tempFile(".zip");
        Zipper.zip(zip, source);
        try (ZipFile z = new ZipFile(zip)) {
            assertEquals(1, z.size());
        }
    }

    @Test
    void zipSkipsMissingFile() throws Exception {
        String zip = tempFile(".zip");
        Zipper.zip(zip, "no_such_file.txt");
        try (ZipFile z = new ZipFile(zip)) {
            assertEquals(0, z.size());
        }
    }
}

class LogTest {
    @Test
    void errorIsWrittenToFile() throws Exception {
        File file = File.createTempFile("test", ".log");
        file.deleteOnExit();
        Log.file = file.getAbsolutePath();
        Log.error("Ошибка", "bad line");
        List<String> lines = Files.readAllLines(file.toPath());
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("bad line"));
    }
}

class DataStoreTest {
    @Test
    void returnsSameInstance() {
        assertSame(DataStore.getInstance(), DataStore.getInstance());
    }

    @Test
    void pathMapsEveryFormat() {
        DataStore store = DataStore.getInstance();
        assertEquals("data.txt", store.path("txt").getFileName().toString());
        assertEquals("data.xml", store.path("xml").getFileName().toString());
        assertEquals("data.json", store.path("json").getFileName().toString());
        assertEquals("data.enc", store.path("enc").getFileName().toString());
        assertEquals("data.sax", store.path("sax").getFileName().toString());
    }

    @Test
    void writeReadRoundTrip() throws Exception {
        Path dir = Files.createTempDirectory("store");
        DataStore store = DataStore.getInstance();
        store.setDirectory(dir);
        try {
            List<String> lines = List.of("1;Фронтальная;LG;7.0;1200;10.05.2023;45000.0");
            store.writeLines("txt", lines);
            assertEquals(lines, store.readLines("txt"));
        }
        finally {
            store.setDirectory(Path.of(""));
        }
    }

    @Test
    void connectCreatesMissingDataFile() throws Exception {
        Path dir = Files.createTempDirectory("store");
        DataStore store = DataStore.getInstance();
        store.setDirectory(dir);
        try {
            store.connect();
            assertTrue(Files.exists(dir.resolve("data.txt")));
            assertTrue(store.isConnected());
        }
        finally {
            store.setDirectory(Path.of(""));
        }
    }
}
