import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class InfraiGateway {
    private static final Pattern MESSAGE_ID = Pattern.compile("\\\"message_id\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");
    private static final int MAX_RATE_RETRIES = 3;
    private static final long INITIAL_RETRY_DELAY_MILLIS = 500L;
    private final HttpClient client;
    private final String apiKey;
    private final String baseUrl;

    public InfraiGateway(HttpClient client, String apiKey, String baseUrl) {
        this.client = client;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
    }

    public String accountAutorechargeConfigure(double triggerBalance, double rechargeAmount)
            throws IOException, InterruptedException {
        String body = "{\"trigger_balance\":" + triggerBalance
                + ",\"recharge_amount\":" + rechargeAmount + "}";
        return request("PUT", "/v1/account/autorecharge/configure", body);
    }

    public String emailSend(String to, String subject, String bodyText)
            throws IOException, InterruptedException {
        String body = "{\"to\":\"" + escape(to) + "\",\"subject\":\""
                + escape(subject) + "\",\"body\":\"" + escape(bodyText) + "\"}";
        return extractMessageId(request("POST", "/v1/email/send", body));
    }

    private static String extractMessageId(String envelope) throws IOException {
        Matcher matcher = MESSAGE_ID.matcher(envelope);
        if (!matcher.find()) {
            throw new IOException("Infrai email response did not contain data.message_id: " + envelope);
        }
        return matcher.group(1).replace("\\\\", "\\").replace("\\\"", "\"");
    }

    private String request(String method, String path, String body) throws IOException, InterruptedException {
        String requestPath = path.startsWith("/v1") && baseUrl.endsWith("/v1")
                ? path.substring(3) : path;
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + requestPath))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        for (int attempt = 0; ; attempt++) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429) {
                if (attempt == MAX_RATE_RETRIES) {
                    throw new IOException("rate response after retries: " + response.body());
                }
                Thread.sleep(retryDelayMillis(response, attempt));
                continue;
            }
            String envelope = response.body();
            if (envelope.contains("\"ok\":false")) {
                throw new IOException("Infrai business error: " + envelope);
            }
            if (response.statusCode() >= 500) {
                throw new IOException("transport response: " + response.statusCode());
            }
            return envelope;
        }
    }

    private static long retryDelayMillis(HttpResponse<String> response, int attempt) {
        String retryAfter = response.headers().firstValue("Retry-After").orElse("").trim();
        try {
            return Math.max(0L, Long.parseLong(retryAfter) * 1000L);
        } catch (NumberFormatException ignored) {
            try {
                long delay = Duration.between(java.time.Instant.now(),
                        ZonedDateTime.parse(retryAfter, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant())
                        .toMillis();
                return Math.max(0L, delay);
            } catch (DateTimeParseException ignoredDate) {
                return INITIAL_RETRY_DELAY_MILLIS * (1L << attempt);
            }
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
