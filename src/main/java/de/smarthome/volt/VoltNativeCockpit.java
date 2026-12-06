package de.smarthome.volt;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.nio.file.Files;
import java.nio.file.Paths;

public class VoltNativeCockpit extends JFrame {
    private JTextArea ideaTextArea;
    private JButton switchButton;
    private JButton pipelineButton;

    public VoltNativeCockpit() {
        setTitle("Volt Native Cockpit");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        setLayout(new BorderLayout());

        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(Color.DARK_GRAY);
        buttonPanel.setLayout(new FlowLayout());

        switchButton = new JButton("OLLAMA-BACKUP");
        switchButton.addActionListener(new SwitchButtonListener());
        buttonPanel.add(switchButton);

        pipelineButton = new JButton("IN PIPELINE SCHIEBEN");
        pipelineButton.addActionListener(new PipelineButtonListener());
        buttonPanel.add(pipelineButton);

        add(buttonPanel, BorderLayout.NORTH);

        ideaTextArea = new JTextArea();
        ideaTextArea.setLineWrap(true);
        ideaTextArea.setWrapStyleWord(true);
        add(new JScrollPane(ideaTextArea), BorderLayout.CENTER);

        loadIdeas();
    }

    private void loadIdeas() {
        try {
            String content = new String(Files.readAllBytes(Paths.get("F:\\SmartHome\\volt_engine\\config\\ideen_pipeline.txt")));
            ideaTextArea.setText(content);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void saveIdeas() {
        try {
            Files.write(Paths.get("F:\\SmartHome\\volt_engine\\config\\ideen_pipeline.txt"), ideaTextArea.getText().getBytes());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private class SwitchButtonListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            String text = ideaTextArea.getSelectedText();
            if (text == null) {
                text = "Your idea here";
            }
            String result = VoltTransformerForward.generateNative(text, 32);
            JOptionPane.showMessageDialog(null, "Result: " + result);
        }
    }

    private class PipelineButtonListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            saveIdeas();
            JOptionPane.showMessageDialog(null, "Idee gespeichert!");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            VoltNativeCockpit cockpit = new VoltNativeCockpit();
            cockpit.setVisible(true);
        });
    }
}