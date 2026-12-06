// FILE: VoltIdeaBrainstormer.java
package de.smarthome.volt;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class VoltIdeaBrainstormer {
    public static String runAllInOne() throws Exception {
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        String text = (String) clipboard.getData(DataFlavor.stringFlavor);
        String[] lines = text.split("\n");
        
        StringBuilder result = new StringBuilder();
        for (String line : lines) {
            String transformedLine = VoltTransformerForward.generateNative(line, 64);
            result.append(transformedLine).append("\n");
        }
        
        Path path = Path.of("output.txt");
        Files.write(path, result.toString().getBytes());
        return path.toString();
    }
}