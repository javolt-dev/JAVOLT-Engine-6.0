package de.smarthome.volt;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

public class VoltUdpWledSync {

    public static void main(String[] args) {
        String ipAddress = "192.168.1.1"; // IP-Adresse des ZielgerÃ¤ts
        int port = 21324; // Portnummer

        try {
            // Erstelle einen DatagramSocket
            DatagramSocket socket = new DatagramSocket();

            // Die Nachricht, die gesendet werden soll
            String message = "Hello, WLED!";
            byte[] buffer = message.getBytes();

            // Erstelle einen DatagramPacket mit der Nachricht und dem Ziel
            InetAddress address = InetAddress.getByName(ipAddress);
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length, address, port);

            // Sende den Packet
            socket.send(packet);
            System.out.println("Nachricht gesendet: " + message);

            // SchlieÃAe den Socket
            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}