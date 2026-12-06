package de.smarthome.volt;

import java.nio.file.*;
import javax.tools.*;
import java.io.*;

public class VoltAuditor {
    public static String safeWriteAny(String fileName, String code) {
        try {
            if (code == null || code.isBlank()) return "BLOCKED: Leerer Code";
            String cls = fileName.replace(".java", "");
            String clean = code.replaceFirst("public\\s+class\\s+[A-Za-z0-9_]+", "public class " + cls);
            if (!clean.contains("package de.smarthome.volt;")) {
                clean = "package de.smarthome.volt;\n\n" + clean;
            }
            if (clean.contains("###") || clean.contains("```")) {
                return "BLOCKED: Markdown-Rest im Code";
            }
            Path playDir = Paths.get("F:\\SmartHome\\volt_engine\\playground");
            Files.createDirectories(playDir);
            Path testFile = playDir.resolve(fileName);
            Files.writeString(testFile, clean);

            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
            int res = compiler.run(null, null, errBuf, "-d", playDir.toString(), "-cp", "F:\\SmartHome\\volt_engine\\bin", testFile.toString());
            if (res != 0) {
                Files.copy(testFile, playDir.resolve("last_rejected.java"), StandardCopyOption.REPLACE_EXISTING); Files.deleteIfExists(testFile);
                String firstErr = errBuf.toString().lines().filter(l -> l.contains("error:") || l.contains("Fehler:")).findFirst().orElse("Syntaxfehler");
                return "SANDBOX_REJECTED: " + firstErr.replace("\"", "'");
            }
            Path prodFile = Paths.get("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt", fileName);
            Files.writeString(prodFile, clean);
            return "SANDBOX_PASSED_&_DEPLOYED: " + fileName;
        } catch (Exception e) {
            return "AUDITOR_ERR: " + e.getMessage();
        }
    }
}