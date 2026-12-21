package app.billing.channel;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import app.billing.auth.AuthService;

/**
 * Wi-Fi reachability for the admin card. Starting LAN never waits on this;
 * the card just shows what the checks found.
 */
@Service
public class LanStatusService {

    public record LanStatus(String state, List<String> reasons, String os, boolean canAutoFix, int port) {
    }

    private final AccessService access;
    private final AuthService auth;
    private final ListenPorts ports;
    private final LanSelfTest selfTest;
    private final FirewallInspector firewall;
    private final LanVisitTracker visits;

    public LanStatusService(AccessService access, AuthService auth, ListenPorts ports, LanSelfTest selfTest,
                            FirewallInspector firewall, LanVisitTracker visits) {
        this.access = access;
        this.auth = auth;
        this.ports = ports;
        this.selfTest = selfTest;
        this.firewall = firewall;
        this.visits = visits;
    }

    public LanStatus check() {
        String os = FirewallInspector.osFamily();
        int port = ports.billingPort();
        List<String> reasons = new ArrayList<>();

        if (!access.lanRunning()) {
            reasons.add("Wi-Fi access is turned off.");
            return new LanStatus("BLOCKED", List.copyOf(reasons), os, false, port);
        }

        List<String> ips = NetworkInfo.lanAddresses();
        String lanIp = ips.isEmpty() ? null : ips.get(0);

        LanSelfTest.Outcome self = selfTest.check(lanIp, port);
        if (!self.passed() && self.reason() != null) {
            reasons.add(self.reason());
        }

        FirewallInspector.Outcome fw = firewall.inspect(port);
        if (fw.blocking()) {
            reasons.addAll(fw.reasons());
        }

        boolean blocked = !self.passed() || fw.blocking();
        if (blocked) {
            if (reasons.stream().noneMatch(r -> r.contains("firewall") || r.contains("Public"))) {
                reasons.add("Other devices can't connect — this computer's firewall is blocking OpenBill.");
            }
            boolean canAutoFix = "mac".equals(os) || "windows".equals(os);
            return new LanStatus("BLOCKED", List.copyOf(reasons), os, canAutoFix, port);
        }

        if (deviceConfirmed()) {
            return new LanStatus("CONNECTED", List.of(), os, false, port);
        }
        return new LanStatus("UNVERIFIED",
                List.of("Scan the QR with a phone on the same Wi-Fi to confirm"),
                os, false, port);
    }

    boolean deviceConfirmed() {
        if (visits.seen()) {
            return true;
        }
        return lanDeviceCount() >= 1;
    }

    long lanDeviceCount() {
        return auth.activeSessions().stream().filter(t -> t.getChannel() == Channel.LAN).count();
    }
}
