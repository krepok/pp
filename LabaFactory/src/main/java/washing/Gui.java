package washing;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/** Точка входа графического приложения: вход по паролю и запуск главного окна. */
class GuiApp {
    private static final String PASSWORD_HASH = "21232f297a57a5a743894a0e4a801fc3";

    static boolean authenticate(String password) {
        try {
            return Crypto.md5(password).equals(PASSWORD_HASH);
        } catch (Exception e) {
            return false;
        }
    }

    static void start() {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // системный Look and Feel недоступен — остаёмся на стандартном
            }

            LoginDialog login = new LoginDialog(null);
            if (!login.showDialog()) {
                System.exit(0);
                return;
            }

            MachineService service = new MachineService();
            try {
                DataStore.getInstance().connect();
                service.replaceAll(service.load("txt"));
            } catch (Exception e) {
                Log.error("Ошибка чтения data.txt", String.valueOf(e.getMessage()));
            }

            MainFrame frame = new MainFrame(service);
            frame.setVisible(true);
        });
    }
}

/** Модальное окно входа: три попытки, пароль проверяется через MD5-хэш. */
class LoginDialog extends JDialog {
    private static final int MAX_ATTEMPTS = 3;

    private final JPasswordField passwordField = new JPasswordField(16);
    private int attempts;
    private boolean authenticated;

    LoginDialog(Frame owner) {
        super(owner, "Вход в приложение", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        form.add(new JLabel("Пароль (по умолчанию admin):"), BorderLayout.NORTH);
        form.add(passwordField, BorderLayout.CENTER);

        JButton ok = new JButton("Войти");
        JButton cancel = new JButton("Отмена");
        ok.addActionListener(e -> tryLogin());
        cancel.addActionListener(e -> dispose());
        passwordField.addActionListener(e -> tryLogin());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(ok);
        buttons.add(cancel);

        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
        pack();
        setLocationRelativeTo(owner);
    }

    boolean showDialog() {
        setVisible(true);
        return authenticated;
    }

    private void tryLogin() {
        if (GuiApp.authenticate(new String(passwordField.getPassword()))) {
            authenticated = true;
            dispose();
            return;
        }
        attempts++;
        if (attempts >= MAX_ATTEMPTS) {
            JOptionPane.showMessageDialog(this, "Превышено число попыток", "Вход", JOptionPane.ERROR_MESSAGE);
            dispose();
            return;
        }
        JOptionPane.showMessageDialog(this, "Неверный пароль. Осталось попыток: " + (MAX_ATTEMPTS - attempts),
                "Вход", JOptionPane.WARNING_MESSAGE);
        passwordField.setText("");
    }
}

/** Табличная модель поверх снапшота хранилища. */
class MachineTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {"ID", "Тип", "Модель", "Загрузка, кг", "Отжим", "Дата", "Цена"};

    private List<WashingMachine> items = List.of();

    void setItems(Collection<WashingMachine> items) {
        this.items = List.copyOf(items);
        fireTableDataChanged();
    }

    WashingMachine getMachineAt(int row) {
        return items.get(row);
    }

    @Override
    public int getRowCount() {
        return items.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return switch (column) {
            case 0, 4 -> Integer.class;
            case 3, 6 -> Double.class;
            case 5 -> Date.class;
            default -> String.class;
        };
    }

    @Override
    public Object getValueAt(int row, int column) {
        WashingMachine machine = items.get(row);
        return switch (column) {
            case 0 -> machine.getId();
            case 1 -> machine.getType();
            case 2 -> machine.getModel();
            case 3 -> machine.getCapacity();
            case 4 -> machine.getSpinSpeed();
            case 5 -> machine.getReleaseDate();
            case 6 -> machine.getPrice();
            default -> "";
        };
    }
}

/** Главное окно: таблица, панель кнопок, фильтр, журнал потоков и строка состояния. */
class MainFrame extends JFrame {
    private final MachineService service;
    private final MachineTableModel model = new MachineTableModel();
    private final JTable table = new JTable(model);
    private final TableRowSorter<MachineTableModel> sorter = new TableRowSorter<>(model);

