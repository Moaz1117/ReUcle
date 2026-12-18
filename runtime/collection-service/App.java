import edu.aiu.reucle.collection.client.IFleetClient;
import edu.aiu.reucle.collection.model.CollectionTask;
import edu.aiu.reucle.collection.repository.ICollectionRepository;
import edu.aiu.reucle.collection.service.CollectionManager;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: CollectionManager with an in-memory repository and a simulated fleet client. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, CollectionTask> store = new ConcurrentHashMap<>();
        ICollectionRepository repo = new ICollectionRepository() {
            public Optional<CollectionTask> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public List<CollectionTask> findByStatus(CollectionTask.TaskStatus s) {
                return store.values().stream().filter(t -> t.getStatus() == s).toList();
            }
            public CollectionTask save(CollectionTask t) { store.put(t.getTaskId(), t); return t; }
        };
        IFleetClient fleet = new IFleetClient() {
            public boolean reserveVehicle(String vehicleId, String taskId) { return true; }
            public void releaseVehicle(String vehicleId) { /* simulated */ }
        };
        CollectionManager manager = new CollectionManager(repo, fleet);
        ServiceServer server = new ServiceServer();

        server.route("POST", "/pickups", q -> json(manager.schedulePickup(required(q, "binId"))));
        server.route("POST", "/dispatch", q -> json(manager.dispatchTask(required(q, "taskId"), required(q, "vehicleId"))));
        server.route("POST", "/complete",
                q -> json(manager.completePickup(required(q, "taskId"), Double.parseDouble(required(q, "weight")))));
        server.start();
    }

    private static String json(CollectionTask t) {
        return "{\"taskId\":\"" + t.getTaskId() + "\",\"status\":\"" + t.getStatus() + "\"}";
    }

    private static String required(Map<String, String> q, String key) {
        String value = q.get(key);
        if (value == null) throw new IllegalArgumentException("Missing parameter: " + key);
        return value;
    }
}
