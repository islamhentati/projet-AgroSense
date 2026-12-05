package com.agrosense.jms;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.common.model.AlerteJMS;
import org.apache.activemq.ActiveMQConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.jms.*;

/**
 * Producteur JMS publiant les alertes agricoles sur un Topic ActiveMQ de façon asynchrone.
 */
public class JmsAlertProducer implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(JmsAlertProducer.class);

    private final Connection connection;
    private final Session session;
    private final MessageProducer producer;

    public JmsAlertProducer() throws JMSException {
        this(AgroSenseConstants.JMS_BROKER_URL, AgroSenseConstants.JMS_ALERT_TOPIC);
    }

    public JmsAlertProducer(String brokerUrl, String topicName) throws JMSException {
        ActiveMQConnectionFactory factory = new ActiveMQConnectionFactory(brokerUrl);
        factory.setTrustAllPackages(true);
        this.connection = factory.createConnection();
        this.connection.start();
        this.session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        Topic topic = session.createTopic(topicName);
        this.producer = session.createProducer(topic);
        this.producer.setDeliveryMode(DeliveryMode.NON_PERSISTENT);
    }

    public synchronized void envoyerAlerte(AlerteJMS alerte) {
        try {
            ObjectMessage msg = session.createObjectMessage(alerte);
            producer.send(msg);
            LOG.info("Alerte JMS publiée [{} - {}] : {}", alerte.getNiveau(), alerte.getNomFerme(), alerte.getMessage());
        } catch (JMSException e) {
            LOG.error("Impossible d'envoyer l'alerte JMS", e);
        }
    }

    @Override
    public void close() {
        try { if (producer != null) producer.close(); } catch (JMSException ignored) {}
        try { if (session != null) session.close(); } catch (JMSException ignored) {}
        try { if (connection != null) connection.close(); } catch (JMSException ignored) {}
    }
}
