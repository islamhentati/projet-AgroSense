package com.agrosense.udp;

import com.agrosense.common.model.MesureCapteur;
import org.junit.Test;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class UdpReceiverServerTest {

    @Test
    public void testUdpTransmissionAndValidation() throws Exception {
        int testPort = 19876;
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<MesureCapteur> received = new AtomicReference<>();

        UdpReceiverServer server = new UdpReceiverServer(testPort, m -> {
            received.set(m);
            latch.countDown();
        });
        server.start();
        Thread.sleep(200);

        try (DatagramSocket client = new DatagramSocket()) {
            MesureCapteur sent = new MesureCapteur(1, 29.5, 24.0, 52.0, 0.0);
            byte[] bytes = sent.toUdpPayload().getBytes(StandardCharsets.UTF_8);
            client.send(new DatagramPacket(bytes, bytes.length, InetAddress.getLoopbackAddress(), testPort));
        }

        assertTrue("Le serveur UDP doit recevoir le paquet", latch.await(3, TimeUnit.SECONDS));
        assertNotNull(received.get());
        assertEquals(1, received.get().getFermeId());
        assertEquals(29.5, received.get().getTemperature(), 0.01);
        assertEquals(24.0, received.get().getHumiditeSol(), 0.01);
        server.stop();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testInvalidUdpPayloadRejected() {
        MesureCapteur.fromUdpPayload("1;999.0;50.0;50.0;0.0");
    }
}
