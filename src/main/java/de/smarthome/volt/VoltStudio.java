package de.smarthome.volt;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

public class VoltStudio extends JFrame {
    private static final StringBuilder CHAT = new StringBuilder();
    private int pikaX = 40;
    private int pikaDir = 3;
    private boolean busy = false;

    public VoltStudio() {
        setTitle("VOLT-STUDIO // CYBERPUNK COCKPIT & PICHU-BRIDGE");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setSize(1600, 950);
        getContentPane().setBackground(new Color(10, 11, 16));
        setLayout(new BorderLayout(6, 6));

        DefaultListModel<String> fileModel = new DefaultListModel<>();
        refreshFiles(fileModel);
        JList<String> fileList = new JList<>(fileModel);
        fileList.setBackground(new Color(14, 16, 24));
        fileList.setForeground(new Color(0, 240, 255));
        fileList.setFont(new Font("Consolas", Font.PLAIN, 13));

        JTextArea statusBox = new JTextArea("PICHU & SYSTEM-RADAR:\n- Hardware: Ryzen 5 9600X + RX 9060 XT\n- Modi: VIDEO (Ambilight) | MUSIC | IDLE\n- Sandbox-Vollschutz: AKTIV (playground)");
        statusBox.setEditable(false);
        statusBox.setBackground(new Color(18, 10, 32));
        statusBox.setForeground(new Color(252, 238, 9));
        statusBox.setFont(new Font("Consolas", Font.PLAIN, 12));
        statusBox.setLineWrap(true);
        statusBox.setWrapStyleWord(true);

        JSplitPane leftSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(fileList), new JScrollPane(statusBox));
        leftSplit.setDividerLocation(520);
        leftSplit.setPreferredSize(new Dimension(280, 800));

        JTextArea editor = new JTextArea("// Waehle links eine Java-25-Klasse aus volt_engine\\src...");
        editor.setBackground(new Color(8, 10, 15));
        editor.setForeground(new Color(230, 235, 245));
        editor.setCaretColor(Color.CYAN);
        editor.setFont(new Font("Consolas", Font.PLAIN, 14));

