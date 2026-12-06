package de.smarthome.volt;

import java.lang.foreign.*;

public class VulkanBufferHelper {
    public record GpuBuffer(MemorySegment buffer, MemorySegment memory, MemorySegment mapped) {}

    public static GpuBuffer createMappedStorageBuffer(
            Arena arena, SymbolLookup vk, MemorySegment dev, int memTypeIdx, long bytes) throws Throwable {
        Linker lk = Linker.nativeLinker();
        var vkCreateBuffer = lk.downcallHandle(vk.find("vkCreateBuffer").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkGetBufferMemoryRequirements = lk.downcallHandle(vk.find("vkGetBufferMemoryRequirements").orElseThrow(),
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkAllocateMemory = lk.downcallHandle(vk.find("vkAllocateMemory").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        var vkBindBufferMemory = lk.downcallHandle(vk.find("vkBindBufferMemory").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
        var vkMapMemory = lk.downcallHandle(vk.find("vkMapMemory").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));

        MemorySegment bci = arena.allocate(56, 8);
        bci.set(ValueLayout.JAVA_INT, 0, 12); // VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO
        bci.set(ValueLayout.JAVA_LONG, 24, bytes);
        bci.set(ValueLayout.JAVA_INT, 32, 0x80); // VK_BUFFER_USAGE_STORAGE_BUFFER_BIT

        MemorySegment pBuf = arena.allocate(ValueLayout.ADDRESS);
        int rb = (int) vkCreateBuffer.invokeExact(dev, bci, MemorySegment.NULL, pBuf);
        MemorySegment buf = pBuf.get(ValueLayout.ADDRESS, 0);

        MemorySegment req = arena.allocate(24, 8);
        vkGetBufferMemoryRequirements.invokeExact(dev, buf, req);
        long allocSize = req.get(ValueLayout.JAVA_LONG, 0);

        MemorySegment mai = arena.allocate(32, 8);
        mai.set(ValueLayout.JAVA_INT, 0, 5); // VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO
        mai.set(ValueLayout.JAVA_LONG, 16, allocSize);
        mai.set(ValueLayout.JAVA_INT, 24, memTypeIdx);

        MemorySegment pMem = arena.allocate(ValueLayout.ADDRESS);
        int rm = (int) vkAllocateMemory.invokeExact(dev, mai, MemorySegment.NULL, pMem);
        MemorySegment mem = pMem.get(ValueLayout.ADDRESS, 0);

        int rBind = (int) vkBindBufferMemory.invokeExact(dev, buf, mem, 0L);
        MemorySegment pMap = arena.allocate(ValueLayout.ADDRESS);
        int rMap = (int) vkMapMemory.invokeExact(dev, mem, 0L, bytes, 0, pMap);
        if ((rb | rm | rBind | rMap) != 0) {
            throw new IllegalStateException("Buffer-Init Fehlercode: " + rb + "/" + rm + "/" + rBind + "/" + rMap);
        }
        MemorySegment mapped = pMap.get(ValueLayout.ADDRESS, 0).reinterpret(bytes, arena, null);
        return new GpuBuffer(buf, mem, mapped);
    }
}