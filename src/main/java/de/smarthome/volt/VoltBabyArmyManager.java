package de.smarthome.volt;

import java.nio.file.*;
import java.util.*;

public class VoltBabyArmyManager {
    public static String getArmyReport() {
        try {
            long freeMb = Runtime.getRuntime().freeMemory() / 1048576L;
            Path ds = Path.of("F:\\SmartHome\\volt_engine\\config\\volt_baby_dataset.jsonl");
            Path pipe = Path.of("F:\\SmartHome\\volt_engine\\config\\ideen_pipeline.txt");
            long dsLines = Files.exists(ds) ? Files.readAllLines(ds).size() : 0;
            long dsKb = Files.exists(ds) ? Files.size(ds) / 1024L : 0;
            long pipeLines = Files.exists(pipe) ? Files.readAllLines(pipe).size() : 0;
            long total = dsLines + pipeLines;
            long trainedBabys = total / 5;
            long stage = (total / 10) + 1;
            String state = freeMb < 1500 ? "PAUSIERT (RAM-SCHUTZ)" : "AKTIV (TRAINING & WACHSTUM)";
            String rep = "=== VOLT BABY-ARMY STATUS ===\n"
                + "Status: " + state + "\n"
                + "Ausgebildete Babys: " + trainedBabys + " (Stufe " + stage + ")\n"
                + "Anliegende Daten: " + total + " Eintraege (" + dsKb + " KB Dataset + " + pipeLines + " Pipeline)\n"
                + "Freier Heap-RAM: " + freeMb + " MB\n";
            Files.writeString(Path.of("F:\\SmartHome\\volt_engine\\config\\baby_army_status.txt"), rep);
            return rep;
        } catch (Exception e) {
            return "BabyArmy Report Fehler: " + e.getMessage();
        }
    }
}
