package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;

public class VulkanGpuProbe {
    public static void detectAmdGpu() {
        System.out.println("=== VOLT-ENGINE RDNA-4 VULKAN GPU PROBE ===");
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup vkLib = SymbolLookup.libraryLookup("vulkan-1", arena);
            Linker linker = Linker.nativeLinker();

            var vkCreateInstance = linker.downcallHandle(
                    vkLib.find("vkCreateInstance").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkEnumeratePhysicalDevices = linker.downcallHandle(
                    vkLib.find("vkEnumeratePhysicalDevices").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetPhysicalDeviceProperties = linker.downcallHandle(
                    vkLib.find("vkGetPhysicalDeviceProperties").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkDestroyInstance = linker.downcallHandle(
                    vkLib.find("vkDestroyInstance").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));

            MemorySegment appInfo = arena.allocate(48, 8);
            appInfo.set(ValueLayout.JAVA_INT, 0, 0);
            appInfo.set(ValueLayout.ADDRESS, 16, arena.allocateFrom("VOLT-ENGINE", StandardCharsets.UTF_8));
            appInfo.set(ValueLayout.JAVA_INT, 24, 1);
            appInfo.set(ValueLayout.ADDRESS, 32, arena.allocateFrom("VOLT-RDNA4", StandardCharsets.UTF_8));
            appInfo.set(ValueLayout.JAVA_INT, 40, 1);
            appInfo.set(ValueLayout.JAVA_INT, 44, (1 << 22) | (3 << 12));

            MemorySegment createInfo = arena.allocate(64, 8);
            createInfo.set(ValueLayout.JAVA_INT, 0, 1);
            createInfo.set(ValueLayout.ADDRESS, 24, appInfo);

            MemorySegment pInstance = arena.allocate(ValueLayout.ADDRESS);
            int res = (int) vkCreateInstance.invokeExact(createInfo, MemorySegment.NULL, pInstance);
            if (res != 0) {
                System.out.println("Vulkan-Startcode: " + res);
                return;
            }
            MemorySegment instance = pInstance.get(ValueLayout.ADDRESS, 0);

            MemorySegment pCount = arena.allocate(ValueLayout.JAVA_INT);
            int r1 = (int) vkEnumeratePhysicalDevices.invokeExact(instance, pCount, MemorySegment.NULL);
            int gpuCount = pCount.get(ValueLayout.JAVA_INT, 0);
            System.out.println("Gefundene Vulkan-GPUs: " + gpuCount + " (Code: " + r1 + ")");

            if (gpuCount > 0) {
                MemorySegment devices = arena.allocate(ValueLayout.ADDRESS, gpuCount);
                int r2 = (int) vkEnumeratePhysicalDevices.invokeExact(instance, pCount, devices);

                for (int i = 0; i < gpuCount; i++) {
                    MemorySegment physDev = devices.getAtIndex(ValueLayout.ADDRESS, i);
                    MemorySegment props = arena.allocate(1024, 8);
                    vkGetPhysicalDeviceProperties.invokeExact(physDev, props);

                    int apiVer = props.get(ValueLayout.JAVA_INT, 0);
                    int vendorId = props.get(ValueLayout.JAVA_INT, 8);
                    int deviceId = props.get(ValueLayout.JAVA_INT, 12);
                    String deviceName = props.getString(20, StandardCharsets.UTF_8);

                    System.out.printf(" -> GPU [%d]: %s (Vendor: 0x%04X | Device: 0x%04X | Vulkan %d.%d.%d | Code: %d)%n",
                            i, deviceName, vendorId, deviceId,
                            (apiVer >> 22), ((apiVer >> 12) & 0x3FF), (apiVer & 0xFFF), r2);
                }
            }
            vkDestroyInstance.invokeExact(instance, MemorySegment.NULL);
        } catch (Throwable t) {
            System.out.println("Vulkan-Probe Fehler: " + t.getMessage());
        }
    }
}