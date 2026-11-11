package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.service.ActivationService;

import javax.swing.*;
import java.awt.*;
import javax.swing.border.EmptyBorder;

/** Procedura di attivazione della licenza (online con fallback offline). */
public class ActivationDialog extends JDialog {

    private final JTextField txtKey = new JTextField(20);
    private final JLabel lblStato = new JLabel(" ");
    private boolean activated = false;

    public ActivationDialog(Window owner) {
        super(owner, "Attivazione licenza", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);

        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBorder(new EmptyBorder(16, 18, 16, 18));

        JLabel intro = new JLabel("<html><b>Attivazione del prodotto</b><br><br>"
                + "L'attivazione online richiede una connessione a Internet<br>"
                + "e contatta: " + AppConfig.activationUrl() + "<br><br>"
                + "Per provare il software senza server di licenze è possibile usare<br>"
                + "una chiave dimostrativa (formato <b>DEMO-XXXX</b>) con l'attivazione offline.</html>");
        p.add(intro, BorderLayout.NORTH);

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Chiave di licenza: "));
        form.add(txtKey);
        p.add(form, BorderLayout.CENTER);

        JButton bOnline = new JButton("Attiva online");
        Ui.stylePrimary(bOnline);
        JButton bOffline = new JButton("Attiva offline (DEMO)");
        JButton bEsci = new JButton("Esci");
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(bEsci);
        pulsanti.add(bOffline);
        pulsanti.add(bOnline);

        bEsci.addActionListener(e -> dispose());
        bOnline.addActionListener(e -> esegui(ActivationService.attivaOnline(txtKey.getText())));
        bOffline.addActionListener(e -> esegui(ActivationService.attivaOffline(txtKey.getText())));

        JPanel sud = new JPanel(new BorderLayout());
        sud.add(lblStato, BorderLayout.CENTER);
        sud.add(pulsanti, BorderLayout.EAST);
        p.add(sud, BorderLayout.SOUTH);

        getContentPane().add(p);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(bOnline);
    }

    private void esegui(ActivationService.Risultato r) {
        if (r.esito() == ActivationService.Esito.OK) {
            activated = true;
            JOptionPane.showMessageDialog(this, r.messaggio(), "Attivazione", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } else {
            lblStato.setForeground(new Color(180, 30, 30));
            lblStato.setText("<html>" + r.messaggio().replace("\n", "<br>") + "</html>");
        }
    }

    public boolean isActivated() {
        return activated;
    }
}
