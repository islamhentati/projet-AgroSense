package com.agrosense.common.config;

/**
 * Constantes de configuration réseau et métier pour la plateforme AgroSense.
 */
public final class AgroSenseConstants {

    private AgroSenseConstants() {}

    // Ports et hôtes réseau
    public static final String DEFAULT_HOST = "localhost";
    public static final int UDP_SERVER_PORT = 9876;
    public static final int ML_TCP_PORT = 5050;
    public static final int CORBA_ORB_PORT = 1050;
    public static final String CORBA_SERVICE_NAME = "AgroSenseService";

    // Configuration JMS ActiveMQ
    public static final String JMS_BROKER_URL = "tcp://localhost:61616";
    public static final String JMS_ALERT_TOPIC = "agrosense.alerts.topic";

    // Seuils agronomiques d'alerte
    public static final double SEUIL_HUMIDITE_SOL_CRITIQUE = 30.0;
    public static final double SEUIL_TEMPERATURE_ELEVEE = 34.0;
    public static final double SEUIL_HUMIDITE_SOL_SATURATION = 85.0;

    // Fréquence par défaut d'envoi des capteurs (en secondes)
    public static final int DEFAULT_SENSOR_INTERVAL_SEC = 5;
}
