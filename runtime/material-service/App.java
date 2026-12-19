import com.reucle.material.model.Material;
import com.reucle.material.repository.IMaterialRepository;
import com.reucle.material.service.MaterialService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: MaterialService with an in-memory catalogue seeded with common materials. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, Material> store = new ConcurrentHashMap<>();
        IMaterialRepository repo = new IMaterialRepository() {
            public Optional<Material> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public List<Material> findAll() { return new ArrayList<>(store.values()); }
            public Material save(Material m) { store.put(m.getMaterialId(), m); return m; }
        };
        MaterialService materials = new MaterialService(repo);
        materials.registerMaterial(new Material("PLASTIC", "Plastic", "RECYCLABLE", 5, true));
        materials.registerMaterial(new Material("METAL", "Metal", "RECYCLABLE", 12, true));
        materials.registerMaterial(new Material("PAPER", "Paper", "RECYCLABLE", 3, true));
        materials.registerMaterial(new Material("GLASS", "Glass", "RECYCLABLE", 4, true));
        materials.registerMaterial(new Material("ORGANIC", "Organic", "GENERAL", 0, false));

        ServiceServer server = new ServiceServer();
        server.route("GET", "/materials", q -> Json.arr(materials.listMaterials(), App::json));
        server.route("GET", "/materials/get", q -> json(materials.getMaterial(Json.required(q, "materialId"))));
        server.route("POST", "/materials/create", q -> json(materials.registerMaterial(new Material(Json.required(q, "materialId"),
                Json.required(q, "name"), q.getOrDefault("category", "RECYCLABLE"),
                Double.parseDouble(Json.required(q, "rate")), Boolean.parseBoolean(q.getOrDefault("recyclable", "true"))))));
        server.route("GET", "/materials/reward", q -> {
            String id = Json.required(q, "materialId");
            double weight = Double.parseDouble(Json.required(q, "weight"));
            return Json.obj("materialId", id, "weightKg", weight, "points", materials.calculateRewardPoints(id, weight));
        });
        server.start();
    }

    private static String json(Material m) {
        return Json.obj("materialId", m.getMaterialId(), "name", m.getName(), "category", m.getCategory(),
                "ratePerKg", m.getRewardRatePerKg(), "recyclable", m.isRecyclable());
    }
}
