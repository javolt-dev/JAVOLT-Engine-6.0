package de.smarthome.volt;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

public class VoltRx9060GpuKernel {
    private static boolean initialized = false;
    private static boolean gpuAvailable = false;
    private static Arena gpuArena = Arena.ofShared();
    private static MemorySegment ctx, queue, kernel, xBuf = MemorySegment.NULL, outBuf = MemorySegment.NULL;
 private static long xCap = 0, outCap = 0;
    private static MethodHandle clCreateBuffer, clEnqueueWriteBuffer, clSetKernelArg, clEnqueueNDRangeKernel, clEnqueueReadBuffer, clFinish;
    private static final ConcurrentHashMap<Long, MemorySegment> vramWeights = new ConcurrentHashMap<>();

    private static final String CL_SRC = """
        inline float halfToFloat(ushort h) {
            uint s = (h >> 15) & 1u;
            uint e = (h >> 10) & 0x1Fu;
            uint m = h & 0x3FFu;
            if (e == 0u) return (s ? -1.0f : 1.0f) * ldexp((float)m, -24);
            if (e == 31u) return m ? NAN : (s ? -INFINITY : INFINITY);
            return (s ? -1.0f : 1.0f) * ldexp((float)(m | 0x400u), (int)e - 25);
        }
        __kernel void q4k_matvec(__global const uchar* w, __global const float* x, __global float* out, int cols) {
            int r = get_global_id(0);
            int nb = cols >> 8;
            long rowOff = (long)r * (long)nb * 144L;
            float sum = 0.0f;
            for (int b = 0; b < nb; b++) {
                __global const uchar* blk = w + rowOff + (long)b * 144L;
                float d = halfToFloat((ushort)(blk[0] | (blk[1] << 8)));
                float dmin = halfToFloat((ushort)(blk[2] | (blk[3] << 8)));
                __global const uchar* sc = blk + 4;
                __global const uchar* qs = blk + 16;
                int xBase = b << 8;
                for (int j = 0; j < 4; j++) {
                    int is = j * 2;
                    uchar sc0 = (is < 4) ? (sc[is] & 63) : ((sc[is + 4] & 0xF) | ((sc[is - 4] >> 6) << 4));
                    uchar mn0 = (is < 4) ? (sc[is + 4] & 63) : ((sc[is + 4] >> 4) | ((sc[is] >> 6) << 4));
                    int is2 = is + 1;
                    uchar sc1 = (is2 < 4) ? (sc[is2] & 63) : ((sc[is2 + 4] & 0xF) | ((sc[is2 - 4] >> 6) << 4));
                    uchar mn1 = (is2 < 4) ? (sc[is2 + 4] & 63) : ((sc[is2 + 4] >> 4) | ((sc[is2] >> 6) << 4));
                    float d1 = d * (float)sc0, m1 = dmin * (float)mn0;
                    float d2 = d * (float)sc1, m2 = dmin * (float)mn1;
                    __global const uchar* q = qs + (j << 5);
                    int xb = xBase + (j << 6);
                    for (int l = 0; l < 32; l++) {
                        uchar v = q[l];
                        sum += (d1 * (float)(v & 0x0Fu) - m1) * x[xb + l];
                        sum += (d2 * (float)(v >> 4) - m2) * x[xb + 32 + l];
                    }
                }
            }
            out[r] = sum;
        }
        """;

