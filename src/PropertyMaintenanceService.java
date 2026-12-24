import java.io.IOException;

public final class PropertyMaintenanceService {
    private static final String CAPABILITY = "account.autorecharge.configure";
    private final InfraiGateway infrai;
    private final double triggerBalance;
    private final double rechargeAmount;

    public PropertyMaintenanceService(InfraiGateway infrai, double triggerBalance, double rechargeAmount) {
        this.infrai = infrai;
        this.triggerBalance = triggerBalance;
        this.rechargeAmount = rechargeAmount;
    }

    public Decision handle(MaintenanceRequest request, double balance)
            throws IOException, InterruptedException {
        if (balance > triggerBalance) {
            return new Decision(false, "balance is above trigger");
        }
        infrai.accountAutorechargeConfigure(triggerBalance, rechargeAmount);
        String email = infrai.emailSend(request.tenantEmail(), "Maintenance account recharged",
                "The maintenance account for " + request.unit() + " was recharged.");
        return new Decision(true, email);
    }

    public record MaintenanceRequest(String unit, String tenantEmail, boolean documentsCurrent,
                                     String nextInspection) {}

    public record Decision(boolean rechargeTriggered, String detail) {}
}
