package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FileHandlerTest {
    String tempFile(String suffix) throws Exception {
        File file = File.createTempFile("test", suffix);
        file.deleteOnExit();
        return file.getAbsolutePath();
    }

    List<WashingMachine> sample() {
        List<WashingMachine> list = new ArrayList<>();
        list.add(WashingMachine.parse("1;Фронтальная;LG;7.0;1200;10.05.2023;45000.0"));
        list.add(WashingMachine.parse("2;Вертикальная;Haier;6.5;1000;03.11.2022;30000.0"));
        return list;
    }

    void checkWriteRead(FileHandler handler, String suffix) throws Exception {
        String path = tempFile(suffix);
        handler.write(path, sample());
        List<WashingMachine> result = handler.read(path);
        assertEquals(2, result.size());
        assertEquals(sample().get(0).toLine(), result.get(0).toLine());
        assertEquals(sample().get(1).toLine(), result.get(1).toLine());
    }

    @Test
    void txtWriteRead() throws Exception {
        checkWriteRead(new TxtFile(), ".txt");
    }

    @Test
    void xmlWriteRead() throws Exception {
        checkWriteRead(new XmlFile(), ".xml");
    }

    @Test
    void saxWriteRead() throws Exception {
        checkWriteRead(new SaxXmlFile(), ".xml");
    }

    @Test
    void saxReadsDomWrittenFile() throws Exception {
        String path = tempFile(".xml");
        new XmlFile().write(path, sample());
        List<WashingMachine> result = new SaxXmlFile().read(path);
        assertEquals(2, result.size());
        assertEquals(sample().get(0).toLine(), result.get(0).toLine());
    }

    @Test
    void jsonWriteRead() throws Exception {
        checkWriteRead(new JsonFile(), ".json");
    }

    @Test
    void encWriteRead() throws Exception {
        checkWriteRead(new EncFile("key"), ".enc");
    }

    @Test
    void txtSkipsBadLinesAndLogsThem() throws Exception {
        Log.file = tempFile(".log");
        String path = tempFile(".txt");
        Files.write(Path.of(path), List.of("1;a;b;7;1200;10.05.2023;100", "bad line", "2;a;b;x;1200;10.05.2023;100"));
        List<WashingMachine> result = new TxtFile().read(path);
        assertEquals(1, result.size());
        assertEquals(2, Files.readAllLines(Path.of(Log.file)).size());
    }

    @Test
    void jsonSkipsInvalidObject() throws Exception {
        Log.file = tempFile(".log");
        String path = tempFile(".json");
        Files.writeString(Path.of(path), "[{\"id\":1,\"type\":\"a\",\"model\":\"b\",\"capacity\":7.0,\"spinSpeed\":1200,\"releaseDate\":\"10.05.2023\",\"price\":-5.0}]");
        assertTrue(new JsonFile().read(path).isEmpty());
    }

    @Test
    void xmlSkipsInvalidElement() throws Exception {
        Log.file = tempFile(".log");
        String path = tempFile(".xml");
        Files.writeString(Path.of(path), "<machines><machine><id>1</id><type>a</type></machine></machines>");
        assertTrue(new XmlFile().read(path).isEmpty());
    }

    @Test
    void encFileDoesNotContainPlainText() throws Exception {
        String path = tempFile(".enc");
        new EncFile("key").write(path, sample());
        assertFalse(Files.readString(Path.of(path)).contains("Фронтальная"));
    }
}
