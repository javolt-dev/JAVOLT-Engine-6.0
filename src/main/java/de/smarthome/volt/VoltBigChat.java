package de.smarthome.volt;

import javax.swing.*;
import javax.swing.border.BevelBorder;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class VoltBigChat {
    public static volatile boolean busy = false;
    private static volatile long startMs = 0L;
    private static volatile boolean buildMode = false;
    private static volatile String activeKnowledge = "";
    private static int tickerX = 300;

    private static String getLiveFilesMsg() {
        try { return " >>> LIVE-MODULE (src): " + String.join(" | ", java.nio.file.Files.list(java.nio.file.Path.of("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt")).map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".java")).sorted().toList()) + " <<< "; } catch (Exception e) { return " >>> JAVOLT ENGINE 6.0 <<< "; }
    }
    private static final String TICKER_MSG = " >>> PS C:\\Kuehlschrank> Get-ChildItem -Path 'C:\\Kuehlschrank\\Bier' -Filter '*Kalt*' | Invoke-Item // STATUS: 200 OK (EISKALT) // DIAGNOSE: SPRICHT JETZT FLIESSEND JAVANISCH <<< ";

    static {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("JAVOLT OS // JAVOLT ENGINE 6.0 // UNIFIED STUDIO & CODER ENGINE");
            f.setBounds(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds());
            f.setExtendedState(JFrame.MAXIMIZED_BOTH);
            f.setLayout(new BorderLayout(0, 0));
            try { f.setIconImage(VoltIconFactory.createIcon(64)); } catch (Throwable ignored) {}
            f.getContentPane().setBackground(new Color(10, 14, 28));

            // 1. Schlanker 3D-Header oben
            JPanel nav = new JPanel(new BorderLayout(12, 0));
            nav.setBackground(new Color(14, 20, 40));
            nav.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, new Color(0, 210, 255)),
                BorderFactory.createEmptyBorder(8, 14, 8, 14)));

            JLabel brand = new JLabel("JAVOLT ENGINE 6.0");
            brand.setFont(new Font("Consolas", Font.BOLD, 20));
            brand.setForeground(new Color(255, 210, 40));
            nav.add(brand, BorderLayout.WEST);

            JLabel liveFilesIcon = new JLabel("[LIVE: 50 DATEIEN | 4221 JAVA-ZEILEN (~11818 C-ZEILEN) | BEREIT]");
            liveFilesIcon.setFont(new Font("Consolas", Font.BOLD, 13));
            liveFilesIcon.setForeground(new Color(255, 210, 40));
            liveFilesIcon.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createBevelBorder(BevelBorder.LOWERED, new Color(255, 210, 40), new Color(20, 14, 4)),
                BorderFactory.createEmptyBorder(4, 12, 4, 12)));
            nav.add(liveFilesIcon, BorderLayout.EAST);
            f.add(nav, BorderLayout.NORTH);

            // 2. Linke Spalte: 3D-Chat-Ausgabe + garantiert sichtbare 3D-Eingabebox
            JTextArea out = new JTextArea();
            out.setEditable(false); out.setLineWrap(true); out.setWrapStyleWord(true);
            out.setFont(new Font("Consolas", Font.PLAIN, 15));
            out.setBackground(new Color(8, 12, 24)); out.setForeground(new Color(0, 240, 255));
            out.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
            out.append("[J.A.R.V.I.S. SYSTEM-MAINTAINER AKTIV] Brainstorming & Safe-Patch-Guard bereit.\n");
            out.append("=== JAVOLT OS // JAVOLT ENGINE 6.0 // UNIFIED STUDIO & CODER ENGINE ===\n");
            out.append("[+] 3D-Cockpit, Licht-Engine & Auto-Sandbox vereint!\n");

            JScrollPane spOut = new JScrollPane(out);
            spOut.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createBevelBorder(BevelBorder.LOWERED, new Color(0, 220, 255), new Color(4, 10, 22)),
                BorderFactory.createLineBorder(new Color(0, 140, 180), 1)));

            JTextArea in = new JTextArea(4, 40);
            in.setLineWrap(true); in.setWrapStyleWord(true);
            in.setFont(new Font("Consolas", Font.BOLD, 15));
            in.setBackground(new Color(18, 24, 46)); in.setForeground(new Color(255, 220, 60));
            in.setCaretColor(Color.WHITE);
            in.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

            JScrollPane spIn = new JScrollPane(in);
            spIn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createBevelBorder(BevelBorder.LOWERED, new Color(255, 205, 55), new Color(24, 16, 4)),
                BorderFactory.createLineBorder(new Color(180, 135, 25), 1)));

            JLabel status = new JLabel("[JOS // JE 6.0 BEREIT] ENTER = Senden | SHIFT+ENTER = Neue Zeile");
            status.setFont(new Font("Consolas", Font.BOLD, 13));
            status.setForeground(new Color(0, 240, 255));

            JPanel bottom = new JPanel(new BorderLayout(0, 6));
            bottom.setBackground(new Color(10, 14, 28));
            bottom.setPreferredSize(new Dimension(100, 135));
            bottom.add(spIn, BorderLayout.CENTER);
            bottom.add(status, BorderLayout.SOUTH);

            JPanel leftCol = new JPanel(new BorderLayout(0, 10));
            leftCol.setBackground(new Color(10, 14, 28));
            leftCol.add(spOut, BorderLayout.CENTER);
            leftCol.add(bottom, BorderLayout.SOUTH);
            // 3. Rechte Sidebar: 3D-Taster untereinander -> rahmenloser schwebender Ticker -> 3D-Globus
            JButton btnMode = createBtn("MODUS: CHAT", new Color(0, 220, 255));
            JButton btnWled = createBtn("WLED-SYNC", new Color(0, 235, 255));
            VoltMediaContextEngine.attachButton(btnWled);

            JButton btnColor = createBtn("FARBE: AMBILIGHT 3D", new Color(255, 200, 70));
            btnColor.addActionListener(e -> btnColor.setText("FARBE: " + VoltWledZoneMapper.nextPalette()));

            JButton btnUndo = VoltSystemMaintainer.createRollbackButton(out);
            JButton btnSandboxGo = createBtn("ABLAGE -> BAUEN (0)", new Color(255, 190, 60));
                            JButton btnLichtMixer = createBtn("PRO-FARBMISCHPULT", new Color(210, 110, 255));
        btnLichtMixer.addActionListener(e -> {
            JDialog dlg = new JDialog((Frame) SwingUtilities.getWindowAncestor(btnLichtMixer), "JAVOLT // VOLL-FARBMISCHPLATTE & LIVE-REGLER", false);
            dlg.setSize(980, 620);
            dlg.setLocationRelativeTo(null);
            dlg.setLayout(new BorderLayout(12, 12));
            dlg.getContentPane().setBackground(new Color(10, 14, 24));

            // Links: Volle Farbmischplatte (JColorChooser) + Freier Statik-Modus
            JColorChooser chooser = new JColorChooser(VoltWledZoneMapper.livePickedColor);
            chooser.setPreviewPanel(new JPanel());
            chooser.getSelectionModel().addChangeListener(ev -> {
                VoltWledZoneMapper.livePickedColor = chooser.getColor();
                float[] hsb = Color.RGBtoHSB(chooser.getColor().getRed(), chooser.getColor().getGreen(), chooser.getColor().getBlue(), null);
                VoltWledZoneMapper.liveHueShift = hsb[0];
            });

            JPanel leftPanel = new JPanel(new BorderLayout(6, 6));
            leftPanel.setBackground(new Color(14, 18, 30));
            leftPanel.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(0, 240, 255)), "FREIE FARBMISCHPLATTE (ECHTZEIT)", 0, 0, new Font("Monospaced", Font.BOLD, 12), new Color(0, 240, 255)));
            leftPanel.add(chooser, BorderLayout.CENTER);

            JCheckBox cbSolid = new JCheckBox("NUR GEWAEHLTE FARBMISCHPLATTEN-FARBE AUF ALLE 300 LEDs LEGEN", VoltWledZoneMapper.liveCustomSolid);
            cbSolid.setOpaque(false);
            cbSolid.setForeground(new Color(255, 220, 70));
            cbSolid.setFont(new Font("Monospaced", Font.BOLD, 12));
            cbSolid.addActionListener(ev -> VoltWledZoneMapper.liveCustomSolid = cbSolid.isSelected());
            leftPanel.add(cbSolid, BorderLayout.SOUTH);

            // Rechts: Alle Live-Parameter als freie Schieberegler
            JPanel p = new JPanel(new GridLayout(0, 1, 6, 6));
            p.setBackground(new Color(14, 18, 30));
            p.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(210, 110, 255)), "FREIE PARAMETER-KONTROLLE", 0, 0, new Font("Monospaced", Font.BOLD, 12), new Color(210, 110, 255)));

            java.util.function.BiFunction<String, JSlider, JPanel> row = (lbl, sl) -> {
                JPanel r = new JPanel(new BorderLayout(4, 0));
                r.setOpaque(false);
                JLabel l = new JLabel(lbl);
                l.setForeground(new Color(170, 245, 255));
                l.setFont(new Font("Monospaced", Font.BOLD, 12));
                sl.setOpaque(false);
                r.add(l, BorderLayout.NORTH);
                r.add(sl, BorderLayout.CENTER);
                return r;
            };

            JSlider sMaster = new JSlider(5, 100, (int)(VoltWledZoneMapper.liveMasterBri * 100));
            sMaster.addChangeListener(ev -> VoltWledZoneMapper.liveMasterBri = sMaster.getValue() / 100f);

            JSlider sSat = new JSlider(0, 100, (int)(VoltWledZoneMapper.liveSatBoost * 100));
            sSat.addChangeListener(ev -> VoltWledZoneMapper.liveSatBoost = sSat.getValue() / 100f);

            JSlider sHue = new JSlider(0, 100, (int)(VoltWledZoneMapper.liveHueShift * 100));
            sHue.addChangeListener(ev -> VoltWledZoneMapper.liveHueShift = sHue.getValue() / 100f);

            JSlider sBass = new JSlider(0, 250, (int)(VoltWledZoneMapper.liveBassGain * 100));
            sBass.addChangeListener(ev -> VoltWledZoneMapper.liveBassGain = sBass.getValue() / 100f);

            JSlider sCenter = new JSlider(0, 250, (int)(VoltWledZoneMapper.liveCenterBass * 100));
            sCenter.addChangeListener(ev -> VoltWledZoneMapper.liveCenterBass = sCenter.getValue() / 100f);

            JSlider sSmooth = new JSlider(1, 35, (int)(VoltWledZoneMapper.liveSmooth * 100));
            sSmooth.addChangeListener(ev -> VoltWledZoneMapper.liveSmooth = sSmooth.getValue() / 100f);

            JSlider sSpeed = new JSlider(0, 300, (int)(VoltWledZoneMapper.liveSpectrumSpeed * 100));
            sSpeed.addChangeListener(ev -> VoltWledZoneMapper.liveSpectrumSpeed = sSpeed.getValue() / 100f);

            JSlider sBlue = new JSlider(20, 100, (int)(VoltWledZoneMapper.liveBlueDim * 100));
            sBlue.addChangeListener(ev -> VoltWledZoneMapper.liveBlueDim = sBlue.getValue() / 100f);

            JCheckBox cbStrobo = new JCheckBox("EASTER-EGG: MythicalStrobo aktivieren", VoltWledZoneMapper.mythicalStrobo);
            cbStrobo.setOpaque(false);
            cbStrobo.setForeground(new Color(255, 215, 70));
            cbStrobo.setFont(new Font("Monospaced", Font.BOLD, 12));
            cbStrobo.addActionListener(ev -> VoltWledZoneMapper.mythicalStrobo = cbStrobo.isSelected());

            p.add(row.apply("MASTER-HELLIGKEIT (5% - 100%)", sMaster));
            p.add(row.apply("FARBSATTIGUNG (Pastell <-> Voll-Neon)", sSat));
            p.add(row.apply("FREIER FARBTON-SHIFT (0 - 360 Grad)", sHue));
            p.add(row.apply("BASS-REAKTIVITAET (0% - 250%)", sBass));
            p.add(row.apply("ROTER BASS-KERN IN DER MITTE (LED 150)", sCenter));
            p.add(row.apply("UEBERGANGS-SMOOTHNESS (links = weich)", sSmooth));
            p.add(row.apply("BEWEGUNGS- & FARBFLUSS-GESCHWINDIGKEIT", sSpeed));
            p.add(row.apply("BLAU-BALANCE (links = gedaempft)", sBlue));
            p.add(cbStrobo);

            dlg.add(leftPanel, BorderLayout.CENTER);
            dlg.add(p, BorderLayout.EAST);
            dlg.setVisible(true);
        });
        JButton btnHolyFix = createBtn("JAVA-HOLY-FIX", new Color(255, 90, 140)); JButton btnDoppelBackup = createBtn("VOLT-DOPPEL-BACKUP", new Color(80, 255, 160)); btnDoppelBackup.addActionListener(e -> { out.append("[BACKUP] Starte 20GB Doppel-Backup (Pikachu + Pichu)...\n"); new Thread(() -> { try { new ProcessBuilder("powershell", "-ExecutionPolicy", "Bypass", "-File", "F:\\SmartHome\\volt_engine\\JAVOLT-DOPPEL-BACKUP.ps1").start().waitFor(); SwingUtilities.invokeLater(() -> out.append("[BACKUP OK] Pikachu & Pichu doppelt gesichert (F: + C:, Auto-Cleanup aktiv).\n")); } catch (Exception ex) { SwingUtilities.invokeLater(() -> out.append("[BACKUP FEHLER] " + ex.getMessage() + "\n")); } }).start(); });

            JPanel btnStack = new JPanel(new GridLayout(0, 1, 0, 7));
            btnStack.setBackground(new Color(10, 14, 28));
            btnStack.add(btnMode);
            btnStack.add(btnWled);
            btnStack.add(btnColor);
            btnStack.add(btnUndo);
            btnStack.add(btnSandboxGo);
            btnStack.add(btnLichtMixer);
 btnStack.add(btnHolyFix); btnStack.add(btnDoppelBackup);

            // Schwebender Ticker ohne Rahmen direkt ueber VOLT-SPARK ONLINE
            JPanel tickerPanel = new JPanel() {
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(new Font("Consolas", Font.BOLD, 14));
                    g2.setColor(new Color(0, 235, 255));
                    g2.drawString(TICKER_MSG, tickerX, 20);
                }
            };
            tickerPanel.setOpaque(false);
            tickerPanel.setPreferredSize(new Dimension(320, 28));
            new Timer(16, e -> { tickerX -= 2; if (tickerX < -9500) tickerX = tickerPanel.getWidth(); tickerPanel.repaint(); }).start();

            JPanel eastMid = new JPanel(new BorderLayout(0, 6));
            eastMid.setBackground(new Color(10, 14, 28));
            eastMid.add(tickerPanel, BorderLayout.NORTH);

            try {
                JPanel east3D = new JPanel(new BorderLayout());
                east3D.setBackground(new Color(10, 14, 28));
                east3D.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createBevelBorder(BevelBorder.LOWERED, new Color(0, 235, 195), new Color(4, 12, 20)),
                    BorderFactory.createLineBorder(new Color(0, 150, 130), 1)));
                east3D.add(new VoltSpark3DRenderer(), BorderLayout.CENTER);
                eastMid.add(east3D, BorderLayout.CENTER);
            } catch (Throwable ignored) {}

            JPanel rightSidebar = new JPanel(new BorderLayout(0, 12));
            rightSidebar.setBackground(new Color(10, 14, 28));
            rightSidebar.setPreferredSize(new Dimension(330, 100));
            rightSidebar.add(btnStack, BorderLayout.NORTH);
            rightSidebar.add(eastMid, BorderLayout.CENTER);

            JPanel centerSplit = new JPanel(new BorderLayout(12, 0));
            centerSplit.setBackground(new Color(10, 14, 28));
            centerSplit.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            centerSplit.add(leftCol, BorderLayout.CENTER);
            centerSplit.add(rightSidebar, BorderLayout.EAST);
            f.add(centerSplit, BorderLayout.CENTER);

            // 4. Button-Aktionen & Live-C-Zeilen-Zaehler
            btnMode.addActionListener(e -> {
                buildMode = !buildMode;
                btnMode.setText(buildMode ? "MODUS: BAUEN" : "MODUS: CHAT");
                btnMode.setForeground(buildMode ? new Color(255, 200, 60) : new Color(0, 220, 255));
            });

            btnHolyFix.addActionListener(e -> {
                out.append("[SYSTEM] Starte JAVA-HOLY-FIX Rebuild...\n");
                new Thread(() -> {
                    try { new ProcessBuilder("powershell", "-ExecutionPolicy", "Bypass", "-File", "F:\\SmartHome\\volt_engine\\JAVA-HOLY-FIX.ps1").start(); }
                    catch (Exception ex) { SwingUtilities.invokeLater(() -> out.append("[FEHLER] " + ex.getMessage() + "\n")); }
                }).start();
            });

            new Timer(2000, e -> {
                try {
                    var fs = Files.list(Path.of("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt"))
                        .filter(p -> p.toString().endsWith(".java")).toList();
                    long ln = 0;
                    for (Path p : fs) ln += Files.readAllLines(p).size();
                    liveFilesIcon.setText("[LIVE: " + fs.size() + " DATEIEN | " + ln + " JAVA-ZEILEN (~" + (ln * 28 / 10) + " C-ZEILEN) | " + (busy ? "AKTIV" : "BEREIT") + "]");
                } catch (Throwable ignored) {}
            }).start();

            char[] spin = {'|', '/', '-', '\\'};
            new Timer(180, e -> {
                if (busy) {
                    long sec = (System.currentTimeMillis() - startMs) / 1000L;
                    status.setText("[" + spin[(int)((System.currentTimeMillis() / 180L) % 4)] + "] JE 6.0 RECHNET... " + sec + "s");
                }
            }).start();

            Runnable sendAction = () -> {
                String q = in.getText().trim();
                if (q.isEmpty() || busy) return;
                in.setText("");
                String instant = VoltJarvisHeartbeat.handleInstantCommand(q, out); if (instant != null) { out.append("\nDU: " + q + "\nJOS: " + instant + "\n"); return; } busy = true; startMs = System.currentTimeMillis();
                out.append("\nDU: " + q + "\n\n");
                boolean forceBuild = buildMode;
                new Thread(() -> {
                    try {
                        String rawJson = VoltCoderRouter.dispatchTask("JAVOLT ENGINE", q, forceBuild);
                        String ans = extractJson(rawJson, "output");
                        long sec = (System.currentTimeMillis() - startMs) / 1000L;
                        SwingUtilities.invokeLater(() -> {
                            out.append("JAVOLT ENGINE: " + ans + "\n--------------------------------------------------\n");
                            out.setCaretPosition(out.getDocument().getLength());
                            status.setText("[FERTIG in " + sec + "s] ENTER = Senden | SHIFT+ENTER = Neue Zeile");
                            busy = false;
                        });
                    } catch (Exception ex) {
                        SwingUtilities.invokeLater(() -> { out.append("[FEHLER] " + ex.getMessage() + "\n"); busy = false; });
                    }
                }).start();
            };

            in.addKeyListener(new KeyAdapter() {
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ENTER && !e.isShiftDown()) { e.consume(); sendAction.run(); }
                }
            });

            btnSandboxGo.addActionListener(e -> {
                String ideas = VoltIdeaPipeline.drainIdeas();
                if (ideas.isEmpty()) { out.append("[ABLAGE] Keine neuen Ideen in der Ablage.\n"); return; }
                btnSandboxGo.setText("ABLAGE -> BAUEN (0)");
                buildMode = true; btnMode.setText("MODUS: BAUEN");
                in.setText("Baue aus diesen Ideen eine saubere Java-25-Klasse:\n" + ideas);
                sendAction.run();
            });

            try { VoltStartupSplash.showAndPlay(); } catch (Throwable ignored) {}
            f.setVisible(true); VoltJarvisHeartbeat.startHeartbeat(out);
            in.requestFocusInWindow();
        });
    }

    private static JButton createBtn(String text, Color fg) {
        JButton b = new JButton(text);
        b.setOpaque(true);
        b.setFont(new Font("Consolas", Font.BOLD, 13));
        b.setBackground(new Color(22, 30, 58));
        b.setForeground(fg);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createBevelBorder(BevelBorder.RAISED, fg.brighter(), fg.darker().darker()),
            BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        return b;
    }

    private static String extractJson(String json, String key) {
        String pat = "\"" + key + "\":\"";
        int i = json.indexOf(pat);
        if (i < 0) return json;
        StringBuilder sb = new StringBuilder(); boolean esc = false;
        for (int p = i + pat.length(); p < json.length(); p++) {
            char c = json.charAt(p);
            if (esc) {
                if (c == 'n') sb.append('\n');
                else if (c == 't') sb.append('\t');
                else if (c != 'r') sb.append(c);
                esc = false;
            } else if (c == '\\') esc = true;
            else if (c == '"') break;
            else sb.append(c);
        }
        return sb.toString();
    }

    public static void main(String[] args) {
 VoltPichuStream.start();}
}