package de.smarthome.volt;

public class VoltSelfHealer {
    public static String heal(String brokenCode, String compilerError) {
        String p = "Repariere diesen Java-25-Code anhand des Compiler-Fehlers. Antworte NUR mit reinem Java-Code ohne Markdown und ohne Einleitung:\nFehler:\n" + compilerError + "\nCode:\n" + brokenCode;
        String fixed = VoltTransformerForward.generateNative(p, 380);
        if (fixed == null) return brokenCode;
        fixed = fixed.replace("```java", "").replace("```", "").trim();
        int idx = fixed.indexOf("// FILE:");
        if (idx > 0) fixed = fixed.substring(idx);
        return fixed;
    }
}
