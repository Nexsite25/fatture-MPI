package com.pmi.fatture.service;

public final class DocumentBrandingHtml {
    private DocumentBrandingHtml() {
    }

    public static String start(DocumentAppearance appearance, String additionalCss) {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><style>"
                + appearance.styles() + additionalCss
                + "</style></head><body><div class=\"document-page\">";
    }

    public static String company(DocumentAppearance appearance, CompanyProfile company) {
        StringBuilder html = new StringBuilder();
        String logo = appearance.image(appearance.logoPath(), "Logo aziendale");
        if (!logo.isEmpty()) {
            html.append(appearance.element("logo", logo, "document-logo"));
        }
        String name = company.name();
        StringBuilder details = new StringBuilder("<strong>")
                .append(escape(name.isBlank() ? "Azienda" : name)).append("</strong>");
        appendLine(details, company.address());
        String location = company.postalCode() + " " + company.city();
        String province = company.province();
        if (!province.isBlank()) location += " (" + province + ")";
        appendLine(details, location.trim());
        if (!company.vatNumber().isBlank()) appendLine(details, "Partita IVA: " + company.vatNumber());
        appendLine(details, company.email());
        appendLine(details, company.phone());
        html.append(appearance.element("company", details.toString(), "document-company"));
        return html.toString();
    }

    public static String signature(DocumentAppearance appearance, CompanyProfile company) {
        String image = appearance.image(appearance.signaturePath(), "Firma grafica");
        if (image.isEmpty()) return "";
        return appearance.element("signature", image + "<div>" + escape(company.name()) + "</div>",
                "document-signature");
    }

    public static String footer(DocumentAppearance appearance, CompanyProfile company) {
        StringBuilder details = new StringBuilder();
        appendLine(details, company.name());
        if (!company.vatNumber().isBlank()) appendLine(details, "Partita IVA: " + company.vatNumber());
        if (!company.email().isBlank()) appendLine(details, company.email());
        return appearance.element("footer", details.toString(), "document-footer");
    }

    public static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static void appendLine(StringBuilder html, String value) {
        if (value != null && !value.isBlank()) html.append("<br/>").append(escape(value));
    }
}
