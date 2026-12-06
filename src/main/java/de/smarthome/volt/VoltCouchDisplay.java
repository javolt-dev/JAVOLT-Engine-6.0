package de.smarthome.volt;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class VoltCouchDisplay extends JFrame {
    private static final long serialVersionUID = 1L;

    public VoltCouchDisplay() {
        setTitle("Volt Couch Display");
        setSize(300, 200);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JButton switchButton = new JButton("Switch Mode");
        switchButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Hier kannst du den Umschaltzustand ändern
                System.out.println("Switch Mode Button clicked");
            }
        });

        add(switchButton);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            VoltCouchDisplay display = new VoltCouchDisplay();
            display.setVisible(true);
        });
    }
}