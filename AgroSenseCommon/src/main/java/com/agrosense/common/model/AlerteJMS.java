package com.agrosense.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Alerte asynchrone diffusée sur le topic JMS d'AgroSense.
 */
public class AlerteJMS implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Niveau {
        INFO, WARNING, CRITICAL
    }

    private int fermeId;
    private String nomFerme;
    private Niveau niveau;
    private String message;
    private String timestamp;

    public AlerteJMS() {
        this.timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    public AlerteJMS(int fermeId, String nomFerme, Niveau niveau, String message) {
        this();
        this.fermeId = fermeId;
        this.nomFerme = nomFerme;
        this.niveau = niveau;
        this.message = message;
    }

    public int getFermeId() { return fermeId; }
    public void setFermeId(int fermeId) { this.fermeId = fermeId; }
    public String getNomFerme() { return nomFerme; }
    public void setNomFerme(String nomFerme) { this.nomFerme = nomFerme; }
    public Niveau getNiveau() { return niveau; }
    public void setNiveau(Niveau niveau) { this.niveau = niveau; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}
