package com.pmi.fatture.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DocumentAppearanceTest {
    @TempDir
    Path directory;

    @Test
    void defaultLayoutCanBeSavedAndRestored() {
        DocumentAppearance original = DocumentAppearance.defaults();

        DocumentAppearance restored = DocumentAppearance.parse(original.font(),
                original.primaryColor(), original.accentColor(), original.pageMargin(),
                original.layoutJson(), "", "");

        assertEquals(original.elements(), restored.elements());
        assertTrue(restored.styles().contains("#layout-items{left:15mm;top:164mm"));
    }

    @Test
    void rejectsInvalidColorsAndOutOfPageElements() {
        assertThrows(IllegalArgumentException.class, () -> new DocumentAppearance(
                "Arial", "navy", "#315A91", 15, DocumentAppearance.defaults().elements(), "", ""));
        assertThrows(IllegalArgumentException.class, () -> new DocumentAppearance.Element(
                "items", "Righe", 200, 10, 20, 20));
    }

    @Test
    void onlyAllowsSupportedFonts() {
        assertThrows(IllegalArgumentException.class, () -> new DocumentAppearance(
                "Comic Sans", "#202938", "#315A91", 15, DocumentAppearance.defaults().elements(), "", ""));
    }

    @Test
    void embedsLocalLogoAndSignatureAndAppliesCompanyName() throws Exception {
        Path logo = directory.resolve("logo.png");
        Path signature = directory.resolve("signature.png");
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ImageIO.write(image, "png", logo.toFile());
        ImageIO.write(image, "png", signature.toFile());
        DocumentAppearance defaults = DocumentAppearance.defaults();
        DocumentAppearance appearance = new DocumentAppearance("Inter", "#123456", "#654321", 12,
                defaults.elements(), logo.toString(), signature.toString());
        CompanyProfile company = new CompanyProfile("Impresa Locale", "", "", "", "", "", "", "", "", "", "", "RF01", "IT");

        String branded = DocumentBrandingHtml.company(appearance, company)
                + DocumentBrandingHtml.signature(appearance, company);

        assertTrue(branded.contains("Impresa Locale"));
        assertTrue(branded.contains("data:image/png;base64,"));
        assertTrue(appearance.styles().contains("font-family:'Inter'"));
        assertTrue(appearance.styles().contains("background:#654321"));
    }

    @Test
    void rejectsLayoutsMissingRequiredElements() {
        String incomplete = """
                [{"id":"title","label":"Titolo","x":1,"y":1,"width":10,"height":5}]
                """;
        assertThrows(IllegalArgumentException.class, () -> DocumentAppearance.parse(
                "Arial", "#202938", "#315A91", 15, incomplete, "", ""));
    }
}
