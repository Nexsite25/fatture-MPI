package com.pmi.fatture.ui;

import com.pmi.fatture.db.DocumentoTrasportoDao;
import com.pmi.fatture.model.AllegatoDdt;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class AllegatiDdtDialog {
    private AllegatiDdtDialog() {
    }

    static void apri(Window owner, long ddtId) {
        DefaultListModel<AllegatoDdt> model = new DefaultListModel<>();
        JList<AllegatoDdt> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Ui.styleList(list);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                                     boolean selected, boolean focus) {
                super.getListCellRendererComponent(l, value, index, selected, focus);
                if (value instanceof AllegatoDdt a) setText(a.nomeFile());
                return this;
            }
        });
        Runnable refresh = () -> {
            model.clear();
            List<AllegatoDdt> allegati = DocumentoTrasportoDao.allegati(ddtId);
            allegati.forEach(model::addElement);
        };
        refresh.run();

        JDialog dialog = new JDialog(owner, "Allegati DDT", Dialog.ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(dialog);
        JButton add = new JButton("Aggiungi");
        JButton export = new JButton("Apri / Esporta");
        JButton remove = new JButton("Elimina");
        JButton close = new JButton("Chiudi");
        Ui.styleSecondary(add);
        Ui.styleSecondary(export);
        Ui.styleSecondary(remove);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(add);
        actions.add(export);
        actions.add(remove);
        actions.add(close);
        add.addActionListener(e -> aggiungi(dialog, ddtId, refresh));
        export.addActionListener(e -> {
            AllegatoDdt selected = list.getSelectedValue();
            if (selected != null) esporta(dialog, selected);
            else Ui.info(dialog, "Selezionare un allegato.");
        });
        remove.addActionListener(e -> {
            AllegatoDdt selected = list.getSelectedValue();
            if (selected == null) {
                Ui.info(dialog, "Selezionare un allegato.");
                return;
            }
            if (!Ui.conferma(dialog, "Eliminare l'allegato \"" + selected.nomeFile() + "\"?")) return;
            try {
                DocumentoTrasportoDao.eliminaAllegato(selected.id());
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

    private static void aggiungi(Component owner, long ddtId, Runnable refresh) {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(owner) != JFileChooser.APPROVE_OPTION) return;
        Path path = chooser.getSelectedFile().toPath();
        try {
            long size = Files.size(path);
            if (size == 0 || size > 10 * 1024 * 1024) {
                Ui.error(owner, "L'allegato deve avere dimensione compresa tra 1 byte e 10 MB.");
                return;
            }
            String nome = path.getFileName().toString();
            if (nome.length() > 255) {
                Ui.error(owner, "Il nome del file supera 255 caratteri.");
                return;
            }
            String mime = Files.probeContentType(path);
            DocumentoTrasportoDao.aggiungiAllegato(ddtId, nome, mime, Files.readAllBytes(path));
            refresh.run();
        } catch (IOException | RuntimeException ex) {
            Ui.error(owner, "Impossibile salvare l'allegato: " + ex.getMessage());
        }
    }

    private static void esporta(Component owner, AllegatoDdt metadata) {
        try {
            AllegatoDdt allegato = DocumentoTrasportoDao.allegato(metadata.id());
            if (allegato == null) throw new IOException("Allegato non trovato.");
            JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
            chooser.setSelectedFile(new java.io.File(allegato.nomeFile()));
            if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) return;
            Path destination = chooser.getSelectedFile().toPath();
            Files.write(destination, allegato.contenuto());
            if (Desktop.isDesktopSupported() && Ui.conferma(owner, "File esportato. Aprirlo ora?")) {
                Desktop.getDesktop().open(destination.toFile());
            } else {
                Ui.info(owner, "Allegato esportato in:\n" + destination);
            }
        } catch (IOException | RuntimeException ex) {
            Ui.error(owner, "Impossibile esportare l'allegato: " + ex.getMessage());
        }
    }
}
