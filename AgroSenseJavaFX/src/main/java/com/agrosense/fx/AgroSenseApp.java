package com.agrosense.fx;

import com.agrosense.common.model.AlerteJMS;
import com.agrosense.corba.FermeEtatIDL;
import com.agrosense.corba.PredictionIDL;
import com.agrosense.corba.client.AgroSenseCorbaClient;
import com.agrosense.jms.JmsAlertConsumer;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.prefs.Preferences;

/**
 * Interface JavaFX 8 d'AgroSense — thème moderne (sombre/clair), 7 vues :
 * Dashboard, Fermes, Surveillance, Prédictions ML, Alertes JMS, Historique, Irrigation.
 *
 * Fonctions avancées : jauges animées, tendances, graphiques multi-métriques avec pause,
 * irrigation automatique pilotée par le ML (seuil réglable), filtres/recherche, export CSV,
 * notifications « toast », reconnexion automatique, raccourcis clavier, mode démo.
 * Aucun appel réseau bloquant sur le JavaFX Application Thread.
 */
public class AgroSenseApp extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(AgroSenseApp.class);
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String GREEN = "#10b981";
    private static final String SKY = "#38bdf8";
    private static final String AMBER = "#f59e0b";
    private static final String RED = "#ef4444";
    private static final String VIOLET = "#a78bfa";
    private static final String[] FARM_COLORS = {GREEN, SKY, AMBER};
    private static final int MAX_SAMPLES = 60;
    private static final int MAX_HISTORY = 500;

    // Icônes vectorielles (Material Design, viewBox 24x24)
    private static final String IC_DASH = "M3 13h8V3H3v10zm0 8h8v-6H3v6zm10 0h8V11h-8v10zm0-18v6h8V3h-8z";
    private static final String IC_LEAF = "M17 8C8 10 5.9 16.17 3.82 21.34l1.89.66.95-2.3c.48.17.98.3 1.34.3C19 20 22 3 22 3c-1 2-8 2.25-13 3.25S2 11.5 2 13.5s1.75 3.75 1.75 3.75C7 8 17 8 17 8z";
    private static final String IC_CHART = "M3.5 18.49l6-6.01 4 4L22 6.92l-1.41-1.41-7.09 7.97-4-4L2 16.99z";
    private static final String IC_BULB = "M9 21c0 .55.45 1 1 1h4c.55 0 1-.45 1-1v-1H9v1zm3-19C8.14 2 5 5.14 5 9c0 2.38 1.19 4.47 3 5.74V17c0 .55.45 1 1 1h6c.55 0 1-.45 1-1v-2.26c1.81-1.27 3-3.36 3-5.74 0-3.86-3.14-7-7-7z";
    private static final String IC_BELL = "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.89 2 2 2zm6-6v-5c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z";
    private static final String IC_HISTORY = "M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z";
    private static final String IC_DROP = "M12 2c-5.33 4.55-8 8.48-8 11.8 0 4.98 3.8 8.2 8 8.2s8-3.22 8-8.2c0-3.32-2.67-7.25-8-11.8z";
    private static final String IC_SUN = "M12 7c-2.76 0-5 2.24-5 5s2.24 5 5 5 5-2.24 5-5-2.24-5-5-5zM2 13h2c.55 0 1-.45 1-1s-.45-1-1-1H2c-.55 0-1 .45-1 1s.45 1 1 1zm18 0h2c.55 0 1-.45 1-1s-.45-1-1-1h-2c-.55 0-1 .45-1 1s.45 1 1 1zM11 2v2c0 .55.45 1 1 1s1-.45 1-1V2c0-.55-.45-1-1-1s-1 .45-1 1zm0 18v2c0 .55.45 1 1 1s1-.45 1-1v-2c0-.55-.45-1-1-1s-1 .45-1 1zM5.99 4.58c-.39-.39-1.03-.39-1.41 0-.39.39-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0s.39-1.03 0-1.41L5.99 4.58zm12.37 12.37c-.39-.39-1.03-.39-1.41 0-.39.39-.39 1.03 0 1.41l1.06 1.06c.39.39 1.03.39 1.41 0 .39-.39.39-1.03 0-1.41l-1.06-1.06zm1.06-10.96c.39-.39.39-1.03 0-1.41-.39-.39-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06zM7.05 18.36c.39-.39.39-1.03 0-1.41-.39-.39-1.03-.39-1.41 0l-1.06 1.06c-.39.39-.39 1.03 0 1.41s1.03.39 1.41 0l1.06-1.06z";
    private static final String IC_DOWNLOAD = "M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z";
    private static final String IC_TRASH = "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";
    private static final String IC_REFRESH = "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z";
    private static final String IC_THERMO = "M15 13V5c0-1.66-1.34-3-3-3S9 3.34 9 5v8c-1.21.91-2 2.37-2 4 0 2.76 2.24 5 5 5s5-2.24 5-5c0-1.63-.79-3.09-2-4zm-4-8c0-.55.45-1 1-1s1 .45 1 1h-1v1h1v2h-1v1h1v2h-2V5z";
    private static final String IC_PLAY = "M8 5v14l11-7z";
    private static final String IC_PAUSE = "M6 19h4V5H6v14zm8-14v14h4V5h-4z";
    private static final String IC_FLASK = "M7 2v2h1v6.17L3.4 17.8C2.6 19.1 3.5 21 5.2 21h13.6c1.7 0 2.6-1.9 1.8-3.2L16 10.17V4h1V2H7zm3 2h4v6.5l.2.5.9 1.5H8.9l.9-1.5.2-.5V4z";

    // ---------------- Services distribués ----------------
    private enum Conn { CONNECTING, ONLINE, OFFLINE, DEMO }

    private volatile AgroSenseCorbaClient corbaClient;
    private volatile JmsAlertConsumer jmsConsumer;
    private final AtomicBoolean connecting = new AtomicBoolean(false);
    private final DemoEngine demo = new DemoEngine();
    private volatile boolean demoMode = false;
    private int failures = 0;
    private int retryTicks = 0;
    private final ScheduledExecutorService bgExecutor = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "fx-bg-worker");
        t.setDaemon(true);
        return t;
    });

    // ---------------- Structure UI ----------------
    private final Preferences prefs = Preferences.userNodeForPackage(AgroSenseApp.class);
    private StackPane overlayRoot;
    private final StackPane contentArea = new StackPane();
    private final VBox toastBox = new VBox(10);
    private final Map<String, Node> pages = new LinkedHashMap<>();
    private final Map<String, String[]> pageMeta = new LinkedHashMap<>();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final Label pageTitle = new Label();
    private final Label pageSub = new Label();
    private final Label clockLabel = new Label();
    private final Label connLabel = new Label("Connexion…");
    private final Circle connDot = new Circle(5);
    private final HBox connPill = new HBox(8);
    private final Label navAlertBadge = new Label("0");
    private final Label footLabel = new Label("En attente…");
    private final Label syncLabel = new Label("Dernière synchro : —");
    private ToggleButton demoToggle;
    private String currentPage = "Dashboard";
    private boolean dark = true;
    private int unreadAlerts = 0;

    // ---------------- Données ----------------
    private final ObservableList<FermeEtatIDL> fermesList = FXCollections.observableArrayList();
    private final ObservableList<AlertItem> alerts = FXCollections.observableArrayList();
    private final ObservableList<HistoryRow> historyRows = FXCollections.observableArrayList();
    private final ObservableList<String> journal = FXCollections.observableArrayList();
    private final Map<Integer, LinkedList<double[]>> samples = new HashMap<>(); // [tick, sol, temp, air, pluie]
    private final Map<Integer, String> lastTimestamp = new HashMap<>();
    private final Map<Integer, Long> lastAutoAction = new HashMap<>();
    private final LinkedList<Double> avgSoilHistory = new LinkedList<>();
    private int tick = 0;

    // Widgets mis à jour en place
    private final Map<Integer, FarmCard> farmCards = new TreeMap<>();
    private final Map<Integer, MlCard> mlCards = new TreeMap<>();
    private final Map<Integer, IrrCard> irrCards = new TreeMap<>();
    private final FlowPane farmFlow = new FlowPane(16, 16);
    private final VBox mlCardsBox = new VBox(14);
    private final VBox irrCardsBox = new VBox(14);
    private final VBox feedBox = new VBox(0);
    private final VBox emptyState = new VBox(10);

    private final Label kpiIrr = new Label("0 / 0");
    private final Label kpiIrrSub = new Label("aucune exploitation");
    private final Label kpiSoil = new Label("--");
    private final Label kpiTemp = new Label("--");
    private final Label kpiAlerts = new Label("0");
    private final Label kpiAlertsSub = new Label("aucune alerte critique");
    private final Sparkline kpiSoilSpark = new Sparkline(140, 30);

    private final Map<String, XYChart.Series<Number, Number>> chartSeries = new LinkedHashMap<>();
    private LineChart<Number, Number> lineChart;
    private NumberAxis lineYAxis;
    private int metricIndex = 1; // 1=sol 2=temp 3=air 4=pluie
    private boolean chartPaused = false;
    private final VBox statsBox = new VBox(10);
    private final XYChart.Series<String, Number> mlBarSeries = new XYChart.Series<>();
    private final ProgressIndicator mlSpinner = new ProgressIndicator();
    private Button mlRefreshBtn;

    private boolean autoMode = false;
    private double autoThreshold = 0.60;
    private final Label autoThresholdLabel = new Label();

    private TextField fermeSearch;
    private FilteredList<FermeEtatIDL> fermesFiltered;
    private HBox historyFilterBar;
    private int historyFarmFilter = 0;
    private String historySearch = "";
    private FilteredList<HistoryRow> historyFiltered;
    private final Label historyCount = new Label();
    private ToggleGroup alertFilterGroup;
    private FilteredList<AlertItem> alertsFiltered;
    private String alertLevelFilter = "TOUS";
    private final Label alertCount = new Label();

    // ======================================================================
    //  Démarrage
    // ======================================================================
    @Override
    public void start(Stage stage) {
        dark = "dark".equals(prefs.get("theme", "dark"));

        BorderPane main = new BorderPane();
        main.setLeft(buildSidebar());
        contentArea.setPadding(new Insets(4, 28, 24, 28));
        VBox.setVgrow(contentArea, Priority.ALWAYS);
        main.setCenter(new VBox(buildTopbar(), contentArea));

        toastBox.setPickOnBounds(false);
        toastBox.setAlignment(Pos.TOP_RIGHT);
        toastBox.setPadding(new Insets(74, 18, 18, 18));
        toastBox.setMaxWidth(Region.USE_PREF_SIZE);
        toastBox.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(toastBox, Pos.TOP_RIGHT);

        overlayRoot = new StackPane(main, toastBox);
        applyTheme();

        initPages();
        showPage("Dashboard");

        Scene scene = new Scene(overlayRoot, 1366, 820);
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/styles.css")).toExternalForm());
        installShortcuts(scene);

        stage.setTitle("AgroSense — Surveillance & Gestion Intelligente des Exploitations Agricoles");
        stage.setMinWidth(1120);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();

        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(1), e ->
                clockLabel.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")))));
        clock.setCycleCount(Timeline.INDEFINITE);
        clock.play();
        clockLabel.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));

        startServices();
    }

    private void installShortcuts(Scene scene) {
        String[] names = pages.keySet().toArray(new String[0]);
        for (int i = 0; i < names.length; i++) {
            final String n = names[i];
            scene.getAccelerators().put(new KeyCodeCombination(KeyCode.getKeyCode(String.valueOf(i + 1)),
                    KeyCombination.CONTROL_DOWN), () -> showPage(n));
        }
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.T, KeyCombination.CONTROL_DOWN), this::toggleTheme);
    }

    private void applyTheme() {
        ObservableList<String> sc = overlayRoot.getStyleClass();
        sc.removeAll("dark", "light");
        sc.add(dark ? "dark" : "light");
    }

    private void toggleTheme() {
        dark = !dark;
        prefs.put("theme", dark ? "dark" : "light");
        applyTheme();
        toast(dark ? "Thème sombre activé" : "Thème clair activé", "info");
    }

    // ======================================================================
    //  Helpers visuels
    // ======================================================================
    private static SVGPath icon(String path, String styleClass, double size) {
        SVGPath p = new SVGPath();
        p.setContent(path);
        p.getStyleClass().add(styleClass);
        double s = size / 24.0;
        p.setScaleX(s);
        p.setScaleY(s);
        return p;
    }

    private static Node iconBox(String path, String styleClass, double size) {
        StackPane box = new StackPane(icon(path, styleClass, size));
        box.setPrefSize(size, size);
        box.setMinSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    private static Label chip(String text, String cls) {
        Label l = new Label(text);
        l.getStyleClass().addAll("chip", cls);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static void setChip(Label l, String text, String cls) {
        l.setText(text);
        l.getStyleClass().removeAll("chip-ok", "chip-warn", "chip-danger", "chip-info", "chip-muted", "chip-violet");
        l.getStyleClass().add(cls);
    }

    private static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private static Label styled(String text, String cls) {
        Label l = new Label(text);
        l.getStyleClass().add(cls);
        return l;
    }

    private static String fmt(double v, String f) {
        return String.format(f, v);
    }

    private static String soilColor(double v) {
        if (v < 30) return RED;
        if (v < 45) return AMBER;
        if (v > 85) return SKY;
        return GREEN;
    }

    private static String tempColor(double v) {
        if (v > 34) return RED;
        if (v > 30) return AMBER;
        if (v < 5) return SKY;
        return GREEN;
    }

    private Button iconButton(String path, String tooltip) {
        Button b = new Button();
        b.setGraphic(icon(path, "ico", 18));
        b.getStyleClass().add("icon-btn");
        b.setTooltip(new Tooltip(tooltip));
        return b;
    }

    private Button textButton(String text, String path, String cls) {
        Button b = new Button(text);
        if (path != null) {
            b.setGraphic(icon(path, "ico-white", 16));
            b.setGraphicTextGap(8);
        }
        b.getStyleClass().add(cls);
        return b;
    }

    private VBox card(double spacing) {
        VBox v = new VBox(spacing);
        v.getStyleClass().add("card");
        return v;
    }

    private void toast(String message, String level) {
        String cls = "danger".equals(level) ? "toast-danger" : "warn".equals(level) ? "toast-warn"
                : "ok".equals(level) ? "toast-ok" : "toast-info";
        Label l = new Label(message);
        l.setWrapText(true);
        HBox t = new HBox(l);
        t.getStyleClass().addAll("toast", cls);
        t.setOpacity(0);
        toastBox.getChildren().add(0, t);
        if (toastBox.getChildren().size() > 4) {
            toastBox.getChildren().remove(4, toastBox.getChildren().size());
        }
        FadeTransition in = new FadeTransition(Duration.millis(220), t);
        in.setToValue(1);
        in.play();
        PauseTransition wait = new PauseTransition(Duration.seconds(4.5));
        wait.setOnFinished(e -> {
            FadeTransition out = new FadeTransition(Duration.millis(350), t);
            out.setToValue(0);
            out.setOnFinished(ev -> toastBox.getChildren().remove(t));
            out.play();
        });
        wait.play();
    }

    // ======================================================================
    //  Sidebar & topbar
    // ======================================================================
    private VBox buildSidebar() {
        VBox sidebar = new VBox(4);
        sidebar.getStyleClass().add("sidebar");

        StackPane logo = new StackPane(icon(IC_LEAF, "brand-ico", 22));
        logo.getStyleClass().add("brand-logo");
        ((SVGPath) logo.getChildren().get(0)).setFill(javafx.scene.paint.Color.WHITE);
        VBox brandText = new VBox(1, styled("AgroSense", "brand-title"), styled("Smart Farm Platform", "brand-sub"));
        HBox brand = new HBox(12, logo, brandText);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(0, 0, 14, 4));
        sidebar.getChildren().add(brand);

        sidebar.getChildren().add(styled("NAVIGATION", "nav-section"));
        pageMeta.put("Dashboard", new String[]{IC_DASH, "Vue d'ensemble de vos exploitations en temps réel"});
        pageMeta.put("Fermes", new String[]{IC_LEAF, "Exploitations agricoles et état courant (service CORBA)"});
        pageMeta.put("Surveillance", new String[]{IC_CHART, "Capteurs en temps réel (flux UDP)"});
        pageMeta.put("Prédictions ML", new String[]{IC_BULB, "Besoins d'irrigation prédits par le Random Forest (TCP)"});
        pageMeta.put("Alertes JMS", new String[]{IC_BELL, "Notifications asynchrones (ActiveMQ)"});
        pageMeta.put("Historique", new String[]{IC_HISTORY, "Mesures et prédictions enregistrées durant la session"});
        pageMeta.put("Irrigation", new String[]{IC_DROP, "Pilotage manuel et automatique de l'irrigation (CORBA)"});

        for (Map.Entry<String, String[]> e : pageMeta.entrySet()) {
            final String name = e.getKey();
            Button btn = new Button(name);
            btn.setGraphic(icon(e.getValue()[0], "nav-icon", 18));
            btn.getStyleClass().add("nav-btn");
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setOnAction(ev -> showPage(name));
            navButtons.put(name, btn);

            StackPane item = new StackPane(btn);
            if ("Alertes JMS".equals(name)) {
                navAlertBadge.getStyleClass().add("nav-badge");
                navAlertBadge.setVisible(false);
                navAlertBadge.setMouseTransparent(true);
                StackPane.setAlignment(navAlertBadge, Pos.CENTER_RIGHT);
                StackPane.setMargin(navAlertBadge, new Insets(0, 14, 0, 0));
                item.getChildren().add(navAlertBadge);
            }
            sidebar.getChildren().add(item);
        }

        Region grow = new Region();
        VBox.setVgrow(grow, Priority.ALWAYS);

        footLabel.setWrapText(true);
        syncLabel.setWrapText(true);
        VBox foot = new VBox(4, styled("Services distribués", "foot-title"), footLabel, syncLabel,
                styled("Ctrl+1…7 : pages • Ctrl+T : thème", "foot-hint"));
        foot.getStyleClass().add("sidebar-foot");
        sidebar.getChildren().addAll(grow, foot);
        return sidebar;
    }

    private HBox buildTopbar() {
        VBox titles = new VBox(2, pageTitle, pageSub);
        pageTitle.getStyleClass().add("page-title");
        pageSub.getStyleClass().add("page-sub");

        connDot.setFill(javafx.scene.paint.Color.web(AMBER));
        connLabel.setMinWidth(Region.USE_PREF_SIZE);
        connPill.getChildren().addAll(connDot, connLabel);
        connPill.setAlignment(Pos.CENTER_LEFT);
        connPill.getStyleClass().addAll("pill", "pill-connecting");

        Button reconnect = iconButton(IC_REFRESH, "Reconnecter aux services");
        reconnect.setOnAction(e -> {
            if (demoMode) {
                toast("Quittez le mode démo pour vous reconnecter.", "info");
            } else {
                closeClients();
                tryConnect();
            }
        });

        demoToggle = new ToggleButton();
        demoToggle.setGraphic(icon(IC_FLASK, "ico", 18));
        demoToggle.getStyleClass().addAll("icon-btn", "toggle-btn-demo");
        demoToggle.setTooltip(new Tooltip("Mode démo : données simulées, sans serveurs"));
        demoToggle.setOnAction(e -> setDemoMode(demoToggle.isSelected()));

        Button themeBtn = iconButton(IC_SUN, "Basculer thème clair / sombre (Ctrl+T)");
        themeBtn.setOnAction(e -> toggleTheme());

        HBox bar = new HBox(10, titles, spacer(), clockLabel, connPill, reconnect, demoToggle, themeBtn);
        clockLabel.getStyleClass().add("clock");
        clockLabel.setPadding(new Insets(0, 6, 0, 0));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    private void setConn(Conn c, String text) {
        connLabel.setText(text);
        connPill.getStyleClass().removeAll("pill-online", "pill-offline", "pill-connecting", "pill-demo");
        String color;
        switch (c) {
            case ONLINE: connPill.getStyleClass().add("pill-online"); color = "#34d399"; break;
            case OFFLINE: connPill.getStyleClass().add("pill-offline"); color = "#f87171"; break;
            case DEMO: connPill.getStyleClass().add("pill-demo"); color = VIOLET; break;
            default: connPill.getStyleClass().add("pill-connecting"); color = "#fbbf24"; break;
        }
        connDot.setFill(javafx.scene.paint.Color.web(color));
        footLabel.setText(text);
    }

    // ======================================================================
    //  Pages
    // ======================================================================
    private void initPages() {
        pages.put("Dashboard", buildDashboardPage());
        pages.put("Fermes", buildFermesPage());
        pages.put("Surveillance", buildSurveillancePage());
        pages.put("Prédictions ML", buildPredictionsPage());
        pages.put("Alertes JMS", buildAlertesPage());
        pages.put("Historique", buildHistoriquePage());
        pages.put("Irrigation", buildIrrigationPage());
    }

    private void showPage(String name) {
        currentPage = name;
        Node page = pages.get(name);
        contentArea.getChildren().setAll(page);
        page.setOpacity(0);
        FadeTransition ft = new FadeTransition(Duration.millis(220), page);
        ft.setToValue(1);
        ft.play();
        pageTitle.setText(name);
        pageSub.setText(pageMeta.get(name)[1]);
        for (Map.Entry<String, Button> e : navButtons.entrySet()) {
            e.getValue().getStyleClass().remove("nav-btn-active");
            if (e.getKey().equals(name)) {
                e.getValue().getStyleClass().add("nav-btn-active");
            }
        }
        if ("Alertes JMS".equals(name)) {
            unreadAlerts = 0;
            refreshAlertBadge();
        }
    }

    // ---------------- Dashboard ----------------
    private Node buildDashboardPage() {
        HBox kpis = new HBox(16,
                kpiCard(IC_DROP, SKY, "Irrigations actives", kpiIrr, kpiIrrSub, null),
                kpiCard(IC_LEAF, GREEN, "Humidité du sol (moy.)", kpiSoil, null, kpiSoilSpark),
                kpiCard(IC_THERMO, AMBER, "Température (moy.)", kpiTemp, styled("sur l'ensemble des fermes", "kpi-sub"), null),
                kpiCard(IC_BELL, RED, "Alertes JMS reçues", kpiAlerts, kpiAlertsSub, null));
        for (Node n : kpis.getChildren()) {
            HBox.setHgrow(n, Priority.ALWAYS);
            ((Region) n).setMaxWidth(Double.MAX_VALUE);
        }

        buildEmptyState();
        farmFlow.setPadding(new Insets(4, 4, 8, 0));
        VBox farmArea = new VBox(14, styledSection("Exploitations"), emptyState, farmFlow);
        ScrollPane farmScroll = new ScrollPane(farmArea);
        farmScroll.setFitToWidth(true);
        HBox.setHgrow(farmScroll, Priority.ALWAYS);

        VBox feedCard = card(10);
        feedCard.setPrefWidth(310);
        feedCard.setMinWidth(310);
        Button seeAll = new Button("Tout voir");
        seeAll.getStyleClass().add("btn-link");
        seeAll.setOnAction(e -> showPage("Alertes JMS"));
        HBox feedHead = new HBox(styled("Alertes récentes", "card-title"), spacer(), seeAll);
        feedHead.setAlignment(Pos.CENTER_LEFT);
        feedBox.getChildren().add(styled("Aucune alerte pour le moment.", "card-sub"));
        feedCard.getChildren().addAll(feedHead, feedBox);
        VBox rightCol = new VBox(feedCard);

        HBox body = new HBox(18, farmScroll, rightCol);
        VBox.setVgrow(body, Priority.ALWAYS);

        VBox page = new VBox(18, kpis, body);
        return page;
    }

    private Label styledSection(String t) {
        return styled(t, "section-title");
    }

    private void buildEmptyState() {
        emptyState.getStyleClass().addAll("card", "empty-state");
        Button demoBtn = textButton("Essayer le mode démo", IC_FLASK, "btn-primary");
        demoBtn.setOnAction(e -> {
            demoToggle.setSelected(true);
            setDemoMode(true);
        });
        emptyState.getChildren().addAll(
                iconBox(IC_LEAF, "ico-muted", 42),
                styled("En attente des données des exploitations…", "empty-title"),
                styled("Démarrez le serveur central et le simulateur, ou explorez l'interface avec des données simulées.", "card-sub"),
                demoBtn);
    }

    private VBox kpiCard(String iconPath, String color, String label, Label value, Node sub, Node extra) {
        StackPane ico = new StackPane(icon(iconPath, "kpi-ico", 22));
        ((SVGPath) ico.getChildren().get(0)).setFill(javafx.scene.paint.Color.web(color));
        ico.getStyleClass().add("kpi-icon-wrap");
        ico.setStyle("-fx-background-color: " + color + "29;");
        value.getStyleClass().add("kpi-value");
        VBox texts = new VBox(2, styled(label, "kpi-label"), value);
        if (sub != null) {
            if (sub instanceof Label && ((Label) sub).getStyleClass().isEmpty()) {
                sub.getStyleClass().add("kpi-sub");
            } else if (sub instanceof Label && !((Label) sub).getStyleClass().contains("kpi-sub")) {
                sub.getStyleClass().add("kpi-sub");
            }
            texts.getChildren().add(sub);
        }
        HBox top = new HBox(14, ico, texts);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox card = card(10);
        card.getChildren().add(top);
        if (extra != null) {
            card.getChildren().add(extra);
        }
        card.setMinWidth(190);
        return card;
    }

    // ---------------- Fermes ----------------
    @SuppressWarnings("unchecked")
    private Node buildFermesPage() {
        fermeSearch = new TextField();
        fermeSearch.setPromptText("Rechercher une exploitation ou une culture…");
        fermeSearch.setPrefWidth(340);

        fermesFiltered = new FilteredList<>(fermesList, f -> true);
        fermeSearch.textProperty().addListener((o, a, q) -> {
            String s = q == null ? "" : q.trim().toLowerCase();
            fermesFiltered.setPredicate(f -> s.isEmpty() || f.nom.toLowerCase().contains(s) || f.culture.toLowerCase().contains(s));
        });

        TableView<FermeEtatIDL> table = new TableView<>(fermesFiltered);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Aucune donnée — en attente du serveur central (ou activez le mode démo)."));

        TableColumn<FermeEtatIDL, String> cId = col("ID", d -> String.valueOf(d.id));
        cId.setMaxWidth(60);
        TableColumn<FermeEtatIDL, String> cNom = col("Exploitation", d -> d.nom);
        TableColumn<FermeEtatIDL, String> cCult = col("Culture", d -> d.culture);
        TableColumn<FermeEtatIDL, String> cTemp = col("Température", d -> fmt(d.derniereMesure.temperature, "%.1f °C"));
        TableColumn<FermeEtatIDL, String> cSol = col("Humidité du sol", d -> fmt(d.derniereMesure.humiditeSol, "%.1f"));
        cSol.setCellFactory(c -> new TableCell<FermeEtatIDL, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                double v = Double.parseDouble(item.replace(',', '.'));
                ProgressBar pb = new ProgressBar(Math.max(0, Math.min(1, v / 100.0)));
                pb.setPrefWidth(90);
                pb.setStyle("-fx-accent: " + soilColor(v) + ";");
                Label l = new Label(item + " %");
                HBox box = new HBox(10, pb, l);
                box.setAlignment(Pos.CENTER_LEFT);
                setGraphic(box);
                setText(null);
            }
        });
        TableColumn<FermeEtatIDL, String> cAir = col("Humidité air", d -> fmt(d.derniereMesure.humiditeAir, "%.1f %%"));
        TableColumn<FermeEtatIDL, String> cRain = col("Pluie", d -> fmt(d.derniereMesure.precipitations, "%.1f mm"));
        TableColumn<FermeEtatIDL, String> cIrr = col("Irrigation", d -> d.irrigationActive ? "ACTIVE" : "ARRÊTÉE");
        cIrr.setCellFactory(c -> new TableCell<FermeEtatIDL, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                setGraphic(chip(item, "ACTIVE".equals(item) ? "chip-info" : "chip-muted"));
                setText(null);
            }
        });
        TableColumn<FermeEtatIDL, String> cMl = col("Prédiction ML", d -> d.dernierePrediction.irrigationRequise
                ? "Irriguer (" + Math.round(d.dernierePrediction.probabilite * 100) + " %)" : "OK (" + Math.round(d.dernierePrediction.probabilite * 100) + " %)");
        TableColumn<FermeEtatIDL, String> cTs = col("Dernière mesure", d -> d.derniereMesure.timestamp);
        table.getColumns().addAll(cId, cNom, cCult, cTemp, cSol, cAir, cRain, cIrr, cMl, cTs);

        HBox tools = new HBox(12, fermeSearch, spacer());
        tools.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(table, Priority.ALWAYS);
        return new VBox(14, tools, table);
    }

    private static TableColumn<FermeEtatIDL, String> col(String title, java.util.function.Function<FermeEtatIDL, String> f) {
        TableColumn<FermeEtatIDL, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleStringProperty(f.apply(d.getValue())));
        return c;
    }

    // ---------------- Surveillance ----------------
    private Node buildSurveillancePage() {
        String[] metrics = {"Humidité du sol", "Température", "Humidité de l'air", "Précipitations"};
        ToggleGroup tg = new ToggleGroup();
        HBox seg = new HBox();
        for (int i = 0; i < metrics.length; i++) {
            ToggleButton b = new ToggleButton(metrics[i]);
            b.setToggleGroup(tg);
            b.getStyleClass().add("seg-btn");
            if (i == 0) b.getStyleClass().add("seg-first");
            if (i == metrics.length - 1) b.getStyleClass().add("seg-last");
            final int idx = i + 1;
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                metricIndex = idx;
                refreshChart();
            });
            if (i == 0) b.setSelected(true);
            seg.getChildren().add(b);
        }

        Button pause = textButton("Pause", IC_PAUSE, "btn-ghost");
        pause.setGraphic(icon(IC_PAUSE, "ico", 14));
        pause.setOnAction(e -> {
            chartPaused = !chartPaused;
            pause.setText(chartPaused ? "Reprendre" : "Pause");
            pause.setGraphic(icon(chartPaused ? IC_PLAY : IC_PAUSE, "ico", 14));
            if (!chartPaused) refreshChart();
        });

        NumberAxis xAxis = new NumberAxis();
        xAxis.setLabel("Mesures reçues");
        xAxis.setForceZeroInRange(false);
        xAxis.setMinorTickVisible(false);
        lineYAxis = new NumberAxis();
        lineYAxis.setForceZeroInRange(false);
        lineYAxis.setLabel("Humidité du sol (%)");
        lineChart = new LineChart<>(xAxis, lineYAxis);
        lineChart.setAnimated(false);
        lineChart.setCreateSymbols(false);
        lineChart.setLegendSide(javafx.geometry.Side.TOP);

        VBox chartCard = card(8);
        chartCard.getChildren().add(lineChart);
        VBox.setVgrow(lineChart, Priority.ALWAYS);
        VBox.setVgrow(chartCard, Priority.ALWAYS);

        HBox tools = new HBox(14, seg, spacer(), pause);
        tools.setAlignment(Pos.CENTER_LEFT);
        return new VBox(14, tools, chartCard, statsBox);
    }

    private static final String[] METRIC_LABELS = {"", "Humidité du sol (%)", "Température (°C)", "Humidité de l'air (%)", "Précipitations (mm)"};
    private static final String[] METRIC_UNITS = {"", "%", "°C", "%", "mm"};

    private void refreshChart() {
        if (lineChart == null || chartPaused) return;
        lineYAxis.setLabel(METRIC_LABELS[metricIndex]);
        int k = 0;
        for (Map.Entry<Integer, LinkedList<double[]>> e : samples.entrySet()) {
            String nameKey = nameOf(e.getKey());
            XYChart.Series<Number, Number> s = chartSeries.get(nameKey);
            if (s == null) {
                s = new XYChart.Series<>();
                s.setName(nameKey);
                chartSeries.put(nameKey, s);
                lineChart.getData().add(s);
            }
            List<XYChart.Data<Number, Number>> pts = new ArrayList<>();
            for (double[] row : e.getValue()) {
                pts.add(new XYChart.Data<Number, Number>(row[0], row[metricIndex]));
            }
            s.getData().setAll(pts);
            k++;
        }
        refreshStats();
    }

    private String nameOf(int id) {
        for (FermeEtatIDL f : fermesList) {
            if (f.id == id) return f.nom;
        }
        return "Ferme " + id;
    }

    private void refreshStats() {
        statsBox.getChildren().clear();
        HBox row = new HBox(16);
        int k = 0;
        for (Map.Entry<Integer, LinkedList<double[]>> e : samples.entrySet()) {
            LinkedList<double[]> data = e.getValue();
            if (data.isEmpty()) continue;
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE, sum = 0;
            for (double[] r : data) {
                double v = r[metricIndex];
                min = Math.min(min, v);
                max = Math.max(max, v);
                sum += v;
            }
            double cur = data.getLast()[metricIndex];
            String u = " " + METRIC_UNITS[metricIndex];
            Label name = styled(nameOf(e.getKey()), "card-title");
            name.setStyle("-fx-text-fill: " + FARM_COLORS[k % 3] + ";");
            Label cur1 = styled(fmt(cur, "%.1f") + u, "kpi-value");
            cur1.setStyle("-fx-font-size: 22px;");
            Label detail = styled("min " + fmt(min, "%.1f") + " · max " + fmt(max, "%.1f") + " · moy " + fmt(sum / data.size(), "%.1f"), "card-sub");
            VBox c = card(4);
            c.getChildren().addAll(name, cur1, detail);
            HBox.setHgrow(c, Priority.ALWAYS);
            c.setMaxWidth(Double.MAX_VALUE);
            row.getChildren().add(c);
            k++;
        }
        statsBox.getChildren().add(row);
    }

    // ---------------- Prédictions ML ----------------
    private Node buildPredictionsPage() {
        mlRefreshBtn = textButton("Recalculer via CORBA → ML", IC_REFRESH, "btn-primary");
        mlRefreshBtn.setOnAction(e -> refreshMlPredictionsAsync());
        mlSpinner.setPrefSize(22, 22);
        mlSpinner.setVisible(false);
        HBox head = new HBox(12, styled("Random Forest — probabilité de besoin d'irrigation", "section-title"), spacer(), mlSpinner, mlRefreshBtn);
        head.setAlignment(Pos.CENTER_LEFT);

        CategoryAxis cx = new CategoryAxis();
        NumberAxis ny = new NumberAxis(0, 100, 20);
        ny.setLabel("Probabilité (%)");
        BarChart<String, Number> bar = new BarChart<>(cx, ny);
        bar.setLegendVisible(false);
        bar.setAnimated(false);
        bar.setCategoryGap(40);
        bar.getData().add(mlBarSeries);
        bar.setPrefHeight(260);
        VBox chartCard = card(6);
        chartCard.getChildren().addAll(styled("Comparatif des exploitations", "card-title"), bar);

        ScrollPane scroll = new ScrollPane(mlCardsBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox rightCol = new VBox(chartCard);
        HBox lower = new HBox(18, scroll, rightCol);
        HBox.setHgrow(scroll, Priority.ALWAYS);
        chartCard.setPrefWidth(430);
        chartCard.setMinWidth(380);
        VBox.setVgrow(lower, Priority.ALWAYS);
        return new VBox(14, head, lower);
    }

    // ---------------- Alertes ----------------
    private Node buildAlertesPage() {
        alertsFiltered = new FilteredList<>(alerts, a -> true);
        ListView<AlertItem> lv = new ListView<>(alertsFiltered);
        lv.setPlaceholder(new Label("Aucune alerte reçue."));
        lv.setCellFactory(l -> new ListCell<AlertItem>() {
            @Override
            protected void updateItem(AlertItem a, boolean empty) {
                super.updateItem(a, empty);
                if (empty || a == null) {
                    setGraphic(null);
                    return;
                }
                Label lvl = chip(a.labelFr(), a.chipClass());
                Label msg = styled(a.ferme + " — " + a.message, "alert-msg");
                msg.setWrapText(true);
                Label meta = styled(a.ts, "alert-meta");
                VBox txt = new VBox(3, msg, meta);
                HBox row = new HBox(14, lvl, txt);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("alert-row");
                if ("CRITICAL".equals(a.level)) row.getStyleClass().add("alert-row-critical");
                if ("WARNING".equals(a.level)) row.getStyleClass().add("alert-row-warn");
                setGraphic(row);
                setText(null);
            }
        });
        lv.setFixedCellSize(-1);
        VBox.setVgrow(lv, Priority.ALWAYS);

        alertFilterGroup = new ToggleGroup();
        HBox seg = new HBox();
        String[][] filters = {{"TOUS", "Toutes"}, {"CRITICAL", "Critiques"}, {"WARNING", "Avertissements"}, {"INFO", "Infos"}};
        for (int i = 0; i < filters.length; i++) {
            final String code = filters[i][0];
            ToggleButton b = new ToggleButton(filters[i][1]);
            b.setToggleGroup(alertFilterGroup);
            b.getStyleClass().add("seg-btn");
            if (i == 0) b.getStyleClass().add("seg-first");
            if (i == filters.length - 1) b.getStyleClass().add("seg-last");
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                alertLevelFilter = code;
                alertsFiltered.setPredicate(a -> "TOUS".equals(code) || a.level.equals(code));
                updateAlertCount();
            });
            if (i == 0) b.setSelected(true);
            seg.getChildren().add(b);
        }
        Button clear = textButton("Effacer", IC_TRASH, "btn-danger");
        clear.setGraphic(icon(IC_TRASH, "ico-red", 14));
        clear.setOnAction(e -> {
            alerts.clear();
            kpiAlerts.setText("0");
            kpiAlertsSub.setText("aucune alerte critique");
            refreshFeed();
            updateAlertCount();
        });
        alertCount.getStyleClass().add("card-sub");
        HBox tools = new HBox(14, seg, alertCount, spacer(), clear);
        tools.setAlignment(Pos.CENTER_LEFT);
        updateAlertCount();
        return new VBox(14, tools, lv);
    }

    private void updateAlertCount() {
        alertCount.setText(alertsFiltered == null ? "" : alertsFiltered.size() + " alerte(s)");
    }

    // ---------------- Historique ----------------
    @SuppressWarnings("unchecked")
    private Node buildHistoriquePage() {
        historyFiltered = new FilteredList<>(historyRows, r -> true);
        SortedList<HistoryRow> sorted = new SortedList<>(historyFiltered);
        TableView<HistoryRow> table = new TableView<>(sorted);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Aucune mesure enregistrée pour le moment."));
        String[] cols = {"Horodatage", "Exploitation", "Température", "Hum. sol", "Hum. air", "Pluie", "Prédiction ML"};
        for (int i = 0; i < cols.length; i++) {
            final int idx = i;
            TableColumn<HistoryRow, String> c = new TableColumn<>(cols[i]);
            c.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().cell(idx)));
            table.getColumns().add(c);
        }

        TextField search = new TextField();
        search.setPromptText("Filtrer (texte libre)…");
        search.setPrefWidth(260);
        search.textProperty().addListener((o, a, q) -> {
            historySearch = q == null ? "" : q.trim().toLowerCase();
            applyHistoryFilter();
        });

        historyFilterBar = new HBox();
        rebuildHistoryFarmFilter();

        Button export = textButton("Exporter CSV", IC_DOWNLOAD, "btn-primary");
        export.setOnAction(e -> exportCsv(table.getScene() == null ? null : table.getScene().getWindow()));
        Button clear = textButton("Vider", IC_TRASH, "btn-danger");
        clear.setGraphic(icon(IC_TRASH, "ico-red", 14));
        clear.setOnAction(e -> {
            historyRows.clear();
            applyHistoryFilter();
        });
        historyCount.getStyleClass().add("card-sub");

        HBox tools = new HBox(14, search, historyFilterBar, historyCount, spacer(), clear, export);
        tools.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(table, Priority.ALWAYS);
        applyHistoryFilter();
        return new VBox(14, tools, table);
    }

    private void rebuildHistoryFarmFilter() {
        historyFilterBar.getChildren().clear();
        ToggleGroup g = new ToggleGroup();
        List<String[]> items = new ArrayList<>();
        items.add(new String[]{"0", "Toutes"});
        for (FermeEtatIDL f : fermesList) {
            items.add(new String[]{String.valueOf(f.id), "Ferme " + f.id});
        }
        for (int i = 0; i < items.size(); i++) {
            final int id = Integer.parseInt(items.get(i)[0]);
            ToggleButton b = new ToggleButton(items.get(i)[1]);
            b.setToggleGroup(g);
            b.getStyleClass().add("seg-btn");
            if (i == 0) b.getStyleClass().add("seg-first");
            if (i == items.size() - 1) b.getStyleClass().add("seg-last");
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                historyFarmFilter = id;
                applyHistoryFilter();
            });
            if (id == historyFarmFilter) b.setSelected(true);
            historyFilterBar.getChildren().add(b);
        }
    }

    private void applyHistoryFilter() {
        if (historyFiltered == null) return;
        historyFiltered.setPredicate(r -> (historyFarmFilter == 0 || r.fermeId == historyFarmFilter)
                && (historySearch.isEmpty() || r.searchable().contains(historySearch)));
        historyCount.setText(historyFiltered.size() + " ligne(s)");
    }

    private void exportCsv(javafx.stage.Window owner) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Exporter l'historique");
        fc.setInitialFileName("agrosense-historique.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File f = fc.showSaveDialog(owner);
        if (f == null) return;
        StringBuilder sb = new StringBuilder("﻿Horodatage;Exploitation;Température (°C);Humidité sol (%);Humidité air (%);Pluie (mm);Irrigation requise (ML)\n");
        for (HistoryRow r : historyFiltered) {
            sb.append(r.ts).append(';').append(r.ferme).append(';')
                    .append(r.temp).append(';').append(r.sol).append(';').append(r.air).append(';')
                    .append(r.pluie).append(';').append(r.ml).append('\n');
        }
        try {
            Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
            toast("Export réussi : " + f.getName(), "ok");
        } catch (Exception ex) {
            LOG.error("Export CSV impossible", ex);
            toast("Échec de l'export : " + ex.getMessage(), "danger");
        }
    }

    // ---------------- Irrigation ----------------
    private Node buildIrrigationPage() {
        ToggleSwitch autoSwitch = new ToggleSwitch();
        autoSwitch.setOnUserToggle(on -> {
            autoMode = on;
            toast(on ? "Irrigation automatique activée (pilotée par le ML)" : "Irrigation automatique désactivée", on ? "ok" : "info");
            logJournal(on ? "Mode automatique ACTIVÉ" : "Mode automatique désactivé");
        });
        Slider slider = new Slider(40, 95, autoThreshold * 100);
        slider.setPrefWidth(260);
        updateThresholdLabel();
        slider.valueProperty().addListener((o, a, v) -> {
            autoThreshold = v.doubleValue() / 100.0;
            updateThresholdLabel();
        });
        VBox autoText = new VBox(2, styled("Irrigation automatique", "card-title"),
                styled("Active l'irrigation quand le modèle ML la requiert au-delà du seuil de confiance.", "card-sub"));
        HBox autoHead = new HBox(16, autoSwitch, autoText);
        autoHead.setAlignment(Pos.CENTER_LEFT);
        HBox sliderRow = new HBox(14, styled("Seuil de confiance", "card-sub"), slider, autoThresholdLabel);
        sliderRow.setAlignment(Pos.CENTER_LEFT);
        autoThresholdLabel.getStyleClass().add("card-title");
        VBox autoCard = card(14);
        autoCard.getChildren().addAll(autoHead, sliderRow);

        ListView<String> jl = new ListView<>(journal);
        jl.setPlaceholder(new Label("Aucune action pour le moment."));
        jl.setPrefHeight(180);
        VBox journalCard = card(8);
        journalCard.getChildren().addAll(styled("Journal des actions", "card-title"), jl);
        VBox.setVgrow(jl, Priority.ALWAYS);

        ScrollPane scroll = new ScrollPane(irrCardsBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox left = new VBox(14, autoCard, scroll);
        HBox.setHgrow(left, Priority.ALWAYS);
        journalCard.setPrefWidth(380);
        journalCard.setMinWidth(340);
        HBox body = new HBox(18, left, journalCard);
        VBox.setVgrow(body, Priority.ALWAYS);
        return body;
    }

    private void updateThresholdLabel() {
        autoThresholdLabel.setText(Math.round(autoThreshold * 100) + " %");
    }

    private void logJournal(String msg) {
        journal.add(0, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "  " + msg);
        if (journal.size() > 80) journal.remove(80, journal.size());
    }

    // ======================================================================
    //  Cartes mises à jour en place
    // ======================================================================
    private final class FarmCard {
        final VBox root = card(12);
        final Label name = styled("", "farm-name");
        final Label meta = styled("", "farm-meta");
        final Label irrChip = chip("", "chip-muted");
        final Gauge gSol = new Gauge("Sol", "%", 0, 100, 96);
        final Gauge gTemp = new Gauge("Température", "°C", 0, 50, 96);
        final Gauge gAir = new Gauge("Air", "%", 0, 100, 96);
        final Label rain = styled("", "farm-meta");
        final Sparkline spark = new Sparkline(290, 40);
        final Label mlChip = chip("", "chip-muted");
        final Label mlText = styled("", "card-sub");
        final ToggleSwitch sw = new ToggleSwitch();
        final int id;

        FarmCard(int id) {
            this.id = id;
            root.setPrefWidth(340);
            root.setMinWidth(320);
            HBox head = new HBox(10, new VBox(2, name, meta), spacer(), irrChip);
            head.setAlignment(Pos.CENTER_LEFT);
            HBox gauges = new HBox(6, gSol, gTemp, gAir);
            gauges.setAlignment(Pos.CENTER);
            Region div = new Region();
            div.getStyleClass().add("farm-divider");
            mlText.setWrapText(true);
            mlText.setMaxWidth(300);
            HBox ml = new HBox(8, styled("IA", "card-sub"), mlChip);
            ml.setAlignment(Pos.CENTER_LEFT);
            HBox foot = new HBox(10, styled("Irrigation", "card-title"), spacer(), sw);
            foot.setAlignment(Pos.CENTER_LEFT);
            sw.setOnUserToggle(on -> setIrrigationAsync(id, on, "manuel"));
            root.getChildren().addAll(head, gauges, rain, spark, div, ml, mlText, foot);
        }

        void update(FermeEtatIDL f, List<Double> soilHist) {
            name.setText(f.nom);
            meta.setText("Culture : " + f.culture);
            setChip(irrChip, f.irrigationActive ? "IRRIGATION ACTIVE" : "ARRÊTÉE", f.irrigationActive ? "chip-info" : "chip-muted");
            double sol = f.derniereMesure.humiditeSol, t = f.derniereMesure.temperature;
            gSol.set(sol, fmt(sol, "%.0f"), soilColor(sol));
            gTemp.set(t, fmt(t, "%.1f"), tempColor(t));
            gAir.set(f.derniereMesure.humiditeAir, fmt(f.derniereMesure.humiditeAir, "%.0f"), SKY);
            rain.setText("Précipitations : " + fmt(f.derniereMesure.precipitations, "%.1f mm")
                    + "   ·   Mesure : " + shortTime(f.derniereMesure.timestamp));
            spark.set(soilHist, soilColor(sol));
            boolean need = f.dernierePrediction.irrigationRequise;
            setChip(mlChip, need ? "IRRIGATION REQUISE · " + Math.round(f.dernierePrediction.probabilite * 100) + " %"
                    : "AUCUNE ACTION · " + Math.round(f.dernierePrediction.probabilite * 100) + " %", need ? "chip-warn" : "chip-ok");
            mlText.setText(f.dernierePrediction.recommandation);
            sw.setSelectedSilently(f.irrigationActive);
        }
    }

    private final class MlCard {
        final VBox root = card(10);
        final Label name = styled("", "card-title");
        final Label verdict = chip("", "chip-muted");
        final Label reco = styled("", "alert-msg");
        final Label ts = styled("", "alert-meta");
        final Gauge ring = new Gauge("Confiance", "%", 0, 100, 110);

        MlCard() {
            reco.setWrapText(true);
            VBox info = new VBox(8, name, verdict, reco, ts);
            HBox row = new HBox(20, ring, info);
            row.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(info, Priority.ALWAYS);
            root.getChildren().add(row);
        }

        void update(FermeEtatIDL f) {
            PredictionIDL p = f.dernierePrediction;
            name.setText(f.nom + " — " + f.culture);
            setChip(verdict, p.irrigationRequise ? "IRRIGATION REQUISE" : "AUCUNE ACTION NÉCESSAIRE", p.irrigationRequise ? "chip-warn" : "chip-ok");
            reco.setText(p.recommandation);
            ts.setText("Dernière prédiction : " + (p.timestamp == null || p.timestamp.isEmpty() ? "—" : p.timestamp));
            double pct = p.probabilite * 100.0;
            ring.set(pct, fmt(pct, "%.0f"), p.irrigationRequise ? AMBER : GREEN);
        }
    }

    private final class IrrCard {
        final HBox root = new HBox(16);
        final Label name = styled("", "card-title");
        final Label sub = styled("", "card-sub");
        final Label state = chip("", "chip-muted");
        final ToggleSwitch sw = new ToggleSwitch();

        IrrCard(int id) {
            root.getStyleClass().add("card");
            root.setAlignment(Pos.CENTER_LEFT);
            sw.setOnUserToggle(on -> setIrrigationAsync(id, on, "manuel"));
            root.getChildren().addAll(new VBox(3, name, sub), spacer(), state, sw);
        }

        void update(FermeEtatIDL f) {
            name.setText(f.nom);
            sub.setText("Culture : " + f.culture + "  ·  Sol " + fmt(f.derniereMesure.humiditeSol, "%.0f") + " %");
            setChip(state, f.irrigationActive ? "EN COURS" : "ARRÊTÉE", f.irrigationActive ? "chip-info" : "chip-muted");
            sw.setSelectedSilently(f.irrigationActive);
        }
    }

    private static String shortTime(String ts) {
        if (ts == null || ts.length() < 19) return ts == null ? "—" : ts;
        return ts.substring(11, 19);
    }

    // ======================================================================
    //  Services distribués (CORBA, JMS, ML via serveur central)
    // ======================================================================
    private void startServices() {
        tryConnect();
        bgExecutor.scheduleWithFixedDelay(this::pollTick, 1, 2, TimeUnit.SECONDS);
    }

    private void tryConnect() {
        if (demoMode || !connecting.compareAndSet(false, true)) return;
        Platform.runLater(() -> {
            if (!demoMode) setConn(Conn.CONNECTING, "Connexion en cours…");
        });
        bgExecutor.submit(() -> {
            try {
                AgroSenseCorbaClient c = new AgroSenseCorbaClient();
                corbaClient = c;
                String jms = "JMS ✓";
                try {
                    jmsConsumer = new JmsAlertConsumer(this::onJmsAlertReceived);
                } catch (Exception e) {
                    LOG.warn("JMS indisponible : {}", e.getMessage());
                    jms = "JMS ✗";
                }
                failures = 0;
                final String text = "Connecté · CORBA ✓ · " + jms;
                Platform.runLater(() -> {
                    if (demoMode) return;
                    setConn(Conn.ONLINE, text);
                    toast("Connecté au serveur central", "ok");
                });
            } catch (Exception e) {
                LOG.error("Connexion initiale aux services distribués impossible", e);
                Platform.runLater(() -> {
                    if (!demoMode) setConn(Conn.OFFLINE, "Hors ligne — serveur central introuvable");
                });
            } finally {
                connecting.set(false);
            }
        });
    }

    private void closeClients() {
        try {
            if (jmsConsumer != null) jmsConsumer.close();
        } catch (Exception ignored) {
            // fermeture silencieuse
        }
        try {
            if (corbaClient != null) corbaClient.close();
        } catch (Exception ignored) {
            // fermeture silencieuse
        }
        jmsConsumer = null;
        corbaClient = null;
    }

    private void pollTick() {
        try {
            if (demoMode) {
                final FermeEtatIDL[] data = demo.step();
                final List<AlerteJMS> al = demo.drainAlerts();
                Platform.runLater(() -> {
                    updateUiWithFermes(data);
                    for (AlerteJMS a : al) onJmsAlertReceivedFx(a);
                });
                return;
            }
            AgroSenseCorbaClient c = corbaClient;
            if (c == null) {
                if (!connecting.get() && ++retryTicks % 5 == 0) tryConnect();
                return;
            }
            final FermeEtatIDL[] data = c.getToutesLesFermes();
            if (failures > 0) {
                failures = 0;
                Platform.runLater(() -> setConn(Conn.ONLINE, "Connecté · CORBA ✓"));
            }
            Platform.runLater(() -> updateUiWithFermes(data));
        } catch (Exception e) {
            LOG.warn("Erreur lors de la synchronisation CORBA : {}", e.getMessage());
            if (!demoMode && ++failures >= 3) {
                closeClients();
                Platform.runLater(() -> {
                    setConn(Conn.OFFLINE, "Connexion perdue — nouvelle tentative…");
                    toast("Connexion au serveur central perdue", "danger");
                });
            }
        }
    }

    private void setDemoMode(boolean on) {
        demoMode = on;
        resetData();
        if (on) {
            closeClients();
            setConn(Conn.DEMO, "MODE DÉMO · données simulées");
            toast("Mode démo : les données affichées sont simulées.", "info");
        } else {
            setConn(Conn.CONNECTING, "Connexion en cours…");
            retryTicks = 0;
            tryConnect();
        }
    }

    private void resetData() {
        samples.clear();
        lastTimestamp.clear();
        lastAutoAction.clear();
        avgSoilHistory.clear();
        historyRows.clear();
        alerts.clear();
        fermesList.clear();
        for (XYChart.Series<Number, Number> s : chartSeries.values()) s.getData().clear();
        farmFlow.getChildren().clear();
        mlCardsBox.getChildren().clear();
        irrCardsBox.getChildren().clear();
        farmCards.clear();
        mlCards.clear();
        irrCards.clear();
        unreadAlerts = 0;
        refreshAlertBadge();
        refreshFeed();
        kpiAlerts.setText("0");
        kpiAlertsSub.setText("aucune alerte critique");
        emptyState.setVisible(true);
        emptyState.setManaged(true);
        applyHistoryFilter();
        updateAlertCount();
    }

    // ---------------- Mise à jour de l'UI ----------------
    private void updateUiWithFermes(FermeEtatIDL[] data) {
        if (data == null || data.length == 0) return;
        boolean firstTime = fermesList.isEmpty();
        fermesList.setAll(data);
        if (firstTime) {
            emptyState.setVisible(false);
            emptyState.setManaged(false);
            rebuildHistoryFarmFilter();
        }

        tick++;
        double sumSoil = 0, sumTemp = 0;
        int active = 0, counted = 0;
        for (FermeEtatIDL f : data) {
            if (f.irrigationActive) active++;
            FarmCard fc = farmCards.get(f.id);
            if (fc == null) {
                fc = new FarmCard(f.id);
                farmCards.put(f.id, fc);
                MlCard mc = new MlCard();
                mlCards.put(f.id, mc);
                IrrCard ic = new IrrCard(f.id);
                irrCards.put(f.id, ic);
                farmFlow.getChildren().clear();
                mlCardsBox.getChildren().clear();
                irrCardsBox.getChildren().clear();
                for (FarmCard x : farmCards.values()) farmFlow.getChildren().add(x.root);
                for (MlCard x : mlCards.values()) mlCardsBox.getChildren().add(x.root);
                for (IrrCard x : irrCards.values()) irrCardsBox.getChildren().add(x.root);
            }

            boolean hasMeasure = f.derniereMesure.humiditeSol > 0;
            String ts = f.derniereMesure.timestamp;
            boolean isNew = hasMeasure && !Objects.equals(lastTimestamp.get(f.id), ts);
            if (isNew) {
                lastTimestamp.put(f.id, ts);
                LinkedList<double[]> list = samples.get(f.id);
                if (list == null) {
                    list = new LinkedList<>();
                    samples.put(f.id, list);
                }
                list.add(new double[]{tick, f.derniereMesure.humiditeSol, f.derniereMesure.temperature,
                        f.derniereMesure.humiditeAir, f.derniereMesure.precipitations});
                while (list.size() > MAX_SAMPLES) list.removeFirst();

                historyRows.add(0, new HistoryRow(ts, f.id, f.nom,
                        fmt(f.derniereMesure.temperature, "%.1f"), fmt(f.derniereMesure.humiditeSol, "%.1f"),
                        fmt(f.derniereMesure.humiditeAir, "%.1f"), fmt(f.derniereMesure.precipitations, "%.1f"),
                        f.dernierePrediction.irrigationRequise ? "OUI" : "NON"));
                if (historyRows.size() > MAX_HISTORY) historyRows.remove(MAX_HISTORY, historyRows.size());
            }

            List<Double> soilHist = new ArrayList<>();
            LinkedList<double[]> sl = samples.get(f.id);
            if (sl != null) for (double[] r : sl) soilHist.add(r[1]);
            farmCards.get(f.id).update(f, soilHist);
            mlCards.get(f.id).update(f);
            irrCards.get(f.id).update(f);

            if (hasMeasure) {
                sumSoil += f.derniereMesure.humiditeSol;
                sumTemp += f.derniereMesure.temperature;
                counted++;
            }
        }

        // KPI
        kpiIrr.setText(active + " / " + data.length);
        kpiIrrSub.setText(data.length + " exploitation(s) suivie(s)");
        if (counted > 0) {
            double avg = sumSoil / counted;
            kpiSoil.setText(fmt(avg, "%.1f %%"));
            kpiTemp.setText(fmt(sumTemp / counted, "%.1f °C"));
            avgSoilHistory.add(avg);
            while (avgSoilHistory.size() > 40) avgSoilHistory.removeFirst();
            kpiSoilSpark.set(avgSoilHistory, soilColor(avg));
        }
        syncLabel.setText("Dernière synchro : " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));

        // Graphique ML (barres colorées par exploitation)
        if (mlBarSeries.getData().size() != data.length) {
            mlBarSeries.getData().clear();
            for (FermeEtatIDL f : data) {
                mlBarSeries.getData().add(new XYChart.Data<String, Number>(f.nom, 0));
            }
        }
        for (int i = 0; i < data.length; i++) {
            XYChart.Data<String, Number> d = mlBarSeries.getData().get(i);
            d.setXValue(data[i].nom);
            d.setYValue(Math.round(data[i].dernierePrediction.probabilite * 1000) / 10.0);
            final String color = FARM_COLORS[i % 3];
            if (d.getNode() != null) d.getNode().setStyle("-fx-bar-fill: " + color + ";");
            d.nodeProperty().addListener((o, a, n) -> {
                if (n != null) n.setStyle("-fx-bar-fill: " + color + ";");
            });
        }

        refreshChart();
        applyHistoryFilter();
        if (autoMode) applyAutoMode(data);
    }

    private void applyAutoMode(FermeEtatIDL[] data) {
        long now = System.currentTimeMillis();
        for (FermeEtatIDL f : data) {
            if (f.derniereMesure.humiditeSol <= 0) continue;
            Long last = lastAutoAction.get(f.id);
            if (last != null && now - last < 20_000) continue;
            boolean want = f.dernierePrediction.irrigationRequise && f.dernierePrediction.probabilite >= autoThreshold;
            if (want && !f.irrigationActive) {
                lastAutoAction.put(f.id, now);
                setIrrigationAsync(f.id, true, "auto (ML " + Math.round(f.dernierePrediction.probabilite * 100) + " %)");
            } else if (!want && f.irrigationActive && !f.dernierePrediction.irrigationRequise && f.derniereMesure.humiditeSol > 60) {
                lastAutoAction.put(f.id, now);
                setIrrigationAsync(f.id, false, "auto (sol " + Math.round(f.derniereMesure.humiditeSol) + " %)");
            }
        }
    }

    private void setIrrigationAsync(int fermeId, boolean activer, String origine) {
        final String label = nameOf(fermeId);
        if (demoMode) {
            demo.setIrrigation(fermeId, activer);
            logJournal((activer ? "ACTIVÉE" : "ARRÊTÉE") + " — " + label + " [" + origine + "]");
            toast("Irrigation " + (activer ? "activée" : "arrêtée") + " : " + label, "ok");
            return;
        }
        AgroSenseCorbaClient c = corbaClient;
        if (c == null) {
            toast("Serveur central indisponible : action impossible.", "danger");
            pollNow();
            return;
        }
        bgExecutor.submit(() -> {
            try {
                if (activer) c.activerIrrigation(fermeId);
                else c.desactiverIrrigation(fermeId);
                Platform.runLater(() -> {
                    logJournal((activer ? "ACTIVÉE" : "ARRÊTÉE") + " — " + label + " [" + origine + "]");
                    toast("Irrigation " + (activer ? "activée" : "arrêtée") + " : " + label, "ok");
                });
            } catch (Exception e) {
                LOG.error("Erreur lors du changement d'état d'irrigation", e);
                Platform.runLater(() -> toast("Échec : " + e.getMessage(), "danger"));
            }
            pollTick();
        });
    }

    private void pollNow() {
        bgExecutor.submit(this::pollTick);
    }

    private void refreshMlPredictionsAsync() {
        if (demoMode) {
            toast("Mode démo : les prédictions sont simulées en continu.", "info");
            return;
        }
        AgroSenseCorbaClient c = corbaClient;
        if (c == null) {
            toast("Serveur central indisponible.", "danger");
            return;
        }
        mlRefreshBtn.setDisable(true);
        mlSpinner.setVisible(true);
        bgExecutor.submit(() -> {
            try {
                for (FermeEtatIDL f : fermesList.toArray(new FermeEtatIDL[0])) {
                    PredictionIDL p = c.getPredictionML(f.id);
                    LOG.info("Prédiction ML rafraîchie pour ferme {} : {}", f.id, p.recommandation);
                }
                pollTick();
                Platform.runLater(() -> toast("Prédictions ML recalculées", "ok"));
            } catch (Exception e) {
                LOG.error("Erreur lors de l'actualisation ML", e);
                Platform.runLater(() -> toast("Échec ML : " + e.getMessage(), "danger"));
            } finally {
                Platform.runLater(() -> {
                    mlRefreshBtn.setDisable(false);
                    mlSpinner.setVisible(false);
                });
            }
        });
    }

    // ---------------- Alertes ----------------
    private void onJmsAlertReceived(AlerteJMS a) {
        Platform.runLater(() -> onJmsAlertReceivedFx(a));
    }

    private void onJmsAlertReceivedFx(AlerteJMS a) {
        String level = a.getNiveau() == null ? "INFO" : a.getNiveau().name();
        AlertItem item = new AlertItem(a.getTimestamp(), level, a.getNomFerme() == null ? "Système" : a.getNomFerme(), a.getMessage());
        alerts.add(0, item);
        if (alerts.size() > 300) alerts.remove(300, alerts.size());
        long crit = alerts.stream().filter(x -> "CRITICAL".equals(x.level)).count();
        kpiAlerts.setText(String.valueOf(alerts.size()));
        kpiAlertsSub.setText(crit == 0 ? "aucune alerte critique" : crit + " critique(s)");
        if (!"Alertes JMS".equals(currentPage)) {
            unreadAlerts++;
            refreshAlertBadge();
        }
        refreshFeed();
        updateAlertCount();
        if (!"INFO".equals(level)) {
            toast(item.ferme + " — " + item.message, "CRITICAL".equals(level) ? "danger" : "warn");
        }
    }

    private void refreshAlertBadge() {
        navAlertBadge.setText(String.valueOf(unreadAlerts));
        navAlertBadge.setVisible(unreadAlerts > 0);
    }

    private void refreshFeed() {
        feedBox.getChildren().clear();
        if (alerts.isEmpty()) {
            feedBox.getChildren().add(styled("Aucune alerte pour le moment.", "card-sub"));
            return;
        }
        int n = Math.min(6, alerts.size());
        for (int i = 0; i < n; i++) {
            AlertItem a = alerts.get(i);
            Label msg = styled(a.ferme + " — " + a.message, "alert-msg");
            msg.setWrapText(true);
            msg.setMaxWidth(250);
            VBox t = new VBox(2, msg, styled(shortTime(a.ts), "alert-meta"));
            HBox row = new HBox(10, chip(a.labelFr(), a.chipClass()), t);
            row.setAlignment(Pos.TOP_LEFT);
            row.getStyleClass().add("feed-item");
            feedBox.getChildren().add(row);
        }
    }

    // ---------------- Modèles de données de l'UI ----------------
    private static final class AlertItem {
        final String ts;
        final String level;
        final String ferme;
        final String message;

        AlertItem(String ts, String level, String ferme, String message) {
            this.ts = ts == null ? LocalDateTime.now().format(TS_FMT) : ts;
            this.level = level;
            this.ferme = ferme;
            this.message = message;
        }

        String labelFr() {
            return "CRITICAL".equals(level) ? "CRITIQUE" : "WARNING".equals(level) ? "AVERTISSEMENT" : "INFO";
        }

        String chipClass() {
            return "CRITICAL".equals(level) ? "chip-danger" : "WARNING".equals(level) ? "chip-warn" : "chip-info";
        }
    }

    private static final class HistoryRow {
        final String ts;
        final int fermeId;
        final String ferme;
        final String temp;
        final String sol;
        final String air;
        final String pluie;
        final String ml;

        HistoryRow(String ts, int fermeId, String ferme, String temp, String sol, String air, String pluie, String ml) {
            this.ts = ts;
            this.fermeId = fermeId;
            this.ferme = ferme;
            this.temp = temp;
            this.sol = sol;
            this.air = air;
            this.pluie = pluie;
            this.ml = ml;
        }

        String cell(int i) {
            switch (i) {
                case 0: return ts;
                case 1: return ferme;
                case 2: return temp + " °C";
                case 3: return sol + " %";
                case 4: return air + " %";
                case 5: return pluie + " mm";
                default: return "OUI".equals(ml) ? "Irrigation requise" : "Aucune action";
            }
        }

        String searchable() {
            return (ts + " " + ferme + " " + temp + " " + sol + " " + air + " " + pluie + " " + ml).toLowerCase();
        }
    }

    @Override
    public void stop() {
        bgExecutor.shutdownNow();
        closeClients();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
