package app.billing.channel;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Asks this computer for {@code /api/health} on its current Wi-Fi address.
 * A timeout, reset, or empty reply means other devices will not get through either.
 */
@Component
public class LanSelfTest {

    static final Duration TIMEOUT = Duration.ofSeconds(3);

    public record Outcome(boolean passed, String reason) {
        public static Outcome ok() {
            return new Outcome(true, null);
        }

        public static Outcome fail(String reason) {
            return new Outcome(false, reason);
        }
    }

    public Outcome check(String lanIp, int port) {
        if (lanIp == null || lanIp.isBlank() || port <= 0) {
            return Outcome.fail("This computer is not on a Wi-Fi or wired network.");
        }
        HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://" + lanIp + ":" + port + "/api/health"))
                .timeout(TIMEOUT)
                .GET()
                .build();
        try {
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            String body = res.body();
            if (body == null || body.isBlank()) {
                return Outcome.fail("This computer could not reach OpenBill on the Wi-Fi address.");
            }
            return Outcome.ok();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Outcome.fail("This computer could not reach OpenBill on the Wi-Fi address.");
        } catch (Exception e) {
            return Outcome.fail("This computer could not reach OpenBill on the Wi-Fi address.");
        }
    }
}
