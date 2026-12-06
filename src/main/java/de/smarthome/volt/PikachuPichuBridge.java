package de.smarthome.volt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PikachuPichuBridge {

    private static final String PIKACHU_IP = "127.0.0.1";
    private static final int PIKACHU_PORT = 11434;
    private static final int STATUS_COLOR_HOLD_TIME = 30000; // 30 seconds in milliseconds
    private static final String MOSQUITTO_BROKER = "localhost";
    private static final int MOSQUITTO_PORT = 1883;
    private static final String DEEZER_APP = "MUSIC";
    private static final String OTHER_APP = "VIDEO";

    private ExecutorService executor;
    private Socket sshConnection;
    private boolean pichuMuted;
    private long lastAudioActivity;
    private String currentLightMode;

    public PikachuPichuBridge() {
        executor = Executors.newSingleThreadExecutor();
        pichuMuted = false;
        lastAudioActivity = System.currentTimeMillis();
        currentLightMode = "DEFAULT";
    }

    public void start() {
        connectToPichu();
        monitorAudio();
        reconnectSshLoop();
    }

    private void connectToPichu() {
        try {
            sshConnection = new Socket(PIKACHU_IP, PIKACHU_PORT);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void monitorAudio() {
        executor.submit(() -> {
            while (true) {
                if (isAudioActive()) {
                    lastAudioActivity = System.currentTimeMillis();
                    if (!pichuMuted) {
                        mutePichu();
                    }
                    publishAudioOwnerState(OTHER_APP);
                } else {
                    if (System.currentTimeMillis() - lastAudioActivity > STATUS_COLOR_HOLD_TIME) {
                        if (pichuMuted) {
                            unmutePichu();
                        }
                        publishAudioOwnerState(currentLightMode);
                    }
                }
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    private void reconnectSshLoop() {
        executor.submit(() -> {
            while (true) {
                if (sshConnection == null || sshConnection.isClosed()) {
                    connectToPichu();
                }
                try {
                    Thread.sleep(10000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    private boolean isAudioActive() {
        // Placeholder for actual audio detection logic
        return Math.random() > 0.9; // Simulate 10% chance of active audio
    }

    private void mutePichu() {
        pichuMuted = true;
        sendSshCommand("mute");
    }

    private void unmutePichu() {
        pichuMuted = false;
        sendSshCommand("unmute");
    }

    private void sendSshCommand(String command) {
        if (sshConnection != null && !sshConnection.isClosed()) {
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(sshConnection.getInputStream()));
                // Placeholder for sending command to SSH
                System.out.println("Sending command: " + command);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void publishAudioOwnerState(String state) {
        // Placeholder for publishing to Mosquitto broker
        System.out.println("Publishing audio owner state: " + state);
    }

    public static void main(String[] args) {
        PikachuPichuBridge bridge = new PikachuPichuBridge();
        bridge.start();
    }
}