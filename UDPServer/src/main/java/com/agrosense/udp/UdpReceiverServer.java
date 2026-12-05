package com.agrosense.udp;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.common.model.MesureCapteur;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Serveur UDP recevant les paquets des capteurs agricoles, validant les données
 * et les transmettant au serveur central via MesureListener.
 */
public class UdpReceiverServer {

    private static final Logger LOG = LoggerFactory.getLogger(UdpReceiverServer.class);
    private static final int BUFFER_SIZE = 1024;

    private final int port;
    private final MesureListener listener;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private DatagramSocket socket;
    private ExecutorService executor;

    public UdpReceiverServer(int port, MesureListener listener) {
        this.port = port;
        this.listener = listener;
    }

    public synchronized void start() {
        if (running.get()) {
            return;
        }
        running.set(true);
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "udp-receiver-thread");
            t.setDaemon(true);
            return t;
        });
        executor.submit(this::listenLoop);
    }

    private void listenLoop() {
        try (DatagramSocket ds = new DatagramSocket(port)) {
            this.socket = ds;
            LOG.info("UDPServer à l'écoute sur le port {}", port);
            byte[] buffer = new byte[BUFFER_SIZE];

            while (running.get()) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                ds.receive(packet);
                String payload = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
                processPacket(payload);
            }
        } catch (SocketException se) {
            if (running.get()) {
                LOG.error("Erreur socket UDP sur le port {}", port, se);
            } else {
                LOG.info("UDPServer fermé proprement.");
            }
        } catch (Exception e) {
            LOG.error("Erreur inattendue dans UDPServer", e);
        } finally {
            running.set(false);
        }
    }

    private void processPacket(String payload) {
        try {
            MesureCapteur mesure = MesureCapteur.fromUdpPayload(payload);
            if (listener != null) {
                listener.onMesureRecue(mesure);
            }
        } catch (IllegalArgumentException ex) {
            LOG.warn("Paquet UDP rejeté (données invalides) : {} | Raison : {}", payload, ex.getMessage());
        }
    }

    public synchronized void stop() {
        running.set(false);
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    public static void main(String[] args) throws InterruptedException {
        UdpReceiverServer server = new UdpReceiverServer(
                AgroSenseConstants.UDP_SERVER_PORT,
                m -> LOG.info("Mesure reçue -> Ferme {} | T={}°C | Sol={}% | Air={}% | Pluie={}mm",
                        m.getFermeId(), m.getTemperature(), m.getHumiditeSol(), m.getHumiditeAir(), m.getPrecipitations())
        );
        server.start();
        Thread.currentThread().join();
    }
}
