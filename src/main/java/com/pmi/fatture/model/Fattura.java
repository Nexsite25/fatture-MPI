package com.pmi.fatture.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Fattura {

    public static final String EMESSA = "EMESSA";
    public static final String PAGATA = "PAGATA";

    public static final String FE_BOZZA = "BOZZA";
    public static final String FE_PRONTA = "PRONTA";
    public static final String FE_INVIATA = "INVIATA";
    public static final String FE_ACCETTATA = "ACCETTATA";
    public static final String FE_RIFIUTATA = "RIFIUTATA";

    private long id;
    private int numero;
    private int anno;
    private LocalDate data = LocalDate.now();
    private LocalDate dataScadenza;
    private LocalDateTime emessaIl;
    private LocalDateTime pagataIl;
    private long clienteId;
    private String clienteDenominazione = "";
    private String clienteEmail = "";
    private String clienteIndirizzo = "";
    private String clienteCap = "";
    private String clienteCitta = "";
    private String clienteProvincia = "";
    private String clientePiva = "";
    private String clienteCf = "";
    private String clienteTelefono = "";
    private String stato = EMESSA;
    private String statoFe = FE_BOZZA;
    private String feMessaggio = "";
    private String pagamento = "";
    private String note = "";
    private String oggetto = "";
    private final List<RigaFattura> righe = new ArrayList<>();
    private final List<ScadenzaFattura> scadenze = new ArrayList<>();

    // Totali precalcolati (usati nell'elenco fatture, dove le righe non sono caricate)
    private BigDecimal imponibileCache;
    private BigDecimal ivaCache;

    public BigDecimal imponibile() {
        if (righe.isEmpty() && imponibileCache != null) return imponibileCache;
        BigDecimal t = BigDecimal.ZERO;
        for (RigaFattura r : righe) t = t.add(r.imponibileRiga());
        return t;
    }

    public BigDecimal iva() {
        if (righe.isEmpty() && ivaCache != null) return ivaCache;
        BigDecimal t = BigDecimal.ZERO;
        for (RigaFattura r : righe) t = t.add(r.ivaRiga());
        return t;
    }

    public BigDecimal totale() {
        return imponibile().add(iva());
    }

    public String numeroFormattato() {
        return formattaNumero(anno, numero);
    }

    public static String formattaNumero(int anno, int numero) {
        String progressivo = numero < 10
                ? String.format("%02d", numero)
                : String.format("%03d", numero);
        return "FT-" + anno + "-" + progressivo;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public int getNumero() { return numero; }
    public void setNumero(int numero) { this.numero = numero; }
    public int getAnno() { return anno; }
    public void setAnno(int anno) { this.anno = anno; }
    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }
    public LocalDate getDataScadenza() { return dataScadenza; }
    public void setDataScadenza(LocalDate dataScadenza) { this.dataScadenza = dataScadenza; }
    public LocalDateTime getEmessaIl() { return emessaIl; }
    public void setEmessaIl(LocalDateTime emessaIl) { this.emessaIl = emessaIl; }
    public LocalDateTime getPagataIl() { return pagataIl; }
    public void setPagataIl(LocalDateTime pagataIl) { this.pagataIl = pagataIl; }
    public long getClienteId() { return clienteId; }
    public void setClienteId(long clienteId) { this.clienteId = clienteId; }
    public String getClienteDenominazione() { return clienteDenominazione; }
    public void setClienteDenominazione(String clienteDenominazione) { this.clienteDenominazione = clienteDenominazione; }
    public String getClienteEmail() { return clienteEmail; }
    public void setClienteEmail(String clienteEmail) { this.clienteEmail = clienteEmail; }
    public String getClienteIndirizzo() { return clienteIndirizzo; }
    public void setClienteIndirizzo(String clienteIndirizzo) { this.clienteIndirizzo = clienteIndirizzo; }
    public String getClienteCap() { return clienteCap; }
    public void setClienteCap(String clienteCap) { this.clienteCap = clienteCap; }
    public String getClienteCitta() { return clienteCitta; }
    public void setClienteCitta(String clienteCitta) { this.clienteCitta = clienteCitta; }
    public String getClienteProvincia() { return clienteProvincia; }
    public void setClienteProvincia(String clienteProvincia) { this.clienteProvincia = clienteProvincia; }
    public String getClientePiva() { return clientePiva; }
    public void setClientePiva(String clientePiva) { this.clientePiva = clientePiva; }
    public String getClienteCf() { return clienteCf; }
    public void setClienteCf(String clienteCf) { this.clienteCf = clienteCf; }
    public String getClienteTelefono() { return clienteTelefono; }
    public void setClienteTelefono(String clienteTelefono) { this.clienteTelefono = clienteTelefono; }
    public String getStato() { return stato; }
    public void setStato(String stato) { this.stato = stato; }
    public String getStatoFe() { return statoFe; }
    public void setStatoFe(String statoFe) { this.statoFe = statoFe == null || statoFe.isBlank() ? FE_BOZZA : statoFe; }
    public String getFeMessaggio() { return feMessaggio; }
    public void setFeMessaggio(String feMessaggio) { this.feMessaggio = feMessaggio == null ? "" : feMessaggio; }
    public String getPagamento() { return pagamento; }
    public void setPagamento(String pagamento) { this.pagamento = pagamento; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getOggetto() { return oggetto; }
    public void setOggetto(String oggetto) { this.oggetto = oggetto == null ? "" : oggetto; }
    public List<RigaFattura> getRighe() { return righe; }
    @JsonProperty("installments")
    public List<ScadenzaFattura> getScadenze() { return scadenze; }

    @JsonProperty("installments")
    public void setScadenze(List<ScadenzaFattura> values) {
        scadenze.clear();
        if (values != null) scadenze.addAll(values);
    }

    public void setImponibileCache(BigDecimal v) { this.imponibileCache = v; }
    public void setIvaCache(BigDecimal v) { this.ivaCache = v; }
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public BigDecimal getImponibile() { return imponibile(); }
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public BigDecimal getIva() { return iva(); }
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public BigDecimal getTotale() { return totale(); }
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String getNumeroFormattato() { return numeroFormattato(); }
}
