package com.agrosense.jms;

import com.agrosense.common.config.AgroSenseConstants;
import org.apache.activemq.broker.BrokerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Démarre et gère un broker JMS Apache ActiveMQ 5.15.15 embarqué (compatible Java 8).
 */
public class JmsBrokerManager {

    private static final Logger LOG = LoggerFactory.getLogger(JmsBrokerManager.class);

    private BrokerService broker;
    private final String brokerUrl;

    public JmsBrokerManager() {
        this(AgroSenseConstants.JMS_BROKER_URL);
    }

    public JmsBrokerManager(String brokerUrl) {
        this.brokerUrl = brokerUrl;
    }

    public synchronized void start() throws Exception {
        if (broker != null && broker.isStarted()) {
            return;
        }
        broker = new BrokerService();
        broker.setBrokerName("agrosense-broker");
        broker.setPersistent(false);
        broker.setUseJmx(false);
        broker.addConnector(brokerUrl);
        broker.start();
        LOG.info("Broker JMS ActiveMQ démarré sur {}", brokerUrl);
    }

    public synchronized void stop() {
        if (broker != null) {
            try {
                broker.stop();
                LOG.info("Broker JMS ActiveMQ arrêté.");
            } catch (Exception e) {
                LOG.error("Erreur lors de l'arrêt du broker JMS", e);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        JmsBrokerManager manager = new JmsBrokerManager();
        manager.start();
        Runtime.getRuntime().addShutdownHook(new Thread(manager::stop));
        Thread.currentThread().join();
    }
}
