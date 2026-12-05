package com.agrosense.corba.client;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.corba.*;
import com.agrosense.corba.server.AgroSenseCentralServer;
import org.omg.CORBA.ORB;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Client CORBA réutilisable se connectant au serveur AgroSense
 * via le Naming Service (orbd) ou via le fichier IOR.
 */
public class AgroSenseCorbaClient implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(AgroSenseCorbaClient.class);

    private final ORB orb;
    private final AgroSenseService service;

    public AgroSenseCorbaClient() throws Exception {
        this(AgroSenseConstants.DEFAULT_HOST, AgroSenseConstants.CORBA_ORB_PORT);
    }

    public AgroSenseCorbaClient(String host, int port) throws Exception {
        Properties props = new Properties();
        props.put("org.omg.CORBA.ORBInitialHost", host);
        props.put("org.omg.CORBA.ORBInitialPort", String.valueOf(port));
        this.orb = ORB.init(new String[0], props);

        AgroSenseService resolved = null;
        try {
            org.omg.CORBA.Object objRef = orb.resolve_initial_references("NameService");
            NamingContextExt ncRef = NamingContextExtHelper.narrow(objRef);
            resolved = AgroSenseServiceHelper.narrow(ncRef.resolve_str(AgroSenseConstants.CORBA_SERVICE_NAME));
            LOG.info("Connecté au service CORBA via NameService.");
        } catch (Exception e) {
            Path iorPath = findIorFile();
            if (iorPath != null) {
                String ior = new String(Files.readAllBytes(iorPath), StandardCharsets.UTF_8).trim();
                resolved = AgroSenseServiceHelper.narrow(orb.string_to_object(ior));
                LOG.info("Connecté au service CORBA via fichier IOR : {}", iorPath.toAbsolutePath());
            } else {
                throw new IllegalStateException("Impossible de joindre le service CORBA (ni NameService ni agrosense.ior).", e);
            }
        }
        this.service = resolved;
    }

    private Path findIorFile() {
        Path[] candidates = {
                Paths.get(AgroSenseCentralServer.IOR_FILE),
                Paths.get("..", AgroSenseCentralServer.IOR_FILE),
                Paths.get("CORBAServer", AgroSenseCentralServer.IOR_FILE)
        };
        for (Path p : candidates) {
            if (Files.exists(p)) return p;
        }
        return null;
    }

    public FermeEtatIDL[] getToutesLesFermes() {
        return service.getToutesLesFermes();
    }

    public FermeEtatIDL getEtatFerme(int id) throws FermeNotFoundException {
        return service.getEtatFerme(id);
    }

    public MesureIDL getDonneesFerme(int id) throws FermeNotFoundException {
        return service.getDonneesFerme(id);
    }

    public boolean activerIrrigation(int id) throws FermeNotFoundException {
        return service.activerIrrigation(id);
    }

    public boolean desactiverIrrigation(int id) throws FermeNotFoundException {
        return service.desactiverIrrigation(id);
    }

    public PredictionIDL getPredictionML(int id) throws FermeNotFoundException {
        return service.getPredictionML(id);
    }

    @Override
    public void close() {
        if (orb != null) {
            orb.destroy();
        }
    }

    public static void main(String[] args) throws Exception {
        try (AgroSenseCorbaClient client = new AgroSenseCorbaClient()) {
            for (FermeEtatIDL f : client.getToutesLesFermes()) {
                System.out.printf("Ferme %d (%s - %s) | Irrigation=%s | T=%.1f°C | Sol=%.1f%% | ML=%s%n",
                        f.id, f.nom, f.culture, f.irrigationActive,
                        f.derniereMesure.temperature, f.derniereMesure.humiditeSol,
                        f.dernierePrediction.recommandation);
            }
        }
    }
}
