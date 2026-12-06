package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;

public class VulkanShaderFlex {
    public static void runRdna4ShaderFlex() {
        System.out.println("=== VOLT-ENGINE RDNA-4 SPIR-V COMPUTE SHADER FLEX ===");
        int elements = 4_194_304;
        long bufBytes = elements * 4L;

        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup vk = SymbolLookup.libraryLookup("vulkan-1", arena);
            Linker lk = Linker.nativeLinker();

            var vkCreateInstance = lk.downcallHandle(vk.find("vkCreateInstance").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkEnumeratePhysicalDevices = lk.downcallHandle(vk.find("vkEnumeratePhysicalDevices").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetPhysicalDeviceMemoryProperties = lk.downcallHandle(vk.find("vkGetPhysicalDeviceMemoryProperties").orElseThrow(), FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkCreateDevice = lk.downcallHandle(vk.find("vkCreateDevice").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkGetDeviceQueue = lk.downcallHandle(vk.find("vkGetDeviceQueue").orElseThrow(), FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
            var vkCreateCommandPool = lk.downcallHandle(vk.find("vkCreateCommandPool").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkAllocateCommandBuffers = lk.downcallHandle(vk.find("vkAllocateCommandBuffers").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkBeginCommandBuffer = lk.downcallHandle(vk.find("vkBeginCommandBuffer").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkCmdBindPipeline = lk.downcallHandle(vk.find("vkCmdBindPipeline").orElseThrow(), FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
            var vkCmdBindDescriptorSets = lk.downcallHandle(vk.find("vkCmdBindDescriptorSets").orElseThrow(), FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
            var vkCmdDispatch = lk.downcallHandle(vk.find("vkCmdDispatch").orElseThrow(), FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
            var vkEndCommandBuffer = lk.downcallHandle(vk.find("vkEndCommandBuffer").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
            var vkQueueSubmit = lk.downcallHandle(vk.find("vkQueueSubmit").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            var vkQueueWaitIdle = lk.downcallHandle(vk.find("vkQueueWaitIdle").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));

            MemorySegment appInfo = arena.allocate(48, 8);
            appInfo.set(ValueLayout.JAVA_INT, 0, 0);
            appInfo.set(ValueLayout.ADDRESS, 16, arena.allocateFrom("VOLT-FLEX", StandardCharsets.UTF_8));
            appInfo.set(ValueLayout.JAVA_INT, 44, (1 << 22) | (3 << 12));
            MemorySegment ci = arena.allocate(64, 8);
            ci.set(ValueLayout.JAVA_INT, 0, 1);
            ci.set(ValueLayout.ADDRESS, 24, appInfo);

            MemorySegment pInst = arena.allocate(ValueLayout.ADDRESS);
            int r0 = (int) vkCreateInstance.invokeExact(ci, MemorySegment.NULL, pInst);
            MemorySegment inst = pInst.get(ValueLayout.ADDRESS, 0);

            MemorySegment pCnt = arena.allocate(ValueLayout.JAVA_INT);
            int r1 = (int) vkEnumeratePhysicalDevices.invokeExact(inst, pCnt, MemorySegment.NULL);
            MemorySegment devs = arena.allocate(ValueLayout.ADDRESS, 1);
            int r2 = (int) vkEnumeratePhysicalDevices.invokeExact(inst, pCnt, devs);
            MemorySegment phys = devs.getAtIndex(ValueLayout.ADDRESS, 0);

            MemorySegment memProps = arena.allocate(528, 8);
            vkGetPhysicalDeviceMemoryProperties.invokeExact(phys, memProps);
            int mCount = memProps.get(ValueLayout.JAVA_INT, 0);
            int memTypeIdx = 0;
            for (int i = 0; i < mCount; i++) {
                if ((memProps.get(ValueLayout.JAVA_INT, 4 + i * 8L) & 0x6) == 0x6) { memTypeIdx = i; break; }
            }

            MemorySegment prio = arena.allocateFrom(ValueLayout.JAVA_FLOAT, 1.0f);
            MemorySegment qci = arena.allocate(40, 8);
            qci.set(ValueLayout.JAVA_INT, 0, 2);
            qci.set(ValueLayout.JAVA_INT, 20, 1);
            qci.set(ValueLayout.JAVA_INT, 24, 1);
            qci.set(ValueLayout.ADDRESS, 32, prio);
            MemorySegment dci = arena.allocate(72, 8);
            dci.set(ValueLayout.JAVA_INT, 0, 3);
            dci.set(ValueLayout.JAVA_INT, 20, 1);
            dci.set(ValueLayout.ADDRESS, 24, qci);

            MemorySegment pDev = arena.allocate(ValueLayout.ADDRESS);
            int r3 = (int) vkCreateDevice.invokeExact(phys, dci, MemorySegment.NULL, pDev);
            MemorySegment dev = pDev.get(ValueLayout.ADDRESS, 0);
            MemorySegment pQ = arena.allocate(ValueLayout.ADDRESS);
            vkGetDeviceQueue.invokeExact(dev, 1, 0, pQ);
            MemorySegment queue = pQ.get(ValueLayout.ADDRESS, 0);

            var inBuf = VulkanBufferHelper.createMappedStorageBuffer(arena, vk, dev, memTypeIdx, bufBytes);
            var outBuf = VulkanBufferHelper.createMappedStorageBuffer(arena, vk, dev, memTypeIdx, bufBytes);
            for (int i = 0; i < elements; i++) inBuf.mapped().setAtIndex(ValueLayout.JAVA_FLOAT, i, 1.0f + (i % 7) * 0.1f);

            var pipe = VulkanPipelineHelper.buildTwoBufferPipeline(arena, vk, dev, Rdna4ShaderCode.SPIRV_FMA_64, inBuf, outBuf, bufBytes);

            MemorySegment cpInfo = arena.allocate(24, 8);
            cpInfo.set(ValueLayout.JAVA_INT, 0, 39);
            cpInfo.set(ValueLayout.JAVA_INT, 20, 1);
            MemorySegment pCp = arena.allocate(ValueLayout.ADDRESS);
            int r4 = (int) vkCreateCommandPool.invokeExact(dev, cpInfo, MemorySegment.NULL, pCp);

            MemorySegment cbai = arena.allocate(32, 8);
            cbai.set(ValueLayout.JAVA_INT, 0, 40);
            cbai.set(ValueLayout.ADDRESS, 16, pCp.get(ValueLayout.ADDRESS, 0));
            cbai.set(ValueLayout.JAVA_INT, 28, 1);
            MemorySegment pCb = arena.allocate(ValueLayout.ADDRESS);
            int r5 = (int) vkAllocateCommandBuffers.invokeExact(dev, cbai, pCb);
            MemorySegment cmdBuf = pCb.get(ValueLayout.ADDRESS, 0);

            MemorySegment cbbi = arena.allocate(32, 8);
            cbbi.set(ValueLayout.JAVA_INT, 0, 42);
            int r6 = (int) vkBeginCommandBuffer.invokeExact(cmdBuf, cbbi);
            vkCmdBindPipeline.invokeExact(cmdBuf, 1, pipe.pipeline());
            vkCmdBindDescriptorSets.invokeExact(cmdBuf, 1, pipe.layout(), 0, 1, pipe.descSetPtr(), 0, MemorySegment.NULL);
            vkCmdDispatch.invokeExact(cmdBuf, elements / 64, 1, 1);
            int r7 = (int) vkEndCommandBuffer.invokeExact(cmdBuf);

            MemorySegment si = arena.allocate(72, 8);
            si.set(ValueLayout.JAVA_INT, 0, 4);
            si.set(ValueLayout.JAVA_INT, 40, 1);
            si.set(ValueLayout.ADDRESS, 48, pCb);

            long t0 = System.nanoTime();
            int r8 = (int) vkQueueSubmit.invokeExact(queue, 1, si, MemorySegment.NULL);
            int r9 = (int) vkQueueWaitIdle.invokeExact(queue);
            double ms = (System.nanoTime() - t0) / 1e6;

            float out0 = outBuf.mapped().getAtIndex(ValueLayout.JAVA_FLOAT, 0);
            float outLast = outBuf.mapped().getAtIndex(ValueLayout.JAVA_FLOAT, elements - 1);
            double gflops = ((double) elements * 128.0 / 1e9) / (ms / 1000.0);

            System.out.printf(" -> RDNA-4 DISPATCH: 4.194.304 GPU-Threads (65.536 Workgroups x 64) | Codes: %d%n",
                    r0 | r1 | r2 | r3 | r4 | r5 | r6 | r7 | r8 | r9);
            System.out.printf(" -> GPU-Zeit: %.3f ms | Shader-Durchsatz: %.2f GFLOP/s | out[0]=%.4f, out[last]=%.4f%n",
                    ms, gflops, out0, outLast);
        } catch (Throwable t) {
            System.out.println("ShaderFlex Fehler: " + t.getMessage());
        }
    }
}