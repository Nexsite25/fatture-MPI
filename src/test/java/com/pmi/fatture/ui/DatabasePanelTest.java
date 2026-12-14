package com.pmi.fatture.ui;

import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class DatabasePanelTest {
    @Test
    void exposesImportAndExportActions() {
        DatabasePanel panel = new DatabasePanel(() -> { });

        assertNotNull(findButton(panel, "Importa database"));
        assertNotNull(findButton(panel, "Esporta backup"));
        assertNotNull(findButton(panel, "Importa dati InvoiceX"));
    }

    private static JButton findButton(Container container, String text) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton button && text.equals(button.getText())) return button;
            if (component instanceof Container child) {
                JButton found = findButton(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
