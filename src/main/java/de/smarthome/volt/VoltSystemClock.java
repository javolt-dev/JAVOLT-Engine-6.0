package de.smarthome.volt;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;

public class VoltSystemClock {

    public static String nowInfo() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String formattedDateTime = now.format(formatter);

        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapMemoryUsage = memoryMXBean.getHeapMemoryUsage();
        long freeMemory = heapMemoryUsage.getMax() - heapMemoryUsage.getUsed();

        return "Current Date and Time: " + formattedDateTime + ", Free JVM RAM: " + freeMemory + " bytes";
    }

    public static void main(String[] args) {
        System.out.println(nowInfo());
    }
}