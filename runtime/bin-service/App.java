import com.reucle.bin.adapter.ISensorGW;
import com.reucle.bin.domain.SmartBin;
import com.reucle.bin.domain.WasteComposition;
import com.reucle.bin.dto.BinRegistrationData;
import com.reucle.bin.dto.SensorData;
import com.reucle.bin.repository.IBinRepository;
import com.reucle.bin.service.BinManager;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** Demo wiring: BinManager with an in-memory repository and a simulated sensor gateway. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, SmartBin> store = new ConcurrentHashMap<>();
        IBinRepository repo = new IBinRepository() {
            public void save(SmartBin bin) { store.put(bin.getBinId(), bin); }
            public SmartBin findById(String id) { return store.get(id); }
            public List<SmartBin> findNeedingCollection(float threshold) {
                return store.values().stream().filter(b -> b.getCurrentFillLevel() >= threshold).toList();
            }
        };
        ThreadLocal<SensorData> incoming = new ThreadLocal<>();
        ISensorGW gateway = new ISensorGW() {
            public SensorData receiveReading() { return incoming.get(); }
            public boolean registerDevice() { return true; }
        };
        BinManager bins = new BinManager(repo, gateway);
        ServiceServer server = new ServiceServer();

        server.route("POST", "/bins", q -> {
            bins.registerBin(new BinRegistrationData(required(q, "binId"), required(q, "customerId"), "M1"));
            return "{\"registered\":true}";
        });
        server.route("POST", "/readings", q -> {
            String id = required(q, "binId");
            float fill = Float.parseFloat(required(q, "fill"));
            incoming.set(new SensorData(id, fill, new WasteComposition("PLASTIC", 1.0f), Instant.now()));
            bins.processIncomingReading();
            return "{\"status\":\"" + bins.getBinStatus(id) + "\"}";
        });
        server.route("GET", "/bins/needing-collection", q -> bins.getBinsNeedingCollection().stream()
                .map(b -> "\"" + b.getBinId().replaceAll("[\"\\\\]", "") + "\"")
                .collect(Collectors.joining(",", "[", "]")));
        server.start();
    }

    private static String required(Map<String, String> q, String key) {
        String value = q.get(key);
        if (value == null) throw new IllegalArgumentException("Missing parameter: " + key);
        return value;
    }
}
