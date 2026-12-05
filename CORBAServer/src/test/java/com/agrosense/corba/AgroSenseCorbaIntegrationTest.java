package com.agrosense.corba;

import com.agrosense.common.model.MesureCapteur;
import com.agrosense.corba.*;
import com.agrosense.corba.ml.MlTcpClient;
import com.agrosense.corba.server.AgroSenseServiceImpl;
import org.junit.Test;

import static org.junit.Assert.*;

public class AgroSenseCorbaIntegrationTest {

    @Test
    public void testCorbaServantOperationsAndFallback() throws Exception {
        MlTcpClient mlClient = new MlTcpClient("127.0.0.1", 59999); // Port fermé -> teste le mode dégradé
        AgroSenseServiceImpl service = new AgroSenseServiceImpl(mlClient, null);

        FermeEtatIDL[] fermes = service.getToutesLesFermes();
        assertEquals(3, fermes.length);

        assertTrue(service.activerIrrigation(1));
        assertTrue(service.getEtatFerme(1).irrigationActive);

        assertTrue(service.desactiverIrrigation(1));
        assertFalse(service.getEtatFerme(1).irrigationActive);

        service.traiterNouvelleMesure(new MesureCapteur(1, 35.0, 22.0, 40.0, 0.0));
        Thread.sleep(400);

        assertEquals(35.0, service.getDonneesFerme(1).temperature, 0.01);
        assertTrue(service.getPredictionML(1).irrigationRequise);
        service.shutdown();
    }

    @Test(expected = FermeNotFoundException.class)
    public void testUnknownFermeThrowsIdlException() throws Exception {
        AgroSenseServiceImpl service = new AgroSenseServiceImpl(new MlTcpClient(), null);
        try {
            service.getEtatFerme(99);
        } finally {
            service.shutdown();
        }
    }
}
