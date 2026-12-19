import com.reucle.reward.model.RewardTransaction;
import com.reucle.reward.model.Wallet;
import com.reucle.reward.repository.IWalletRepository;
import com.reucle.reward.service.RewardCalculator;
import com.reucle.reward.service.RewardManager;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: RewardManager with an in-memory wallet store. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, Wallet> wallets = new ConcurrentHashMap<>();
        IWalletRepository repo = new IWalletRepository() {
            public Optional<Wallet> findByCustomerId(String id) { return Optional.ofNullable(wallets.get(id)); }
            public Wallet saveWallet(Wallet w) { wallets.put(w.getCustomerId(), w); return w; }
            public RewardTransaction saveTransaction(RewardTransaction t) { return t; }
        };
        RewardManager rewards = new RewardManager(repo, new RewardCalculator());

        ServiceServer server = new ServiceServer();
        server.route("POST", "/rewards/credit", q -> json(rewards.creditCustomerReward(Json.required(q, "customerId"),
                Double.parseDouble(Json.required(q, "weight")), Double.parseDouble(Json.required(q, "rate"))), wallets));
        server.route("POST", "/rewards/redeem", q -> json(rewards.redeemPoints(Json.required(q, "customerId"),
                Double.parseDouble(Json.required(q, "points"))), wallets));
        server.route("GET", "/rewards/wallet", q -> {
            String id = Json.required(q, "customerId");
            Wallet w = repo.findByCustomerId(id).orElseThrow(() -> new java.util.NoSuchElementException("Wallet not found for customer: " + id));
            return Json.obj("customerId", id, "balance", w.getBalance());
        });
        server.start();
    }

    private static String json(RewardTransaction t, Map<String, Wallet> wallets) {
        return Json.obj("transactionId", t.getTransactionId(), "customerId", t.getCustomerId(), "type", t.getType(),
                "points", t.getPoints(), "balance", wallets.get(t.getCustomerId()).getBalance());
    }
}
