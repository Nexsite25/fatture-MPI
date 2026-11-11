package com.pmi.fatture.ui;

import com.pmi.fatture.db.ImpostazioniDao;
import com.pmi.fatture.service.DocumentAppearance;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class DocumentLayoutEditorDialog extends JDialog {
    private static final double SCALE = 2.15;
    private final JComboBox<String> font = new JComboBox<>(
            DocumentAppearance.supportedFonts().toArray(String[]::new));
    private final JTextField primaryColor = new JTextField(8);
    private final JTextField accentColor = new JTextField(8);
    private final JSpinner margin = new JSpinner(new SpinnerNumberModel(15, 5, 30, 1));
    private final LayoutCanvas canvas;

    DocumentLayoutEditorDialog(Window owner, DocumentAppearance appearance) {
        super(owner, "Editor visuale layout documenti", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        font.setSelectedItem(appearance.font());
        primaryColor.setText(appearance.primaryColor());
        accentColor.setText(appearance.accentColor());
        margin.setValue(appearance.pageMargin());
        canvas = new LayoutCanvas(appearance);
        font.addActionListener(event -> updateCanvasStyle());
        DocumentListener colorListener = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateCanvasStyle(); }
            @Override public void removeUpdate(DocumentEvent event) { updateCanvasStyle(); }
            @Override public void changedUpdate(DocumentEvent event) { updateCanvasStyle(); }
        };
        primaryColor.getDocument().addDocumentListener(colorListener);
        accentColor.getDocument().addDocumentListener(colorListener);
        margin.addChangeListener(event -> canvas.setMargin((Integer) margin.getValue()));

        JPanel controls = new JPanel();
        controls.setBorder(new EmptyBorder(12, 14, 12, 14));
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(new JLabel("Aspetto condiviso"));
        controls.add(Box.createVerticalStrut(12));
        controls.add(new JLabel("Font"));
        controls.add(font);
        controls.add(Box.createVerticalStrut(12));
        controls.add(colorControl("Colore principale", primaryColor));
        controls.add(Box.createVerticalStrut(8));
        controls.add(colorControl("Colore intestazioni", accentColor));
        controls.add(Box.createVerticalStrut(12));
        controls.add(new JLabel("Margine pagina (mm)"));
        controls.add(margin);
        controls.add(Box.createVerticalStrut(18));
        controls.add(new JLabel("<html>Trascina un riquadro per spostarlo.<br>"
                + "Trascina l'angolo in basso a destra per ridimensionarlo.<br>"
                + "Layout applicato a tutti i documenti.</html>"));
        JButton reset = new JButton("Ripristina layout");
        Ui.styleSecondary(reset);
        reset.addActionListener(event -> canvas.setElements(DocumentAppearance.defaults().elements()));
        controls.add(Box.createVerticalStrut(18));
        controls.add(reset);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton cancel = new JButton("Annulla");
        JButton save = new JButton("Salva layout");
        Ui.styleSecondary(cancel);
        Ui.stylePrimary(save);
        cancel.addActionListener(event -> dispose());
        save.addActionListener(event -> save());
        actions.add(cancel);
        actions.add(save);

        add(new JScrollPane(controls), BorderLayout.WEST);
        JScrollPane canvasScroll = new JScrollPane(new LayoutCanvas.CanvasViewport(canvas));
        canvasScroll.getViewport().setBackground(new Color(229, 229, 234));
        add(canvasScroll, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        setSize(1040, 820);
        setLocationRelativeTo(owner);
    }

    private JPanel colorControl(String label, JTextField field) {
        JPanel panel = new JPanel(new BorderLayout(4, 3));
        panel.add(new JLabel(label), BorderLayout.NORTH);
        JButton choose = new JButton("Scegli…");
        Ui.styleSecondary(choose);
        choose.addActionListener(event -> {
            Color initial = parseColor(field.getText());
            Color selected = JColorChooser.showDialog(this, label, initial);
            if (selected != null) field.setText(String.format("#%02X%02X%02X",
                    selected.getRed(), selected.getGreen(), selected.getBlue()));
        });
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.add(field, BorderLayout.CENTER);
        row.add(choose, BorderLayout.EAST);
        panel.add(row, BorderLayout.CENTER);
        return panel;
    }

    private void save() {
        try {
            DocumentAppearance updated = new DocumentAppearance(
                    (String) font.getSelectedItem(), primaryColor.getText().trim(),
                    accentColor.getText().trim(), (Integer) margin.getValue(),
                    canvas.elements(), "", "");
            ImpostazioniDao.set("documenti.font", updated.font());
            ImpostazioniDao.set("documenti.colore_primario", updated.primaryColor());
            ImpostazioniDao.set("documenti.colore_accento", updated.accentColor());
            ImpostazioniDao.set("documenti.margine_mm", Integer.toString(updated.pageMargin()));
            ImpostazioniDao.set("documenti.layout", updated.layoutJson());
            Ui.info(this, "Layout condiviso salvato per fatture, preventivi, ordini e DDT.");
            dispose();
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void updateCanvasStyle() {
        if (canvas == null) return;
        canvas.setStyle((String) font.getSelectedItem(),
                parseColor(primaryColor.getText()), parseColor(accentColor.getText()));
    }

    private static Color parseColor(String value) {
        try {
            return Color.decode(value);
        } catch (RuntimeException ignored) {
            return Color.WHITE;
        }
    }

    private static final class LayoutCanvas extends JPanel {
        private List<DocumentAppearance.Element> elements;
        private int selected = -1;
        private Point last;
        private boolean resizing;
        private String fontName = "Arial";
        private Color primary = new Color(32, 41, 56);
        private Color accent = new Color(49, 90, 145);
        private int margin = 15;
        private final BufferedImage logo;

        private LayoutCanvas(DocumentAppearance appearance) {
            fontName = appearance.font();
            primary = parseColor(appearance.primaryColor());
            accent = parseColor(appearance.accentColor());
            margin = appearance.pageMargin();
            logo = loadLogo(appearance.logoPath());
            setBackground(new Color(229, 229, 234));
            setBorder(new EmptyBorder(24, 24, 24, 24));
            setPreferredSize(new Dimension((int) (210 * SCALE) + 48, (int) (297 * SCALE) + 48));
            elements = new ArrayList<>(appearance.elements());
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent event) {
                    int x = (int) ((event.getX() - 24) / SCALE);
                    int y = (int) ((event.getY() - 24) / SCALE);
                    selected = -1;
                    for (int i = elements.size() - 1; i >= 0; i--) {
                        DocumentAppearance.Element element = elements.get(i);
                        if (x >= element.x() && x <= element.x() + element.width()
                                && y >= element.y() && y <= element.y() + element.height()) {
                            selected = i;
                            break;
                        }
                    }
                    if (selected >= 0) {
                        DocumentAppearance.Element element = elements.get(selected);
                        resizing = x >= element.x() + element.width() - 5
                                && y >= element.y() + element.height() - 5;
                        last = event.getPoint();
                    }
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent event) {
                    last = null;
                }
            });
            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseDragged(MouseEvent event) {
                    if (last == null || selected < 0) return;
                    DocumentAppearance.Element element = elements.get(selected);
                    int dx = (int) Math.round((event.getX() - last.x) / SCALE);
                    int dy = (int) Math.round((event.getY() - last.y) / SCALE);
                    int x = element.x();
                    int y = element.y();
                    int width = element.width();
                    int height = element.height();
                    if (resizing) {
                        width = Math.max(10, Math.min(210 - x, width + dx));
                        height = Math.max(5, Math.min(297 - y, height + dy));
                    } else {
                        x = Math.max(0, Math.min(210 - width, x + dx));
                        y = Math.max(0, Math.min(297 - height, y + dy));
                    }
                    elements.set(selected, element.moveResize(x, y, width, height));
                    last = event.getPoint();
                    repaint();
                }
            });
        }

        private List<DocumentAppearance.Element> elements() {
            return List.copyOf(elements);
        }

        private void setElements(List<DocumentAppearance.Element> replacement) {
            elements = new ArrayList<>(replacement);
            selected = -1;
            repaint();
        }

        private void setStyle(String font, Color primaryColor, Color accentColor) {
            if (font != null) fontName = font;
            primary = primaryColor;
            accent = accentColor;
            repaint();
        }

        private void setMargin(int pageMargin) {
            margin = pageMargin;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(24, 24);
            g.scale(SCALE, SCALE);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 210, 297);
            g.setColor(new Color(210, 216, 224));
            g.drawRect(0, 0, 209, 296);
            g.setColor(new Color(185, 191, 201));
            g.setStroke(new BasicStroke(0.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    1f, new float[]{2f, 2f}, 0f));
            g.drawRect(margin, margin, 210 - margin * 2, 297 - margin * 2);
            g.setStroke(new BasicStroke());
            for (int i = 0; i < elements.size(); i++) {
                DocumentAppearance.Element element = elements.get(i);
                Color fill = accent;
                g.setColor(i == selected ? new Color(fill.getRed(), fill.getGreen(), fill.getBlue(), 65)
                        : new Color(fill.getRed(), fill.getGreen(), fill.getBlue(), 24));
                g.fillRect(element.x(), element.y(), element.width(), element.height());
                g.setColor(i == selected ? accent : new Color(112, 129, 151));
                g.drawRect(element.x(), element.y(), element.width(), element.height());
                if ("logo".equals(element.id()) && logo != null) {
                    double scale = Math.min((double) (element.width() - 4) / logo.getWidth(),
                            (double) (element.height() - 4) / logo.getHeight());
                    int width = Math.max(1, (int) Math.round(logo.getWidth() * scale));
                    int height = Math.max(1, (int) Math.round(logo.getHeight() * scale));
                    g.drawImage(logo, element.x() + (element.width() - width) / 2,
                            element.y() + (element.height() - height) / 2, width, height, null);
                }
                if (!("logo".equals(element.id()) && logo != null)) {
                    g.setFont(new Font(fontName, Font.BOLD, 4));
                    g.setColor(primary);
                    g.drawString(element.label(), element.x() + 2, element.y() + 6);
                }
                g.setFont(new Font(fontName, Font.PLAIN, 3));
                g.setColor(new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), 170));
                String preview = switch (element.id()) {
                    case "company" -> "Nome azienda · contatti";
                    case "title" -> "FATTURA / PREVENTIVO / DDT";
                    case "meta" -> "Numero · data · scadenza";
                    case "party" -> "Cliente o fornitore";
                    case "notes" -> "Note del documento";
                    case "items" -> "Descrizione     Quantità     Prezzo     IVA";
                    case "payment" -> "Modalità di pagamento · IBAN";
                    case "totals" -> "Imponibile · IVA · Totale";
                    case "footer" -> "Dicitura aziendale";
                    case "logo" -> "Logo";
                    case "signature" -> "Firma grafica";
                    default -> "";
                };
                if (!("logo".equals(element.id()) && logo != null)) {
                    g.drawString(preview, element.x() + 2, element.y() + 11);
                }
                if (i == selected) {
                    g.fillRect(element.x() + element.width() - 3, element.y() + element.height() - 3, 4, 4);
                }
            }
            g.dispose();
        }

        private static BufferedImage loadLogo(String path) {
            if (path == null || path.isBlank()) return null;
            try {
                return javax.imageio.ImageIO.read(Path.of(path).toFile());
            } catch (IOException | RuntimeException ex) {
                return null;
            }
        }

        private static final class CanvasViewport extends JPanel implements Scrollable {
            private final LayoutCanvas canvas;

            private CanvasViewport(LayoutCanvas canvas) {
                super(new GridBagLayout());
                this.canvas = canvas;
                setBackground(new Color(229, 229, 234));
                add(canvas);
            }

            @Override
            public Dimension getPreferredScrollableViewportSize() {
                return canvas.getPreferredSize();
            }

            @Override
            public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
                return 24;
            }

            @Override
            public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
                return Math.max(24, (orientation == SwingConstants.HORIZONTAL
                        ? visibleRect.width : visibleRect.height) - 24);
            }

            @Override
            public boolean getScrollableTracksViewportWidth() {
                return getParent() instanceof JViewport viewport
                        && viewport.getExtentSize().width >= canvas.getPreferredSize().width;
            }

            @Override
            public boolean getScrollableTracksViewportHeight() {
                return getParent() instanceof JViewport viewport
                        && viewport.getExtentSize().height >= canvas.getPreferredSize().height;
            }
        }
    }
}
