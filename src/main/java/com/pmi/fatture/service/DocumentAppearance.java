package com.pmi.fatture.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pmi.fatture.db.ImpostazioniDao;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record DocumentAppearance(String font, String primaryColor, String accentColor,
                                 int pageMargin, List<Element> elements,
                                 String logoPath, String signaturePath) {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> FONTS = Set.of(
            "Arial", "Helvetica", "Inter", "Roboto", "Source Sans Pro", "Noto Sans",
            "IBM Plex Sans", "Lato", "Georgia", "Serif", "Monospaced");
    private static final String DEFAULT_PRIMARY = "#202938";
    private static final String DEFAULT_ACCENT = "#315A91";
    private static final int STYLE_CACHE_LIMIT = 32;
    private static final int PAGE_WIDTH_MM = 210;
    private static final int PAGE_HEIGHT_MM = 297;
    private static final Set<String> REQUIRED_ELEMENTS = Set.of(
            "logo", "company", "title", "meta", "party", "notes", "items",
            "payment", "totals", "footer", "signature");
    private static final Map<StyleKey, String> STYLE_CACHE =
            new LinkedHashMap<>(STYLE_CACHE_LIMIT, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<StyleKey, String> eldest) {
                    return size() > STYLE_CACHE_LIMIT;
                }
            };

    private record StyleKey(String font, String primaryColor, String accentColor,
                            int pageMargin, List<Element> elements) {
    }

    public record Element(String id, String label, int x, int y, int width, int height) {
        public Element {
            if (id == null || !id.matches("[a-z-]+") || label == null
                    || x < 0 || y < 0 || width < 10 || height < 5
                    || width > PAGE_WIDTH_MM || height > PAGE_HEIGHT_MM
                    || x > PAGE_WIDTH_MM - width || y > PAGE_HEIGHT_MM - height) {
                throw new IllegalArgumentException("Posizione o dimensioni di un elemento non valide.");
            }
        }

        public Element moveResize(int x, int y, int width, int height) {
            return new Element(id, label, x, y, width, height);
        }
    }

    public DocumentAppearance {
        if (font == null || !FONTS.contains(font)) {
            throw new IllegalArgumentException("Selezionare un font supportato.");
        }
        if (!validColor(primaryColor) || !validColor(accentColor)) {
            throw new IllegalArgumentException("I colori devono essere nel formato esadecimale #RRGGBB.");
        }
        if (pageMargin < 5 || pageMargin > 30) {
            throw new IllegalArgumentException("I margini devono essere compresi tra 5 e 30 mm.");
        }
        elements = List.copyOf(elements);
        if (elements.stream().map(Element::id).distinct().count() != elements.size()) {
            throw new IllegalArgumentException("Il layout contiene elementi duplicati.");
        }
        if (!elements.stream().map(Element::id).collect(java.util.stream.Collectors.toSet())
                .equals(REQUIRED_ELEMENTS)) {
            throw new IllegalArgumentException("Il layout deve contenere tutti gli elementi del documento.");
        }
        logoPath = logoPath == null ? "" : logoPath;
        signaturePath = signaturePath == null ? "" : signaturePath;
    }

    public static DocumentAppearance defaults() {
        return new DocumentAppearance("Arial", DEFAULT_PRIMARY, DEFAULT_ACCENT, 15, List.of(
                new Element("logo", "Logo", 15, 12, 36, 24),
                new Element("company", "Azienda", 112, 12, 83, 34),
                new Element("title", "Titolo documento", 15, 52, 180, 14),
                new Element("meta", "Numero e date", 15, 70, 180, 18),
                new Element("party", "Cliente / fornitore", 15, 92, 180, 42),
                new Element("notes", "Note", 15, 140, 180, 20),
                new Element("items", "Righe documento", 15, 164, 180, 84),
                new Element("payment", "Pagamento", 15, 253, 92, 28),
                new Element("totals", "Totali", 112, 253, 83, 28),
                new Element("footer", "Piè di pagina", 15, 284, 180, 9),
                new Element("signature", "Firma grafica", 150, 267, 45, 15)
        ), "", "");
    }

    public static DocumentAppearance load() {
        return parse(
                ImpostazioniDao.get("documenti.font", "Arial"),
                ImpostazioniDao.get("documenti.colore_primario", DEFAULT_PRIMARY),
                ImpostazioniDao.get("documenti.colore_accento", DEFAULT_ACCENT),
                parseMargin(ImpostazioniDao.get("documenti.margine_mm", "15")),
                ImpostazioniDao.get("documenti.layout", ""),
                ImpostazioniDao.get("documenti.logo_path", ""),
                ImpostazioniDao.get("documenti.firma_path", ""));
    }

    public static DocumentAppearance parse(String font, String primaryColor, String accentColor,
                                           int pageMargin, String layoutJson,
                                           String logoPath, String signaturePath) {
        List<Element> layout = defaults().elements();
        if (layoutJson != null && !layoutJson.isBlank()) {
            try {
                var tree = JSON.readTree(layoutJson);
                if (tree == null || !tree.isArray()) {
                    throw new IllegalArgumentException("Il layout deve essere un elenco di elementi.");
                }
                layout = JSON.readValue(tree.traverse(),
                        JSON.getTypeFactory().constructCollectionType(List.class, Element.class));
            } catch (IOException e) {
                throw new IllegalArgumentException("Il layout documenti salvato non è valido.", e);
            }
        }
        return new DocumentAppearance(font, primaryColor, accentColor, pageMargin,
                layout, logoPath, signaturePath);
    }

    public static List<String> supportedFonts() {
        return List.of("Arial", "Helvetica", "Inter", "Roboto", "Source Sans Pro",
                "Noto Sans", "IBM Plex Sans", "Lato", "Georgia", "Serif", "Monospaced");
    }

    public String layoutJson() {
        try {
            return JSON.writeValueAsString(elements);
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile serializzare il layout documenti.", e);
        }
    }

    public Element element(String id) {
        return elements.stream().filter(item -> item.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Elemento di layout mancante: " + id));
    }

    public String styles() {
        StyleKey key = new StyleKey(font, primaryColor, accentColor, pageMargin, elements);
        synchronized (STYLE_CACHE) {
            return STYLE_CACHE.computeIfAbsent(key, ignored -> createStyles());
        }
    }

    private String createStyles() {
        StringBuilder css = new StringBuilder("""
                @page{size:A4;margin:0}
                html,body{margin:0;padding:0}
                body{font-family:%s,sans-serif;color:%s;font-size:10pt}
                .document-page{position:relative;box-sizing:border-box;width:210mm;min-height:297mm;
                  padding:%dmm;page-break-after:always}
                .document-page:last-child{page-break-after:auto}
                .document-element{position:absolute;box-sizing:border-box;overflow:visible}
                .document-title{color:%s;font-size:22pt;font-weight:bold}
                .section{background:%s;color:#fff}
                .document-table th{background:%s;color:#fff}
                .document-header{border-bottom:2px solid %s}
                .document-logo img{max-width:100%%;max-height:100%%;object-fit:contain}
                .document-signature img{max-width:100%%;max-height:75%%;object-fit:contain}
                .document-company{text-align:right;line-height:1.45}
                """.formatted(cssFont(font), primaryColor, pageMargin, primaryColor,
                accentColor, accentColor, accentColor));
        for (Element element : elements) {
            css.append("#layout-").append(element.id()).append("{left:")
                    .append(element.x()).append("mm;top:").append(element.y()).append("mm;width:")
                    .append(element.width()).append("mm;height:").append(element.height()).append("mm;}");
        }
        return css.toString();
    }

    public String image(String path, String alt) {
        if (path == null || path.isBlank()) return "";
        try {
            Path image = Path.of(path);
            if (!Files.isRegularFile(image)) {
                throw new IllegalArgumentException("Immagine aziendale non trovata: " + image);
            }
            if (Files.size(image) > 5 * 1024 * 1024) {
                throw new IllegalArgumentException("L'immagine aziendale supera il limite di 5 MB.");
            }
            String name = image.getFileName().toString().toLowerCase();
            String mime = name.endsWith(".png") ? "image/png"
                    : name.endsWith(".jpg") || name.endsWith(".jpeg") ? "image/jpeg" : null;
            if (mime == null) throw new IllegalArgumentException("Formato immagine aziendale non supportato.");
            String data = Base64.getEncoder().encodeToString(Files.readAllBytes(image));
            return "<img alt=\"" + escape(alt) + "\" src=\"data:" + mime + ";base64," + data + "\"/>";
        } catch (IOException e) {
            throw new IllegalStateException("Impossibile leggere l'immagine aziendale: " + e.getMessage(), e);
        }
    }

    public String element(String id, String content, String extraClass) {
        return "<div id=\"layout-" + id + "\" class=\"document-element " + extraClass + "\">"
                + content + "</div>";
    }

    private static String cssFont(String font) {
        return "'" + font.replace("'", "") + "'";
    }

    private static int parseMargin(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Margine PDF non valido.", e);
        }
    }

    private static boolean validColor(String value) {
        return value != null && value.matches("#[0-9A-Fa-f]{6}");
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("\"", "&quot;")
                .replace("<", "&lt;").replace(">", "&gt;");
    }
}
