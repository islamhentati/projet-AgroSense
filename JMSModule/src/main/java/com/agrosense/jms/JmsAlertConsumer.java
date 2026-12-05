package com.agrosense.jms;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.common.model.AlerteJMS;
import org.apache.activemq.ActiveMQConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.jms.*;
import java.util.function.Consumer;

/**
 * Consommateur JMS asynchrone écoutant le Topic des alertes AgroSense.
 */
public class JmsAlertConsumer implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(JmsAlertConsumer.class);

    private final Connection connection;
    private final Session session;
    private final MessageConsumer consumer;

    public JmsAlertConsumer(Consumer<AlerteJMS> onAlert) throws JMSException {
        this(AgroSenseConstants.JMS_BROKER_URL, AgroSenseConstants.JMS_ALERT_TOPIC, onAlert);
    }

    public JmsAlertConsumer(String brokerUrl, String topicName, Consumer<AlerteJMS> onAlert) throws JMSException {
        ActiveMQConnectionFactory factory = new ActiveMQConnectionFactory(brokerUrl);
        factory.setTrustAllPackages(true);
        this.connection = factory.createConnection();
        this.connection.start();
        this.session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        Topic topic = session.createTopic(topicName);
        this.consumer = session.createConsumer(topic);

        this.consumer.setMessageListener(message -> {
            if (message instanceof ObjectMessage) {
                try {
                    Object obj = ((ObjectMessage) message).getObject();
                    if (obj instanceof AlerteJMS && onAlert != null) {
                        onAlert.accept((AlerteJMS) obj);
                    }
                } catch (JMSException e) {
                    LOG.error("Erreur lors de la lecture du message JMS", e);
                }
            }
        });
        LOG.info("JmsAlertConsumer abonné au topic {}", topicName);
    }

    @Override
    public void close() {
        try { if (consumer != null) consumer.close(); } catch (JMSException ignored) {}
        try { if (session != null) session.close(); } catch (JMSException ignored) {}
        try { if (connection != null) connection.close(); } catch (JMSException ignored) {}
    }
}
