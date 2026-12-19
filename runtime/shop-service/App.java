import com.reucle.shop.client.IRewardClient;
import com.reucle.shop.model.Order;
import com.reucle.shop.model.ShopItem;
import com.reucle.shop.repository.IShopRepository;
import com.reucle.shop.service.ShopManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: ShopManager with an in-memory catalogue; points are spent through reward-service over HTTP. */
public class App {
    private static final HttpClient HTTP = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
    private static final String REWARD_URL = Optional.ofNullable(System.getenv("REWARD_URL")).orElse("http://reward-service:8080");

    public static void main(String[] args) throws Exception {
        Map<String, ShopItem> items = new ConcurrentHashMap<>();
        Map<String, Order> orders = new ConcurrentHashMap<>();
        IShopRepository repo = new IShopRepository() {
            public Optional<ShopItem> findItemById(String id) { return Optional.ofNullable(items.get(id)); }
            public List<ShopItem> findAllItems() { return new ArrayList<>(items.values()); }
            public ShopItem saveItem(ShopItem i) { items.put(i.getItemId(), i); return i; }
            public Optional<Order> findOrderById(String id) { return Optional.ofNullable(orders.get(id)); }
            public Order saveOrder(Order o) { orders.put(o.getOrderId(), o); return o; }
        };
        IRewardClient rewards = new IRewardClient() {
            public boolean deductPoints(String userId, int points, String orderId) {
                return post("/rewards/redeem?customerId=" + enc(userId) + "&points=" + points);
            }
            public void refundPoints(String userId, int points, String orderId) {
                post("/rewards/credit?customerId=" + enc(userId) + "&weight=" + points + "&rate=1");
            }
        };
        repo.saveItem(new ShopItem("TOTE", "Recycled tote bag", 50, 20));
        repo.saveItem(new ShopItem("BOTTLE", "Reusable water bottle", 120, 10));
        repo.saveItem(new ShopItem("NOTEBOOK", "Recycled-paper notebook", 30, 50));
        ShopManager shop = new ShopManager(repo, rewards);

        ServiceServer server = new ServiceServer();
        server.route("GET", "/shop/items", q -> Json.arr(repo.findAllItems(), i -> Json.obj("itemId", i.getItemId(),
                "name", i.getName(), "pointsCost", i.getPointsCost(), "stock", i.getStockQuantity())));
        server.route("POST", "/shop/orders", q -> json(shop.placeOrder(Json.required(q, "userId"), Json.required(q, "itemId"),
                Integer.parseInt(q.getOrDefault("quantity", "1")))));
        server.route("POST", "/shop/orders/fulfill", q -> json(shop.fulfillOrder(Json.required(q, "orderId"))));
        server.route("POST", "/shop/orders/cancel", q -> json(shop.cancelOrder(Json.required(q, "orderId"))));
        server.start();
    }

    private static boolean post(String path) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(REWARD_URL + path)).POST(HttpRequest.BodyPublishers.noBody()).build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            System.out.println("reward-service " + path + " -> " + res.statusCode() + " " + res.body());
            return res.statusCode() == 200;
        } catch (Exception e) {
            System.out.println("reward-service unreachable: " + e);
            return false;
        }
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static String json(Order o) {
        return Json.obj("orderId", o.getOrderId(), "userId", o.getUserId(), "itemId", o.getItemId(),
                "quantity", o.getQuantity(), "totalPoints", o.getTotalPoints(), "status", o.getStatus());
    }
}
