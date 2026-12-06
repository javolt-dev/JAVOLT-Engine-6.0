package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;

public class VulkanComputeEngine {
    public static void initComputeContext() {
        System.out.println("=== VOLT-ENGINE RDNA-4 VRAM & COMPUTE QUEUE INIT ===");
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup vkLib = SymbolLookup.libraryLookup("vulkan-1", arena);
            Linker linker = Linker.nativeLinker();

            var vkCreateInstance = linker.downcallHandle(vkLib.find("vkCreateInstance").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkEnumeratePhysicalDevices = linker.downcallHandle(vkLib.find("vkEnumeratePhysicalDevices").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetPhysicalDeviceMemoryProperties = linker.downcallHandle(vkLib.find("vkGetPhysicalDeviceMemoryProperties").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetPhysicalDeviceQueueFamilyProperties = linker.downcallHandle(vkLib.find("vkGetPhysicalDeviceQueueFamilyProperties").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkCreateDevice = linker.downcallHandle(vkLib.find("vkCreateDevice").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetDeviceQueue = linker.downcallHandle(vkLib.find("vkGetDeviceQueue").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
            var vkCreateCommandPool = linker.downcallHandle(vkLib.find("vkCreateCommandPool").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkDestroyCommandPool = linker.downcallHandle(vkLib.find("vkDestroyCommandPool").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkDestroyDevice = linker.downcallHandle(vkLib.find("vkDestroyDevice").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkDestroyInstance = linker.downcallHandle(vkLib.find("vkDestroyInstance").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));

            MemorySegment appInfo = arena.allocate(48, 8);
            appInfo.set(ValueLayout.JAVA_INT, 0, 0);
            appInfo.set(ValueLayout.ADDRESS, 16, arena.allocateFrom("VOLT-COMPUTE", StandardCharsets.UTF_8));
            appInfo.set(ValueLayout.JAVA_INT, 44, (1 << 22) | (3 << 12));

            MemorySegment createInfo = arena.allocate(64, 8);
            createInfo.set(ValueLayout.JAVA_INT, 0, 1);
            createInfo.set(ValueLayout.ADDRESS, 24, appInfo);

            MemorySegment pInstance = arena.allocate(ValueLayout.ADDRESS);
            int r0 = (int) vkCreateInstance.invokeExact(createInfo, MemorySegment.NULL, pInstance);
            if (r0 != 0) return;
            MemorySegment instance = pInstance.get(ValueLayout.ADDRESS, 0);

            MemorySegment pCount = arena.allocate(ValueLayout.JAVA_INT);
            int r1 = (int) vkEnumeratePhysicalDevices.invokeExact(instance, pCount, MemorySegment.NULL);
            MemorySegment devices = arena.allocate(ValueLayout.ADDRESS, pCount.get(ValueLayout.JAVA_INT, 0));
            int r2 = (int) vkEnumeratePhysicalDevices.invokeExact(instance, pCount, devices);
            MemorySegment physDev = devices.getAtIndex(ValueLayout.ADDRESS, 0);

            // 1. VRAM-Heaps der RX 9060 XT auslesen (VkPhysicalDeviceMemoryProperties = 520 Bytes)
            MemorySegment memProps = arena.allocate(528, 8);
            vkGetPhysicalDeviceMemoryProperties.invokeExact(physDev, memProps);
            int memTypeCount = memProps.get(ValueLayout.JAVA_INT, 0);
            int memHeapCount = memProps.get(ValueLayout.JAVA_INT, 260);
            long heapBase = 8 + 32 * 8L;
            System.out.println("VRAM-Heaps gefunden: " + memHeapCount + " (Init: " + r1 + "/" + r2 + ")");
            for (int h = 0; h < memHeapCount; h++) {
                long off = heapBase + h * 16L;
                long sizeBytes = memProps.get(ValueLayout.JAVA_LONG, off);
                int flags = memProps.get(ValueLayout.JAVA_INT, off + 8);
                boolean deviceLocal = (flags & 1) != 0;
                System.out.printf(" -> Heap [%d]: %.2f GB | Typ: %s%n",
                        h, sizeBytes / (1026.0 * 1026.0 * 1026.0),
                        deviceLocal ? "DEVICE_LOCAL (High-Speed RDNA-4 VRAM)" : "HOST_SYSTEM (Shared RAM)");
            }

            // 2. Compute Queue Family suchen (VkQueueFamilyProperties = 24 Bytes pro Eintrag)
            MemorySegment qCountPtr = arena.allocate(ValueLayout.JAVA_INT);
            vkGetPhysicalDeviceQueueFamilyProperties.invokeExact(physDev, qCountPtr, MemorySegment.NULL);
            int qCount = qCountPtr.get(ValueLayout.JAVA_INT, 0);
            MemorySegment qProps = arena.allocate(qCount * 24L, 8);
            vkGetPhysicalDeviceQueueFamilyProperties.invokeExact(physDev, qCountPtr, qProps);

            int computeFamily = -1;
            for (int q = 0; q < qCount; q++) {
                int qFlags = qProps.get(ValueLayout.JAVA_INT, q * 24L);
                int numQueues = qProps.get(ValueLayout.JAVA_INT, q * 24L + 4);
                boolean hasCompute = (qFlags & 0x2) != 0;
                boolean hasGraphics = (qFlags & 0x1) != 0;
                if (hasCompute) {
                    System.out.printf(" -> QueueFamily [%d]: %d Queues | Flags: 0x%X (%s)%n",
                            q, numQueues, qFlags, hasGraphics ? "Graphics+Compute" : "DEDICATED ASYNC COMPUTE");
                    if (computeFamily == -1 || !hasGraphics) computeFamily = q;
                }
            }

            // 3. Logisches VkDevice + Compute-Queue + CommandPool erstellen
            MemorySegment priority = arena.allocateFrom(ValueLayout.JAVA_FLOAT, 1.0f);
            MemorySegment qCreateInfo = arena.allocate(40, 8);
            qCreateInfo.set(ValueLayout.JAVA_INT, 0, 2); // VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO
            qCreateInfo.set(ValueLayout.JAVA_INT, 20, computeFamily);
            qCreateInfo.set(ValueLayout.JAVA_INT, 24, 1);
            qCreateInfo.set(ValueLayout.ADDRESS, 32, priority);

            MemorySegment devCreateInfo = arena.allocate(72, 8);
            devCreateInfo.set(ValueLayout.JAVA_INT, 0, 3); // VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO
            devCreateInfo.set(ValueLayout.JAVA_INT, 20, 1);
            devCreateInfo.set(ValueLayout.ADDRESS, 24, qCreateInfo);

            MemorySegment pDevice = arena.allocate(ValueLayout.ADDRESS);
            int devRes = (int) vkCreateDevice.invokeExact(physDev, devCreateInfo, MemorySegment.NULL, pDevice);
            MemorySegment device = pDevice.get(ValueLayout.ADDRESS, 0);

            MemorySegment pQueue = arena.allocate(ValueLayout.ADDRESS);
            vkGetDeviceQueue.invokeExact(device, computeFamily, 0, pQueue);
            MemorySegment computeQueue = pQueue.get(ValueLayout.ADDRESS, 0);

            MemorySegment poolInfo = arena.allocate(24, 8);
            poolInfo.set(ValueLayout.JAVA_INT, 0, 39); // VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO
            poolInfo.set(ValueLayout.JAVA_INT, 16, 0x2); // VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT
            poolInfo.set(ValueLayout.JAVA_INT, 20, computeFamily);

            MemorySegment pPool = arena.allocate(ValueLayout.ADDRESS);
            int poolRes = (int) vkCreateCommandPool.invokeExact(device, poolInfo, MemorySegment.NULL, pPool);
            MemorySegment cmdPool = pPool.get(ValueLayout.ADDRESS, 0);

            System.out.printf(" -> Logisches VkDevice OK (Code:%d) | ComputeQueue: 0x%X | CommandPool OK (Code:%d)%n",
                    devRes, computeQueue.address(), poolRes);

            vkDestroyCommandPool.invokeExact(device, cmdPool, MemorySegment.NULL);
            vkDestroyDevice.invokeExact(device, MemorySegment.NULL);
            vkDestroyInstance.invokeExact(instance, MemorySegment.NULL);
        } catch (Throwable t) {
            System.out.println("VulkanCompute Fehler: " + t.getMessage());
        }
    }
}