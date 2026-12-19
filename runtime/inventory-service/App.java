import com.reucle.inventory.model.InventoryItem;
import com.reucle.inventory.repository.IInventoryRepository;
import com.reucle.inventory.service.InventoryManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: InventoryManager with an in-memory repository. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, InventoryItem> store = new ConcurrentHashMap<>();
        IInventoryRepository repo = new IInventoryRepository() {
            public Optional<InventoryItem> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public Optional<InventoryItem> findByBinIdAndMaterialId(String binId, String materialId) {
                return store.values().stream()
                        .filter(i -> i.getBinId().equals(binId) && i.getMaterialId().equals(materialId)).findFirst();
            }
            public List<InventoryItem> findAll() { return new ArrayList<>(store.values()); }
            public InventoryItem save(InventoryItem i) { store.put(i.getItemId(), i); return i; }
        };
        InventoryManager inventory = new InventoryManager(repo);

        ServiceServer server = new ServiceServer();
        server.route("GET", "/inventory", q -> Json.arr(inventory.getAllItems(), App::json));
        server.route("POST", "/inventory/deposit", q -> json(inventory.recordDeposit(Json.required(q, "binId"),
                Json.required(q, "materialId"), Double.parseDouble(Json.required(q, "weight")))));
        server.route("POST", "/inventory/dispatch", q -> json(inventory.dispatchStock(Json.required(q, "itemId"),
                Double.parseDouble(Json.required(q, "weight")))));
        server.start();
    }

    private static String json(InventoryItem i) {
        return Json.obj("itemId", i.getItemId(), "binId", i.getBinId(), "materialId", i.getMaterialId(),
                "quantityKg", i.getQuantityKg(), "status", i.getStatus());
    }
}
