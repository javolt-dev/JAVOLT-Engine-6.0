package de.smarthome.volt;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

public class VoltCoderGui {
    private static final StringBuilder CHAT = new StringBuilder();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("? VOLT-PARTNER // ENTER = BRAINSTORM | 'GO' = AUTO-BUILD");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setSize(1020, 720);
            f.getContentPane().setBackground(new Color(10, 11, 16));
            f.setLayout(new BorderLayout(8, 8));

            JTextArea chatArea = new JTextArea("? Einfach losschreiben & ENTER dr?cken (Brainstormen & Validieren).\n? Wenn du nichts mehr zu sagen hast: schreib einfach 'go' oder 'bau das' -> dann baut & startet er alles selbst!\n\n");
            chatArea.setBackground(new Color(7, 8, 13));
            chatArea.setForeground(new Color(57, 255, 20));
            chatArea.setFont(new Font("Consolas", Font.PLAIN, 14));
            chatArea.setLineWrap(true);
            chatArea.setWrapStyleWord(true);
            chatArea.setEditable(false);

            JTextArea inputArea = new JTextArea(3, 60);
            inputArea.setBackground(new Color(15, 18, 28));
            inputArea.setForeground(Color.WHITE);
            inputArea.setCaretColor(Color.CYAN);
            inputArea.setFont(new Font("Consolas", Font.PLAIN, 14));

            JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(chatArea), new JScrollPane(inputArea));
            split.setDividerLocation(580);

            Runnable sendAction = () -> {
                String msg = inputArea.getText().trim();
                if (msg.isEmpty()) return;
                inputArea.setText("");
                inputArea.setEnabled(false);

                String low = msg.toLowerCase();
                if (low.equals("neu") || low.equals("clear") || low.equals("reset")) {
                    CHAT.setLength(0);
                    chatArea.setText("?? Thema zur?ckgesetzt! Neue Idee reinschreiben & ENTER...\n\n");
                    inputArea.setEnabled(true);
                    inputArea.requestFocus();
                    return;
                }

                boolean buildTrigger = low.matches(".*\\b(go|bau das|mach das|umsetzen|klopp rein)\\b.*");
                String coder = buildTrigger ? "VoltJava" : "Brainstormer";
                CHAT.append("DU: ").append(msg).append("\n");
                chatArea.append("DU:\n" + msg + "\n\n" + (buildTrigger ? "?? Alles klar ? baue, pr?fe & starte automatisch...\n\n" : "?? Brainstorme & validiere...\n\n"));

                Thread.startVirtualThread(() -> {
                    try {
                        String promptText = buildTrigger
                                ? CHAT + "\nSetze genau das Besprochene jetzt als vollst?ndige Java-25-Klasse um (beginne mit // FILE: Dateiname.java)."
                                : CHAT.toString();
                        String escaped = promptText.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
                        String json = "{\"coder\":\"" + coder + "\",\"apply\":" + buildTrigger + ",\"max_tokens\":350,\"num_predict\":350,\"think\":false,\"options\":{\"num_ctx\":2048,\"num_predict\":350,\"temperature\":0.3},\"prompt\":\"" + escaped + "\"}";

                        HttpClient client = HttpClient.newHttpClient();
                        HttpRequest req = HttpRequest.newBuilder()
                                .uri(URI.create("http://localhost:11435/api/coder"))
                                .header("Content-Type", "application/json; charset=utf-8")
                                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                                .build();
                        String resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
                        String audit = resp.replaceAll("(?s).*\"audit\":\"([^\"]+)\".*", "$1");
                        String out = resp.replaceAll("(?s).*\"output\":\"(.*)\"\\}$", "$1")
                                         .replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
                        CHAT.append("PARTNER: ").append(out).append("\n\n");

                        String buildStatus = "";
                        if (buildTrigger && audit.startsWith("APPROVED_AND_WRITTEN")) {
                            List<String> javaFiles = Files.walk(Path.of("F:\\SmartHome\\volt_engine\\src"))
                                    .filter(p -> p.toString().endsWith(".java")).map(Path::toString).toList();
                            var cmd = new java.util.ArrayList<>(List.of("F:\\SmartHome\\volt_engine\\jdk\\bin\\javac.exe",
                                    "-encoding", "UTF-8", "--add-modules", "jdk.incubator.vector", "-d", "F:\\SmartHome\\volt_engine\\bin"));
                            cmd.addAll(javaFiles);
                            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
                            String log = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                            int exit = p.waitFor();
                            if (exit == 0) {
                                new ProcessBuilder("F:\\SmartHome\\volt_engine\\jdk\\bin\\javaw.exe",
                                        "--enable-native-access=ALL-UNNAMED", "--add-modules", "jdk.incubator.vector",
                                        "-cp", "F:\\SmartHome\\volt_engine\\bin", "de.smarthome.volt.VoltEngineMain").start();
                                buildStatus = "\n? AUTO-BUILD OK (0 Fehler) & VOLT-ENGINE frisch gestartet!";
                            } else {
                                VoltMemory.learn("Compiler-Fehler vermeiden: " + log.lines().findFirst().orElse("Syntaxfehler")); buildStatus = "\n? COMPILER-FEHLER (in lessons_learned.txt gespeichert!):\n" + log;
                            }
                        }

                        final String finalReport = (buildTrigger ? "??? " + audit + buildStatus + "\n" : "") + "?? VOLT-PARTNER:\n" + out + "\n" + "-".repeat(60) + "\n\n";
                        SwingUtilities.invokeLater(() -> {
                            chatArea.append(finalReport);
                            chatArea.setCaretPosition(chatArea.getDocument().getLength());
                            inputArea.setEnabled(true);
                            inputArea.requestFocus();
                        });
                    } catch (Exception ex) {
                        SwingUtilities.invokeLater(() -> {
                            chatArea.append("? Fehler: " + ex.getMessage() + "\n\n");
                            inputArea.setEnabled(true);
                            inputArea.requestFocus();
                        });
                    }
                });
            };

            inputArea.addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ENTER && !e.isShiftDown()) {
                        e.consume();
                        sendAction.run();
                    }
                }
            });

            f.add(split, BorderLayout.CENTER);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            inputArea.requestFocus();
        });
    }
}