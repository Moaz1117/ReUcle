import edu.aiu.reucle.fleet.model.DriverAssignment;
import edu.aiu.reucle.fleet.model.Vehicle;
import edu.aiu.reucle.fleet.repository.IVehicleRepository;
import edu.aiu.reucle.fleet.service.FleetManager;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: FleetManager with an in-memory repository and seeded vehicles. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, Vehicle> store = new ConcurrentHashMap<>();
        IVehicleRepository repo = new IVehicleRepository() {
            public Optional<Vehicle> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public List<Vehicle> findByStatus(Vehicle.VehicleStatus s) {
                return store.values().stream().filter(v -> v.getStatus() == s).toList();
            }
            public Vehicle save(Vehicle v) { store.put(v.getVehicleId(), v); return v; }
            public DriverAssignment saveAssignment(DriverAssignment a) { return a; }
        };
        repo.save(new Vehicle("V1", "RCL-101", 1000));
        repo.save(new Vehicle("V2", "RCL-102", 1500));
        FleetManager fleet = new FleetManager(repo);

        ServiceServer server = new ServiceServer();
        server.route("GET", "/vehicles/available", q -> Json.arr(fleet.getAvailableVehicles(), App::json));
        server.route("POST", "/vehicles/dispatch", q -> {
            DriverAssignment a = fleet.assignDriverAndDispatch(Json.required(q, "vehicleId"), Json.required(q, "driverId"));
            return Json.obj("assignmentId", a.getAssignmentId(), "vehicleId", a.getVehicleId(), "driverId", a.getDriverId(),
                    "vehicle", Json.raw(json(store.get(a.getVehicleId()))));
        });
        server.route("POST", "/vehicles/load", q ->
                json(fleet.recordVehicleLoad(Json.required(q, "vehicleId"), Double.parseDouble(Json.required(q, "weight")))));
        server.route("POST", "/vehicles/return", q -> json(fleet.completeRouteAndReturn(Json.required(q, "vehicleId"))));
        server.start();
    }

    private static String json(Vehicle v) {
        return Json.obj("vehicleId", v.getVehicleId(), "plate", v.getPlateNumber(), "capacityKg", v.getCapacityKg(),
                "loadKg", v.getCurrentLoadKg(), "status", v.getStatus());
    }
}
