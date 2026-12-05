package com.agrosense.corba.ml;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.common.model.MesureCapteur;
import com.agrosense.common.model.PredictionML;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client TCP communiquant avec le serveur Python Machine Learning (ml_server.py).
 */
public class MlTcpClient {

    private static final Logger LOG = LoggerFactory.getLogger(MlTcpClient.class);
    private static final int TIMEOUT_MS = 2500;

    private final String host;
    private final int port;

    public MlTcpClient() {
        this(AgroSenseConstants.DEFAULT_HOST, AgroSenseConstants.ML_TCP_PORT);
    }

    public MlTcpClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    /**
     * Envoie une mesure au service Python ML via socket TCP et retourne la prédiction.
     * En cas d'indisponibilité du service Python, retourne une prédiction de repli explicite.
     */
    public PredictionML demanderPrediction(MesureCapteur m) {
        String jsonReq = String.format(
                Locale.US,
                "{\"fermeId\":%d,\"temperature\":%.2f,\"humiditeSol\":%.2f,\"humiditeAir\":%.2f,\"precipitations\":%.2f}",
                m.getFermeId(), m.getTemperature(), m.getHumiditeSol(), m.getHumiditeAir(), m.getPrecipitations()
        );

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);

            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            out.println(jsonReq);
            String jsonResp = in.readLine();
            if (jsonResp == null || jsonResp.contains("\"error\"")) {
                throw new IllegalStateException("Réponse ML invalide : " + jsonResp);
            }
            return parsePredictionJson(jsonResp, m.getFermeId());
        } catch (Exception e) {
            LOG.warn("Service Python ML indisponible ({}:{}), utilisation du mode dégradé : {}", host, port, e.getMessage());
            boolean fallbackNeed = m.getHumiditeSol() < AgroSenseConstants.SEUIL_HUMIDITE_SOL_CRITIQUE;
            String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            return new PredictionML(
                    m.getFermeId(),
                    fallbackNeed,
                    fallbackNeed ? 0.85 : 0.15,
                    "Mode dégradé (service ML TCP hors ligne) : " + (fallbackNeed ? "Irrigation conseillée." : "Sol suffisant."),
                    now
            );
        }
    }

    private PredictionML parsePredictionJson(String json, int fermeId) {
        boolean req = extractBoolean(json, "irrigationRequise");
        double prob = extractDouble(json, "probabilite");
        String rec = extractString(json, "recommandation");
        String ts = extractString(json, "timestamp");
        return new PredictionML(fermeId, req, prob, rec, ts);
    }

    private boolean extractBoolean(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(true|false)").matcher(json);
        return m.find() && Boolean.parseBoolean(m.group(1));
    }

    private double extractDouble(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*([0-9.]+)").matcher(json);
        return m.find() ? Double.parseDouble(m.group(1)) : 0.0;
    }

    private String extractString(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : "";
    }
}
