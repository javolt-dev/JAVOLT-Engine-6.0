package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;

public class VulkanPipelineHelper {
    public record ComputePipe(MemorySegment pipeline, MemorySegment layout, MemorySegment descSetPtr) {}

    public static ComputePipe buildTwoBufferPipeline(
            Arena arena, SymbolLookup vk, MemorySegment dev, int[] spirv,
            VulkanBufferHelper.GpuBuffer inBuf, VulkanBufferHelper.GpuBuffer outBuf, long bytes) throws Throwable {
        Linker lk = Linker.nativeLinker();
        var vkCreateShaderModule = lk.downcallHandle(vk.find("vkCreateShaderModule").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkCreateDescriptorSetLayout = lk.downcallHandle(vk.find("vkCreateDescriptorSetLayout").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkCreatePipelineLayout = lk.downcallHandle(vk.find("vkCreatePipelineLayout").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkCreateComputePipelines = lk.downcallHandle(vk.find("vkCreateComputePipelines").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkCreateDescriptorPool = lk.downcallHandle(vk.find("vkCreateDescriptorPool").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkAllocateDescriptorSets = lk.downcallHandle(vk.find("vkAllocateDescriptorSets").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkUpdateDescriptorSets = lk.downcallHandle(vk.find("vkUpdateDescriptorSets").orElseThrow(), FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));

        MemorySegment spvSeg = arena.allocate(spirv.length * 4L, 4);
        for (int i = 0; i < spirv.length; i++) spvSeg.setAtIndex(ValueLayout.JAVA_INT, i, spirv[i]);
        MemorySegment smci = arena.allocate(40, 8);
        smci.set(ValueLayout.JAVA_INT, 0, 16);
        smci.set(ValueLayout.JAVA_LONG, 24, spvSeg.byteSize());
        smci.set(ValueLayout.ADDRESS, 32, spvSeg);
        MemorySegment pSm = arena.allocate(ValueLayout.ADDRESS);
        int r1 = (int) vkCreateShaderModule.invokeExact(dev, smci, MemorySegment.NULL, pSm);

        MemorySegment bindings = arena.allocate(48, 8);
        for (int b = 0; b < 2; b++) {
            bindings.set(ValueLayout.JAVA_INT, b * 24L, b);
            bindings.set(ValueLayout.JAVA_INT, b * 24L + 4, 7);
            bindings.set(ValueLayout.JAVA_INT, b * 24L + 8, 1);
            bindings.set(ValueLayout.JAVA_INT, b * 24L + 12, 0x20);
        }
        MemorySegment dslci = arena.allocate(32, 8);
        dslci.set(ValueLayout.JAVA_INT, 0, 32);
        dslci.set(ValueLayout.JAVA_INT, 20, 2);
        dslci.set(ValueLayout.ADDRESS, 24, bindings);
        MemorySegment pDsl = arena.allocate(ValueLayout.ADDRESS);
        int r2 = (int) vkCreateDescriptorSetLayout.invokeExact(dev, dslci, MemorySegment.NULL, pDsl);

        MemorySegment plci = arena.allocate(48, 8);
        plci.set(ValueLayout.JAVA_INT, 0, 30);
        plci.set(ValueLayout.JAVA_INT, 20, 1);
        plci.set(ValueLayout.ADDRESS, 24, pDsl);
        MemorySegment pPl = arena.allocate(ValueLayout.ADDRESS);
        int r3 = (int) vkCreatePipelineLayout.invokeExact(dev, plci, MemorySegment.NULL, pPl);
        MemorySegment pipeLayout = pPl.get(ValueLayout.ADDRESS, 0);

        MemorySegment cpci = arena.allocate(96, 8);
        cpci.set(ValueLayout.JAVA_INT, 0, 29);
        cpci.set(ValueLayout.JAVA_INT, 24, 18);
        cpci.set(ValueLayout.JAVA_INT, 44, 0x20);
        cpci.set(ValueLayout.ADDRESS, 48, pSm.get(ValueLayout.ADDRESS, 0));
        cpci.set(ValueLayout.ADDRESS, 56, arena.allocateFrom("main", StandardCharsets.UTF_8));
        cpci.set(ValueLayout.ADDRESS, 72, pipeLayout);
        MemorySegment pPipe = arena.allocate(ValueLayout.ADDRESS);
        int r4 = (int) vkCreateComputePipelines.invokeExact(dev, MemorySegment.NULL, 1, cpci, MemorySegment.NULL, pPipe);

        MemorySegment poolSize = arena.allocate(8, 4);
        poolSize.set(ValueLayout.JAVA_INT, 0, 7);
        poolSize.set(ValueLayout.JAVA_INT, 4, 2);
        MemorySegment dpci = arena.allocate(40, 8);
        dpci.set(ValueLayout.JAVA_INT, 0, 33);
        dpci.set(ValueLayout.JAVA_INT, 20, 1);
        dpci.set(ValueLayout.JAVA_INT, 24, 1);
        dpci.set(ValueLayout.ADDRESS, 32, poolSize);
        MemorySegment pDp = arena.allocate(ValueLayout.ADDRESS);
        int r5 = (int) vkCreateDescriptorPool.invokeExact(dev, dpci, MemorySegment.NULL, pDp);

        MemorySegment dsai = arena.allocate(40, 8);
        dsai.set(ValueLayout.JAVA_INT, 0, 34);
        dsai.set(ValueLayout.ADDRESS, 16, pDp.get(ValueLayout.ADDRESS, 0));
        dsai.set(ValueLayout.JAVA_INT, 24, 1);
        dsai.set(ValueLayout.ADDRESS, 32, pDsl);
        MemorySegment pDs = arena.allocate(ValueLayout.ADDRESS);
        int r6 = (int) vkAllocateDescriptorSets.invokeExact(dev, dsai, pDs);
        MemorySegment descSet = pDs.get(ValueLayout.ADDRESS, 0);

        MemorySegment writes = arena.allocate(128, 8);
        MemorySegment bufInfos = arena.allocate(48, 8);
        MemorySegment[] raw = new MemorySegment[] { inBuf.buffer(), outBuf.buffer() };
        for (int b = 0; b < 2; b++) {
            bufInfos.set(ValueLayout.ADDRESS, b * 24L, raw[b]);
            bufInfos.set(ValueLayout.JAVA_LONG, b * 24L + 8, 0L);
            bufInfos.set(ValueLayout.JAVA_LONG, b * 24L + 16, bytes);
            long wOff = b * 64L;
            writes.set(ValueLayout.JAVA_INT, wOff, 35);
            writes.set(ValueLayout.ADDRESS, wOff + 16, descSet);
            writes.set(ValueLayout.JAVA_INT, wOff + 24, b);
            writes.set(ValueLayout.JAVA_INT, wOff + 32, 1);
            writes.set(ValueLayout.JAVA_INT, wOff + 36, 7);
            writes.set(ValueLayout.ADDRESS, wOff + 48, bufInfos.asSlice(b * 24L, 24));
        }
        vkUpdateDescriptorSets.invokeExact(dev, 2, writes, 0, MemorySegment.NULL);
        if ((r1 | r2 | r3 | r4 | r5 | r6) != 0) throw new IllegalStateException("Pipe-Init: " + r1 + r2 + r3 + r4 + r5 + r6);
        return new ComputePipe(pPipe.get(ValueLayout.ADDRESS, 0), pipeLayout, pDs);
    }
}