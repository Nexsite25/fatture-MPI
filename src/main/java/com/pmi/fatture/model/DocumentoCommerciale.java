package com.pmi.fatture.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DocumentoCommerciale {
    public enum Categoria {
        PREVENTIVO, ORDINE
    }

    public enum Tipo {
        VENDITA, ACQUISTO
    }

    private long id;
    private Categoria categoria = Categoria.PREVENTIVO;
    private Tipo tipo = Tipo.VENDITA;
    private String serie = "";
    private int numero;
    private int anno;
    private LocalDate data = LocalDate.now();
    private LocalDate consegna;
    private LocalDate validoFinoAl;
    private long controparteId;
    private String controparte = "";
    private String oggetto = "";
    private String riferimento = "";
    private String stato = "BOZZA";
    private boolean evaso;
    private String note = "";
    private String conversione = "";
    private Long documentoConvertitoId;
    private boolean ddtCreato;
    private boolean fatturaVenditaCreata;
    private boolean fatturaFornitoreRegistrata;
    private int allegati;
    private BigDecimal imponibileCache;
    private final List<RigaDocumentoCommerciale> righe = new ArrayList<>();

    public BigDecimal imponibile() {
        if (righe.isEmpty() && imponibileCache != null) return imponibileCache;
        return righe.stream().map(RigaDocumentoCommerciale::imponibileRiga)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal iva() {
        return righe.stream().map(RigaDocumentoCommerciale::ivaRiga)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totale() {
        return imponibile().add(iva());
    }

    public String numeroFormattato() {
        return (serie.isBlank() ? "" : serie + "/") + anno + "/" + String.format("%03d", numero);
    }

    public boolean convertito() {
        return documentoConvertitoId != null || ddtCreato
                || fatturaVenditaCreata || fatturaFornitoreRegistrata;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }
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
    public LocalDate getConsegna() { return consegna; }
    public void setConsegna(LocalDate consegna) { this.consegna = consegna; }
    public LocalDate getValidoFinoAl() { return validoFinoAl; }
    public void setValidoFinoAl(LocalDate validoFinoAl) { this.validoFinoAl = validoFinoAl; }
    public long getControparteId() { return controparteId; }
    public void setControparteId(long controparteId) { this.controparteId = controparteId; }
    public String getControparte() { return controparte; }
    public void setControparte(String controparte) { this.controparte = controparte == null ? "" : controparte; }
    public String getOggetto() { return oggetto; }
    public void setOggetto(String oggetto) { this.oggetto = oggetto == null ? "" : oggetto; }
    public String getRiferimento() { return riferimento; }
    public void setRiferimento(String riferimento) { this.riferimento = riferimento == null ? "" : riferimento; }
    public String getStato() { return stato; }
    public void setStato(String stato) { this.stato = stato == null ? "" : stato; }
    public boolean isEvaso() { return evaso; }
    public void setEvaso(boolean evaso) { this.evaso = evaso; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note == null ? "" : note; }
    public String getConversione() { return conversione; }
    public void setConversione(String conversione) { this.conversione = conversione == null ? "" : conversione; }
    public Long getDocumentoConvertitoId() { return documentoConvertitoId; }
    public void setDocumentoConvertitoId(Long documentoConvertitoId) { this.documentoConvertitoId = documentoConvertitoId; }
    public boolean isDdtCreato() { return ddtCreato; }
    public void setDdtCreato(boolean ddtCreato) { this.ddtCreato = ddtCreato; }
    public boolean isFatturaVenditaCreata() { return fatturaVenditaCreata; }
    public void setFatturaVenditaCreata(boolean fatturaVenditaCreata) { this.fatturaVenditaCreata = fatturaVenditaCreata; }
    public boolean isFatturaFornitoreRegistrata() { return fatturaFornitoreRegistrata; }
    public void setFatturaFornitoreRegistrata(boolean fatturaFornitoreRegistrata) { this.fatturaFornitoreRegistrata = fatturaFornitoreRegistrata; }
    public int getAllegati() { return allegati; }
    public void setAllegati(int allegati) { this.allegati = allegati; }
    public void setImponibileCache(BigDecimal imponibileCache) { this.imponibileCache = imponibileCache; }
    public List<RigaDocumentoCommerciale> getRighe() { return righe; }
}
