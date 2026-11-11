package com.pmi.fatture.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Spiega le voci del programma e l'ordine con cui usarle. */
final class GuidaDialog extends JDialog {

    private record Voce(String titolo, String testo) {
        @Override public String toString() { return titolo; }
    }

    GuidaDialog(Window owner) {
        super(owner, "Come si usa", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        setLayout(new BorderLayout());

        Voce[] voci = {
                new Voce("Per iniziare", """
                        L'ordine più utile è questo.
                        1. Impostazioni: ragione sociale, partita IVA, logo e modalità di pagamento.
                        2. Server: collega il database e premi Connetti / Attiva.
                        3. Clienti e Prodotti: carica le anagrafiche e il catalogo.
                        4. Fatture: emetti il documento.

                        Le date si scrivono come gg/mm/aaaa. Nelle tabelle, il tasto di scelta rapida \
                        insieme a N crea un nuovo elemento, insieme a F mette il cursore nella ricerca, \
                        Invio apre la riga selezionata. Il clic destro sulla riga mostra le azioni \
                        disponibili, per esempio PDF, email e segna pagata."""),
                new Voce("Panoramica", """
                        Riassume l'attività: fatture aperte, incassato e numeri del periodo. \
                        Da qui si raggiunge anche l'importazione di un archivio esistente."""),
                new Voce("Reportistica", """
                        Mostra l'andamento mese per mese e la classifica dei clienti per fatturato \
                        e per giorni medi di incasso. Serve a leggere i risultati, non a modificare i documenti."""),
                new Voce("Clienti", """
                        Anagrafiche, recapiti e dati fiscali. Nuovo aggiunge un cliente, il doppio clic \
                        o Invio lo modifica, la ricerca filtra l'elenco. Un cliente va creato prima \
                        della fattura che lo cita."""),
                new Voce("Fornitori", """
                        Stessa logica dei clienti, usata per gli acquisti. Conserva ragione sociale, \
                        partita IVA e recapiti del fornitore."""),
                new Voce("Prodotti e servizi", """
                        Catalogo con descrizione, prezzo e aliquota. Quando compili una fattura puoi \
                        richiamare una voce del catalogo invece di riscriverla ogni volta."""),
                new Voce("Fatture", """
                        Emissione, incasso e scadenze. Nella nuova fattura indichi cliente, data, \
                        scadenza e righe. Una fattura già emessa non si modifica: usa Duplica per \
                        ripartire da una copia con la data di oggi.

                        Gli stati visibili sono Emessa, In scadenza (entro 7 giorni), Scaduta e Pagata. \
                        Sono etichette di lettura: in archivio restano solo Emessa e Pagata. \
                        Dal menu della riga puoi segnare pagata, riaprire, creare il PDF e inviare l'email. \
                        I filtri in alto restringono per periodo, stato e testo."""),
                new Voce("Acquisti", """
                        Fatture dei fornitori, con scadenza e stato di pagamento. Puoi registrare \
                        una fattura effettiva, un importo previsto o un ordine di lavoro. \
                        Segna pagata chiude la scadenza."""),
                new Voce("Preventivi / Ordini", """
                        Preventivi di vendita e ordini. Si creano, si duplicano e possono diventare \
                        il punto di partenza di una fattura."""),
                new Voce("DDT", """
                        Documenti di trasporto, sia di vendita sia di acquisto. Si compilano come \
                        gli altri documenti e si possono duplicare."""),
                new Voce("IVA e versamenti", """
                        Scegli anno e periodo, mensile o trimestrale. La tabella confronta l'IVA \
                        delle vendite con quella degli acquisti. I versamenti si registrano a mano, \
                        con data, importo e riferimento."""),
                new Voce("Importa DB", """
                        Porta dentro un archivio già esistente. Per un file .sql di phpMyAdmin o MariaDB \
                        scegli Dump SQL, indica il file, premi Rileva campi sorgente e poi Avvia importazione. \
                        Se mancano anagrafiche o testate, il programma le ricostruisce dalle righe. \
                        I documenti già presenti possono essere ignorati, così un secondo passaggio \
                        non li duplica."""),
                new Voce("Server", """
                        Elenco dei database. Aggiungi un profilo, poi Connetti / Attiva per usarlo \
                        senza chiudere il programma. L'app sul telefono parla con il servizio HTTPS \
                        di questo computer: il server deve essere avviato e il telefono collegato."""),
                new Voce("Impostazioni", """
                        Dati che compaiono sui documenti: ragione sociale, indirizzo, IBAN, logo e firma. \
                        Qui si impostano anche le aliquote IVA e il server di posta per inviare le fatture. \
                        Da questa sezione si avvia il servizio usato dal telefono."""),
                new Voce("App sul telefono", """
                        In basso trovi Home, Fatture, Clienti, Acquisti e Altro. Altro raccoglie \
                        reportistica, prodotti, fornitori, preventivi, DDT, registri IVA, Importa DB \
                        e Impostazioni. Importa DB invia il file .sql a questo computer, che deve \
                        essere acceso e raggiungibile. In modalità solo locale, senza server, \
                        l'importazione del dump non è disponibile.""")
        };

        JList<Voce> elenco = new JList<>(voci);
        elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Ui.styleList(elenco);
        elenco.setBackground(Ui.SIDEBAR);
        elenco.setBorder(new EmptyBorder(8, 8, 8, 8));
        elenco.setSelectedIndex(0);

        JTextArea testo = new JTextArea(voci[0].testo());
        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setFont(testo.getFont().deriveFont(14f));
        testo.setForeground(Ui.TEXT);
        testo.setBorder(new EmptyBorder(18, 20, 18, 20));
        testo.setBackground(Color.WHITE);
        elenco.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || elenco.getSelectedValue() == null) return;
            testo.setText(elenco.getSelectedValue().testo());
            testo.setCaretPosition(0);
        });

        JScrollPane elencoScroll = new JScrollPane(elenco);
        elencoScroll.setPreferredSize(new Dimension(220, 420));
        elencoScroll.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Ui.BORDER));
        JScrollPane testoScroll = new JScrollPane(testo);
        testoScroll.setBorder(null);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, elencoScroll, testoScroll);
        split.setDividerLocation(220);
        split.setDividerSize(1);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        JButton chiudi = new JButton("Chiudi");
        Ui.stylePrimary(chiudi);
        chiudi.addActionListener(e -> dispose());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        footer.setBackground(Ui.CANVAS);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER));
        footer.add(chiudi);
        add(footer, BorderLayout.SOUTH);

        setSize(760, 520);
        setMinimumSize(new Dimension(640, 420));
        setLocationRelativeTo(owner);
    }
}
