package com.agrosense.corba.server;

import com.agrosense.common.config.AgroSenseConstants;
import com.agrosense.corba.*;
import com.agrosense.corba.ml.MlTcpClient;
import com.agrosense.jms.JmsAlertProducer;
import com.agrosense.jms.JmsBrokerManager;
import com.agrosense.udp.UdpReceiverServer;
import org.omg.CORBA.ORB;
import org.omg.CosNaming.NameComponent;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;
import org.omg.PortableServer.POA;
import org.omg.PortableServer.POAHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Serveur central AgroSense :
 * - Démarre le broker JMS ActiveMQ
 * - Démarre le serveur UDP (port 9876)
 * - Publie le service CORBA AgroSenseService (ORB + IOR + NameService)
 */
public class AgroSenseCentralServer {

    private static final Logger LOG = LoggerFactory.getLogger(AgroSenseCentralServer.class);
    public static final String IOR_FILE = "agrosense.ior";

    public static void main(String[] args) throws Exception {
        // 1. Démarrer le broker JMS ActiveMQ
        JmsBrokerManager jmsBroker = new JmsBrokerManager();
        jmsBroker.start();
        JmsAlertProducer jmsProducer = new JmsAlertProducer();

        // 2. Créer le servant CORBA avec client TCP ML + producteur JMS
        MlTcpClient mlClient = new MlTcpClient();
        AgroSenseServiceImpl servant = new AgroSenseServiceImpl(mlClient, jmsProducer);

        // 3. Démarrer le serveur UDP
        UdpReceiverServer udpServer = new UdpReceiverServer(
                AgroSenseConstants.UDP_SERVER_PORT,
                servant::traiterNouvelleMesure
        );
        udpServer.start();

        // 4. Initialiser l'ORB CORBA et le RootPOA
        Properties props = new Properties();
        props.put("org.omg.CORBA.ORBInitialPort", String.valueOf(AgroSenseConstants.CORBA_ORB_PORT));
        props.put("org.omg.CORBA.ORBInitialHost", AgroSenseConstants.DEFAULT_HOST);
        ORB orb = ORB.init(args, props);

        POA rootpoa = POAHelper.narrow(orb.resolve_initial_references("RootPOA"));
        rootpoa.the_POAManager().activate();

        org.omg.CORBA.Object ref = rootpoa.servant_to_reference(servant);
        AgroSenseService href = AgroSenseServiceHelper.narrow(ref);

        // Sauvegarde de l'IOR dans un fichier pour permettre la connexion directe même sans orbd
        String ior = orb.object_to_string(href);
        Files.write(Paths.get(IOR_FILE), ior.getBytes(StandardCharsets.UTF_8));
        LOG.info("Référence CORBA IOR écrite dans {}", Paths.get(IOR_FILE).toAbsolutePath());

        // Enregistrement optionnel dans le Naming Service (si orbd est lancé)
        try {
            org.omg.CORBA.Object objRef = orb.resolve_initial_references("NameService");
            NamingContextExt ncRef = NamingContextExtHelper.narrow(objRef);
            NameComponent[] path = ncRef.to_name(AgroSenseConstants.CORBA_SERVICE_NAME);
            ncRef.rebind(path, href);
            LOG.info("Service CORBA enregistré dans NameService : {}", AgroSenseConstants.CORBA_SERVICE_NAME);
        } catch (Exception e) {
            LOG.info("orbd NameService non détecté ({}). Connexion via fichier IOR '{}' activée.", e.getMessage(), IOR_FILE);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            udpServer.stop();
            servant.shutdown();
            jmsProducer.close();
            jmsBroker.stop();
            orb.shutdown(false);
        }));

        LOG.info("AgroSenseCentralServer prêt (UDP:{}, JMS:{}, CORBA IOR:{})",
                AgroSenseConstants.UDP_SERVER_PORT, AgroSenseConstants.JMS_BROKER_URL, IOR_FILE);
        orb.run();
    }
}
