# 🌱 AgroSense — Plateforme Distribuée de Surveillance et de Gestion Intelligente des Exploitations Agricoles

## 1. Présentation du projet
**AgroSense** est une plateforme distribuée développée en **Java 8** et **Python** permettant de surveiller en temps réel trois exploitations agricoles (Tomates, Pommes de terre, Blé), de prédire les besoins d'irrigation via un modèle **Random Forest** et de diffuser automatiquement des alertes asynchrones.

---

## 2. Objectifs et problématique
Les exploitations agricoles nécessitent un suivi continu de l'humidité du sol, de la température et des précipitations pour éviter le gaspillage d'eau ou le stress hydrique. AgroSense répond à cette problématique en combinant capteurs UDP, services distants CORBA, prédiction Machine Learning via TCP, messagerie asynchrone JMS et tableau de bord JavaFX.

---

## 3. Fonctionnalités principales
- Simulation multi-fermes périodique (Ferme 1 : Tomates, Ferme 2 : Pommes de terre, Ferme 3 : Blé).
- Collecte et validation des mesures par **UDP**.
- Exposition des services de gestion et contrôle d'irrigation via **CORBA (IDL)**.
- Prédiction des besoins d'irrigation via **Random Forest (Scikit-learn)** interrogé par **socket TCP**.
- Diffusion asynchrone des alertes critiques et météorologiques via **JMS (Apache ActiveMQ)**.
- Interface graphique **JavaFX 8** à 7 vues (Dashboard, Fermes, Surveillance, Prédictions ML, Alertes JMS, Historique, Gestion Irrigation).

---

## 4. Architecture générale

```mermaid
flowchart LR
    SIM["SensorSimulator (Java 8)"] -->|"UDP :9876"| UDP["UDPServer"]
    UDP -->|"Mesure validée"| CENTRAL["CORBAServer (Central + ORB)"]
    CENTRAL <-->|"TCP :5050 (JSON)"| ML["MachineLearning (Python Random Forest)"]
    CENTRAL -->|"Topic JMS :61616"| JMS["JMSModule (ActiveMQ 5.15.15)"]
    CENTRAL <-->|"CORBA IIOP / IOR"| FX["AgroSenseJavaFX (JavaFX 8)"]
    JMS -->|"Alertes async"| FX
    CLIENT["CORBAClient"] <-->|"CORBA IIOP / IOR"| CENTRAL
```

---

## 5. Rôle de chaque technologie
| Technologie | Rôle dans AgroSense |
|---|---|
| **Java 8** | Langage principal et support natif de CORBA (`org.omg.CORBA`, `idlj`) et JavaFX 8. |
| **UDP** | Transmission rapide et légère des mesures de capteurs vers `UDPServer`. |
| **CORBA (Java 8)** | Exposition distante des opérations métier (`getEtatFerme`, `activerIrrigation`, `getPredictionML`, etc.) via `AgroSense.idl`. |
| **Python + Scikit-learn** | Entraînement et exécution du modèle Random Forest sur le dataset agricole. |
| **TCP (Java/Python)** | Échange fiable JSON entre `CORBAServer` et `ml_server.py`. |
| **JMS (ActiveMQ 5.15.15)** | Diffusion asynchrone des alertes sur le topic `agrosense.alerts.topic`. |
| **JavaFX 8** | Interface utilisateur réactive utilisant `Platform.runLater()` et `ExecutorService`. |
| **Maven** | Compilation multi-modules, génération IDL (`idlj`) et exécution des tests JUnit. |

---

## 6. Structure des dossiers et modules
- `AgroSenseCommon/` : Modèles partagés (`Ferme`, `MesureCapteur`, `PredictionML`, `AlerteJMS`) et constantes.
- `SensorSimulator/` : Générateur de mesures réalistes et émetteur UDP.
- `UDPServer/` : Récepteur UDP, validation des bornes physiques et transfert.
- `CORBAServer/` : Contrat `AgroSense.idl`, génération `idlj`, serveur central (ORB + UDP + Broker JMS + client ML TCP).
- `CORBAClient/` : Client CORBA réutilisable.
- `JMSModule/` : Broker ActiveMQ embarqué, producteur et consommateur JMS.
- `MachineLearning/` : `train_model.py` (Random Forest) et `ml_server.py` (serveur TCP).
- `AgroSenseJavaFX/` : Application graphique JavaFX 8 (7 vues + CSS agricole).
- `data/` : Dataset agricole `agricultural_dataset.csv`.
- `docs/` & `images/` : Documentation et captures d'écran.

