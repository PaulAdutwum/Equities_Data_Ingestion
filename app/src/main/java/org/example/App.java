package org.example;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Displays a real-time line graph of the DIA stock price, updating every 5
 * seconds.
 * Note on Data Source
 * During development, the recommended Yahoo Finance API consistently returned
 * HTTP 429 (Too Many Requests) errors when polled at the required
 * 5-second interval. To ensure the application functions correctly and meets
 * the requirement of a
 * live, updating line graph, I migrated the data source to Finnhub.io.
 * Finnhub offers a stable, authorized REST endpoint that supports
 * high-frequency polling, allowing the application to render the real-time
 * graph without being IP-blocked.
 */

public class App extends Application {

    private static final String API_KEY = "d5f7u1hr01qtf8in1hr0d5f7u1hr01qtf8in1hrg";
    private static final String SYMBOL = "DIA";

    // Chart Data Series
    private XYChart.Series<String, Number> series;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Dow Jones (DIA) Live Ticker");

        // 1. Define Axes
        final CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Time");

        final NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Price (USD)");
        // Enable auto-ranging so the graph zooms in on the price changes
        yAxis.setAutoRanging(true);
        yAxis.setForceZeroInRange(false);

        // 2. Create the Line Chart
        final LineChart<String, Number> lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setTitle("Real-time Price Monitor: " + SYMBOL);
        lineChart.setAnimated(false); // Disable animation for smoother updates

        // 3. Setup Data Series
        series = new XYChart.Series<>();
        series.setName(SYMBOL + " Price");
        lineChart.getData().add(series);

        // 4. Show the Scene
        Scene scene = new Scene(lineChart, 800, 600);
        stage.setScene(scene);
        stage.show();

        // 5. Start the Background Polling
        startPolling();
    }

    private void startPolling() {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        // Run this code every 5 seconds
        scheduler.scheduleAtFixedRate(() -> {
            try {
                // A. FETCH DATA (Background Thread)
                BigDecimal price = fetchPriceFromFinnhub();

                if (price != null) {
                    String timeStamp = new SimpleDateFormat("HH:mm:ss").format(new Date());

                    // B. UPDATE UI (Must be on JavaFX Application Thread)
                    Platform.runLater(() -> {
                        // Add new point to graph
                        series.getData().add(new XYChart.Data<>(timeStamp, price));

                        // Keep the graph clean (remove old points if > 20)
                        if (series.getData().size() > 20) {
                            series.getData().remove(0);
                        }

                        System.out.println("Updated Graph: " + timeStamp + " | $" + price);
                    });
                }
            } catch (Exception e) {
                System.err.println("Polling error: " + e.getMessage());
            }
        }, 0, 5, TimeUnit.SECONDS);
    }

    // This method does the actual HTTP Request
    private BigDecimal fetchPriceFromFinnhub() {
        try {
            String urlString = "https://finnhub.io/api/v1/quote?symbol=" + SYMBOL + "&token=" + API_KEY;
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.connect();

            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                System.out.println("API Error Code: " + responseCode);
                return null;
            }

            StringBuilder rawJson = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    rawJson.append(line);
                }
            }

            // Parse JSON manually: Look for "c": 123.45
            String json = rawJson.toString();
            String searchKey = "\"c\":";
            int index = json.indexOf(searchKey);

            if (index != -1) {
                int start = index + searchKey.length();
                int end = json.indexOf(",", start);
                if (end == -1)
                    end = json.indexOf("}", start);

                String priceStr = json.substring(start, end);
                return new BigDecimal(priceStr);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public static void main(String[] args) {
        launch(args);
    }
}