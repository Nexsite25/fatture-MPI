package com.pmi.fatture.ui;

import com.pmi.fatture.service.migration.ImportDataset;
import com.pmi.fatture.service.migration.ImportService;
import com.pmi.fatture.service.migration.ImportStrategy;
import com.pmi.fatture.service.migration.InvoicexImportStrategy;
import com.pmi.fatture.service.migration.NoSqlImportStrategy;
import com.pmi.fatture.service.migration.SqlImportStrategy;
import com.pmi.fatture.service.migration.SqlSchemaAutoDetector;
import com.pmi.fatture.service.migration.TxtImportStrategy;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PannelloImportazione extends JPanel {
    private enum Source {
        TEXT("CSV / TXT / JSON"),
        SQL("Database SQL (JDBC)"),
        MONGO("MongoDB"),
        COUCH("CouchDB"),
        INVOICEX("Database Invoicex"),
        DUMP("Dump SQL (.sql)");

        private final String label;
        Source(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final JComboBox<Source> source = new JComboBox<>(Source.values());
    private final JComboBox<String> sqlEngine = new JComboBox<>(
            new String[]{"MySQL", "PostgreSQL", "SQLite", "Microsoft SQL Server"});
    private final JTextField host = new JTextField("localhost", 18);
    private final JTextField port = new JTextField("3306", 7);
    private final JTextField database = new JTextField("fatturazione", 18);
    private final JTextField username = new JTextField(16);
    private final JPasswordField password = new JPasswordField(16);
    private final JComboBox<String> couchScheme = new JComboBox<>(new String[]{"https", "http"});
    private final JComboBox<String> delimiter = new JComboBox<>(
            new String[]{"Punto e virgola (;)", "Virgola (,)", "Tabulazione", "Larghezza fissa"});
    private final JTextField fixedWidths = new JTextField("20,150,20", 14);
    private final JPanel filesPanel = new JPanel(new GridBagLayout());
    private final JPanel sourceTables = new JPanel(new GridBagLayout());
    private final JPanel selectionCards = new JPanel(new CardLayout());
    private final JPanel scopePanel = new JPanel(new GridLayout(0, 2, 8, 5));
    private final JPanel mappingsPanel = new JPanel(new BorderLayout());
    private final JTabbedPane mappingTabs = new JTabbedPane();
    private final JCheckBox customers = new JCheckBox("Anagrafiche clienti", true);
    private final JCheckBox suppliers = new JCheckBox("Anagrafiche fornitori");
    private final JCheckBox products = new JCheckBox("Listino prodotti e servizi");
    private final JCheckBox sales = new JCheckBox("Fatture attive e relative righe");
    private final JCheckBox purchases = new JCheckBox("Fatture passive e relative righe");
    private final JCheckBox transport = new JCheckBox("DDT ricostruiti");
    private final JCheckBox orders = new JCheckBox("Ordini ricostruiti");
    private final JTextField dumpFile = new JTextField(18);
    private JComponent dumpChooser;
    private final JComboBox<ImportService.DuplicatePolicy> duplicatePolicy =
            new JComboBox<>(ImportService.DuplicatePolicy.values());
    private final JButton detectFields = new JButton("Rileva campi sorgente");
    private final JButton start = new JButton("Avvia importazione");
    private final JButton refreshButton = new JButton("Rileva di nuovo");
    private final JProgressBar progress = new JProgressBar();
    private final JTextArea log = new JTextArea(8, 60);
    private final ImportWizardController controller = new ImportWizardController();
    private final Map<ImportDataset, JTextField> filePaths = new EnumMap<>(ImportDataset.class);
    private final Map<ImportDataset, JTextField> tableNames = new EnumMap<>(ImportDataset.class);
    private final Map<ImportDataset, JTextField> collectionNames = new EnumMap<>(ImportDataset.class);
    private final Map<ImportDataset, Map<String, JComboBox<String>>> mappingControls =
            new EnumMap<>(ImportDataset.class);
    private final Map<ImportDataset, List<String>> detectedFields = new EnumMap<>(ImportDataset.class);
    private final Map<JComponent, JLabel> sourceLabels = new IdentityHashMap<>();
    private boolean detecting;

    PannelloImportazione(Runnable refresh) {
        this.onImported = refresh;
        setLayout(new BorderLayout(0, 10));
        setBackground(Ui.CANVAS);
        setBorder(new EmptyBorder(15, 18, 18, 18));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        JLabel heading = new JLabel("Importa DB");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 18f));
        heading.setForeground(Ui.TEXT);
        JLabel hint = new JLabel("Importa anagrafiche e storico dati in una transazione con rimappatura delle chiavi esterne.");
        hint.setForeground(Ui.MUTED);
        top.add(heading);
        top.add(Box.createVerticalStrut(4));
        top.add(hint);

        JPanel settings = new JPanel(new GridLayout(1, 2, 12, 0));
        settings.setOpaque(false);
        settings.add(card("1. Origine e connessione", createSourcePanel()));
        settings.add(card("2. Dati da importare", createScopePanel()));
        JPanel topContent = new JPanel(new BorderLayout(0, 12));
        topContent.setOpaque(false);
        topContent.add(top, BorderLayout.NORTH);
        topContent.add(settings, BorderLayout.CENTER);

        mappingsPanel.setBorder(BorderFactory.createTitledBorder("3. Mappatura campi"));
        mappingsPanel.add(new JLabel("Seleziona le categorie, scegli i file/tabelle e rileva i campi sorgente."),
                BorderLayout.NORTH);
        mappingsPanel.add(mappingTabs, BorderLayout.CENTER);

        log.setEditable(false);
        log.setLineWrap(true);
        log.setWrapStyleWord(true);
        JScrollPane logScroll = new JScrollPane(log);
        logScroll.setBorder(BorderFactory.createTitledBorder("Registro importazione"));
        progress.setStringPainted(true);
        progress.setString("In attesa");

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);
        Ui.styleSecondary(detectFields);
        Ui.styleSecondary(refreshButton);
        Ui.stylePrimary(start);
        actions.add(detectFields);
        actions.add(refreshButton);
        actions.add(start);
        JPanel footer = new JPanel(new BorderLayout(8, 5));
        footer.setOpaque(false);
        footer.add(progress, BorderLayout.CENTER);
        footer.add(actions, BorderLayout.EAST);

        JPanel lower = new JPanel(new BorderLayout(0, 8));
        lower.setOpaque(false);
        lower.add(logScroll, BorderLayout.CENTER);
        lower.add(footer, BorderLayout.SOUTH);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, mappingsPanel, lower);
        split.setResizeWeight(0.58);
        split.setBorder(null);
        add(topContent, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        source.addActionListener(event -> {
            if (source.getSelectedItem() == Source.DUMP) {
                customers.setSelected(true);
                suppliers.setSelected(true);
                products.setSelected(true);
                sales.setSelected(true);
                purchases.setSelected(true);
                transport.setSelected(true);
                orders.setSelected(true);
            }
            updateSourceUi();
        });
        sqlEngine.addActionListener(event -> updateSqlPort());
        delimiter.addActionListener(event -> updateSourceUi());
        customers.addActionListener(event -> updateScope());
        suppliers.addActionListener(event -> updateScope());
        sales.addActionListener(event -> updateScope());
        purchases.addActionListener(event -> updateScope());
        transport.addActionListener(event -> updateScope());
        orders.addActionListener(event -> updateScope());
        products.addActionListener(event -> updateScope());
        detectFields.addActionListener(event -> detect());
        start.addActionListener(event -> beginImport());
        refreshButton.addActionListener(event -> {
            detect();
        });
        updateSourceUi();
        updateScope();
    }

    private JComponent createSourcePanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setOpaque(false);
        JPanel config = new JPanel(new GridBagLayout());
        config.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        addSourceField(gbc, config, 0, "Sorgente", source);
        addSourceField(gbc, config, 1, "Motore SQL", sqlEngine);
        addSourceField(gbc, config, 2, "Host / server", host);
        addSourceField(gbc, config, 3, "Porta", port);
        addSourceField(gbc, config, 4, "Database / file SQLite", database);
        addSourceField(gbc, config, 5, "Username", username);
        addSourceField(gbc, config, 6, "Password", password);
        addSourceField(gbc, config, 7, "Delimitatore TXT/CSV", delimiter);
        addSourceField(gbc, config, 8, "Larghezze campi", fixedWidths);
        addSourceField(gbc, config, 9, "Protocollo CouchDB", couchScheme);
        dumpFile.setEditable(false);
        JButton browseDump = new JButton("Scegli...");
        browseDump.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Seleziona dump SQL");
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                dumpFile.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        dumpChooser = new JPanel(new BorderLayout(5, 0));
        dumpChooser.add(dumpFile, BorderLayout.CENTER);
        dumpChooser.add(browseDump, BorderLayout.EAST);
        addSourceField(gbc, config, 10, "File dump .sql", dumpChooser);
        panel.add(config, BorderLayout.NORTH);

        JScrollPane tablesScroll = new JScrollPane(sourceTables);
        tablesScroll.setPreferredSize(new Dimension(350, 105));
        tablesScroll.setBorder(BorderFactory.createTitledBorder("Tabelle / raccolte per categoria"));
        JScrollPane filesScroll = new JScrollPane(filesPanel);
        filesScroll.setPreferredSize(new Dimension(350, 105));
        filesScroll.setBorder(BorderFactory.createTitledBorder("File sorgente per categoria"));
        selectionCards.setOpaque(false);
        selectionCards.add(tablesScroll, "tables");
        selectionCards.add(filesScroll, "files");
        panel.add(selectionCards, BorderLayout.CENTER);
        return panel;
    }

    private JComponent createScopePanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);
        scopePanel.setOpaque(false);
        scopePanel.add(customers);
        scopePanel.add(suppliers);
        scopePanel.add(products);
        scopePanel.add(sales);
        scopePanel.add(purchases);
        scopePanel.add(transport);
        scopePanel.add(orders);
        panel.add(scopePanel, BorderLayout.NORTH);

        JPanel duplicates = new JPanel(new GridBagLayout());
        duplicates.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, duplicates, 0, "Record già presenti", duplicatePolicy);
        JLabel description = new JLabel("<html><div style='width:260px'>"
                + "Ignora mantiene il record esistente; Sovrascrivi aggiorna il record; "
                + "Crea duplicato aggiunge il suffisso _OLD a P.IVA/codice prodotto. "
                + "Le fatture duplicate ricevono un nuovo numero progressivo.</div></html>");
        description.setForeground(Ui.MUTED);
        duplicates.add(description);
        panel.add(duplicates, BorderLayout.CENTER);
        return panel;
    }

    private void updateSourceUi() {
        Source selected = (Source) source.getSelectedItem();
        boolean textSource = selected == Source.TEXT;
        boolean nosql = selected == Source.MONGO || selected == Source.COUCH;
        boolean invoicex = selected == Source.INVOICEX;
        boolean dump = selected == Source.DUMP;
        boolean sql = selected == Source.SQL || invoicex;
        boolean sqlite = sql && sqlEngine.getSelectedItem().equals("SQLite");
        setSourceFieldVisible(sqlEngine, selected == Source.SQL || invoicex);
        setSourceFieldVisible(host, !textSource && !sqlite && !dump);
        setSourceFieldVisible(port, (nosql || selected == Source.SQL && !sqlite || invoicex && !sqlite) && !dump);
        setSourceFieldVisible(database, !textSource && !dump);
        setSourceFieldVisible(username, !textSource && !sqlite && !dump);
        setSourceFieldVisible(password, !textSource && !sqlite && !dump);
        setSourceFieldVisible(couchScheme, selected == Source.COUCH);
        setSourceFieldVisible(delimiter, textSource);
        setSourceFieldVisible(fixedWidths,
                textSource && "Larghezza fissa".equals(delimiter.getSelectedItem()));
        setSourceFieldVisible(dumpChooser, dump);
        sourceTables.setVisible(sql || selected == Source.MONGO || selected == Source.COUCH);
        filesPanel.setVisible(textSource);
        ((CardLayout) selectionCards.getLayout()).show(selectionCards, textSource ? "files" : "tables");
        rebuildDatasetSourceFields();
        revalidate();
        repaint();
    }

    private void updateSqlPort() {
        String engine = (String) sqlEngine.getSelectedItem();
        port.setText(switch (engine) {
            case "MySQL" -> "3306";
            case "PostgreSQL" -> "5432";
            case "Microsoft SQL Server" -> "1433";
            default -> "";
        });
        updateSourceUi();
    }

    private void rebuildDatasetSourceFields() {
        Source selected = (Source) source.getSelectedItem();
        sourceTables.removeAll();
        filesPanel.removeAll();
        tableNames.clear();
        filePaths.clear();
        collectionNames.clear();
        int row = 0;
        for (ImportDataset dataset : selectedDatasets()) {
            if (selected == Source.SQL || selected == Source.INVOICEX) {
                JTextField table = new JTextField(dataset.defaultTable(), 18);
                tableNames.put(dataset, table);
                Ui.rigaForm(new GridBagConstraints(), sourceTables, row++, dataset.label(), table);
            } else if (selected == Source.TEXT) {
                JTextField path = new JTextField(18);
                path.setEditable(false);
                filePaths.put(dataset, path);
                JButton browse = new JButton("Scegli...");
                browse.addActionListener(event -> chooseFile(dataset));
                JPanel field = new JPanel(new BorderLayout(5, 0));
                field.add(path, BorderLayout.CENTER);
                field.add(browse, BorderLayout.EAST);
                Ui.rigaForm(new GridBagConstraints(), filesPanel, row++, dataset.label(), field);
            } else if (selected == Source.MONGO || selected == Source.COUCH) {
                JTextField collection = new JTextField(dataset.defaultTable(), 18);
                collectionNames.put(dataset, collection);
                Ui.rigaForm(new GridBagConstraints(), sourceTables, row++, dataset.label(),
                        selected == Source.COUCH
                                ? fieldWithLabel("Tipo documento (campo type)", collection)
                                : collection);
            }
        }
        sourceTables.revalidate();
        sourceTables.repaint();
        filesPanel.revalidate();
        filesPanel.repaint();
    }

    private void chooseFile(ImportDataset dataset) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleziona sorgente: " + dataset.label());
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            filePaths.get(dataset).setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void updateScope() {
        sales.setEnabled(customers.isSelected());
        purchases.setEnabled(suppliers.isSelected());
        transport.setEnabled(customers.isSelected());
        orders.setEnabled(customers.isSelected());
        rebuildDatasetSourceFields();
        detectedFields.clear();
        mappingControls.clear();
        mappingTabs.removeAll();
    }

    private List<ImportDataset> selectedDatasets() {
        List<ImportDataset> selected = new ArrayList<>();
        if (customers.isSelected()) selected.add(ImportDataset.CLIENTI);
        if (suppliers.isSelected()) selected.add(ImportDataset.FORNITORI);
        if (products.isSelected()) selected.add(ImportDataset.PRODOTTI);
        if (sales.isSelected() && customers.isSelected()) {
            selected.add(ImportDataset.FATTURE_VENDITA);
            selected.add(ImportDataset.RIGHE_VENDITA);
        }
        if (purchases.isSelected() && suppliers.isSelected()) {
            selected.add(ImportDataset.FATTURE_ACQUISTO);
            selected.add(ImportDataset.RIGHE_ACQUISTO);
        }
        if (transport.isSelected() && customers.isSelected()) {
            selected.add(ImportDataset.DDT);
            selected.add(ImportDataset.RIGHE_DDT);
        }
        if (orders.isSelected() && customers.isSelected()) {
            selected.add(ImportDataset.ORDINI);
            selected.add(ImportDataset.RIGHE_ORDINI);
        }
        return List.copyOf(selected);
    }

    private void detect() {
        if (detecting || selectedDatasets().isEmpty()) {
            if (selectedDatasets().isEmpty()) Ui.info(this, "Selezionare almeno una categoria.");
            return;
        }
        Map<String, String> params;
        try {
            params = connectionParams();
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage());
            return;
        }
        detecting = true;
        setBusy(true);
        progress.setIndeterminate(true);
        progress.setString("Connessione e rilevamento campi...");
        List<ImportDataset> datasets = selectedDatasets();
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                Map<ImportDataset, List<String>> found = new EnumMap<>(ImportDataset.class);
                Map<ImportDataset, String> foundTables = new EnumMap<>(ImportDataset.class);
                ImportStrategy importStrategy = strategy();
                List<String> dumpNotes = new ArrayList<>();
                try (importStrategy) {
                    importStrategy.connect(params);
                    if (importStrategy instanceof SqlImportStrategy sqlStrategy) dumpNotes.addAll(sqlStrategy.notes());
                    List<String> availableTables = importStrategy instanceof SqlImportStrategy sqlStrategy
                            ? sqlStrategy.availableTables() : List.of();
                    for (ImportDataset dataset : datasets) {
                        if (importStrategy instanceof SqlImportStrategy sqlStrategy) {
                            String table = SqlSchemaAutoDetector.findTable(dataset, availableTables)
                                    .orElse(params.getOrDefault("table." + dataset.name(),
                                            dataset.defaultTable()));
                            foundTables.put(dataset, table);
                            found.put(dataset, sqlStrategy.availableFields(dataset, table));
                        } else {
                            found.put(dataset, importStrategy.availableFields(dataset));
                        }
                    }
                }
                SwingUtilities.invokeLater(() -> {
                    detecting = false;
                    setBusy(false);
                    progress.setIndeterminate(false);
                    detectedFields.clear();
                    detectedFields.putAll(found);
                    foundTables.forEach((dataset, table) -> {
                        JTextField tableField = tableNames.get(dataset);
                        if (tableField != null) tableField.setText(table);
                    });
                    buildMappingTabs();
                    dumpNotes.forEach(this::appendLog);
                    progress.setString(foundTables.isEmpty()
                            ? "Campi rilevati"
                            : "Tabelle e campi rilevati");
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    detecting = false;
                    setBusy(false);
                    progress.setIndeterminate(false);
                    progress.setString("Rilevamento non riuscito");
                    Ui.error(PannelloImportazione.this,
                            "Impossibile rilevare i campi: " + rootMessage(ex));
                });
            }
        });
    }

    private void buildMappingTabs() {
        mappingTabs.removeAll();
        mappingControls.clear();
        Source selectedSource = (Source) source.getSelectedItem();
        for (ImportDataset dataset : selectedDatasets()) {
            List<String> fields = detectedFields.getOrDefault(dataset, List.of());
            JPanel fieldsPanel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(3, 5, 3, 5);
            gbc.anchor = GridBagConstraints.WEST;
            Map<String, JComboBox<String>> controls = new LinkedHashMap<>();
            Map<String, String> invoicexMapping = Map.of();
            if (selectedSource == Source.INVOICEX) {
                try {
                    invoicexMapping = InvoicexImportStrategy.fixedMapping(dataset, fields);
                } catch (IllegalArgumentException ex) {
                    Ui.error(this, ex.getMessage());
                }
            }
            addMappingHeader(fieldsPanel, gbc);
            int row = 1;
            for (String target : dataset.fields()) {
                gbc.gridy = row;
                gbc.gridx = 0;
                gbc.weightx = 0.4;
                gbc.fill = GridBagConstraints.HORIZONTAL;
                fieldsPanel.add(new JLabel(target), gbc);
                gbc.gridx = 1;
                gbc.weightx = 0.6;
                JComboBox<String> choice = new JComboBox<>();
                choice.addItem("");
                fields.forEach(choice::addItem);
                String preset = selectedSource == Source.INVOICEX
                        ? invoicexMapping.get(target) : guessField(target, fields);
                if (selectedSource == Source.SQL || selectedSource == Source.DUMP) {
                    String detected = SqlSchemaAutoDetector.findField(dataset, target, fields);
                    if (!detected.isBlank()) preset = detected;
                }
                if (preset != null) choice.setSelectedItem(preset);
                choice.setEnabled(selectedSource != Source.INVOICEX);
                fieldsPanel.add(choice, gbc);
                controls.put(target, choice);
                row++;
            }
            mappingControls.put(dataset, controls);
            mappingTabs.addTab(dataset.label(), new JScrollPane(fieldsPanel));
        }
        mappingsPanel.revalidate();
        mappingsPanel.repaint();
    }

    private static void addMappingHeader(JPanel panel, GridBagConstraints gbc) {
        gbc.gridy = 0;
        gbc.gridx = 0;
        gbc.weightx = 0.4;
        panel.add(new JLabel("Campo Fatture PMI"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.6;
        panel.add(new JLabel("Campo sorgente"), gbc);
    }

    private static String guessField(String target, List<String> fields) {
        String normalized = (target.equals("external_id") ? "id"
                : target.replace("_external_id", "_id")).toLowerCase(java.util.Locale.ROOT);
        return fields.stream().filter(field -> field.equalsIgnoreCase(target)
                        || field.equalsIgnoreCase(normalized)
                        || field.replace("_", "").equalsIgnoreCase(normalized.replace("_", "")))
                .findFirst().orElse("");
    }

    private void beginImport() {
        if (controller.running() || detecting) return;
        Set<ImportDataset> datasets = Set.copyOf(selectedDatasets());
        if (datasets.isEmpty()) {
            Ui.info(this, "Selezionare almeno una categoria da importare.");
            return;
        }
        if (mappingControls.size() != datasets.size()) {
            Ui.info(this, "Rilevare e mappare i campi prima di avviare l'importazione.");
            return;
        }
        Map<ImportDataset, Map<String, String>> mappings = collectMappings(datasets);
        try {
            validateMappings(datasets, mappings);
            ImportService.Request request = new ImportService.Request(strategy(), connectionParams(),
                    datasets, mappings, (ImportService.DuplicatePolicy) duplicatePolicy.getSelectedItem());
            log.setText("");
            progress.setIndeterminate(true);
            progress.setString("Importazione in corso...");
            setBusy(true);
            controller.start(request, progress::setString, this::appendLog,
                    result -> {
                        setBusy(false);
                        progress.setIndeterminate(false);
                        progress.setString("Completata: " + result.imported() + " importati, "
                                + result.skipped() + " saltati");
                        appendLog(result.messages().getLast());
                        onImported.run();
                    },
                    error -> {
                        setBusy(false);
                        progress.setIndeterminate(false);
                        progress.setString("Importazione annullata");
                        Ui.error(this, "Importazione non completata; la transazione è stata annullata:\n"
                                + rootMessage(error));
                        appendLog("ERRORE: " + rootMessage(error));
                    });
        } catch (Exception ex) {
            setBusy(false);
            progress.setIndeterminate(false);
            Ui.error(this, "Dati di importazione non validi: " + rootMessage(ex));
        }
    }

    private final Runnable onImported;

    private Map<ImportDataset, Map<String, String>> collectMappings(Set<ImportDataset> datasets) {
        Map<ImportDataset, Map<String, String>> mappings = new EnumMap<>(ImportDataset.class);
        for (ImportDataset dataset : datasets) {
            Map<String, String> selectedMapping = new LinkedHashMap<>();
            mappingControls.getOrDefault(dataset, Map.of()).forEach((target, combo) -> {
                String selected = (String) combo.getSelectedItem();
                if ((selected == null || selected.isBlank())
                        && (source.getSelectedItem() == Source.SQL || source.getSelectedItem() == Source.DUMP)) {
                    selected = SqlSchemaAutoDetector.findField(dataset, target,
                            detectedFields.getOrDefault(dataset, List.of()));
                }
                selectedMapping.put(target, selected == null ? "" : selected);
            });
            Map<String, String> mapping = selectedMapping;
            if (source.getSelectedItem() == Source.INVOICEX) {
                mapping = InvoicexImportStrategy.fixedMapping(
                        dataset, detectedFields.getOrDefault(dataset, List.of()));
            }
            if (source.getSelectedItem() == Source.MONGO) {
                mapping.put("_collection", collectionNames.get(dataset).getText().trim());
            }
            mappings.put(dataset, Map.copyOf(mapping));
        }
        return Map.copyOf(mappings);
    }

    private void validateMappings(Set<ImportDataset> datasets,
                                  Map<ImportDataset, Map<String, String>> mappings) {
        for (ImportDataset dataset : datasets) {
            Map<String, String> map = mappings.get(dataset);
            for (String required : requiredFields(dataset)) {
                if (map.getOrDefault(required, "").isBlank()) {
                    throw new IllegalArgumentException("Mappare il campo obbligatorio "
                            + required + " per " + dataset.label() + ".");
                }
            }
            if (((Source) source.getSelectedItem()) == Source.TEXT) {
                Path file = Path.of(filePaths.get(dataset).getText());
                if (!java.nio.file.Files.isRegularFile(file)) {
                    throw new IllegalArgumentException("Selezionare un file valido per " + dataset.label() + ".");
                }
            }
        }
    }

    private static List<String> requiredFields(ImportDataset dataset) {
        return switch (dataset) {
            case CLIENTI, FORNITORI -> List.of("external_id", "ragione_sociale");
            case PRODOTTI -> List.of("external_id", "descrizione");
            case FATTURE_VENDITA -> List.of("external_id", "numero", "data", "cliente_external_id");
            case FATTURE_ACQUISTO -> List.of("external_id", "numero", "data", "fornitore_external_id");
            case RIGHE_VENDITA, RIGHE_ACQUISTO -> List.of("fattura_external_id", "descrizione");
            case DDT -> List.of("external_id", "numero", "data", "cliente_external_id");
            case RIGHE_DDT -> List.of("ddt_external_id", "descrizione");
            case ORDINI -> List.of("external_id", "numero", "data", "cliente_external_id");
            case RIGHE_ORDINI -> List.of("documento_external_id", "descrizione");
        };
    }

    private Map<String, String> connectionParams() {
        Source selected = (Source) source.getSelectedItem();
        Map<String, String> params = new LinkedHashMap<>();
        if (selected == Source.DUMP) {
            if (dumpFile.getText().isBlank()) {
                throw new IllegalArgumentException("Selezionare il file dump .sql.");
            }
            params.put("engine", "sqlite");
            params.put("database", dumpFile.getText().trim());
            tableNames.forEach((dataset, field) -> params.put("table." + dataset.name(), field.getText().trim()));
            return Map.copyOf(params);
        }
        if (selected == Source.TEXT) {
            params.put("delimiter", switch ((String) delimiter.getSelectedItem()) {
                case "Virgola (,)" -> ",";
                case "Tabulazione" -> "\t";
                case "Larghezza fissa" -> "fixed";
                default -> ";";
            });
            params.put("widths", fixedWidths.getText().trim());
            filePaths.forEach((dataset, path) -> params.put("file." + dataset.name(), path.getText().trim()));
            return Map.copyOf(params);
        }
        params.put("host", host.getText().trim());
        params.put("database", database.getText().trim());
        params.put("username", username.getText().trim());
        params.put("password", new String(password.getPassword()));
        if (selected != Source.MONGO && selected != Source.COUCH) {
            params.put("engine", selected == Source.INVOICEX
                    ? sqlEngine.getSelectedItem().toString().toLowerCase(java.util.Locale.ROOT)
                    .replace("microsoft ", "").replace(" ", "")
                    : sqlEngine.getSelectedItem().toString().toLowerCase(java.util.Locale.ROOT)
                    .replace("microsoft ", "").replace(" ", ""));
        }
        if (selected == Source.MONGO) {
            params.put("engine", "mongodb");
            params.put("authDatabase", database.getText().trim());
            collectionNames.forEach((dataset, field) ->
                    params.put("collection." + dataset.name(), field.getText().trim()));
        } else if (selected == Source.COUCH) {
            params.put("engine", "couchdb");
            params.put("scheme", couchScheme.getSelectedItem().toString());
            collectionNames.forEach((dataset, field) ->
                    params.put("collection." + dataset.name(), field.getText().trim()));
        }
        if (!port.getText().isBlank()) params.put("port", port.getText().trim());
        tableNames.forEach((dataset, field) -> params.put("table." + dataset.name(), field.getText().trim()));
        return Map.copyOf(params);
    }

    private ImportStrategy strategy() {
        return switch ((Source) source.getSelectedItem()) {
            case TEXT -> new TxtImportStrategy();
            case SQL, DUMP -> new SqlImportStrategy();
            case MONGO, COUCH -> new NoSqlImportStrategy();
            case INVOICEX -> new InvoicexImportStrategy();
        };
    }

    private void appendLog(String message) {
        log.append(message + System.lineSeparator());
        log.setCaretPosition(log.getDocument().getLength());
    }

    private void setBusy(boolean busy) {
        start.setEnabled(!busy);
        detectFields.setEnabled(!busy);
        refreshButton.setEnabled(!busy);
        source.setEnabled(!busy);
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private static JPanel card(String title, JComponent content) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(5, 7, 7, 7)));
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    private static JPanel fieldWithLabel(String label, JTextField field) {
        JPanel panel = new JPanel(new BorderLayout(5, 0));
        panel.add(new JLabel(label), BorderLayout.WEST);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    private void addSourceField(GridBagConstraints constraints, JPanel targetPanel, int row,
                                String label, JComponent field) {
        JLabel fieldLabel = new JLabel(label);
        sourceLabels.put(field, fieldLabel);
        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.weightx = 0;
        constraints.fill = GridBagConstraints.NONE;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(4, 4, 4, 8);
        targetPanel.add(fieldLabel, constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(4, 4, 4, 4);
        targetPanel.add(field, constraints);
    }

    private void setSourceFieldVisible(JComponent field, boolean visible) {
        field.setVisible(visible);
        JLabel label = sourceLabels.get(field);
        if (label != null) label.setVisible(visible);
    }
}
