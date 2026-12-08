
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FarmAdvisoryApp extends Application {

    // CHANGE THIS to the IP printed in the ESP32 Serial Monitor.
    private static final String ESP32_URL = "http://192.168.1.162/data";

    // CHANGE these to match your MySQL installation.
    private static final String DB_URL =
            "jdbc:mysql://localhost:3306/farm_advisory?useSSL=false&serverTimezone=UTC";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "YOUR_PASSWORD_HERE";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(4)).build();
    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor();

    private Label connectionLabel;
    private Label airValue, humidityValue, soilValue, soilTempValue, rainValue, lightValue;
    private Label conditionValue;
    private TextArea adviceArea;
    private Label lastUpdated;
    private LineChart<Number, Number> temperatureChart;
    private LineChart<Number, Number> moistureChart;
    private TableView<Reading> historyTable;
    private final ObservableList<Reading> history = FXCollections.observableArrayList();
    private int chartIndex = 0;

    @Override
    public void start(Stage stage) {
        Label title = new Label("Smart Farm");
        title.setFont(Font.font("System", 27));
        title.setTextFill(Color.web("#153b2b"));
        Label subtitle = new Label("Intelligent crop and environmental monitoring");
        subtitle.setTextFill(Color.web("#6b7c72"));

        connectionLabel = new Label("● Connecting...");
        connectionLabel.setStyle("-fx-text-fill: #b7791f; -fx-font-weight: bold;");

        HBox headerRight = new HBox(12, connectionLabel);
        headerRight.setAlignment(Pos.CENTER_RIGHT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, new VBox(4, title, subtitle), spacer, headerRight);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(22, 26, 16, 26));

        GridPane cards = new GridPane();
        cards.setHgap(14);
        cards.setVgap(14);
        cards.add(sensorCard("AIR TEMPERATURE", "— °C", "#eaf3ff", (v) -> airValue = v), 0, 0);
        cards.add(sensorCard("AIR HUMIDITY", "— %", "#e8f7f1", (v) -> humidityValue = v), 1, 0);
        cards.add(sensorCard("SOIL MOISTURE", "— %", "#f4f0ff", (v) -> soilValue = v), 2, 0);
        cards.add(sensorCard("SOIL TEMPERATURE", "— °C", "#fff3e7", (v) -> soilTempValue = v), 0, 1);
        cards.add(sensorCard("RAIN DETECTION", "—", "#e9f6fb", (v) -> rainValue = v), 1, 1);
        cards.add(sensorCard("LIGHT INTENSITY", "— %", "#fff8df", (v) -> lightValue = v), 2, 1);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(33.333);
            cc.setHgrow(Priority.ALWAYS);
            cards.getColumnConstraints().add(cc);
        }

        conditionValue = new Label("Waiting for sensor data");
        conditionValue.setFont(Font.font("System", 17));
        conditionValue.setStyle("-fx-font-weight: bold; -fx-text-fill: #234b36;");
        adviceArea = new TextArea("Advice will appear when the ESP32 sends readings.");
        adviceArea.setEditable(false);
        adviceArea.setWrapText(true);
        adviceArea.setPrefRowCount(4);
        adviceArea.setStyle("-fx-control-inner-background: #fbfdfb; -fx-font-size: 13px;");
        VBox advisory = panel("FARM ADVISORY", conditionValue, adviceArea);

        temperatureChart = makeChart("Temperature trend", "Reading", "°C");
        moistureChart = makeChart("Soil moisture and light trend", "Reading", "%");
        HBox charts = new HBox(14, temperatureChart, moistureChart);
        HBox.setHgrow(temperatureChart, Priority.ALWAYS);
        HBox.setHgrow(moistureChart, Priority.ALWAYS);

        historyTable = makeHistoryTable();
        VBox historyPanel = panel("RECENT SENSOR HISTORY", historyTable);

        lastUpdated = new Label("Last updated: —");
        lastUpdated.setTextFill(Color.web("#7b8a80"));
        HBox footer = new HBox(lastUpdated);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.setPadding(new Insets(0, 4, 4, 4));

        VBox content = new VBox(18, header, cards, advisory, charts, historyPanel, footer);
        content.setPadding(new Insets(0, 24, 22, 24));
        content.setStyle("-fx-background-color: #f4f7f4;");

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: #f4f7f4; -fx-background-color: #f4f7f4;");

        Scene scene = new Scene(scroll, 1180, 850);
        stage.setTitle("Smart Farm Advisory System");
        stage.setMinWidth(900);
        stage.setMinHeight(650);
        stage.setScene(scene);
        stage.show();

        loadHistory();

     // Fetch ESP32 data and save new readings to SQL every 5 seconds
     scheduler.scheduleAtFixedRate(
         this::fetchAndStore,
         0,
         5,
         TimeUnit.SECONDS
     );

     // Refresh SQL history and update the JavaFX table every 5 seconds
     scheduler.scheduleAtFixedRate(
         this::loadHistory,
         5,
         5,
         TimeUnit.SECONDS
     );

     }

    private interface LabelConsumer { void accept(Label label); }

    private VBox sensorCard(String heading, String initial, String color, LabelConsumer consumer) {
        Label name = new Label(heading);
        name.setStyle("-fx-text-fill: #6b7c72; -fx-font-size: 11px; -fx-font-weight: bold;");
        Label value = new Label(initial);
        value.setFont(Font.font("System", 25));
        value.setStyle("-fx-text-fill: #193b2b; -fx-font-weight: bold;");
        consumer.accept(value);
        VBox box = new VBox(12, name, value);
        box.setPadding(new Insets(18));
        box.setMinHeight(105);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 13;");
        return box;
    }

    private VBox panel(String heading, javafx.scene.Node... nodes) {
        Label label = new Label(heading);
        label.setStyle("-fx-text-fill: #587064; -fx-font-size: 11px; -fx-font-weight: bold;");
        VBox box = new VBox(12);
        box.getChildren().add(label);
        box.getChildren().addAll(nodes);
        box.setPadding(new Insets(18));
        box.setStyle("-fx-background-color: white; -fx-background-radius: 14;");
        return box;
    }

    private LineChart<Number, Number> makeChart(String title, String xLabel, String yLabel) {
        NumberAxis x = new NumberAxis();
        x.setLabel(xLabel);
        NumberAxis y = new NumberAxis();
        y.setLabel(yLabel);
        LineChart<Number, Number> chart = new LineChart<>(x, y);
        chart.setTitle(title);
        chart.setAnimated(false);
        chart.setCreateSymbols(false);
        chart.setLegendVisible(true);
        chart.setMinHeight(260);
        chart.setStyle("-fx-background-color: white; -fx-background-radius: 12;");
        return chart;
    }

    private TableView<Reading> makeHistoryTable() {
        TableView<Reading> table = new TableView<>();
        table.setItems(history);
        table.setPrefHeight(250);

        TableColumn<Reading, String> time = new TableColumn<>("Time");
        time.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().time));
        TableColumn<Reading, String> air = new TableColumn<>("Air °C");
        air.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(fmt(c.getValue().airTemp, 1)));
        TableColumn<Reading, String> hum = new TableColumn<>("Humidity %");
        hum.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(fmt(c.getValue().humidity, 1)));
        TableColumn<Reading, String> soil = new TableColumn<>("Soil %");
        soil.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(String.valueOf(c.getValue().soilMoisture)));
        TableColumn<Reading, String> soilT = new TableColumn<>("Soil °C");
        soilT.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(fmt(c.getValue().soilTemp, 1)));
        TableColumn<Reading, String> rain = new TableColumn<>("Rain");
        rain.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().rain ? "Detected" : "No"));
        TableColumn<Reading, String> light = new TableColumn<>("Light %");
        light.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(String.valueOf(c.getValue().light)));

        table.getColumns().addAll(time, air, hum, soil, soilT, rain, light);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private void fetchAndStore() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(ESP32_URL))
                    .timeout(java.time.Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new RuntimeException("ESP32 HTTP " + response.statusCode());

            String json = response.body();
            Reading r = new Reading(
                    number(json, "airTemperature"),
                    number(json, "humidity"),
                    number(json, "soilTemperature"),
                    (int) number(json, "soilMoisture"),
                    bool(json, "rainDetected"),
                    (int) number(json, "lightIntensity"),
                    (int) number(json, "soilRaw"),
                    (int) number(json, "rainRaw"),
                    (int) number(json, "lightRaw"),
                    java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
            );

            if (r.airTemp < -100 || r.humidity < -100) {
                throw new RuntimeException("Air temperature or humidity sensor returned invalid data.");
            }

            saveReading(r);
            Platform.runLater(() -> updateDashboard(r));
        } catch (Exception ex) {
            Platform.runLater(() -> {
                connectionLabel.setText("● Disconnected");
                connectionLabel.setStyle("-fx-text-fill: #c0392b; -fx-font-weight: bold;");
                lastUpdated.setText("Connection error: " + ex.getMessage());
            });
        }
    }

    private double number(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").matcher(json);
        if (!m.find()) throw new IllegalArgumentException("Missing JSON field: " + key);
        return Double.parseDouble(m.group(1));
    }

    private boolean bool(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(true|false)", Pattern.CASE_INSENSITIVE).matcher(json);
        if (!m.find()) throw new IllegalArgumentException("Missing JSON field: " + key);
        return Boolean.parseBoolean(m.group(1));
    }


