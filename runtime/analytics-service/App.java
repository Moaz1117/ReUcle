import com.reucle.analytics.client.BinClient;
import com.reucle.analytics.engine.PredictionEngine;
import com.reucle.analytics.model.BinPrediction;
import com.reucle.analytics.model.Reading;
import com.reucle.analytics.service.AnalyticsService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Demo wiring: AnalyticsService over an in-memory reading history (simulated bin feed, seeded with sample data). */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, List<Reading>> history = new ConcurrentHashMap<>();
        BinClient bins = new BinClient() {
            public List<Reading> fetchRecentReadings(String binId) { return history.getOrDefault(binId, List.of()); }
            public List<String> getActiveBinIds() { return new ArrayList<>(history.keySet()); }
        };
        Instant now = Instant.now();
        add(history, "B-SEED-1", 40, now.minus(6, ChronoUnit.HOURS));
        add(history, "B-SEED-1", 85, now);
        add(history, "B-SEED-2", 10, now.minus(6, ChronoUnit.HOURS));
        add(history, "B-SEED-2", 20, now);
        AnalyticsService analytics = new AnalyticsService(bins, new PredictionEngine());

        ServiceServer server = new ServiceServer();
        server.route("POST", "/analytics/readings", q -> {
            String id = Json.required(q, "binId");
            Instant at = q.containsKey("hoursAgo")
                    ? Instant.now().minus(Long.parseLong(q.get("hoursAgo")), ChronoUnit.HOURS) : Instant.now();
            add(history, id, Double.parseDouble(Json.required(q, "fill")), at);
            return Json.obj("binId", id, "readings", history.get(id).size());
        });
        server.route("GET", "/analytics/predict", q -> json(analytics.analyzeBin(Json.required(q, "binId"),
                Double.parseDouble(q.getOrDefault("hours", "6")))));
        server.route("GET", "/analytics/urgent", q -> Json.arr(analytics.getUrgentBins(
                Double.parseDouble(q.getOrDefault("hours", "6"))), App::json));
        server.start();
    }

    private static void add(Map<String, List<Reading>> h, String binId, double fill, Instant at) {
        h.computeIfAbsent(binId, k -> new CopyOnWriteArrayList<>()).add(new Reading(UUID.randomUUID().toString(), binId, fill, 0, at));
    }

    private static String json(BinPrediction p) {
        double hours = p.getEstimatedHoursToFull();
        return Json.obj("binId", p.getBinId(), "predictedFillPercent", Math.round(p.getPredictedFillPercent() * 10) / 10.0,
                "hoursToFull", Double.isInfinite(hours) ? null : Math.round(hours * 10) / 10.0, "urgency", p.getUrgencyState());
    }
}
