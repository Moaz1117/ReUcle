import com.reucle.notification.model.Notification;
import com.reucle.notification.repository.INotificationRepository;
import com.reucle.notification.sender.INotificationSender;
import com.reucle.notification.service.NotificationService;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: NotificationService with an in-memory log and a simulated email/SMS gateway (prints to stdout). */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, Notification> store = new ConcurrentHashMap<>();
        INotificationRepository repo = new INotificationRepository() {
            public Optional<Notification> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public Notification save(Notification n) { store.put(n.getNotificationId(), n); return n; }
        };
        INotificationSender sender = n -> {
            System.out.println("SIMULATED " + n.getChannel() + " to " + n.getRecipientId() + ": " + n.getMessage());
            return true;
        };
        NotificationService notifications = new NotificationService(repo, sender);

        ServiceServer server = new ServiceServer();
        server.route("POST", "/notifications/send", q -> json(notifications.dispatchNotification(Json.required(q, "recipientId"),
                Notification.Channel.valueOf(q.getOrDefault("channel", "EMAIL").toUpperCase()), Json.required(q, "message"))));
        server.route("GET", "/notifications", q -> Json.arr(new ArrayList<>(store.values()), App::json));
        server.start();
    }

    private static String json(Notification n) {
        return Json.obj("notificationId", n.getNotificationId(), "recipientId", n.getRecipientId(), "channel", n.getChannel(),
                "message", n.getMessage(), "status", n.getStatus(), "createdAt", n.getCreatedAt());
    }
}
