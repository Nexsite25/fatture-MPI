package com.pmi.fatture.ui;

import com.pmi.fatture.db.DocumentoCommercialeDao;
import com.pmi.fatture.model.AllegatoDdt;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class AllegatiCommercialiDialog {
    private AllegatiCommercialiDialog() {
    }

    static void apri(Window owner, long documentoId) {
        DefaultListModel<AllegatoDdt> model = new DefaultListModel<>();
        JList<AllegatoDdt> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Ui.styleList(list);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> source, Object value, int index,
                                                                     boolean selected, boolean focus) {
                super.getListCellRendererComponent(source, value, index, selected, focus);
                if (value instanceof AllegatoDdt attachment) setText(attachment.nomeFile());
                return this;
            }
        });
        Runnable refresh = () -> {
            model.clear();
            List<AllegatoDdt> attachments = DocumentoCommercialeDao.allegati(documentoId);
            attachments.forEach(model::addElement);
        };
        refresh.run();

        JDialog dialog = new JDialog(owner, "Allegati documento", Dialog.ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(dialog);
        JButton add = new JButton("Aggiungi");
        JButton export = new JButton("Esporta");
        JButton remove = new JButton("Elimina");
        JButton close = new JButton("Chiudi");
        for (JButton button : List.of(add, export, remove, close)) Ui.styleSecondary(button);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(add);
        actions.add(export);
        actions.add(remove);
        actions.add(close);
        add.addActionListener(e -> aggiungi(dialog, documentoId, refresh));
        export.addActionListener(e -> {
            AllegatoDdt selected = list.getSelectedValue();
            if (selected == null) Ui.info(dialog, "Selezionare un allegato.");
            else esporta(dialog, selected);
        });
        remove.addActionListener(e -> {
            AllegatoDdt selected = list.getSelectedValue();
            if (selected == null) {
                Ui.info(dialog, "Selezionare un allegato.");
                return;
            }
            if (!Ui.conferma(dialog, "Eliminare l'allegato \"" + selected.nomeFile() + "\"?")) return;
            try {
                DocumentoCommercialeDao.eliminaAllegato(selected.id());
                refresh.run();
            } catch (RuntimeException ex) {
                Ui.error(dialog, ex.getMessage());
            }
        });
        close.addActionListener(e -> dialog.dispose());
        dialog.add(new JScrollPane(list), BorderLayout.CENTER);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.setSize(560, 360);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void aggiungi(Component owner, long documentoId, Runnable refresh) {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(owner) != JFileChooser.APPROVE_OPTION) return;
        Path file = chooser.getSelectedFile().toPath();
        try {
            long size = Files.size(file);
            if (size == 0 || size > 10 * 1024 * 1024) {
                Ui.error(owner, "L'allegato deve avere dimensione compresa tra 1 byte e 10 MB.");
                return;
            }
            String mime = Files.probeContentType(file);
            DocumentoCommercialeDao.aggiungiAllegato(documentoId, file.getFileName().toString(),
                    mime, Files.readAllBytes(file));
            refresh.run();
        } catch (IOException | RuntimeException ex) {
            Ui.error(owner, "Impossibile salvare l'allegato: " + ex.getMessage());
        }
    }

    private static void esporta(Component owner, AllegatoDdt metadata) {
        try {
            AllegatoDdt attachment = DocumentoCommercialeDao.allegato(metadata.id());
            if (attachment == null) throw new IOException("Allegato non trovato.");
            JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
            chooser.setSelectedFile(new java.io.File(attachment.nomeFile()));
            if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) return;
            Path destination = chooser.getSelectedFile().toPath();
            Files.write(destination, attachment.contenuto());
            Ui.info(owner, "Allegato esportato in:\n" + destination);
        } catch (IOException | RuntimeException ex) {
            Ui.error(owner, "Impossibile esportare l'allegato: " + ex.getMessage());
        }
    }
}
