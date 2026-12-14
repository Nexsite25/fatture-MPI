package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ScadenzaFattura {
    private long id;
    private long fatturaId;
    private int numeroRata = 1;
    private LocalDate dataScadenza = LocalDate.now();
    private BigDecimal importo = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private LocalDateTime pagataIl;
    private String note = "";

    public ScadenzaFattura() {
    }

    public ScadenzaFattura(long id, long fatturaId, int numeroRata, LocalDate dataScadenza,
                           BigDecimal importo, LocalDateTime pagataIl, String note) {
        this.id = id;
        this.fatturaId = fatturaId;
        this.numeroRata = numeroRata;
        this.dataScadenza = dataScadenza;
        this.importo = importo == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : importo.setScale(2, RoundingMode.HALF_UP);
        this.pagataIl = pagataIl;
        this.note = note == null ? "" : note;
    }

    public boolean isPagata() {
        return pagataIl != null;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getFatturaId() { return fatturaId; }
    public void setFatturaId(long fatturaId) { this.fatturaId = fatturaId; }
    public int getNumeroRata() { return numeroRata; }
    public void setNumeroRata(int numeroRata) { this.numeroRata = numeroRata; }
    public LocalDate getDataScadenza() { return dataScadenza; }
    public void setDataScadenza(LocalDate dataScadenza) { this.dataScadenza = dataScadenza; }
    public BigDecimal getImporto() { return importo; }
    public void setImporto(BigDecimal importo) {
        this.importo = importo == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : importo.setScale(2, RoundingMode.HALF_UP);
    }
    public LocalDateTime getPagataIl() { return pagataIl; }
    public void setPagataIl(LocalDateTime pagataIl) { this.pagataIl = pagataIl; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note == null ? "" : note; }
}
