package washing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GuiAppTest {
    @Test
    void acceptsAdminPassword() {
        assertTrue(GuiApp.authenticate("admin"));
    }

    @Test
    void rejectsWrongPassword() {
        assertFalse(GuiApp.authenticate("admin1"));
        assertFalse(GuiApp.authenticate(""));
    }
}
