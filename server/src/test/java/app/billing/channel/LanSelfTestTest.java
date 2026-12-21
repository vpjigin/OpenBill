package app.billing.channel;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class LanSelfTestTest {

    private final LanSelfTest selfTest = new LanSelfTest();

    @Test
    void passesWhenHealthReplies() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/health", ex -> {
            byte[] body = "{\"status\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            assertThat(selfTest.check("127.0.0.1", port).passed()).isTrue();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void failsOnEmptyReply() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/health", ex -> {
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            assertThat(selfTest.check("127.0.0.1", port).passed()).isFalse();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void failsOnTimeoutOrClosedPort() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        int port = server.getAddress().getPort();
        server.stop(0);
        LanSelfTest.Outcome out = selfTest.check("127.0.0.1", port);
        assertThat(out.passed()).isFalse();
        assertThat(out.reason()).contains("could not reach");
    }

    @Test
    void failsWithoutLanAddress() {
        assertThat(selfTest.check(null, 8080).passed()).isFalse();
        assertThat(selfTest.check("", 8080).reason()).contains("not on a Wi-Fi");
    }
}
