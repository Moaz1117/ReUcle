import com.reucle.user.domain.Customer;
import com.reucle.user.domain.Staff;
import com.reucle.user.domain.StaffRole;
import com.reucle.user.domain.User;
import com.reucle.user.domain.UserStatus;
import com.reucle.user.dto.LoginCredentials;
import com.reucle.user.dto.RegistrationData;
import com.reucle.user.dto.Token;
import com.reucle.user.dto.UserFilter;
import com.reucle.user.repository.IAuditRepository;
import com.reucle.user.repository.IUserRepository;
import com.reucle.user.service.UserService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: UserService with in-memory repositories and seeded demo accounts. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, User> store = new ConcurrentHashMap<>();
        IUserRepository repo = new IUserRepository() {
            public void save(User u) { store.put(u.getUserId(), u); }
            public User findById(String id) { return store.get(id); }
            public User findByEmail(String email) {
                return store.values().stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst().orElse(null);
            }
            public List<User> findAll() { return new ArrayList<>(store.values()); }
        };
        IAuditRepository audit = (userId, action) -> System.out.println("AUDIT " + userId + " " + action);
        UserService users = new UserService(repo, audit);
        // Seed data for the demo
        repo.save(new Staff("U-admin", "Admin", "admin@reucle.com", "admin123", UserStatus.ACTIVE, StaffRole.ADMIN));
        repo.save(new Customer("U-demo", "Demo Customer", "customer@reucle.com", "demo123", UserStatus.ACTIVE, "12 Green St", "+200000000"));

        ServiceServer server = new ServiceServer();
        server.route("POST", "/users/register", q -> {
            String email = Json.required(q, "email");
            users.register(new RegistrationData(Json.required(q, "name"), email, Json.required(q, "password"),
                    q.getOrDefault("address", ""), q.getOrDefault("phone", "")));
            return json(repo.findByEmail(email));
        });
        server.route("POST", "/users/verify", q -> {
            User u = users.getUser(Json.required(q, "userId"));
            u.verifyEmail();
            repo.save(u);
            return json(u);
        });
        server.route("POST", "/users/login", q -> {
            Token t = users.login(new LoginCredentials(Json.required(q, "email"), Json.required(q, "password")));
            return Json.obj("token", t.value(), "userId", t.userId(), "expiresAt", t.expiresAt());
        });
        server.route("POST", "/users/reset-password", q -> {
            users.resetPassword(Json.required(q, "email"));
            return Json.obj("resetRequested", true);
        });
        server.route("GET", "/users/get", q -> json(users.getUser(Json.required(q, "userId"))));
        server.route("GET", "/users", q -> Json.arr(users.listUsers(new UserFilter(
                q.containsKey("status") ? UserStatus.valueOf(q.get("status")) : null, null, q.get("email"))), App::json));
        server.start();
    }

    private static String json(User u) {
        return Json.obj("userId", u.getUserId(), "name", u.getName(), "email", u.getEmail(),
                "status", u.getStatus(), "type", u.getClass().getSimpleName());
    }
}