---

## 7. Prérequis et versions des outils (Windows 11)
- **JDK 8** (`C:\Program Files\Java\jdk1.8.0`) — contient `idlj.exe` et JavaFX 8.
- **Maven 3**
- **Python 3.10+** avec `pandas`, `scikit-learn`, `joblib`, `numpy`.

---

## 8. Installation des dépendances
### Dépendances Java (Maven)
```powershell
$env:JAVA_HOME="C:\Program Files\Java\jdk1.8.0"
& "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" clean test-compile
```
### Dépendances Python
```powershell
cd MachineLearning
pip install -r requirements.txt
```

---

## 9. Configuration de CORBA et JMS
- **CORBA** : Le contrat `CORBAServer/src/main/idl/AgroSense.idl` est compilé automatiquement par `idlj.exe` lors de la phase `generate-sources`. `AgroSenseCentralServer` génère le fichier `agrosense.ior` (et s'enregistre dans `NameService` si `orbd` est lancé sur le port `1050`).
- **JMS** : **Apache ActiveMQ 5.15.15** (100% compatible Java 8) démarre automatiquement en mode embarqué sur `tcp://localhost:61616` lors du lancement de `AgroSenseCentralServer`.

---

## 10. Préparation et lancement du service Python ML
```powershell
cd MachineLearning
python train_model.py
python ml_server.py
```
Le serveur TCP écoute sur `127.0.0.1:5050`.

---

## 11. Ordre exact de lancement (Windows 11 PowerShell)
Ouvrir 4 terminaux PowerShell dans `AgroSense\` (avec `$env:JAVA_HOME="C:\Program Files\Java\jdk1.8.0"`) :

1. **Terminal 1 — Serveur ML Python (TCP :5050)** :
   ```powershell
   cd MachineLearning; python ml_server.py
   ```
2. **Terminal 2 — Serveur Central (CORBA + UDP :9876 + Broker JMS :61616)** :
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Java\jdk1.8.0"
   & "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" -pl CORBAServer exec:java -Dexec.mainClass="com.agrosense.corba.server.AgroSenseCentralServer"
   ```
3. **Terminal 3 — Simulateur de Capteurs (UDP)** :
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Java\jdk1.8.0"
   & "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" -pl SensorSimulator exec:java -Dexec.mainClass="com.agrosense.simulator.SensorSimulatorService"
   ```

---

## 12. Exécution de l'application JavaFX
4. **Terminal 4 — Interface JavaFX 8** :
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Java\jdk1.8.0"
   & "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" -pl AgroSenseJavaFX exec:java -Dexec.mainClass="com.agrosense.fx.AgroSenseApp"
   ```

---

## 13. Exemples d'utilisation
- Consulter les mesures en direct sur **Dashboard** et **Surveillance**.
- Aller dans **Prédictions ML** et cliquer sur *Recalculer via CORBA -> ML*.
- Activer/désactiver l'irrigation dans **Gestion Irrigation** et observer la notification JMS instantanée dans **Alertes JMS**.

---

## 14. Gestion des erreurs courantes
- **Port 61616 ou 9876 déjà utilisé** : vérifier qu'une ancienne instance Java n'est pas encore active.
- **Service Python ML hors ligne** : `MlTcpClient` bascule automatiquement en mode dégradé avec un log explicite sans bloquer le serveur central.
- **`idlj` introuvable** : vérifier que `JAVA_HOME` pointe bien vers **JDK 8** (`C:\Program Files\Java\jdk1.8.0`), et non JDK 17.



---

## 16. Perspectives d'amélioration
- Persistance historique dans une base PostgreSQL / TimescaleDB.
- Sécurisation des échanges TCP/JMS par TLS.
- Ajout de prévisions météorologiques externes par API REST.
