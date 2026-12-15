package washing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Общий слой доступа к данным для GUI: хранилища, обработчики форматов и DataStore.
 * Все методы, меняющие Storage, вызываются только из потока EDT; тяжёлые load/save
 * выполняются в фоновых потоках над снапшотом.
 */
class MachineService {
    static final String KEY = "secret";

    private final Storage list;
    private final Storage map;
    private Storage storage;
    private final Map<String, FileHandler> handlers = new LinkedHashMap<>();

    MachineService() {
        this(new ListStorage(), new MapStorage());
    }

    MachineService(Storage list, Storage map) {
        this.list = list;
        this.map = map;
        this.storage = list;
        handlers.put("txt", new TxtFile());
        handlers.put("xml", new XmlFile());
        handlers.put("json", new JsonFile());
        handlers.put("enc", new EncFile(KEY));
        handlers.put("sax", new SaxXmlFile());
    }

    Collection<String> formats() {
        return handlers.keySet();
    }

    boolean hasFormat(String ext) {
        return handlers.containsKey(ext);
    }

    String storageName() {
        return storage.getClass().getSimpleName();
    }

    List<WashingMachine> snapshot() {
        return new ArrayList<>(storage.getAll());
    }

    boolean add(WashingMachine machine) {
        return storage.add(machine);
    }

    boolean update(WashingMachine machine) {
        return storage.update(machine);
    }

    boolean delete(int id) {
        return storage.delete(id);
    }

    WashingMachine get(int id) {
        return storage.get(id);
    }

    void replaceAll(Collection<WashingMachine> items) {
        storage.clear();
        for (WashingMachine machine : items) {
            if (!storage.add(machine)) {
                Log.error("Повторный ID", machine.toLine());
            }
        }
    }

    void switchStorage() {
        Storage other = storage == list ? map : list;
        other.clear();
        for (WashingMachine machine : storage.getAll()) {
            other.add(machine);
        }
        storage = other;
    }

    List<WashingMachine> load(String ext) throws Exception {
        return handler(ext).read(DataStore.getInstance().path(ext).toString());
    }

    void save(String ext, Collection<WashingMachine> items) throws Exception {
        handler(ext).write(DataStore.getInstance().path(ext).toString(), items);
    }

    private FileHandler handler(String ext) {
        FileHandler handler = handlers.get(ext);
        if (handler == null) {
            throw new IllegalArgumentException("Неизвестный формат: " + ext);
        }
        return handler;
    }
}
