package app.billing.channel;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

/**
 * Read-only firewall check. Never asks for admin rights.
 * If a tool is missing or the answer is unclear, the check is skipped.
 */
@Component
public class FirewallInspector {

    static final Duration TIMEOUT = Duration.ofSeconds(5);
    static final String MAC_FW = "/usr/libexec/ApplicationFirewall/socketfilterfw";

    public record Outcome(boolean blocking, boolean inspected, List<String> reasons) {
        public static Outcome clear() {
            return new Outcome(false, true, List.of());
        }

        public static Outcome skipped() {
            return new Outcome(false, false, List.of());
        }

        public static Outcome block(String reason) {
            return new Outcome(true, true, List.of(reason));
        }
    }

    public Outcome inspect(int port) {
        String os = osFamily();
        return switch (os) {
            case "mac" -> inspectMac();
            case "windows" -> inspectWindows(port);
            case "linux" -> inspectLinux(port);
            default -> Outcome.skipped();
        };
    }

    public static String osFamily() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("mac")) {
            return "mac";
        }
        if (os.contains("win")) {
            return "windows";
        }
        if (os.contains("nux") || os.contains("linux")) {
            return "linux";
        }
        return "other";
    }

    Outcome inspectMac() {
        OsCommands.Result global = OsCommands.run(TIMEOUT, MAC_FW, "--getglobalstate");
        if (global.missing() || global.timedOut()) {
            return Outcome.skipped();
        }
        if (macFirewallOff(global.output())) {
            return Outcome.clear();
        }
        OsCommands.Result blockAll = OsCommands.run(TIMEOUT, MAC_FW, "--getblockall");
        if (macBlockAllOn(blockAll.output())) {
            return Outcome.block("This computer's firewall is blocking OpenBill.");
        }
        for (String binary : AppBinary.candidates()) {
            OsCommands.Result app = OsCommands.run(TIMEOUT, MAC_FW, "--getappblocked", binary);
            if (macAppBlocked(app.output())) {
                return Outcome.block("This computer's firewall is blocking OpenBill.");
            }
        }
        return Outcome.clear();
    }

    Outcome inspectWindows(int port) {
        List<String> reasons = new ArrayList<>();
        OsCommands.Result profiles = powershell(
                "Get-NetConnectionProfile | ForEach-Object { $_.InterfaceAlias + '|' + $_.NetworkCategory }");
        if (windowsPublicNetwork(profiles.output())) {
            reasons.add("This Wi-Fi is set to Public, so Windows is blocking other devices.");
        }

        OsCommands.Result fwProfiles = powershell(
                "Get-NetFirewallProfile | ForEach-Object { $_.Name + '|' + $_.Enabled + '|' + $_.DefaultInboundAction }");
        boolean firewallOn = windowsFirewallOn(fwProfiles.output());

        boolean allowRule = false;
        boolean blockRule = false;
        boolean listedRules = false;
        for (String binary : AppBinary.candidates()) {
            OsCommands.Result rules = powershell(windowsRuleQuery(binary));
            if (!rules.missing() && !rules.timedOut() && rules.output() != null && !rules.output().isBlank()) {
                listedRules = true;
            }
            if (windowsHasBlockRule(rules.output())) {
                blockRule = true;
            }
            if (windowsHasAllowRule(rules.output(), port)) {
                allowRule = true;
            }
        }

        if (blockRule) {
            reasons.add("This computer's firewall is blocking OpenBill.");
        } else if (firewallOn && listedRules && !allowRule) {
            reasons.add("This computer's firewall is blocking OpenBill.");
        }

        if (!reasons.isEmpty()) {
            return new Outcome(true, true, List.copyOf(reasons));
        }
        if (profiles.missing() && fwProfiles.missing()) {
            return Outcome.skipped();
        }
        return Outcome.clear();
    }

    Outcome inspectLinux(int port) {
        boolean sawTool = false;
        if (OsCommands.onPath("ufw")) {
            sawTool = true;
            OsCommands.Result ufw = OsCommands.run(TIMEOUT, "ufw", "status");
            if (linuxUfwActive(ufw.output()) && linuxUfwBlocksPort(ufw.output(), port)) {
                return Outcome.block("This computer's firewall is blocking OpenBill.");
            }
        }
        if (OsCommands.onPath("firewall-cmd")) {
            sawTool = true;
            OsCommands.Result state = OsCommands.run(TIMEOUT, "firewall-cmd", "--state");
            if (state.output().toLowerCase(Locale.ROOT).contains("running")) {
                OsCommands.Result query = OsCommands.run(TIMEOUT, "firewall-cmd", "--query-port=" + port + "/tcp");
                if (query.ok() && query.output().toLowerCase(Locale.ROOT).contains("no")) {
                    return Outcome.block("This computer's firewall is blocking OpenBill.");
                }
                if (!query.ok() && query.output().toLowerCase(Locale.ROOT).contains("no")) {
                    return Outcome.block("This computer's firewall is blocking OpenBill.");
                }
            }
        }
        return sawTool ? Outcome.clear() : Outcome.skipped();
    }

    static boolean macFirewallOff(String output) {
        if (output == null) {
            return false;
        }
        String s = output.toLowerCase(Locale.ROOT);
        return s.contains("disabled") || s.contains("state = 0");
    }

    static boolean macBlockAllOn(String output) {
        if (output == null) {
            return false;
        }
        String s = output.toLowerCase(Locale.ROOT);
        return s.contains("block all") && s.contains("enabled") && !s.contains("disabled");
    }

    static boolean macAppBlocked(String output) {
        return output != null && output.toLowerCase(Locale.ROOT).contains("is blocked");
    }

    static boolean windowsPublicNetwork(String output) {
        if (output == null || output.isBlank()) {
            return false;
        }
        for (String line : output.split("\\R")) {
            String[] parts = line.split("\\|", 2);
            String category = parts.length == 2 ? parts[1].trim() : line.trim();
            if (category.equalsIgnoreCase("Public") || category.equals("0")) {
                return true;
            }
        }
        return output.toLowerCase(Locale.ROOT).contains("public");
    }

    static boolean windowsFirewallOn(String output) {
        if (output == null || output.isBlank()) {
            return false;
        }
        for (String line : output.split("\\R")) {
            String[] parts = line.split("\\|");
            if (parts.length >= 2) {
                String enabled = parts[1].trim();
                if (enabled.equalsIgnoreCase("True") || enabled.equals("1") || enabled.equalsIgnoreCase("Yes")) {
                    return true;
                }
            }
        }
        String s = output.toLowerCase(Locale.ROOT);
        return s.contains("true") || s.contains("enabled");
    }

    static boolean windowsHasAllowRule(String output, int port) {
        if (output == null || output.isBlank()) {
            return false;
        }
        for (String line : output.split("\\R")) {
            String s = line.toLowerCase(Locale.ROOT);
            if (s.contains("inbound") && s.contains("allow") && (s.contains("true") || s.contains("yes"))) {
                if (s.contains("any") || s.contains(String.valueOf(port)) || s.endsWith("|") || s.contains("|")) {
                    return true;
                }
            }
            if (s.contains("allow") && (s.contains("any") || s.contains(String.valueOf(port)))) {
                return true;
            }
        }
        return false;
    }

    static boolean windowsHasBlockRule(String output) {
        return output != null && output.toLowerCase(Locale.ROOT).contains("block");
    }

    static boolean linuxUfwActive(String output) {
        return output != null && output.toLowerCase(Locale.ROOT).contains("status: active");
    }

    static boolean linuxUfwBlocksPort(String output, int port) {
        if (output == null) {
            return false;
        }
        String needle = port + "/tcp";
        String s = output.toLowerCase(Locale.ROOT);
        if (s.contains("need to be root") || s.contains("permission denied")) {
            return false;
        }
        if (s.contains(needle) && s.contains("allow")) {
            return false;
        }
        // Only decide when the rule list is visible. "Status: active" alone is not enough.
        return s.contains("to ") || s.contains("--");
    }

    private static OsCommands.Result powershell(String command) {
        return OsCommands.run(TIMEOUT, "powershell", "-NoProfile", "-NonInteractive", "-Command", command);
    }

    private static String windowsRuleQuery(String binary) {
        String escaped = binary.replace("'", "''");
        return "$p = '" + escaped + "'; "
                + "Get-NetFirewallApplicationFilter -ErrorAction SilentlyContinue | "
                + "Where-Object { $_.Program -and ($_.Program -ieq $p) } | ForEach-Object { "
                + "$r = $_ | Get-NetFirewallRule -ErrorAction SilentlyContinue; "
                + "if ($r) { $port = ($_ | Get-NetFirewallPortFilter -ErrorAction SilentlyContinue).LocalPort; "
                + "$r.Direction.ToString() + '|' + $r.Action.ToString() + '|' + $r.Enabled.ToString() + '|' + $port } }";
    }
}
