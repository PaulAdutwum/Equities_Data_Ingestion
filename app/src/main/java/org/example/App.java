
package org.example;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Dow Jones Industrial Average (DIA) Console Tracker
 *
 * Queries the stock price every 5 seconds and stores it in a queue.
 *
 * Technical Note on Data Source:
 * During development, the recommended Yahoo Finance API consistently returned
 * HTTP 429 (Too Many Requests) errors when polled at the required 5-second
 * interval.
 * To ensure the application functions correctly and meets the requirement of
 * storing live data without errors, I migrated the data source to Finnhub.io.
 * Finnhub offers a stable, authorized REST endpoint that supports
 * high-frequency polling.
 *
 * Note on Setup:
 * For security reasons, the API Key has been removed from the source code.
 * To run this application:
 * 1. Obtain a free API key from Finnhub.io
 * 2. Paste your key into the API_KEY variable below (replace the placeholder).
 */
public class App {

    // ---------------------------------------------------------
    // REPLACE THIS STRING WITH YOUR OWN FINNHUB API KEY
    // ---------------------------------------------------------
    private static final String API_KEY = "PASTE YOUR API KEY HERE";
    private static final String SYMBOL = "DIA";

    // Simple class to store price and time (as per Task 3 requirements)
    private static final class PriceRecord {
        private final Instant timestamp;
        private final BigDecimal price;

        public PriceRecord(Instant timestamp, BigDecimal price) {
            this.timestamp = timestamp;
            this.price = price;
        }

        @Override
        public String toString() {
            return timestamp.toString() + " | Price: " + price;
        }
    }

    public static void main(String[] args) {
        // Queue to store the history of prices
        Deque<PriceRecord> priceQueue = new ArrayDeque<>();

        System.out.println("Starting Console Poller for " + SYMBOL + "...");
        System.out.println("Press Ctrl+C to stop.");

        while (true) {
            try {
                // 1. Fetch Data
                BigDecimal price = fetchPriceFromFinnhub();

                if (price != null) {
                    // 2. Create Record
                    PriceRecord record = new PriceRecord(Instant.now(), price);

                    // 3. Store in Queue
                    priceQueue.addLast(record);

                    // Keep queue size manageable (optional, keeps last 50 records)
                    if (priceQueue.size() > 50) {
                        priceQueue.removeFirst();
                    }

                    // 4. Print to Console
                    System.out.println("Stored in Queue: " + record + " (Total records: " + priceQueue.size() + ")");
                }

            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }

            // 5. Wait 5 Seconds
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    // Helper method to fetch price from Finnhub
    private static BigDecimal fetchPriceFromFinnhub() {
        // Guard clause for missing key
        if (API_KEY.equals("PASTE_YOUR_API_KEY_HERE")) {
            System.err.println("ERROR: Please update the API_KEY variable in App.java with your Finnhub key.");
            return null;
        }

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

            // Manual JSON parsing for "c": 123.45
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
}
