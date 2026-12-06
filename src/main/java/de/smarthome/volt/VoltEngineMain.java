package de.smarthome.volt;

import de.smarthome.volt.gguf.GgufHeaderReader;
import de.smarthome.volt.simd.Zen5Avx512Benchmark;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

public class VoltEngineMain {
    public static void main(String[] args) throws Exception {
        System.out.println("=== VOLT-ENGINE BOOT (Port 11435) ===");
        Path ollamaBlobs = Path.of("F:\\SmartHome\\volt_models\\blobs");

        if (Files.exists(ollamaBlobs)) {
            System.out.println("Scanne SmartHome Ollama-Blobs (Read-Only): " + ollamaBlobs);
            try (Stream<Path> s = Files.list(ollamaBlobs)) {
                for (Path p : s.filter(Files::isRegularFile).toList()) {
                    if (Files.size(p) > 100_000_000L) {
                        System.out.println("Pruefe Blob: " + p.getFileName());
                        GgufHeaderReader.readHeader(p);
 GgufTensorIndex.inspectTensors(p, 5);
                    }
                }
            }
        } else {
            System.out.println("Hinweis: Pfad nicht gefunden -> " + ollamaBlobs);
        }
        System.out.println();
        Zen5Avx512Benchmark.main(args);
 System.out.println();
 Zen5MultiCoreEngine.runBenchmark();
 System.out.println();
 Q4KZen5Kernel.runQ4KBenchmark();
 System.out.println();
 RealLayerInferenceTest.runFirstRealQ4KLayer();
 System.out.println();
 Zen5TransformerMath.runSelfTest();
 System.out.println();
 VulkanGpuProbe.detectAmdGpu();
 System.out.println();
 VulkanComputeEngine.initComputeContext();
 System.out.println();
 VulkanShaderFlex.runRdna4ShaderFlex();
 System.out.println();
 VoltServer.startServer(11435);
    }
}
