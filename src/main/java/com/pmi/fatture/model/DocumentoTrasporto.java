package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DocumentoTrasporto {
    public enum Tipo {
        VENDITA, ACQUISTO
    }

    private long id;
    private Tipo tipo = Tipo.VENDITA;
    private String serie = "";
    private int numero;
    private int anno;
    private LocalDate data = LocalDate.now();
    private long controparteId;
    private String controparte = "";
    private String destinazioneMerce = "";
    private String causale = "";
    private String note = "";
    private Long fatturaId;
    private String fatturaNumero = "";
    private Long notaCreditoId;
    private String notaCreditoNumero = "";
    private int allegati;
    private BigDecimal imponibileCache;
    private final List<RigaDocumentoTrasporto> righe = new ArrayList<>();
    private final List<FatturaFornitore> fattureFornitore = new ArrayList<>();

    public BigDecimal imponibile() {
        if (righe.isEmpty() && imponibileCache != null) return imponibileCache;
        return righe.stream().map(RigaDocumentoTrasporto::imponibileRiga)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String numeroFormattato() {
        return (serie.isBlank() ? "" : serie + "/") + anno + "/" + String.format("%03d", numero);
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public Tipo getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo; }
    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie == null ? "" : serie.trim(); }
    public int getNumero() { return numero; }
    public void setNumero(int numero) { this.numero = numero; }
    public int getAnno() { return anno; }
    public void setAnno(int anno) { this.anno = anno; }
    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }
    public long getControparteId() { return controparteId; }
    public void setControparteId(long controparteId) { this.controparteId = controparteId; }
    public String getControparte() { return controparte; }
    public void setControparte(String controparte) { this.controparte = controparte == null ? "" : controparte; }
    public String getDestinazioneMerce() { return destinazioneMerce; }
    public void setDestinazioneMerce(String destinazioneMerce) {
        this.destinazioneMerce = destinazioneMerce == null ? "" : destinazioneMerce;
    }
    public String getCausale() { return causale; }
    public void setCausale(String causale) { this.causale = causale == null ? "" : causale; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note == null ? "" : note; }
    public Long getFatturaId() { return fatturaId; }
    public void setFatturaId(Long fatturaId) { this.fatturaId = fatturaId; }
    public String getFatturaNumero() { return fatturaNumero; }
    public void setFatturaNumero(String fatturaNumero) { this.fatturaNumero = fatturaNumero == null ? "" : fatturaNumero; }
    public Long getNotaCreditoId() { return notaCreditoId; }
    public void setNotaCreditoId(Long notaCreditoId) { this.notaCreditoId = notaCreditoId; }
    public String getNotaCreditoNumero() { return notaCreditoNumero; }
    public void setNotaCreditoNumero(String notaCreditoNumero) { this.notaCreditoNumero = notaCreditoNumero == null ? "" : notaCreditoNumero; }
    public int getAllegati() { return allegati; }
    public void setAllegati(int allegati) { this.allegati = allegati; }
    public void setImponibileCache(BigDecimal imponibileCache) { this.imponibileCache = imponibileCache; }
    public List<RigaDocumentoTrasporto> getRighe() { return righe; }
    public List<FatturaFornitore> getFattureFornitore() { return fattureFornitore; }
}
