package com.agrosense.corba.server;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.common.model.AlerteJMS;
import com.agrosense.common.model.Ferme;
import com.agrosense.common.model.MesureCapteur;
import com.agrosense.common.model.PredictionML;
import com.agrosense.corba.*;
import com.agrosense.corba.ml.MlTcpClient;
import com.agrosense.jms.JmsAlertProducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Implémentation CORBA (Servant POA) exposant les services de gestion des 3 fermes.
 * Thread-safe via ConcurrentHashMap et synchronisation par ferme.
 */
public class AgroSenseServiceImpl extends AgroSenseServicePOA {

    private static final Logger LOG = LoggerFactory.getLogger(AgroSenseServiceImpl.class);

    private final Map<Integer, Ferme> fermes = new ConcurrentHashMap<>();
    private final MlTcpClient mlClient;
    private final JmsAlertProducer jmsProducer;
    private final ExecutorService mlExecutor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "ml-prediction-worker");
        t.setDaemon(true);
        return t;
    });

    public AgroSenseServiceImpl(MlTcpClient mlClient, JmsAlertProducer jmsProducer) {
        this.mlClient = mlClient;
        this.jmsProducer = jmsProducer;
        fermes.put(1, new Ferme(1, "Ferme 1 - Soleil", "Tomates"));
        fermes.put(2, new Ferme(2, "Ferme 2 - Val d'Or", "Pommes de terre"));
        fermes.put(3, new Ferme(3, "Ferme 3 - Beauce", "Blé"));
    }

    /**
     * Traite une nouvelle mesure reçue par UDP : met à jour la ferme,
     * sollicite le modèle ML Python via TCP et diffuse les alertes JMS si nécessaire.
     */
    public void traiterNouvelleMesure(MesureCapteur mesure) {
        Ferme ferme = fermes.get(mesure.getFermeId());
        if (ferme == null) {
            LOG.warn("Mesure ignorée : ferme {} inconnue", mesure.getFermeId());
            return;
        }
        ferme.mettreAJourMesure(mesure);
        LOG.info("[UDP->Central] Ferme {} ({}) : T={}°C, Sol={}%, Air={}%, Pluie={}mm",
                ferme.getId(), ferme.getCulture(), mesure.getTemperature(),
                mesure.getHumiditeSol(), mesure.getHumiditeAir(), mesure.getPrecipitations());

        // Traitement ML + Alertes JMS en asynchrone pour ne pas bloquer le thread récepteur UDP
        mlExecutor.submit(() -> {
            PredictionML pred = mlClient.demanderPrediction(mesure);
            ferme.setDernierePrediction(pred);
            evaluerEtDiffuserAlertes(ferme, mesure, pred);
        });
    }

    private void evaluerEtDiffuserAlertes(Ferme ferme, MesureCapteur m, PredictionML pred) {
        if (jmsProducer == null) return;

        if (m.getHumiditeSol() < AgroSenseConstants.SEUIL_HUMIDITE_SOL_CRITIQUE) {
            jmsProducer.envoyerAlerte(new AlerteJMS(
                    ferme.getId(), ferme.getNom(), AlerteJMS.Niveau.CRITICAL,
                    String.format("Humidité du sol critique (%.1f%% < %.0f%%). Irrigation urgente !",
                            m.getHumiditeSol(), AgroSenseConstants.SEUIL_HUMIDITE_SOL_CRITIQUE)
            ));
        } else if (pred != null && pred.isIrrigationRequise()) {
            jmsProducer.envoyerAlerte(new AlerteJMS(
                    ferme.getId(), ferme.getNom(), AlerteJMS.Niveau.WARNING,
                    "Prédiction ML : " + pred.getRecommandation()
            ));
        }

        if (m.getTemperature() > AgroSenseConstants.SEUIL_TEMPERATURE_ELEVEE) {
            jmsProducer.envoyerAlerte(new AlerteJMS(
                    ferme.getId(), ferme.getNom(), AlerteJMS.Niveau.WARNING,
                    String.format("Canicule détectée (%.1f°C). Risque de stress hydrique sur %s.",
                            m.getTemperature(), ferme.getCulture())
            ));
        }
    }

    @Override
    public FermeEtatIDL getEtatFerme(int id) throws FermeNotFoundException {
        Ferme f = getFermeOrThrow(id);
        return toIdl(f);
    }

    @Override
    public MesureIDL getDonneesFerme(int id) throws FermeNotFoundException {
        Ferme f = getFermeOrThrow(id);
        MesureCapteur m = f.getDerniereMesure();
        if (m == null) {
            return new MesureIDL(id, 0.0, 0.0, 0.0, 0.0, "Aucune mesure");
        }
        return toMesureIdl(m);
    }

    @Override
    public FermeEtatIDL[] getToutesLesFermes() {
        return fermes.values().stream()
                .map(this::toIdl)
                .toArray(FermeEtatIDL[]::new);
    }

    @Override
    public boolean activerIrrigation(int id) throws FermeNotFoundException {
        Ferme f = getFermeOrThrow(id);
        f.setIrrigationActive(true);
        LOG.info("[CORBA] Irrigation ACTIVÉE pour {}", f.getNom());
        if (jmsProducer != null) {
            jmsProducer.envoyerAlerte(new AlerteJMS(f.getId(), f.getNom(), AlerteJMS.Niveau.INFO, "Irrigation activée manuellement."));
        }
        return true;
    }

    @Override
    public boolean desactiverIrrigation(int id) throws FermeNotFoundException {
        Ferme f = getFermeOrThrow(id);
        f.setIrrigationActive(false);
        LOG.info("[CORBA] Irrigation DÉSACTIVÉE pour {}", f.getNom());
        if (jmsProducer != null) {
            jmsProducer.envoyerAlerte(new AlerteJMS(f.getId(), f.getNom(), AlerteJMS.Niveau.INFO, "Irrigation désactivée."));
        }
        return true;
    }

    @Override
    public PredictionIDL getPredictionML(int id) throws FermeNotFoundException {
        Ferme f = getFermeOrThrow(id);
        MesureCapteur m = f.getDerniereMesure();
        if (m == null) {
            return new PredictionIDL(id, false, 0.0, "En attente de mesures capteurs", "");
        }
        PredictionML pred = mlClient.demanderPrediction(m);
        f.setDernierePrediction(pred);
        return toPredictionIdl(pred);
    }

    public void shutdown() {
        mlExecutor.shutdownNow();
    }

    private Ferme getFermeOrThrow(int id) throws FermeNotFoundException {
        Ferme f = fermes.get(id);
        if (f == null) {
            throw new FermeNotFoundException("Exploitation agricole introuvable (ID=" + id + ")");
        }
        return f;
    }

    private FermeEtatIDL toIdl(Ferme f) {
        MesureCapteur m = f.getDerniereMesure();
        MesureIDL mIdl = m != null ? toMesureIdl(m) : new MesureIDL(f.getId(), 0, 0, 0, 0, "En attente");
        PredictionML p = f.getDernierePrediction();
        PredictionIDL pIdl = p != null ? toPredictionIdl(p) : new PredictionIDL(f.getId(), false, 0.0, "En attente", "");
        return new FermeEtatIDL(f.getId(), f.getNom(), f.getCulture(), f.isIrrigationActive(), mIdl, pIdl);
    }

    private MesureIDL toMesureIdl(MesureCapteur m) {
        return new MesureIDL(m.getFermeId(), m.getTemperature(), m.getHumiditeSol(), m.getHumiditeAir(), m.getPrecipitations(),
                m.getTimestamp() != null ? m.getTimestamp() : "");
    }

    private PredictionIDL toPredictionIdl(PredictionML p) {
        return new PredictionIDL(p.getFermeId(), p.isIrrigationRequise(), p.getProbabilite(),
                p.getRecommandation() != null ? p.getRecommandation() : "",
                p.getTimestamp() != null ? p.getTimestamp() : "");
    }
}
