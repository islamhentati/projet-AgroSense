package com.agrosense.common.model;

import java.io.Serializable;

/**
 * Représente une exploitation agricole surveillée par AgroSense.
 */
public class Ferme implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private String nom;
    private String culture;
    private boolean irrigationActive;
    private MesureCapteur derniereMesure;
    private PredictionML dernierePrediction;

    public Ferme() {}

    public Ferme(int id, String nom, String culture) {
        this.id = id;
        this.nom = nom;
        this.culture = culture;
        this.irrigationActive = false;
    }

    public synchronized void mettreAJourMesure(MesureCapteur mesure) {
        this.derniereMesure = mesure;
    }

    public synchronized int getId() { return id; }
    public synchronized String getNom() { return nom; }
    public synchronized String getCulture() { return culture; }
    public synchronized boolean isIrrigationActive() { return irrigationActive; }
    public synchronized void setIrrigationActive(boolean irrigationActive) { this.irrigationActive = irrigationActive; }
    public synchronized MesureCapteur getDerniereMesure() { return derniereMesure; }
    public synchronized PredictionML getDernierePrediction() { return dernierePrediction; }
    public synchronized void setDernierePrediction(PredictionML dernierePrediction) { this.dernierePrediction = dernierePrediction; }
}
