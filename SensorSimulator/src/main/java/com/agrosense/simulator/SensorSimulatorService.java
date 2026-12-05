package com.agrosense.simulator;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.common.model.MesureCapteur;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Simulateur multi-fermes générant des mesures réalistes et les envoyant via UDP.
 */
public class SensorSimulatorService {

    private static final Logger LOG = LoggerFactory.getLogger(SensorSimulatorService.class);

    private final String targetHost;
    private final int targetPort;
    private final int intervalSeconds;
    private final Random random = new Random();
    private final double[] soilMoisture = {42.0, 58.0, 28.0}; // Tomates, Pommes de terre, Blé
    private ScheduledExecutorService scheduler;

    public SensorSimulatorService(String targetHost, int targetPort, int intervalSeconds) {
        this.targetHost = targetHost;
        this.targetPort = targetPort;
        this.intervalSeconds = Math.max(1, intervalSeconds);
    }

    /**
     * Démarre l'envoi périodique des mesures pour les 3 fermes.
     */
    public synchronized void start() {
        if (scheduler != null && !scheduler.isShutdown()) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sensor-simulator-thread");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(this::sendBatch, 0, intervalSeconds, TimeUnit.SECONDS);
        LOG.info("SensorSimulator démarré -> {}:{} (intervalle: {}s)", targetHost, targetPort, intervalSeconds);
    }

    /**
     * Génère et envoie une mesure UDP pour chacune des 3 exploitations agricoles.
     */
    public void sendBatch() {
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress address = InetAddress.getByName(targetHost);
            for (int fermeId = 1; fermeId <= 3; fermeId++) {
                MesureCapteur mesure = generateRealisticMeasurement(fermeId);
                byte[] data = mesure.toUdpPayload().getBytes(StandardCharsets.UTF_8);
                DatagramPacket packet = new DatagramPacket(data, data.length, address, targetPort);
                socket.send(packet);
                LOG.debug("UDP envoyé [Ferme {}] -> {}", fermeId, mesure.toUdpPayload());
            }
        } catch (Exception e) {
            LOG.error("Erreur lors de l'envoi UDP des capteurs", e);
        }
    }

    public MesureCapteur generateRealisticMeasurement(int fermeId) {
        int idx = Math.max(0, Math.min(2, fermeId - 1));
        double precip = random.nextDouble() < 0.15 ? round2(random.nextDouble() * 12.0) : 0.0;
        double delta = precip > 0 ? precip * 1.4 : -(0.5 + random.nextDouble() * 2.5);
        soilMoisture[idx] = Math.max(12.0, Math.min(92.0, soilMoisture[idx] + delta));

        // Réinitialisation douce si le sol devient trop sec pour simuler un cycle continu
        if (soilMoisture[idx] <= 15.0 && random.nextDouble() < 0.35) {
            soilMoisture[idx] = 62.0;
        }

        double baseTemp = (fermeId == 1) ? 28.0 : (fermeId == 2 ? 22.0 : 25.0);
        double temp = round2(baseTemp + (random.nextDouble() * 10.0 - 3.0));
        double humAir = round2(Math.max(25.0, Math.min(95.0, 65.0 - (temp - 24.0) * 1.5 + precip)));

        return new MesureCapteur(fermeId, temp, round2(soilMoisture[idx]), humAir, precip);
    }

    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            LOG.info("SensorSimulator arrêté.");
        }
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public static void main(String[] args) throws InterruptedException {
        int interval = args.length > 0 ? Integer.parseInt(args[0]) : AgroSenseConstants.DEFAULT_SENSOR_INTERVAL_SEC;
        SensorSimulatorService service = new SensorSimulatorService(
                AgroSenseConstants.DEFAULT_HOST,
                AgroSenseConstants.UDP_SERVER_PORT,
                interval
        );
        service.start();
        Runtime.getRuntime().addShutdownHook(new Thread(service::stop));
        Thread.currentThread().join();
    }
}
