import com.reucle.payment.gateway.IPaymentGW;
import com.reucle.payment.model.PaymentRecord;
import com.reucle.payment.model.Receipt;
import com.reucle.payment.repository.IPaymentRepository;
import com.reucle.payment.service.PaymentManager;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Demo wiring: PaymentManager with an in-memory repository and a simulated test-mode payment gateway. */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, PaymentRecord> store = new ConcurrentHashMap<>();
        IPaymentRepository repo = new IPaymentRepository() {
            public Optional<PaymentRecord> findById(String id) { return Optional.ofNullable(store.get(id)); }
            public PaymentRecord save(PaymentRecord r) { store.put(r.getPaymentId(), r); return r; }
        };
        IPaymentGW gateway = new IPaymentGW() { // test mode: every charge/refund succeeds
            public boolean charge(String userId, double amount) { System.out.println("GW charge " + userId + " " + amount); return true; }
            public boolean refund(String paymentId, double amount) { System.out.println("GW refund " + paymentId + " " + amount); return true; }
        };
        PaymentManager payments = new PaymentManager(repo, gateway);

        ServiceServer server = new ServiceServer();
        server.route("POST", "/payments", q -> {
            Receipt r = payments.processPayment(Json.required(q, "userId"), Double.parseDouble(Json.required(q, "amount")));
            return Json.obj("receiptId", r.receiptId(), "paymentId", r.paymentId(), "amount", r.amount(),
                    "status", store.get(r.paymentId()).getStatus(), "issuedAt", r.issuedAt());
        });
        server.route("POST", "/payments/refund", q -> {
            PaymentRecord p = payments.refundPayment(Json.required(q, "paymentId"));
            return Json.obj("paymentId", p.getPaymentId(), "amount", p.getAmount(), "status", p.getStatus());
        });
        server.start();
    }
}
