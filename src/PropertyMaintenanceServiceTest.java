import java.net.http.HttpClient;

public final class PropertyMaintenanceServiceTest {
    public static void main(String[] args) throws Exception {
        CountingGateway gateway = new CountingGateway();
        PropertyMaintenanceService service = new PropertyMaintenanceService(gateway, 5.0, 50.0);
        PropertyMaintenanceService.MaintenanceRequest request =
                new PropertyMaintenanceService.MaintenanceRequest("unit-204", "tenant@example.test", true, "2026-11-15");

        PropertyMaintenanceService.Decision low = service.handle(request, 4.0);
        check(low.rechargeTriggered(), "low balance must trigger recharge");
        check(gateway.recharges == 1 && gateway.emails == 1, "low balance must make both calls");

        PropertyMaintenanceService.Decision healthy = service.handle(request, 8.0);
        check(!healthy.rechargeTriggered(), "healthy balance must not trigger recharge");
        check(gateway.recharges == 1 && gateway.emails == 1, "healthy balance must make no call");
        System.out.println("property balance decision: PASS");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class CountingGateway extends InfraiGateway {
        int recharges;
        int emails;

        CountingGateway() {
            super(HttpClient.newHttpClient(), "test-key", "https://api.infrai.cc/v1");
        }

        @Override
        public String accountAutorechargeConfigure(double trigger, double amount) {
            recharges++;
            return "{\"ok\":true}";
        }

        @Override
        public String emailSend(String to, String subject, String body) {
            emails++;
            return "{\"ok\":true,\"data\":{\"message_id\":\"test-message\"}}";
        }
    }
}
