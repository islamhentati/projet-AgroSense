package com.agrosense.fx;

import com.agrosense.common.model.AlerteJMS;
import com.agrosense.corba.FermeEtatIDL;
import com.agrosense.corba.MesureIDL;
import com.agrosense.corba.PredictionIDL;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Générateur de données SIMULÉES utilisé par le « Mode démo » de l'interface,
 * pour explorer l'application sans lancer les serveurs distribués.
 */
final class DemoEngine {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] NOMS = {"Ferme 1 - Soleil", "Ferme 2 - Vallée", "Ferme 3 - Plaine"};
    private static final String[] CULTURES = {"Tomates", "Pommes de terre", "Blé"};
    private static final double[] BASE_TEMP = {28, 24, 22};

    private final Random rnd = new Random();
    private final double[] soil = {52, 44, 38};
    private final double[] temp = {27, 24, 22};
    private final double[] air = {55, 60, 50};
    private final double[] rain = {0, 0, 0};
    private final boolean[] irrigation = new boolean[3];
    private final boolean[] lowSoilAlerted = new boolean[3];
    private final boolean[] hotAlerted = new boolean[3];
    private final List<AlerteJMS> pending = new ArrayList<>();
    private int t = 0;

    synchronized FermeEtatIDL[] step() {
        t++;
        String now = LocalDateTime.now().format(TS);
        FermeEtatIDL[] out = new FermeEtatIDL[3];
        for (int i = 0; i < 3; i++) {
            temp[i] = clamp(BASE_TEMP[i] + 7 * Math.sin(t / 18.0 + i) + rnd.nextGaussian() * 0.4, 8, 45);
            rain[i] = rnd.nextDouble() < 0.07 ? Math.round(rnd.nextDouble() * 60) / 10.0 : 0;
            double delta = irrigation[i] ? 2.4 : -(0.5 + rnd.nextDouble() * 0.7);
            soil[i] = clamp(soil[i] + delta + rain[i] * 0.8, 6, 96);
            air[i] = clamp(45 + 0.3 * (soil[i] - 40) + rnd.nextGaussian() * 1.5, 20, 95);

            checkAlerts(i);

            double score = 0.18 * (42 - soil[i]) + 0.14 * (temp[i] - 28);
            double prob = 1.0 / (1.0 + Math.exp(-score));
            boolean needed = prob >= 0.5;
            String reco = needed
                    ? "Irrigation recommandée : sol sec (" + Math.round(soil[i]) + " %) et chaleur."
                    : "Aucune irrigation nécessaire : humidité du sol suffisante.";

            MesureIDL m = new MesureIDL(i + 1, round1(temp[i]), round1(soil[i]), round1(air[i]), rain[i], now);
            PredictionIDL p = new PredictionIDL(i + 1, needed, prob, reco, now);
            out[i] = new FermeEtatIDL(i + 1, NOMS[i], CULTURES[i], irrigation[i], m, p);
        }
        return out;
    }

    private void checkAlerts(int i) {
        if (soil[i] < 30 && !lowSoilAlerted[i]) {
            lowSoilAlerted[i] = true;
            pending.add(new AlerteJMS(i + 1, NOMS[i], AlerteJMS.Niveau.CRITICAL,
                    String.format("Humidité du sol critique (%.1f%% < 30%%). Irrigation urgente !", soil[i])));
        } else if (soil[i] >= 38) {
            lowSoilAlerted[i] = false;
        }
        if (temp[i] > 34 && !hotAlerted[i]) {
            hotAlerted[i] = true;
            pending.add(new AlerteJMS(i + 1, NOMS[i], AlerteJMS.Niveau.WARNING,
                    String.format("Température élevée (%.1f °C).", temp[i])));
        } else if (temp[i] <= 32) {
            hotAlerted[i] = false;
        }
        if (soil[i] > 85 && irrigation[i]) {
            pending.add(new AlerteJMS(i + 1, NOMS[i], AlerteJMS.Niveau.INFO,
                    "Sol proche de la saturation : pensez à arrêter l'irrigation."));
        }
    }

    synchronized void setIrrigation(int id, boolean on) {
        if (id >= 1 && id <= 3) {
            irrigation[id - 1] = on;
            pending.add(new AlerteJMS(id, NOMS[id - 1], AlerteJMS.Niveau.INFO,
                    on ? "Irrigation activée." : "Irrigation désactivée."));
        }
    }

    synchronized List<AlerteJMS> drainAlerts() {
        List<AlerteJMS> copy = new ArrayList<>(pending);
        pending.clear();
        return copy;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