private void saveReading(Reading r) throws SQLException {

    String sql = "INSERT INTO sensor_readings " +
            "(air_temperature, humidity, soil_temperature, soil_moisture, " +
            "rain_detected, light_intensity, soil_raw, rain_raw, light_raw) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = DriverManager.getConnection(
                DB_URL, DB_USER, DB_PASSWORD);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setDouble(1, r.airTemp);
        ps.setDouble(2, r.humidity);
        ps.setDouble(3, r.soilTemp);
        ps.setInt(4, r.soilMoisture);
        ps.setBoolean(5, r.rain);
        ps.setInt(6, r.light);
        ps.setInt(7, r.soilRaw);
        ps.setInt(8, r.rainRaw);
        ps.setInt(9, r.lightRaw);

        int rows = ps.executeUpdate();

        if (rows > 0) {
            System.out.println("SUCCESS: Sensor data inserted into MySQL!");
        } else {
            System.out.println("WARNING: No record inserted!");
        }

    } catch (SQLException e) {
        System.out.println("MYSQL INSERT ERROR:");
        e.printStackTrace();
        throw e;
    }
}


    private void loadHistory() {
        scheduler.execute(() -> {
            String sql = "SELECT air_temperature, humidity, soil_temperature, soil_moisture, " +
                    "rain_detected, light_intensity, soil_raw, rain_raw, light_raw, recorded_at " +
                    "FROM sensor_readings ORDER BY id DESC LIMIT 30";
            try (Connection con = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
                 PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                ObservableList<Reading> rows = FXCollections.observableArrayList();
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("recorded_at");
                    String time = ts == null ? "" : ts.toLocalDateTime().format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));
                    rows.add(new Reading(rs.getDouble("air_temperature"), rs.getDouble("humidity"),
                            rs.getDouble("soil_temperature"), rs.getInt("soil_moisture"),
                            rs.getBoolean("rain_detected"), rs.getInt("light_intensity"),
                            rs.getInt("soil_raw"), rs.getInt("rain_raw"), rs.getInt("light_raw"), time));
                }
                Platform.runLater(() -> {
                    history.setAll(rows);
                    java.util.Collections.reverse(history);
                });
            } catch (SQLException ex) {
                Platform.runLater(() -> lastUpdated.setText("Database history error: " + ex.getMessage()));
            }
        });
    }

    private void updateDashboard(Reading r) {
        connectionLabel.setText("● ESP32 Connected");
        connectionLabel.setStyle("-fx-text-fill: #16834a; -fx-font-weight: bold;");
        airValue.setText(fmt(r.airTemp, 1) + " °C");
        humidityValue.setText(fmt(r.humidity, 1) + " %");
        soilValue.setText(r.soilMoisture + " %");
        soilTempValue.setText(fmt(r.soilTemp, 1) + " °C");
        rainValue.setText(r.rain ? "Detected" : "No rain");
        lightValue.setText(r.light + " %");

        StringBuilder advice = new StringBuilder();
        int alerts = 0;
        if (r.soilMoisture < 35) {
            if (r.rain) advice.append("Soil moisture is low, but rain is detected. Recheck soil before irrigating.\n");
            else advice.append("Soil moisture is low. Consider checking the crop's irrigation requirement.\n");
            alerts++;
        } else if (r.soilMoisture > 80) {
            advice.append("Soil moisture is high. Check drainage and avoid unnecessary irrigation.\n");
        } else {
            advice.append("Soil moisture is within the demo target range.\n");
        }
        if (r.airTemp >= 35) {
            advice.append("High air temperature detected. Check for heat stress and soil moisture.\n");
            alerts++;
        }
        if (r.humidity < 30) advice.append("Air humidity is low. Monitor crop water stress.\n");
        if (r.humidity > 85) advice.append("High humidity: monitor crops for disease-favouring conditions.\n");
        if (r.soilTemp >= 32) advice.append("Soil temperature is relatively high. Check crop-specific root-zone guidance.\n");
        if (r.light < 20) advice.append("Low light level detected. Check shading or sensor placement.\n");
        if (r.rain) advice.append("Water detected by the rain sensor plate.\n");
        if (advice.length() == 0) advice.append("No demo-threshold alerts. Continue monitoring.");

        conditionValue.setText(alerts > 0 ? "Attention recommended" : "Conditions look stable");
        adviceArea.setText(advice.toString());
        lastUpdated.setText("Last updated: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) +
                "  |  Saved to MySQL");

        addPoint(temperatureChart, "Air temperature", r.airTemp);
        addPoint(temperatureChart, "Soil temperature", r.soilTemp);
        addPoint(moistureChart, "Soil moisture", r.soilMoisture);
        addPoint(moistureChart, "Light", r.light);

        history.add(r);
        if (history.size() > 30) history.remove(0);
    }

    private void addPoint(LineChart<Number, Number> chart, String seriesName, double value) {
        XYChart.Series<Number, Number> series = chart.getData().stream()
                .filter(s -> s.getName().equals(seriesName)).findFirst().orElse(null);
        if (series == null) {
            series = new XYChart.Series<>();
            series.setName(seriesName);
            chart.getData().add(series);
        }
        series.getData().add(new XYChart.Data<>(++chartIndex, value));
        if (series.getData().size() > 30) series.getData().remove(0);
    }

    private static String fmt(double n, int decimals) {
        return String.format(java.util.Locale.US, "%." + decimals + "f", n);
    }

    @Override
    public void stop() {
        scheduler.shutdownNow();
    }

    private static class Reading {
        final double airTemp, humidity, soilTemp;
        final int soilMoisture, light, soilRaw, rainRaw, lightRaw;
        final boolean rain;
        final String time;

        Reading(double airTemp, double humidity, double soilTemp, int soilMoisture,
                boolean rain, int light, int soilRaw, int rainRaw, int lightRaw, String time) {
            this.airTemp = airTemp;
            this.humidity = humidity;
            this.soilTemp = soilTemp;
            this.soilMoisture = soilMoisture;
            this.rain = rain;
            this.light = light;
            this.soilRaw = soilRaw;
            this.rainRaw = rainRaw;
            this.lightRaw = lightRaw;
            this.time = time;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
