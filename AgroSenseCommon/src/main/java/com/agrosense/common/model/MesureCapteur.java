package com.agrosense.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Représente une mesure brute envoyée par les capteurs d'une exploitation agricole.
 */
public class MesureCapteur implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int fermeId;
    private double temperature;      // °C
    private double humiditeSol;      // %
    private double humiditeAir;      // %
    private double precipitations;   // mm
    private String timestamp;

    public MesureCapteur() {
        this.timestamp = LocalDateTime.now().format(FMT);
    }

    public MesureCapteur(int fermeId, double temperature, double humiditeSol,
                         double humiditeAir, double precipitations) {
        this.fermeId = fermeId;
        this.temperature = temperature;
        this.humiditeSol = humiditeSol;
        this.humiditeAir = humiditeAir;
        this.precipitations = precipitations;
        this.timestamp = LocalDateTime.now().format(FMT);
    }

    /**
     * Sérialise la mesure au format texte compact pour la transmission UDP.
     * Format : fermeId;temperature;humiditeSol;humiditeAir;precipitations;timestamp
     */
    public String toUdpPayload() {
        return String.format(java.util.Locale.US, "%d;%.2f;%.2f;%.2f;%.2f;%s",
                fermeId, temperature, humiditeSol, humiditeAir, precipitations, timestamp);
    }

    /**
     * Parse et valide un paquet UDP reçu.
     *
     * @throws IllegalArgumentException si le format ou les bornes physiques sont invalides.
     */
    public static MesureCapteur fromUdpPayload(String payload) {
        if (payload == null || payload.trim().isEmpty()) {
            throw new IllegalArgumentException("Paquet UDP vide.");
        }
        String[] parts = payload.trim().split(";");
        if (parts.length < 5) {
            throw new IllegalArgumentException("Format UDP invalide (attendu >= 5 champs) : " + payload);
        }
        int id = Integer.parseInt(parts[0].trim());
        double temp = Double.parseDouble(parts[1].trim());
        double humSol = Double.parseDouble(parts[2].trim());
        double humAir = Double.parseDouble(parts[3].trim());
        double precip = Double.parseDouble(parts[4].trim());

        if (id <= 0) {
            throw new IllegalArgumentException("Identifiant de ferme invalide : " + id);
        }
        if (temp < -30 || temp > 65) {
            throw new IllegalArgumentException("Température hors bornes (-30..65°C) : " + temp);
        }
        if (humSol < 0 || humSol > 100 || humAir < 0 || humAir > 100) {
            throw new IllegalArgumentException("Humidité hors bornes (0..100%)");
        }
        if (precip < 0 || precip > 500) {
            throw new IllegalArgumentException("Précipitations hors bornes (0..500 mm) : " + precip);
        }

        MesureCapteur m = new MesureCapteur(id, temp, humSol, humAir, precip);
        if (parts.length >= 6 && !parts[5].trim().isEmpty()) {
            m.setTimestamp(parts[5].trim());
        }
        return m;
    }

    public int getFermeId() { return fermeId; }
    public void setFermeId(int fermeId) { this.fermeId = fermeId; }
    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }
    public double getHumiditeSol() { return humiditeSol; }
    public void setHumiditeSol(double humiditeSol) { this.humiditeSol = humiditeSol; }
    public double getHumiditeAir() { return humiditeAir; }
    public void setHumiditeAir(double humiditeAir) { this.humiditeAir = humiditeAir; }
    public double getPrecipitations() { return precipitations; }
    public void setPrecipitations(double precipitations) { this.precipitations = precipitations; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}
