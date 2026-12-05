package com.agrosense.jms;

import com.agrosense.common.model.AlerteJMS;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class JmsAlertTest {

    @Test
    public void testBrokerProducerAndConsumer() throws Exception {
        String url = "vm://test-agrosense-broker?broker.persistent=false";
        JmsBrokerManager broker = new JmsBrokerManager(url);
        broker.start();

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AlerteJMS> received = new AtomicReference<>();

        try (JmsAlertConsumer consumer = new JmsAlertConsumer(url, "test.topic", alerte -> {
            received.set(alerte);
            latch.countDown();
        });
             JmsAlertProducer producer = new JmsAlertProducer(url, "test.topic")) {

            producer.envoyerAlerte(new AlerteJMS(1, "Ferme Tomates", AlerteJMS.Niveau.CRITICAL, "Sol sec (22%)"));
            assertTrue("L'alerte JMS doit être reçue de manière asynchrone", latch.await(5, TimeUnit.SECONDS));
            assertNotNull(received.get());
            assertEquals(1, received.get().getFermeId());
            assertEquals(AlerteJMS.Niveau.CRITICAL, received.get().getNiveau());
        } finally {
            broker.stop();
        }
    }
}
