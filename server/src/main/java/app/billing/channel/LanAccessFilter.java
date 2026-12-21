package app.billing.channel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import app.billing.config.AppProperties;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Billing is bound to 0.0.0.0, so this filter is the LAN on/off switch.
 * Loopback is always allowed (this computer, and cloudflared on the public port).
 * When LAN is off, every other remote address is rejected. When LAN is on, only
 * private-network clients (192.168/16, 10/8, 172.16/12) are allowed through.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 9)
public class LanAccessFilter extends OncePerRequestFilter {

    private static final byte[] DENIED_HTML = """
            <!DOCTYPE html>
            <html lang="en"><head><meta charset="utf-8"/><title>OpenBill</title></head>
            <body style="font-family:system-ui,sans-serif;padding:2rem;color:#1b1f1d">
            <p>Wi-Fi access is turned off on this shop computer.</p>
            <p>Open OpenBill on that computer and start <strong>Wi-Fi / LAN</strong> to use billing from other devices.</p>
            </body></html>
            """.getBytes(StandardCharsets.UTF_8);

    private final AppProperties props;
    private final AccessService access;
    private final LanVisitTracker visits;

    public LanAccessFilter(AppProperties props, AccessService access, LanVisitTracker visits) {
        this.props = props;
        this.access = access;
        this.visits = visits;
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        if (req.getDispatcherType() != DispatcherType.REQUEST) {
            chain.doFilter(req, res);
            return;
        }

        int port = req.getLocalPort();
        if (port == props.adminPort() || port == props.publicPort()) {
            chain.doFilter(req, res);
            return;
        }

        if (allowed(req.getRemoteAddr())) {
            visits.note(req.getRemoteAddr());
            chain.doFilter(req, res);
            return;
        }

        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
        res.setContentType(MediaType.TEXT_HTML_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.setContentLength(DENIED_HTML.length);
        if (!"HEAD".equalsIgnoreCase(req.getMethod())) {
            res.getOutputStream().write(DENIED_HTML);
        }
    }

    boolean allowed(String remoteAddr) {
        if (NetworkInfo.isLoopback(remoteAddr)) {
            return true;
        }
        return access.lanRunning() && NetworkInfo.isPrivateLan(remoteAddr);
    }
}