    private static synchronized void init() {
        if (initialized) return;
        initialized = true;
        try {
            Linker lk = Linker.nativeLinker();
            SymbolLookup cl = SymbolLookup.libraryLookup("OpenCL.dll", gpuArena);
            var P = ValueLayout.ADDRESS;
            var I = ValueLayout.JAVA_INT;
            var L = ValueLayout.JAVA_LONG;

            MethodHandle clGetPlatformIDs = lk.downcallHandle(cl.find("clGetPlatformIDs").get(), FunctionDescriptor.of(I, I, P, P));
            MethodHandle clGetDeviceIDs = lk.downcallHandle(cl.find("clGetDeviceIDs").get(), FunctionDescriptor.of(I, P, L, I, P, P));
            MethodHandle clCreateContext = lk.downcallHandle(cl.find("clCreateContext").get(), FunctionDescriptor.of(P, P, I, P, P, P, P));
            MethodHandle clCreateCommandQueue = lk.downcallHandle(cl.find("clCreateCommandQueue").get(), FunctionDescriptor.of(P, P, P, L, P));
            MethodHandle clCreateProgramWithSource = lk.downcallHandle(cl.find("clCreateProgramWithSource").get(), FunctionDescriptor.of(P, P, I, P, P, P));
            MethodHandle clBuildProgram = lk.downcallHandle(cl.find("clBuildProgram").get(), FunctionDescriptor.of(I, P, I, P, P, P, P));
            MethodHandle clCreateKernel = lk.downcallHandle(cl.find("clCreateKernel").get(), FunctionDescriptor.of(P, P, P, P));

            clCreateBuffer = lk.downcallHandle(cl.find("clCreateBuffer").get(), FunctionDescriptor.of(P, P, L, L, P, P));
            clEnqueueWriteBuffer = lk.downcallHandle(cl.find("clEnqueueWriteBuffer").get(), FunctionDescriptor.of(I, P, P, I, L, L, P, I, P, P));
            clSetKernelArg = lk.downcallHandle(cl.find("clSetKernelArg").get(), FunctionDescriptor.of(I, P, I, L, P));
            clEnqueueNDRangeKernel = lk.downcallHandle(cl.find("clEnqueueNDRangeKernel").get(), FunctionDescriptor.of(I, P, P, I, P, P, P, I, P, P));
            clEnqueueReadBuffer = lk.downcallHandle(cl.find("clEnqueueReadBuffer").get(), FunctionDescriptor.of(I, P, P, I, L, L, P, I, P, P));
            clFinish = lk.downcallHandle(cl.find("clFinish").get(), FunctionDescriptor.of(I, P));

            MemorySegment plats = gpuArena.allocate(P, 4);
            MemorySegment numP = gpuArena.allocate(I);
            clGetPlatformIDs.invoke(4, plats, numP);
            int np = numP.get(I, 0);
            MemorySegment gpuDev = MemorySegment.NULL;
            for (int i = 0; i < np; i++) {
                MemorySegment plat = plats.getAtIndex(P, i);
                MemorySegment devs = gpuArena.allocate(P, 4);
                MemorySegment numD = gpuArena.allocate(I);
                if ((int) clGetDeviceIDs.invoke(plat, 4L, 4, devs, numD) == 0 && numD.get(I, 0) > 0) {
                    gpuDev = devs.getAtIndex(P, 0);
                    break;
                }
            }
            if (gpuDev.equals(MemorySegment.NULL)) return;

            MemorySegment err = gpuArena.allocate(I);
            MemorySegment devArr = gpuArena.allocate(P);
            devArr.set(P, 0, gpuDev);
            ctx = (MemorySegment) clCreateContext.invoke(MemorySegment.NULL, 1, devArr, MemorySegment.NULL, MemorySegment.NULL, err);
            queue = (MemorySegment) clCreateCommandQueue.invoke(ctx, gpuDev, 0L, err);

            MemorySegment srcSeg = gpuArena.allocateFrom(CL_SRC, StandardCharsets.UTF_8);
            MemorySegment srcPtrs = gpuArena.allocate(P);
            srcPtrs.set(P, 0, srcSeg);
            MemorySegment prog = (MemorySegment) clCreateProgramWithSource.invoke(ctx, 1, srcPtrs, MemorySegment.NULL, err);
            if ((int) clBuildProgram.invoke(prog, 1, devArr, MemorySegment.NULL, MemorySegment.NULL, MemorySegment.NULL) != 0) return;

            kernel = (MemorySegment) clCreateKernel.invoke(prog, gpuArena.allocateFrom("q4k_matvec"), err);
            gpuAvailable = !kernel.equals(MemorySegment.NULL);
            if (gpuAvailable) System.out.println("[RX-9060-XT] OpenCL RDNA-4 Q4_K Compute Kernel ONLINE!");
        } catch (Throwable t) {
            gpuAvailable = false;
        }
    }

    public static synchronized boolean tryGpuMatVec(MemorySegment wData, float[] x, float[] out, int rows, int cols) {
        if (!initialized) init();
        if (!gpuAvailable || (cols & 255) != 0) return false;
        try (Arena callArena = Arena.ofConfined()) {
            MemorySegment err = callArena.allocate(ValueLayout.JAVA_INT);
            MemorySegment wBuf = vramWeights.computeIfAbsent(wData.address(), addr -> {
                try {
                    long bytes = wData.byteSize();
                    MemorySegment b = (MemorySegment) clCreateBuffer.invoke(ctx, 4L, bytes, MemorySegment.NULL, err);
                    clEnqueueWriteBuffer.invoke(queue, b, 1, 0L, bytes, wData, 0, MemorySegment.NULL, MemorySegment.NULL);
                    return b;
                } catch (Throwable e) { return MemorySegment.NULL; }
            });
            if (wBuf.equals(MemorySegment.NULL)) return false;

            long xBytes = (long) cols * 4L;
            long outBytes = (long) rows * 4L;
            MemorySegment xHost = callArena.allocateFrom(ValueLayout.JAVA_FLOAT, x);
            MemorySegment outHost = callArena.allocate(outBytes);

            MemorySegment xBuf = (MemorySegment) clCreateBuffer.invoke(ctx, 4L, xBytes, MemorySegment.NULL, err);
            MemorySegment outBuf = (MemorySegment) clCreateBuffer.invoke(ctx, 2L, outBytes, MemorySegment.NULL, err);
            clEnqueueWriteBuffer.invoke(queue, xBuf, 0, 0L, xBytes, xHost, 0, MemorySegment.NULL, MemorySegment.NULL);

            MemorySegment a0 = callArena.allocate(ValueLayout.ADDRESS); a0.set(ValueLayout.ADDRESS, 0, wBuf);
            MemorySegment a1 = callArena.allocate(ValueLayout.ADDRESS); a1.set(ValueLayout.ADDRESS, 0, xBuf);
            MemorySegment a2 = callArena.allocate(ValueLayout.ADDRESS); a2.set(ValueLayout.ADDRESS, 0, outBuf);
            MemorySegment a3 = callArena.allocateFrom(ValueLayout.JAVA_INT, cols);

            clSetKernelArg.invoke(kernel, 0, 8L, a0);
            clSetKernelArg.invoke(kernel, 1, 8L, a1);
            clSetKernelArg.invoke(kernel, 2, 8L, a2);
            clSetKernelArg.invoke(kernel, 3, 4L, a3);

            MemorySegment gWork = callArena.allocateFrom(ValueLayout.JAVA_LONG, (long) rows);
            clEnqueueNDRangeKernel.invoke(queue, kernel, 1, MemorySegment.NULL, gWork, MemorySegment.NULL, 0, MemorySegment.NULL, MemorySegment.NULL);
            clEnqueueReadBuffer.invoke(queue, outBuf, 1, 0L, outBytes, outHost, 0, MemorySegment.NULL, MemorySegment.NULL);
            clFinish.invoke(queue);

            MemorySegment.copy(outHost, ValueLayout.JAVA_FLOAT, 0L, out, 0, rows);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}



