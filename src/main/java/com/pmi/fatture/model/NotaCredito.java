package com.pmi.fatture.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class NotaCredito {
    private long id;
    private int numero;
    private int anno;
    private LocalDate data;
    private String cliente = "";
    private String fatturaNumero = "";
    private String ddtNumero = "";
    private String causale = "";
    private String note = "";
    private final List<RigaDocumentoTrasporto> righe = new ArrayList<>();

    public String numeroFormattato() { return "NC-" + anno + "-" + String.format("%03d", numero); }
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public int getNumero() { return numero; }
    public void setNumero(int numero) { this.numero = numero; }
    public int getAnno() { return anno; }
    public void setAnno(int anno) { this.anno = anno; }
    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public String getFatturaNumero() { return fatturaNumero; }
    public void setFatturaNumero(String fatturaNumero) { this.fatturaNumero = fatturaNumero; }
    public String getDdtNumero() { return ddtNumero; }
    public void setDdtNumero(String ddtNumero) { this.ddtNumero = ddtNumero; }
    public String getCausale() { return causale; }
    public void setCausale(String causale) { this.causale = causale; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public List<RigaDocumentoTrasporto> getRighe() { return righe; }
}
