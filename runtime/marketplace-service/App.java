import com.reucle.marketplace.model.Listing;
import com.reucle.marketplace.repository.IListingRepository;
import com.reucle.marketplace.service.MarketplaceManager;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: MarketplaceManager with an in-memory repository and a seeded listing. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, Listing> store = new ConcurrentHashMap<>();
        IListingRepository repo = new IListingRepository() {
            public Optional<Listing> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public List<Listing> findByStatus(Listing.ListingStatus s) {
                return store.values().stream().filter(l -> l.getStatus() == s).toList();
            }
            public Listing save(Listing l) { store.put(l.getListingId(), l); return l; }
        };
        MarketplaceManager market = new MarketplaceManager(repo);
        market.createListing("ReUcle", "PLASTIC", 250, 0.8);

        ServiceServer server = new ServiceServer();
        server.route("GET", "/listings", q -> Json.arr(market.getActiveListings(), App::json));
        server.route("POST", "/listings/create", q -> json(market.createListing(q.getOrDefault("sellerId", "ReUcle"),
                Json.required(q, "materialId"), Double.parseDouble(Json.required(q, "quantity")),
                Double.parseDouble(Json.required(q, "price")))));
        server.route("POST", "/listings/reserve", q -> json(market.reserveListing(Json.required(q, "listingId"), Json.required(q, "buyerId"))));
        server.route("POST", "/listings/purchase", q -> json(market.completePurchase(Json.required(q, "listingId"))));
        server.start();
    }

    private static String json(Listing l) {
        return Json.obj("listingId", l.getListingId(), "sellerId", l.getSellerId(), "materialId", l.getMaterialId(),
                "quantityKg", l.getQuantityKg(), "pricePerKg", l.getPricePerKg(), "totalPrice", l.getTotalPrice(),
                "buyerId", l.getBuyerId(), "status", l.getStatus());
    }
}
