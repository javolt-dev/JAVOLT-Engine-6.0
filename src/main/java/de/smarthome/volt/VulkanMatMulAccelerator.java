package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;

public class VulkanMatMulAccelerator {
    private static boolean initialized = false;
    private static boolean available = false;
    private static Arena gpuArena;
    private static SymbolLookup vk;
    private static MemorySegment device;
    private static MemorySegment queue;
    private static MemorySegment cmdPool;
    private static VulkanPipelineHelper.ComputePipe pipe;
    private static VulkanBufferHelper.GpuBuffer inBuf;
    private static VulkanBufferHelper.GpuBuffer outBuf;
    private static final long MAX_FLOATS = 32L * 1024L * 1024L;

    public static synchronized boolean init() {
        if (initialized) return available;
        initialized = true;
        try {
            gpuArena = Arena.ofShared();
            vk = SymbolLookup.libraryLookup("vulkan-1", gpuArena);
            Linker lk = Linker.nativeLinker();

            var vkCreateInstance = lk.downcallHandle(vk.find("vkCreateInstance").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkEnumeratePhysicalDevices = lk.downcallHandle(vk.find("vkEnumeratePhysicalDevices").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetPhysicalDeviceQueueFamilyProperties = lk.downcallHandle(vk.find("vkGetPhysicalDeviceQueueFamilyProperties").orElseThrow(),
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetPhysicalDeviceMemoryProperties = lk.downcallHandle(vk.find("vkGetPhysicalDeviceMemoryProperties").orElseThrow(),
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkCreateDevice = lk.downcallHandle(vk.find("vkCreateDevice").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetDeviceQueue = lk.downcallHandle(vk.find("vkGetDeviceQueue").orElseThrow(),
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
            var vkCreateCommandPool = lk.downcallHandle(vk.find("vkCreateCommandPool").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));

            MemorySegment appInfo = gpuArena.allocate(48, 8);
            appInfo.set(ValueLayout.JAVA_INT, 0, 0);
            appInfo.set(ValueLayout.ADDRESS, 16, gpuArena.allocateFrom("VOLT-RDNA4-ACCEL", StandardCharsets.UTF_8));
            appInfo.set(ValueLayout.JAVA_INT, 44, (1 << 22) | (3 << 12));

            MemorySegment ci = gpuArena.allocate(64, 8);
            ci.set(ValueLayout.JAVA_INT, 0, 1);
            ci.set(ValueLayout.ADDRESS, 24, appInfo);

            MemorySegment pInst = gpuArena.allocate(ValueLayout.ADDRESS);
            if ((int) vkCreateInstance.invokeExact(ci, MemorySegment.NULL, pInst) != 0) return false;
            MemorySegment instance = pInst.get(ValueLayout.ADDRESS, 0);

            MemorySegment pCount = gpuArena.allocate(ValueLayout.JAVA_INT);
            vkEnumeratePhysicalDevices.invokeExact(instance, pCount, MemorySegment.NULL);
            int count = pCount.get(ValueLayout.JAVA_INT, 0);
            if (count <= 0) return false;
            MemorySegment devs = gpuArena.allocate(ValueLayout.ADDRESS, count);
            vkEnumeratePhysicalDevices.invokeExact(instance, pCount, devs);
            MemorySegment physDev = devs.getAtIndex(ValueLayout.ADDRESS, 0);

            MemorySegment qCount = gpuArena.allocate(ValueLayout.JAVA_INT);
            vkGetPhysicalDeviceQueueFamilyProperties.invokeExact(physDev, qCount, MemorySegment.NULL);
            int qFamilies = qCount.get(ValueLayout.JAVA_INT, 0);
            MemorySegment qProps = gpuArena.allocate(qFamilies * 24L, 8);
            vkGetPhysicalDeviceQueueFamilyProperties.invokeExact(physDev, qCount, qProps);
            int computeFam = 0;
            for (int q = 0; q < qFamilies; q++) {
                if ((qProps.get(ValueLayout.JAVA_INT, q * 24L) & 0x2) != 0) { computeFam = q; break; }
            }

            MemorySegment memProps = gpuArena.allocate(1024, 8);
            vkGetPhysicalDeviceMemoryProperties.invokeExact(physDev, memProps);
            int memTypeCount = memProps.get(ValueLayout.JAVA_INT, 0);
            int hostVisIdx = 0;
            for (int m = 0; m < memTypeCount; m++) {
                int flags = memProps.get(ValueLayout.JAVA_INT, 4 + m * 8L);
                if ((flags & 0x6) == 0x6) { hostVisIdx = m; break; }
            }

            MemorySegment prio = gpuArena.allocateFrom(ValueLayout.JAVA_FLOAT, 1.0f);
            MemorySegment qci = gpuArena.allocate(40, 8);
            qci.set(ValueLayout.JAVA_INT, 0, 2);
            qci.set(ValueLayout.JAVA_INT, 16, computeFam);
            qci.set(ValueLayout.JAVA_INT, 20, 1);
            qci.set(ValueLayout.ADDRESS, 24, prio);

            MemorySegment dci = gpuArena.allocate(72, 8);
            dci.set(ValueLayout.JAVA_INT, 0, 3);
            dci.set(ValueLayout.JAVA_INT, 20, 1);
            dci.set(ValueLayout.ADDRESS, 24, qci);

            MemorySegment pDev = gpuArena.allocate(ValueLayout.ADDRESS);
            if ((int) vkCreateDevice.invokeExact(physDev, dci, MemorySegment.NULL, pDev) != 0) return false;
            device = pDev.get(ValueLayout.ADDRESS, 0);

            MemorySegment pQ = gpuArena.allocate(ValueLayout.ADDRESS);
            vkGetDeviceQueue.invokeExact(device, computeFam, 0, pQ);
            queue = pQ.get(ValueLayout.ADDRESS, 0);

            MemorySegment cpci = gpuArena.allocate(24, 8);
            cpci.set(ValueLayout.JAVA_INT, 0, 39);
            cpci.set(ValueLayout.JAVA_INT, 16, 0x2);
            cpci.set(ValueLayout.JAVA_INT, 20, computeFam);
            MemorySegment pCp = gpuArena.allocate(ValueLayout.ADDRESS);
            vkCreateCommandPool.invokeExact(device, cpci, MemorySegment.NULL, pCp);
            cmdPool = pCp.get(ValueLayout.ADDRESS, 0);

            long bufBytes = MAX_FLOATS * 4L;
            inBuf = VulkanBufferHelper.createMappedStorageBuffer(gpuArena, vk, device, hostVisIdx, bufBytes);
            outBuf = VulkanBufferHelper.createMappedStorageBuffer(gpuArena, vk, device, hostVisIdx, bufBytes);
            pipe = VulkanPipelineHelper.buildTwoBufferPipeline(gpuArena, vk, device, Rdna4ShaderCode.SPIRV_FMA_64, inBuf, outBuf, bufBytes);

            available = true;
            System.out.println("=== RDNA-4 RX 9060 XT VULKAN COMPUTE TURBO ONLINE (16GB VRAM READY) ===");
            return true;
        } catch (Throwable t) {
            System.out.println("Vulkan-Init Fallback auf Zen-5 AVX-512: " + t.getMessage());
            available = false;
            return false;
        }
    }

    public static boolean isAvailable() {
        return init();
    }
}

