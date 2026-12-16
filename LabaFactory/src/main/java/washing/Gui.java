package washing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;

/** Вход по паролю и запуск окна. */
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
            }
            if (!login()) {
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
            new MainFrame(service).setVisible(true);
        });
    }

    private static boolean login() {
        JPasswordField password = new JPasswordField(12);
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.add(new JLabel("Пароль (admin):"), BorderLayout.NORTH);
        panel.add(password, BorderLayout.CENTER);

        for (int attempt = 0; attempt < 3; attempt++) {
            String title = attempt == 0 ? "Вход" : "Неверный пароль, попробуйте снова";
            if (JOptionPane.showOptionDialog(null, panel, title, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE, null, new Object[]{"Войти", "Отмена"}, "Войти") != 0) {
                return false;
            }
            if (authenticate(new String(password.getPassword()))) {
                return true;
            }
            password.setText("");
        }
        return false;
    }
}

/** Таблица: строка — запись, столбцы — поля строки из WashingMachine.toLine(). */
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
    public Object getValueAt(int row, int column) {
        return items.get(row).toLine().split(";", -1)[column];
    }
}

/** Одно окно: кнопки, таблица и журнал. */
class MainFrame extends JFrame {
    private final MachineService service;
    private final MachineTableModel model = new MachineTableModel();
    private final JTable table = new JTable(model);
    private final JComboBox<String> formatBox = new JComboBox<>();
    private final DefaultListModel<String> logModel = new DefaultListModel<>();

    MainFrame(MachineService service) {
        super("Стиральные машины");
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        for (String format : service.formats()) {
            formatBox.addItem(format);
        }

        JButton add = button("Добавить", this::addAction);
        JButton edit = button("Изменить", this::editAction);
        JButton delete = button("Удалить", this::deleteAction);
        JButton load = button("Загрузить", this::loadAction);
        JButton save = button("Сохранить", this::saveAction);
        JButton parallel = button("JSON+XML параллельно", this::parallelSaveAction);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        top.add(add);
        top.add(edit);
        top.add(delete);
        top.add(load);
        top.add(save);
        top.add(parallel);
        top.add(new JLabel("Формат:"));
        top.add(formatBox);

        JList<String> logList = new JList<>(logModel);
        logList.setVisibleRowCount(4);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(new JScrollPane(logList), BorderLayout.SOUTH);

        refresh();
        setSize(900, 520);
        setLocationRelativeTo(null);
    }

    private JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    private void refresh() {
        model.setItems(service.snapshot());
    }

    private WashingMachine selectedMachine() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Выберите строку в таблице", "Выбор", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return model.getMachineAt(row);
    }

    private void addAction() {
        WashingMachine machine = askMachine(null);
        if (machine == null) {
            return;
        }
        if (!service.add(machine)) {
            JOptionPane.showMessageDialog(this, "ID уже существует", "Добавление", JOptionPane.WARNING_MESSAGE);
            return;
        }
        changed("Добавлено: " + machine.getModel());
    }

    private void editAction() {
        WashingMachine selected = selectedMachine();
        if (selected == null) {
            return;
        }
        WashingMachine machine = askMachine(selected);
        if (machine == null) {
            return;
        }
        if (!service.update(machine)) {
            JOptionPane.showMessageDialog(this, "Запись не найдена", "Изменение", JOptionPane.WARNING_MESSAGE);
            return;
        }
        changed("Изменено: " + machine.getModel());
    }

    private void deleteAction() {
        WashingMachine selected = selectedMachine();
        if (selected == null) {
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Удалить ID " + selected.getId() + "?", "Удаление",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        service.delete(selected.getId());
        changed("Удалено: " + selected.getModel());
    }

    private void changed(String message) {
        refresh();
        log(message);
        try {
            service.save("txt", service.snapshot());
        } catch (Exception e) {
            showError(e);
        }
    }

    private void loadAction() {
        String format = (String) formatBox.getSelectedItem();
        if (format == null) {
            return;
        }
        log("Чтение data." + format + " в потоке read-" + format);
        new BackgroundTask<List<WashingMachine>>("read-" + format,
                () -> service.load(format),
                items -> {
                    service.replaceAll(items);
                    refresh();
                    log("Загружено: " + items.size() + " записей");
                },
                this::showError).start();
    }

    private void saveAction() {
        String format = (String) formatBox.getSelectedItem();
        if (format == null) {
            return;
        }
        List<WashingMachine> snapshot = service.snapshot();
        log("Запись data." + format + " в потоке write-" + format);
        new BackgroundTask<Integer>("write-" + format,
                () -> {
                    service.save(format, snapshot);
                    return snapshot.size();
                },
                count -> log("Сохранено: " + count + " записей"),
                this::showError).start();
    }

    private void parallelSaveAction() {
        List<WashingMachine> snapshot = service.snapshot();
        log("Параллельная запись: потоки write-json и write-xml");
        BackgroundTask<Integer> json = new BackgroundTask<>("write-json",
                () -> {
                    service.save("json", snapshot);
                    return snapshot.size();
                },
                count -> log("JSON: " + count + " записей"),
                this::showError);
        BackgroundTask<Integer> xml = new BackgroundTask<>("write-xml",
                () -> {
                    service.save("xml", snapshot);
                    return snapshot.size();
                },
                count -> log("XML: " + count + " записей"),
                this::showError);
        ParallelIo.runAll("parallel-write", List.of(json, xml), () -> log("Готово: JSON и XML записаны"));
    }

    private WashingMachine askMachine(WashingMachine base) {
        String[] labels = {"ID", "Тип", "Модель", "Загрузка, кг", "Скорость отжима", "Дата (дд.мм.гггг)", "Цена"};
        String[] initial = base == null ? new String[labels.length] : base.toLine().split(";", -1);
        JTextField[] fields = new JTextField[labels.length];
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        for (int i = 0; i < labels.length; i++) {
            fields[i] = new JTextField(initial[i], 14);
            form.add(new JLabel(labels[i]));
            form.add(fields[i]);
        }

        while (true) {
            if (JOptionPane.showOptionDialog(this, form, base == null ? "Добавление" : "Изменение",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                    new Object[]{"Сохранить", "Отмена"}, "Сохранить") != 0) {
                return null;
            }
            String line = String.join(";", Arrays.stream(fields).map(field -> field.getText().trim()).toList());
            try {
                return WashingMachine.parse(line);
            } catch (IllegalArgumentException e) {
                Log.error(e.getMessage(), line);
                JOptionPane.showMessageDialog(this, e.getMessage(), "Ошибка ввода", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void showError(Throwable error) {
        String message = error.getMessage() == null ? error.toString() : error.getMessage();
        log("Ошибка: " + message);
        JOptionPane.showMessageDialog(this, message, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }

    private void log(String message) {
        logModel.addElement(message);
    }
}
