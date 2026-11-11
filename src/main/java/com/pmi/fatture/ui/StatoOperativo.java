package com.pmi.fatture.ui;

import java.awt.Color;
import java.time.LocalDate;

public final class StatoOperativo {
    public static final Color PAGATA = new Color(36, 138, 61);
    public static final Color IN_SCADENZA = new Color(196, 112, 0);
    public static final Color SCADUTA = new Color(215, 0, 21);
    public static final Color EMESSA = new Color(0, 122, 255);

    private StatoOperativo() {
    }

    public static String etichetta(boolean pagata, LocalDate scadenza, LocalDate oggi) {
        if (pagata) return "Pagata";
        if (scadenza == null) return "Emessa";
        if (scadenza.isBefore(oggi)) return "Scaduta";
        if (!scadenza.isAfter(oggi.plusDays(7))) return "In scadenza";
        return "Emessa";
    }

    public static Color colore(String etichetta) {
        return switch (etichetta) {
            case "Pagata" -> PAGATA;
            case "In scadenza" -> IN_SCADENZA;
            case "Scaduta" -> SCADUTA;
            case "Emessa", "Da pagare" -> EMESSA;
            default -> null;
        };
    }
}
