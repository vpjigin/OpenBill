package app.billing.channel;

import org.apache.catalina.connector.Connector;
import org.springframework.boot.web.embedded.tomcat.TomcatWebServer;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import app.billing.config.AppProperties;

/** Actual billing listen port, including when tests bind port 0. */
@Component
public class ListenPorts {

    private final ApplicationContext ctx;
    private final AppProperties props;

    public ListenPorts(ApplicationContext ctx, AppProperties props) {
        this.ctx = ctx;
        this.props = props;
    }

    public int billingPort() {
        if (ctx instanceof ServletWebServerApplicationContext web
                && web.getWebServer() instanceof TomcatWebServer tomcat) {
            for (Connector c : tomcat.getTomcat().getService().findConnectors()) {
                int local = c.getLocalPort();
                Object address = c.getProperty("address");
                String addr = address == null ? "" : address.toString();
                if (local > 0 && !"127.0.0.1".equals(addr) && local != props.adminPort()) {
                    return local;
                }
            }
        }
        return props.billingPort();
    }
}
