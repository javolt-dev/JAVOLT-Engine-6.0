package de.smarthome.volt;

public class VoltFullAutoPilot {
    private static String lastClip = "";
    static {
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    long freeMb = Runtime.getRuntime().freeMemory() / 1048576L;
                    if (freeMb > 1500) {
                        Object data = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                            .getData(java.awt.datatransfer.DataFlavor.stringFlavor);
                        if (data != null) {
                            String clip = data.toString().trim();
                            if (!clip.isEmpty() && !clip.equals(lastClip) && !clip.startsWith("go ")) {
                                lastClip = clip;
                                VoltIdeaBrainstormer.runAllInOne();
                            }
                        }
                    }
                    VoltBabyArmyManager.getArmyReport();
                    Thread.sleep(10000);
                } catch (Throwable ignored) {}
            }
        });
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}
