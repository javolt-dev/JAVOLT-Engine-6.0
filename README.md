# JAVOLT-Engine-6.0
# ⚡ JAVOLT ENGINE 6.0 — Distributed Edge-AI, 66-FPS Stage Lighting & Smart-Home OS

![Java](https://shields.io)
![GPU](https://shields.io)
![Edge Node](https://shields.io)
![WLED](https://shields.io)

**JAVOLT ENGINE 6.0** ist ein vollständig eigenständig entwickeltes, verteiltes Echtzeit-Smart-Home- und Edge-AI-Betriebssystem (~4.117 Zeilen reiner Java-Core-Code, ~11.500 Zeilen C-Äquivalent) ohne Cloud-Zwang und ohne schwere Drittanbieter-Frameworks.

---

## 🏗️ System-Architektur

```text
+-------------------------------------------------------------------+

| PIKACHU (Master-Workstation | Windows) |
| AMD Ryzen 5 9600X (AVX-512) + RX 9060 XT (16GB VRAM) |
| |
| +-----------------------+ +--------------------------------+ |
| | JAVOLT ENGINE 6.0 |--->| Vulkan Compute Core (:8089) | |
| | (49 Java-Module) | | Lokale LLM-Inferenz (~1.8s) | |
| +-----------+-----------+ +--------------------------------+ |
| | |
| +----[ 66-FPS UDP Stream ]----> 300x WLED Strip |
| | (2.5mm² + Wago) |
| | |
| +----[ 100-Byte UDP HUD ]-----> PICHU (Couch Node) |
+-------------------------------------------------------------------+
                                                      |
                                                      v
                                    +-------------------------------+

                                    | PICHU (Sony VAIO | Debian) |
                                    | - Zero-Flash RAM/NVMe Offload|
                                    | - 3D-Vektor-HUD & Voice Wake |
                                    | - Offline Piper-TTS (Thorsten)|
                                    +-------------------------------+
```

---

## 🚀 Kern-Features

* **Lokale Vulkan-GPU-KI (`RX 9060 XT 16GB`):** Direkt gekoppelte lokale LLM-Inferenz ohne Cloud-Abhängigkeit, ohne Ollama-Overhead und mit ~1,8 Sekunden Antwortzeit.
* **Verteilter Edge-Satellit (`Pichu`):** Ein vor dem Elektroschrott geretteter Sony VAIO unter Debian dient als verschleißfreier Couch-Satellit. Kommuniziert über ein eigenes **100-Byte-UDP-Vektor-Protokoll** und lagert Schreibzugriffe komplett aus.
* **66-FPS Echtzeit-Bühnenlicht & Ambilight:** Eigene Audio-Frequenzweiche und Farb-Engine für 300 adressierbare WLEDs mit dynamischen Effekten und Master-Dimmer.
* **Self-Healing & Doppel-Backup:** Integrierter `JAVA-HOLY-FIX`-Compiler-Watchdog sowie automatisches 20-GB-Doppel-Backup über beide Knoten hinweg.

---

## 🛠️ Hardware & Nachhaltigkeits-Stack

| Komponente | Spezifikation | Besonderheit |
| :--- | :--- | :--- |
| **Master-Node (`Pikachu`)** | Ryzen 5 9600X + AMD RX 9060 XT (16 GB) | Haupt-Compute, Vulkan-Inferenz & Master-UI |
| **Couch-Node (`Pichu`)** | Sony VAIO Laptop (Debian Linux) | Hardware-Rettung, 100B-UDP-HUD & Sprach-Satellit |
| **Licht-Elektrik** | 300x WS2812B/WLED + ESP32 | Eigenbau (~80 €), **2,5 mm² Querschnitt**, Crimp-Verbinder & Wago-Klemmen |
| **Audio-System** | Yamaha Pro Logic Verstärker + Lautsprecher | HiFi-Rettung (~40 €) vor dem Schrott bewahrt |

---

## 📂 Projektstruktur

* `src/main/java/de/smarthome/volt/` — Kern-Engine (UI, Router, Vulkan-Bridge, WLED-Engine, UDP-Telemetrie)
* `JAVA-HOLY-FIX.ps1` — Automatisierte Build-, Patch- & Selbstheilungs-Pipeline

