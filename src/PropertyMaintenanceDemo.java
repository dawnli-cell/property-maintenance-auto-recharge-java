import java.net.http.HttpClient;

public final class PropertyMaintenanceDemo {
    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        String recipient = System.getenv("INFRAI_EMAIL_TO");
        if (recipient == null || recipient.isBlank()) throw new IllegalStateException("INFRAI_EMAIL_TO is required");
        InfraiGateway infrai = new InfraiGateway(HttpClient.newHttpClient(), key, "https://api.infrai.cc/v1");
        PropertyMaintenanceService service = new PropertyMaintenanceService(infrai, 5.0, 50.0);
        PropertyMaintenanceService.MaintenanceRequest request =
                new PropertyMaintenanceService.MaintenanceRequest("unit-204", recipient, true, "2026-11-15");
        System.out.println(service.handle(request, 4.0).detail());
    }
}
