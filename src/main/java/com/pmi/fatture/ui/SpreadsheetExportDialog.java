package com.pmi.fatture.ui;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.io.File;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

final class SpreadsheetExportDialog {
    private SpreadsheetExportDialog() {
    }

    static Optional<Path> scegliPercorso(Component owner, String nomeBase) {
        JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        chooser.setAcceptAllFileFilterUsed(false);
        FileNameExtensionFilter xlsx = new FileNameExtensionFilter("Excel .xlsx", "xlsx");
        FileNameExtensionFilter xlsm = new FileNameExtensionFilter("Excel .xlsm (senza macro)", "xlsm");
        FileNameExtensionFilter xls = new FileNameExtensionFilter("Excel .xls", "xls");
        chooser.addChoosableFileFilter(xlsx);
        chooser.addChoosableFileFilter(xlsm);
        chooser.addChoosableFileFilter(xls);
        chooser.setFileFilter(xlsx);
        chooser.setSelectedFile(new File(nomeBase + ".xlsx"));
        if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) return Optional.empty();

        Path selected = chooser.getSelectedFile().toPath();
        String filename = selected.getFileName().toString().toLowerCase(Locale.ROOT);
        if (filename.endsWith(".xlsx") || filename.endsWith(".xlsm") || filename.endsWith(".xls")
                || filename.endsWith(".xlsb")) {
            return Optional.of(selected);
        }
        String extension = chooser.getFileFilter() == xlsm ? ".xlsm"
                : chooser.getFileFilter() == xls ? ".xls" : ".xlsx";
        return Optional.of(selected.resolveSibling(selected.getFileName() + extension));
    }
}
