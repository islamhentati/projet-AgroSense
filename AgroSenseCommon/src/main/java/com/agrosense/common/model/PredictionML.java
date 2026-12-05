package com.agrosense.common.model;

import java.io.Serializable;

/**
 * Résultat de prédiction retourné par le service Python Machine Learning via TCP.
 */
public class PredictionML implements Serializable {

    private static final long serialVersionUID = 1L;

    private int fermeId;
    private boolean irrigationRequise;
    private double probabilite;
    private String recommandation;
    private String timestamp;

    public PredictionML() {}

    public PredictionML(int fermeId, boolean irrigationRequise, double probabilite, String recommandation, String timestamp) {
        this.fermeId = fermeId;
        this.irrigationRequise = irrigationRequise;
        this.probabilite = probabilite;
        this.recommandation = recommandation;
        this.timestamp = timestamp;
    }

    public int getFermeId() { return fermeId; }
    public void setFermeId(int fermeId) { this.fermeId = fermeId; }
    public boolean isIrrigationRequise() { return irrigationRequise; }
    public void setIrrigationRequise(boolean irrigationRequise) { this.irrigationRequise = irrigationRequise; }
    public double getProbabilite() { return probabilite; }
    public void setProbabilite(double probabilite) { this.probabilite = probabilite; }
    public String getRecommandation() { return recommandation; }
    public void setRecommandation(String recommandation) { this.recommandation = recommandation; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}
