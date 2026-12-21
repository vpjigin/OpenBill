package app.billing.channel;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Component;

/**
 * Remembers whether another device on the shop Wi-Fi has opened OpenBill.
 * This computer's own addresses and loopback do not count.
 */
@Component
public class LanVisitTracker {

    private final AtomicBoolean seen = new AtomicBoolean(false);

    public void note(String remoteAddr) {
        if (seen.get() || remoteAddr == null) {
            return;
        }
        if (NetworkInfo.isLoopback(remoteAddr) || !NetworkInfo.isPrivateLan(remoteAddr)) {
            return;
        }
        String ip = NetworkInfo.normalize(remoteAddr);
        List<String> ours = NetworkInfo.lanAddresses();
        if (ip != null && ours.contains(ip)) {
            return;
        }
        seen.set(true);
    }

    public boolean seen() {
        return seen.get();
    }

    public void reset() {
        seen.set(false);
    }
}