        fileList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && fileList.getSelectedValue() != null) {
                try {
                    Path p = Path.of("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt", fileList.getSelectedValue());
                    editor.setText(Files.readString(p, StandardCharsets.UTF_8));
                    editor.setCaretPosition(0);
                } catch (Exception ignored) {}
            }
        });
        JTextArea chatOut = new JTextArea("VOLT-PARTNER BEREIT! (ENTER = Chat | 'go' = Sandbox-Build | 'neu' = Reset):\n\n");
        chatOut.setEditable(false);
        chatOut.setBackground(new Color(7, 8, 13));
        chatOut.setForeground(new Color(57, 255, 20));
        chatOut.setFont(new Font("Consolas", Font.PLAIN, 13));
        chatOut.setLineWrap(true);
        chatOut.setWrapStyleWord(true);

        JTextArea chatIn = new JTextArea(3, 30);
        chatIn.setBackground(new Color(16, 20, 30));
        chatIn.setForeground(Color.WHITE);
        chatIn.setCaretColor(Color.YELLOW);
        chatIn.setFont(new Font("Consolas", Font.PLAIN, 13));

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(chatOut), new JScrollPane(chatIn));
        rightSplit.setDividerLocation(640);
        rightSplit.setPreferredSize(new Dimension(480, 800));

        chatIn.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER && !e.isShiftDown()) {
                    e.consume();
                    String msg = chatIn.getText().trim();
                    if (msg.isEmpty()) return;
                    chatIn.setText("");
                    if (msg.equalsIgnoreCase("neu")) { CHAT.setLength(0); chatOut.setText("Neues Thema!\n\n"); return; }
                    if (CHAT.length() > 3000) CHAT.delete(0, CHAT.length() - 2500);
                    boolean go = msg.toLowerCase().matches(".*\\b(go|bau das|mach das|klopp rein)\\b.*");
                    CHAT.append("DU (Antworte immer auf Deutsch): ").append(msg).append("\n");
                    chatOut.append("DU: " + msg + "\n\n");
                    busy = true;
                    Thread.startVirtualThread(() -> {
                        try {
                            String json = "{\"coder\":\"VOLT\",\"apply\":" + go + ",\"max_tokens\":600,\"num_predict\":600,\"prompt\":\""
                                    + CHAT.toString().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"}";
                            HttpRequest req = HttpRequest.newBuilder().uri(URI.create("http://localhost:11435/api/coder"))
                                    .header("Content-Type", "application/json")
                                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build();
                            String resp = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
                            String audit = resp.replaceAll("(?s).*\"audit\":\"([^\"]+)\".*", "$1");
                            String out = resp.replaceAll("(?s).*\"output\":\"(.*)\"\\}$", "$1")
                                             .replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
                            CHAT.append("PARTNER: ").append(out).append("\n\n");
                            String extra = "";
                            if (go && audit.startsWith("SANDBOX_PASSED")) {
                                List<String> srcs = Files.walk(Path.of("F:\\SmartHome\\volt_engine\\src"))
                                        .filter(p -> p.toString().endsWith(".java")).map(Path::toString).toList();
                                var cmd = new java.util.ArrayList<>(List.of("F:\\SmartHome\\volt_engine\\jdk\\bin\\javac.exe",
                                        "-encoding", "UTF-8", "--add-modules", "jdk.incubator.vector", "-d", "F:\\SmartHome\\volt_engine\\bin"));
                                cmd.addAll(srcs);
                                int exit = new ProcessBuilder(cmd).redirectErrorStream(true).start().waitFor();
                                extra = exit == 0 ? "\n[BUILD OK | " + VoltHygieneGuard.cleanAndVerify() + "]" : "\n[BUILD FEHLER]";
                            }
                            final String res = (go ? "[" + audit + "]" + extra + "\n" : "") + "PARTNER: " + out + "\n\n";
                            SwingUtilities.invokeLater(() -> {
                                chatOut.append(res);
                                chatOut.setCaretPosition(chatOut.getDocument().getLength());
                                refreshFiles(fileModel);
                                busy = false;
                            });
                        } catch (Exception ex) {
                            SwingUtilities.invokeLater(() -> { chatOut.append("Fehler: " + ex.getMessage() + "\n\n"); busy = false; });
                        }
                    });
                }
            }
        });

        JPanel pikaBar = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setColor(new Color(14, 10, 26));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(busy ? new Color(255, 220, 0) : new Color(0, 240, 255));
                g2.drawLine(0, 0, getWidth(), 0);
                int y = 14 + (Math.abs(pikaX / 8) % 2) * 2;
                g2.setColor(new Color(252, 230, 20));
                g2.fillRoundRect(pikaX, y + 8, 28, 22, 8, 8);
                g2.fillRect(pikaX + 3, y, 5, 10);
                g2.fillRect(pikaX + 19, y, 5, 10);
                g2.setColor(Color.BLACK);
                g2.fillRect(pikaX + 3, y, 5, 3);
                g2.fillRect(pikaX + 19, y, 5, 3);
                g2.fillRect(pikaX + 7, y + 13, 3, 3);
                g2.fillRect(pikaX + 17, y + 13, 3, 3);
                g2.setColor(new Color(235, 45, 55));
                g2.fillOval(pikaX + 3, y + 17, 5, 5);
                g2.fillOval(pikaX + 19, y + 17, 5, 5);
                g2.setColor(busy ? Color.YELLOW : new Color(0, 240, 255));
                g2.setFont(new Font("Consolas", Font.BOLD, 13));
                g2.drawString(busy ? "PIKACHU SPRINTET: SANDBOX-ENGINE ARBEITET..." : "PIKACHU ONLINE // PORT 11435 + SANDBOX BEREIT", pikaX + 44, 32);
            }
        };
        pikaBar.setPreferredSize(new Dimension(1600, 50));
        new Timer(40, e -> { pikaX += busy ? pikaDir * 2 : pikaDir; if (pikaX > 900 || pikaX < 20) pikaDir = -pikaDir; pikaBar.repaint(); }).start();

        JSplitPane centerSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(editor), rightSplit);
        centerSplit.setResizeWeight(0.6);
        add(leftSplit, BorderLayout.WEST);
        add(centerSplit, BorderLayout.CENTER);
        add(pikaBar, BorderLayout.SOUTH);
    }

    private static void refreshFiles(DefaultListModel<String> model) {
        try {
            model.clear();
            Files.list(Path.of("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt"))
                 .filter(p -> p.toString().endsWith(".java")).map(p -> p.getFileName().toString()).sorted().forEach(model::addElement);
        } catch (Exception ignored) {}
    }

    public static void main(String[] args) {
 try { Class.forName("de.smarthome.volt.VoltFullAutoPilot"); Class.forName("de.smarthome.volt.VoltBigChat"); } catch (Throwable ignored) {} SwingUtilities.invokeLater(() -> new VoltStudio().setVisible(true)); }
}






