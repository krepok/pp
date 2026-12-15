package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;

class MachineTableModelTest {
    WashingMachine machine() {
        return WashingMachine.parse("1;Фронтальная;LG F2;7.0;1200;10.05.2023;45000.0");
    }

    @Test
    void exposesColumnsAndRows() {
        MachineTableModel model = new MachineTableModel();
        model.setItems(List.of(machine()));

        assertEquals(1, model.getRowCount());
        assertEquals(7, model.getColumnCount());
        assertEquals("ID", model.getColumnName(0));
        assertEquals("Модель", model.getColumnName(2));
        assertEquals("Цена", model.getColumnName(6));

        assertEquals(1, model.getValueAt(0, 0));
        assertEquals("Фронтальная", model.getValueAt(0, 1));
        assertEquals("LG F2", model.getValueAt(0, 2));
        assertEquals(7.0, model.getValueAt(0, 3));
        assertEquals(1200, model.getValueAt(0, 4));
        assertEquals(45000.0, model.getValueAt(0, 6));
    }

    @Test
    void columnClassesMatchValues() {
        MachineTableModel model = new MachineTableModel();
        model.setItems(List.of(machine()));

        assertEquals(Integer.class, model.getColumnClass(0));
        assertEquals(String.class, model.getColumnClass(2));
        assertEquals(Double.class, model.getColumnClass(3));
        assertEquals(Integer.class, model.getColumnClass(4));
        assertEquals(Date.class, model.getColumnClass(5));
        assertEquals(Double.class, model.getColumnClass(6));
    }

    @Test
    void getMachineAtReturnsSourceEntity() {
        MachineTableModel model = new MachineTableModel();
        WashingMachine machine = machine();
        model.setItems(List.of(machine));

        assertSame(machine, model.getMachineAt(0));
    }

    @Test
    void setItemsReplacesRows() {
        MachineTableModel model = new MachineTableModel();
        model.setItems(List.of(machine(), machine()));
        assertEquals(2, model.getRowCount());

        model.setItems(List.of());
        assertEquals(0, model.getRowCount());
    }
}
