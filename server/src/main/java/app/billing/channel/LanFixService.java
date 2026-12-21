package app.billing.channel;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import app.billing.common.ApiException;

/**
 * Optional one-click firewall allow. Asks the shop owner for admin rights.
 * Linux stays manual: the card shows the command to copy.
 */
@Service
public class LanFixService {

    private static final Duration TIMEOUT = Duration.ofSeconds(90);

    private final ListenPorts ports;
    private final LanStatusService status;

    public LanFixService(ListenPorts ports, LanStatusService status) {
        this.ports = ports;
        this.status = status;
    }

    public LanStatusService.LanStatus apply() {
        String os = FirewallInspector.osFamily();
        if ("mac".equals(os)) {
            fixMac();
        } else if ("windows".equals(os)) {
            fixWindows();
        } else {
            throw ApiException.badRequest("On this computer, allow the Wi-Fi port with the command shown.");
        }
        return status.check();
    }

    private void fixMac() {
        String binary = AppBinary.primary();
        if (binary.isBlank()) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find the OpenBill program to allow.");
        }
        String shell = FirewallInspector.MAC_FW + " --add " + shQuote(binary)
                + " && " + FirewallInspector.MAC_FW + " --unblockapp " + shQuote(binary);
        String script = "do shell script " + appleQuote(shell) + " with administrator privileges";
        OsCommands.Result r = OsCommands.run(TIMEOUT, "osascript", "-e", script);
        if (!r.ok()) {
            throw ApiException.badRequest("The firewall was not changed. You can still allow OpenBill in System Settings.");
        }
    }

    private void fixWindows() {
        String binary = AppBinary.primary();
        int port = ports.billingPort();
        if (binary.isBlank() || port <= 0) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find the OpenBill program to allow.");
        }
        List<String> args = new ArrayList<>();
        args.add("advfirewall");
        args.add("firewall");
        args.add("add");
        args.add("rule");
        args.add("name=OpenBill");
        args.add("dir=in");
        args.add("action=allow");
        args.add("program=" + binary);
        args.add("protocol=TCP");
        args.add("localport=" + port);
        args.add("profile=private");

        StringBuilder argList = new StringBuilder();
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                argList.append(',');
            }
            argList.append('\'').append(args.get(i).replace("'", "''")).append('\'');
        }
        String command = "Start-Process -FilePath 'netsh' -ArgumentList @(" + argList
                + ") -Verb RunAs -Wait";
        OsCommands.Result r = OsCommands.run(TIMEOUT, "powershell", "-NoProfile", "-Command", command);
        if (!r.ok()) {
            throw ApiException.badRequest(
                    "The firewall was not changed. You can still allow OpenBill in Windows Defender Firewall.");
        }
    }

    static String shQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    static String appleQuote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    static boolean supportedOs() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("mac") || os.contains("win");
    }
}
