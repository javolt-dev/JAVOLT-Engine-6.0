package de.smarthome.volt.studio;
import javax.swing.*; import javax.swing.border.*; import javax.tools.ToolProvider;
import java.awt.*; import java.awt.geom.*; import java.io.*;
import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.regex.*;

public class VoltStudio extends JFrame {
    static final Path SRC = Path.of("F:\\SmartHome\\volt_engine\\src\\main\\java"), BIN = Path.of("F:\\SmartHome\\volt_engine\\bin");
    static final Color BG_DEEP = new Color(18, 9, 32), BG_BAR = new Color(28, 14, 52), BOX_BLK = new Color(6, 7, 11);
    static final Color NEON_CYAN = new Color(0, 235, 255), NEON_PURP = new Color(185, 70, 255), EAG_YEL = new Color(255, 215, 0);
    JComboBox<String> files = new JComboBox<>();
    JTextArea ed = new JTextArea(), patch = new JTextArea(), out = new JTextArea();
    double ph = 0; volatile boolean work = false;

    public VoltStudio() {
        super("VOLT-STUDIO // CYBERPUNK NEBULA"); setDefaultCloseOperation(EXIT_ON_CLOSE); setSize(1360, 820); setLocationRelativeTo(null);
        JPanel top = new JPanel(new BorderLayout()); top.setBackground(BG_BAR); top.setBorder(new MatteBorder(0,0,2,0,NEON_CYAN));
        JPanel ctrl = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8)); ctrl.setOpaque(false);
        JButton bRun = btn("▶ SAVE & RUN", NEON_CYAN), bInj = btn("⚡ INJECT & RUN", EAG_YEL);
        files.setBackground(BOX_BLK); files.setForeground(NEON_CYAN); ctrl.add(files); ctrl.add(bRun); ctrl.add(bInj);
        JPanel neb = new JPanel() {
            protected void paintComponent(Graphics g) {
                super.paintComponent(g); Graphics2D g2 = (Graphics2D) g; g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                for (int i=0; i<6; i++) {
                    double a = ph + i*1.05; int cx = (int)(130 + Math.cos(a)*70), cy = (int)(24 + Math.sin(a*1.3)*12), r = work ? 32 : 22;
                    Color c = (i%2==0) ? new Color(185,70,255,130) : (work ? new Color(255,215,0,140) : new Color(0,235,255,95));
                    g2.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0f,1f}, new Color[]{c, new Color(28,14,52,0)})); g2.fillOval(cx-r, cy-r, r*2, r*2);
                }
                g2.setFont(new Font("Consolas", Font.BOLD, 12)); g2.setColor(work ? EAG_YEL : NEON_CYAN);
                g2.drawString(work ? "◉ COMPUTING..." : "○ NEBULA READY", 20, 28);
            }
        };
        neb.setBackground(BG_BAR); neb.setPreferredSize(new Dimension(260, 48)); top.add(ctrl, BorderLayout.WEST); top.add(neb, BorderLayout.EAST);
        style(ed, NEON_CYAN); style(patch, EAG_YEL); style(out, new Color(90,255,170)); out.setEditable(false);
        JSplitPane mid = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, box("LIVE-EDITOR", ed, NEON_CYAN), box("PATCH INJECTOR", patch, NEON_PURP)); mid.setDividerLocation(760);
        JSplitPane main = new JSplitPane(JSplitPane.VERTICAL_SPLIT, mid, box("TELEMETRY", out, EAG_YEL)); main.setDividerLocation(490);
        add(top, BorderLayout.NORTH); add(main, BorderLayout.CENTER);
        refresh(); files.addActionListener(e -> load()); bRun.addActionListener(e -> { save(); run(); }); bInj.addActionListener(e -> inject());
        if (files.getItemCount() > 0) { files.setSelectedIndex(0); load(); }
        new javax.swing.Timer(20, e -> { ph += work ? 0.15 : 0.03; neb.repaint(); }).start();
    }
    JPanel box(String t, JTextArea a, Color c) { JPanel p = new JPanel(new BorderLayout()); p.setBackground(BG_DEEP); p.setBorder(new LineBorder(c,1)); JLabel l = new JLabel(" "+t); l.setForeground(c); p.add(l, BorderLayout.NORTH); p.add(new JScrollPane(a), BorderLayout.CENTER); return p; }
    void style(JTextArea a, Color fg) { a.setFont(new Font("Consolas", Font.PLAIN, 14)); a.setBackground(BOX_BLK); a.setForeground(fg); a.setCaretColor(NEON_CYAN); a.setLineWrap(true); a.setWrapStyleWord(true); }
    JButton btn(String t, Color bg) { JButton b = new JButton(t); b.setBackground(bg); b.setForeground(Color.BLACK); b.setFont(new Font("Consolas", Font.BOLD, 12)); return b; }
    void refresh() { String c=(String)files.getSelectedItem(); files.removeAllItems(); try(var s=Files.walk(SRC)){s.filter(p->p.toString().endsWith(".java")).map(p->SRC.relativize(p).toString()).sorted().forEach(files::addItem);}catch(Exception e){} if(c!=null)files.setSelectedItem(c); }
    void load() { try{if(files.getSelectedItem()!=null){ed.setText(Files.readString(SRC.resolve((String)files.getSelectedItem())));ed.setCaretPosition(0);}}catch(Exception e){} }
    void save() { try{if(files.getSelectedItem()!=null)Files.writeString(SRC.resolve((String)files.getSelectedItem()),ed.getText(),StandardCharsets.UTF_8);}catch(Exception e){} }
    void inject() {
        String raw = patch.getText().trim(); if (raw.isEmpty()) return;
        try {
            Matcher pm = Pattern.compile("package\\s+([a-zA-Z0-9_.]+)\\s*;").matcher(raw), cm = Pattern.compile("public\\s+(?:class|record|interface|enum)\\s+([a-zA-Z0-9_]+)").matcher(raw);
            Path t = (pm.find() && cm.find()) ? SRC.resolve(pm.group(1).replace('.', File.separatorChar)).resolve(cm.group(1) + ".java") : SRC.resolve((String) files.getSelectedItem());
            Files.createDirectories(t.getParent()); Files.writeString(t, raw, StandardCharsets.UTF_8); refresh(); files.setSelectedItem(SRC.relativize(t).toString()); load(); out.setText("[PATCH OK] " + SRC.relativize(t) + "\n"); run();
        } catch (Exception ex) { out.setText("Err: " + ex.getMessage()); }
    }
    void run() {
        work = true;
        new Thread(() -> {
            try {
                var l = new ArrayList<>(java.util.List.of("--add-modules","jdk.incubator.vector","-d",BIN.toString()));
                try(var s=Files.walk(SRC)){s.filter(p->p.toString().endsWith(".java")).forEach(p->l.add(p.toString()));}
                var err = new ByteArrayOutputStream();
                if (ToolProvider.getSystemJavaCompiler().run(null,err,err,l.toArray(new String[0]))!=0) { SwingUtilities.invokeLater(()->out.append("\n"+err)); return; }
                SwingUtilities.invokeLater(()->out.append("[BUILD OK] VOLT-ENGINE START...\n\n"));
                var p = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"--add-modules","jdk.incubator.vector","-cp",BIN.toString(),"de.smarthome.volt.VoltEngineMain").redirectErrorStream(true).start();
                try(var r=new BufferedReader(new InputStreamReader(p.getInputStream()))){String ln;while((ln=r.readLine())!=null){String f=ln;SwingUtilities.invokeLater(()->out.append(f+"\n"));}}
            } catch (Exception ex) { SwingUtilities.invokeLater(()->out.append("Err: "+ex.getMessage())); } finally { work = false; }
        }).start();
    }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new VoltStudio().setVisible(true)); }
}