    private final JTextField filterField = new JTextField(16);
    private final JComboBox<String> formatBox = new JComboBox<>();
    private final JComboBox<String> sortBox = new JComboBox<>(new String[]{"Без сортировки", "Модель", "Цена", "Дата", "Загрузка"});
    private final DefaultListModel<String> logModel = new DefaultListModel<>();
    private final JList<String> logList = new JList<>(logModel);
    private final JLabel statusLabel = new JLabel("Готово");
    private final JLabel storageLabel = new JLabel();
    private final JProgressBar progress = new JProgressBar();

    private final JButton addButton = new JButton("Добавить");
    private final JButton editButton = new JButton("Изменить");
    private final JButton deleteButton = new JButton("Удалить");
    private final JButton loadButton = new JButton("Загрузить");
    private final JButton saveButton = new JButton("Сохранить");
    private final JButton parallelButton = new JButton("JSON+XML параллельно");
    private final JButton compareButton = new JButton("Сравнить JSON/XML");
    private final JButton archiveButton = new JButton("Архив");
    private final JButton switchButton = new JButton("Хранилище");

    private final List<JButton> buttons = List.of(addButton, editButton, deleteButton, loadButton, saveButton,
            parallelButton, compareButton, archiveButton, switchButton);

    private final ExecutorService autosave = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "autosave");
        thread.setDaemon(true);
        return thread;
    });

    private boolean busy;

    MainFrame(MachineService service) {
        super("Стиральные машины — лабораторная 6 (Swing + Thread)");
        this.service = service;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        for (String format : service.formats()) {
            formatBox.addItem(format);
        }

        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(5).setCellRenderer(dateRenderer());

        bind(addButton, this::addAction);
        bind(editButton, this::editAction);
        bind(deleteButton, this::deleteAction);
        bind(loadButton, this::loadAction);
        bind(saveButton, this::saveAction);
        bind(parallelButton, this::parallelSaveAction);
        bind(compareButton, this::compareAction);
        bind(archiveButton, this::archiveAction);
        bind(switchButton, this::switchStorageAction);

        buildMenu();
        add(buildToolbar(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildStatus(), BorderLayout.SOUTH);

        filterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                applyFilter();
            }
        });
        sortBox.addActionListener(e -> applySort());
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateSelectionButtons();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exitAction();
            }
        });

        refresh();
        pack();
        setSize(Math.max(1080, getWidth()), Math.max(640, getHeight()));
        setLocationRelativeTo(null);
    }

    private void bind(JButton button, Runnable action) {
        button.addActionListener(e -> action.run());
    }

    private void buildMenu() {
        JMenuBar menuBar = new JMenuBar();

        JMenu file = new JMenu("Файл");
        file.add(menuItem("Загрузить...", this::loadAction));
        file.add(menuItem("Сохранить...", this::saveAction));
        file.add(menuItem("Параллельно JSON+XML", this::parallelSaveAction));
        file.add(menuItem("Сравнить JSON и XML", this::compareAction));
        file.addSeparator();
        file.add(menuItem("Архив", this::archiveAction));
        file.addSeparator();
        file.add(menuItem("Выход", this::exitAction));

        JMenu view = new JMenu("Вид");
        view.add(menuItem("Сменить хранилище", this::switchStorageAction));
        view.add(menuItem("Обновить", this::refresh));

        JMenu help = new JMenu("Справка");
        help.add(menuItem("О программе", this::aboutAction));

        menuBar.add(file);
        menuBar.add(view);
        menuBar.add(help);
        setJMenuBar(menuBar);
    }

    private JMenuItem menuItem(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        return item;
    }

    private JPanel buildToolbar() {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        for (JButton button : buttons) {
            toolbar.add(button);
        }

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        filters.add(new JLabel("Фильтр:"));
        filters.add(filterField);
        filters.add(new JLabel("Формат:"));
        filters.add(formatBox);
        filters.add(new JLabel("Сортировка:"));
        filters.add(sortBox);

        JPanel top = new JPanel(new BorderLayout());
        top.add(toolbar, BorderLayout.NORTH);
        top.add(filters, BorderLayout.SOUTH);
        return top;
    }

    private JSplitPane buildCenter() {
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Стиральные машины"));

        logList.setVisibleRowCount(8);
        JScrollPane logScroll = new JScrollPane(logList);
        logScroll.setBorder(BorderFactory.createTitledBorder("Журнал операций и потоков"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, logScroll);
        split.setResizeWeight(0.75);
        split.setDividerLocation(420);
        return split;
    }

    private JPanel buildStatus() {
        JPanel status = new JPanel(new BorderLayout(8, 0));
        status.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

        JPanel labels = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        labels.add(storageLabel);
        labels.add(statusLabel);

        progress.setPreferredSize(new Dimension(220, 16));
        progress.setStringPainted(true);
        progress.setString("Работает поток...");
        progress.setVisible(false);

        status.add(labels, BorderLayout.WEST);
        status.add(progress, BorderLayout.EAST);
        return status;
    }

    private DefaultTableCellRenderer dateRenderer() {
        SimpleDateFormat format = new SimpleDateFormat("dd.MM.yyyy");
        return new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(value == null ? "" : format.format((Date) value));
            }
        };
    }

    private void applyFilter() {
        String text = filterField.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
    }

    private void applySort() {
        switch (sortBox.getSelectedIndex()) {
            case 1 -> sorter.setSortKeys(List.of(new RowSorter.SortKey(2, SortOrder.ASCENDING)));
            case 2 -> sorter.setSortKeys(List.of(new RowSorter.SortKey(6, SortOrder.ASCENDING)));
            case 3 -> sorter.setSortKeys(List.of(new RowSorter.SortKey(5, SortOrder.ASCENDING)));
            case 4 -> sorter.setSortKeys(List.of(new RowSorter.SortKey(3, SortOrder.ASCENDING)));
            default -> sorter.setSortKeys(null);
        }
    }

    private void refresh() {
        model.setItems(service.snapshot());
        storageLabel.setText("Хранилище: " + service.storageName());
        statusLabel.setText("Записей: " + model.getRowCount());
        updateSelectionButtons();
    }

    private void updateSelectionButtons() {
        boolean hasSelection = table.getSelectedRow() >= 0;
        editButton.setEnabled(hasSelection && !busy);
        deleteButton.setEnabled(hasSelection && !busy);
    }

    private void setBusy(boolean value) {
        busy = value;
        for (JButton button : buttons) {
            button.setEnabled(!value);
        }
        progress.setVisible(value);
        progress.setIndeterminate(value);
        updateSelectionButtons();
    }

    private WashingMachine selectedMachine() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        return model.getMachineAt(table.convertRowIndexToModel(row));
    }

    private String selectedFormat() {
        Object selected = formatBox.getSelectedItem();
        return selected == null ? null : selected.toString();
    }

    private void addAction() {
        WashingMachine machine = MachineDialog.show(this, null);
        if (machine == null) {
            return;
        }
        if (!service.add(machine)) {
            JOptionPane.showMessageDialog(this, "ID " + machine.getId() + " уже существует",
                    "Добавление", JOptionPane.WARNING_MESSAGE);
            return;
        }
        afterChange("Добавлено: " + machine.getModel());
    }

    private void editAction() {
        WashingMachine selected = selectedMachine();
        if (selected == null) {
            return;
        }
        WashingMachine machine = MachineDialog.show(this, selected);
        if (machine == null) {
            return;
        }
        if (!service.update(machine)) {
            JOptionPane.showMessageDialog(this, "Запись с ID " + machine.getId() + " не найдена",
                    "Изменение", JOptionPane.WARNING_MESSAGE);
            return;
        }
        afterChange("Изменено: " + machine.getModel());
    }

    private void deleteAction() {
        WashingMachine selected = selectedMachine();
        if (selected == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                "Удалить запись ID " + selected.getId() + " (" + selected.getModel() + ")?",
                "Удаление", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        service.delete(selected.getId());
        afterChange("Удалено: " + selected.getModel());
    }

    private void afterChange(String message) {
        refresh();
        log(message);
        autosave();
    }

    private void loadAction() {
        String format = selectedFormat();
        if (format == null) {
            return;
        }
        setBusy(true);
        log("Поток read-" + format + ": чтение data." + format + "...");
        BackgroundTask<List<WashingMachine>> task = new BackgroundTask<>("read-" + format,
                () -> service.load(format),
                items -> {
                    service.replaceAll(items);
                    refresh();
                    log("Загружено из data." + format + ": " + items.size() + " записей");
                },
                error -> showError("Чтение data." + format, error),
                () -> setBusy(false));
        task.start();
    }

    private void saveAction() {
        String format = selectedFormat();
        if (format == null) {
            return;
        }
        List<WashingMachine> snapshot = service.snapshot();
        setBusy(true);
        log("Поток write-" + format + ": запись data." + format + "...");
        BackgroundTask<Integer> task = new BackgroundTask<>("write-" + format,
                () -> {
                    service.save(format, snapshot);
                    return snapshot.size();
                },
                count -> log("Сохранено в data." + format + ": " + count + " записей"),
                error -> showError("Запись data." + format, error),
                () -> setBusy(false));
        task.start();
    }

    private void parallelSaveAction() {
        List<WashingMachine> snapshot = service.snapshot();
        setBusy(true);
        log("Старт параллельной записи: потоки write-json и write-xml...");

        BackgroundTask<Integer> json = new BackgroundTask<>("write-json",
                () -> {
                    service.save("json", snapshot);
                    return snapshot.size();
                },
                count -> log("JSON готов: " + count + " записей"),
                error -> showError("Запись JSON", error));
        BackgroundTask<Integer> xml = new BackgroundTask<>("write-xml",
                () -> {
                    service.save("xml", snapshot);
                    return snapshot.size();
                },
                count -> log("XML готов: " + count + " записей"),
                error -> showError("Запись XML", error));

        List<BackgroundTask<?>> tasks = List.of(json, xml);
        ParallelIo.runAll("parallel-write", tasks, () -> {
            setBusy(false);
            log("Параллельная запись JSON и XML завершена");
        });
    }

    private void compareAction() {
        setBusy(true);
        log("Старт параллельного чтения: потоки read-json и read-xml...");
        Map<String, Integer> counts = new ConcurrentHashMap<>();

        BackgroundTask<Integer> json = new BackgroundTask<>("read-json",
                () -> service.load("json").size(),
                count -> counts.put("JSON", count),
                error -> showError("Чтение JSON", error));
        BackgroundTask<Integer> xml = new BackgroundTask<>("read-xml",
                () -> service.load("xml").size(),
                count -> counts.put("XML", count),
                error -> showError("Чтение XML", error));

        List<BackgroundTask<?>> tasks = List.of(json, xml);
        ParallelIo.runAll("parallel-read", tasks, () -> {
            setBusy(false);
            String jsonText = counts.containsKey("JSON") ? counts.get("JSON") + " записей" : "ошибка чтения";
            String xmlText = counts.containsKey("XML") ? counts.get("XML") + " записей" : "ошибка чтения";
            log("Сравнение: JSON — " + jsonText + ", XML — " + xmlText);
            JOptionPane.showMessageDialog(this, "JSON: " + jsonText + "\nXML: " + xmlText,
                    "Сравнение data.json и data.xml", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void archiveAction() {
        setBusy(true);
        log("Поток archive: упаковка файлов данных...");
        BackgroundTask<String> task = new BackgroundTask<>("archive",
                () -> {
                    Zipper.zip("archive.zip", "data.txt", "data.xml", "data.json", "data.enc", "data.sax", "errors.log");
                    return "archive.zip";
                },
                path -> log("Создан архив: " + path),
                error -> showError("Архив", error),
                () -> setBusy(false));
        task.start();
    }

    private void switchStorageAction() {
        service.switchStorage();
        refresh();
        log("Хранилище: " + service.storageName());
    }

    private void autosave() {
        List<WashingMachine> snapshot = service.snapshot();
        autosave.submit(() -> {
            try {
                service.save("txt", snapshot);
                SwingUtilities.invokeLater(() -> log("Автосохранение data.txt: " + snapshot.size() + " записей"));
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> log("Ошибка автосохранения: " + e.getMessage()));
            }
        });
    }

    private void exitAction() {
        autosave.shutdownNow();
        try {
            service.save("txt", service.snapshot());
        } catch (Exception e) {
            Log.error("Ошибка сохранения при выходе", String.valueOf(e.getMessage()));
        }
        dispose();
        System.exit(0);
    }

    private void aboutAction() {
        JOptionPane.showMessageDialog(this,
                "Лабораторная работа №6\nГрафический интерфейс (Swing) и потоки Thread\n"
                        + "Запись/чтение JSON и XML выполняются в параллельных потоках",
                "О программе", JOptionPane.INFORMATION_MESSAGE);
    }

    private void log(String message) {
        logModel.addElement(message);
        while (logModel.size() > 300) {
            logModel.remove(0);
        }
        logList.ensureIndexIsVisible(logModel.size() - 1);
        statusLabel.setText(message);
    }

    private void showError(String action, Throwable error) {
        String message = error.getMessage() == null ? error.toString() : error.getMessage();
        log("Ошибка: " + action + " — " + message);
        JOptionPane.showMessageDialog(this, message, action, JOptionPane.ERROR_MESSAGE);
    }
}

/** Модальная форма добавления/изменения записи с валидацией через WashingMachine.parse. */
class MachineDialog extends JDialog {
    private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM.yyyy");

    private final JTextField idField = new JTextField(12);
    private final JTextField typeField = new JTextField(18);
    private final JTextField modelField = new JTextField(18);
    private final JTextField capacityField = new JTextField(12);
    private final JTextField spinField = new JTextField(12);
    private final JTextField dateField = new JTextField(12);
    private final JTextField priceField = new JTextField(12);

    private WashingMachine result;

    private MachineDialog(Frame owner, WashingMachine machine) {
        super(owner, machine == null ? "Добавление записи" : "Изменение записи", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        addRow(form, 0, "ID", idField);
        addRow(form, 1, "Тип", typeField);
        addRow(form, 2, "Модель", modelField);
        addRow(form, 3, "Загрузка, кг", capacityField);
        addRow(form, 4, "Скорость отжима", spinField);
        addRow(form, 5, "Дата выпуска (дд.мм.гггг)", dateField);
        addRow(form, 6, "Цена", priceField);

        JButton ok = new JButton("Сохранить");
        JButton cancel = new JButton("Отмена");
        ok.addActionListener(e -> confirm());
        cancel.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(ok);
        buttons.add(cancel);

        if (machine != null) {
            fill(machine);
        }

        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
        pack();
        setLocationRelativeTo(owner);
    }

    static WashingMachine show(Frame owner, WashingMachine machine) {
        MachineDialog dialog = new MachineDialog(owner, machine);
        dialog.setVisible(true);
        return dialog.result;
    }

    private void addRow(JPanel panel, int row, String label, JTextField field) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0;
        left.gridy = row;
        left.anchor = GridBagConstraints.LINE_END;
        left.insets = new Insets(4, 4, 4, 8);
        panel.add(new JLabel(label), left);

        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1;
        right.gridy = row;
        right.weightx = 1;
        right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(4, 0, 4, 4);
        panel.add(field, right);
    }

    private void fill(WashingMachine machine) {
        idField.setText(String.valueOf(machine.getId()));
        typeField.setText(machine.getType());
        modelField.setText(machine.getModel());
        capacityField.setText(String.valueOf(machine.getCapacity()));
        spinField.setText(String.valueOf(machine.getSpinSpeed()));
        dateField.setText(machine.getReleaseDate() == null ? "" : DATE.format(machine.getReleaseDate()));
        priceField.setText(String.valueOf(machine.getPrice()));
    }

    private void confirm() {
        String line = String.join(";", idField.getText().trim(), typeField.getText().trim(),
                modelField.getText().trim(), capacityField.getText().trim(), spinField.getText().trim(),
                dateField.getText().trim(), priceField.getText().trim());
        try {
            result = WashingMachine.parse(line);
            dispose();
        } catch (IllegalArgumentException e) {
            Log.error(e.getMessage(), line);
            JOptionPane.showMessageDialog(this, e.getMessage(), "Ошибка ввода", JOptionPane.WARNING_MESSAGE);
        }
    }
}
