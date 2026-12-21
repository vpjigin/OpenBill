package app.billing.channel;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = {"app.admin-port=0", "app.billing-port=0", "app.public-port=0"})
@AutoConfigureMockMvc
class LanAccessFilterTest {

    @DynamicPropertySource
    static void dataDir(DynamicPropertyRegistry r) throws Exception {
        Path dir = Files.createTempDirectory("billing-lan-filter");
        Files.createDirectories(dir.resolve("logs"));
        r.add("app.data-dir", dir::toString);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessService access;

    static RequestPostProcessor asAdmin() {
        return req -> {
            req.setLocalPort(0);
            return req;
        };
    }

    static RequestPostProcessor from(String remote) {
        return req -> {
            req.setLocalPort(1);
            req.setRemoteAddr(remote);
            return req;
        };
    }

    @Test
    void lanOffRejectsPrivateClientsAndLanOnAllowsThem() throws Exception {
        mvc.perform(post("/api/setup").with(asAdmin()).contentType(MediaType.APPLICATION_JSON).content("""
                {"shopName":"Lan Shop","gstin":"","stateCode":"32",
                 "adminName":"Owner","username":"owner","password":"secret1"}"""))
                .andExpect(status().isOk());

        mvc.perform(get("/api/health").with(from("127.0.0.1"))).andExpect(status().isOk());
        mvc.perform(get("/api/health").with(from("192.168.1.20"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/health").with(from("10.1.2.3"))).andExpect(status().isForbidden());
        mvc.perform(get("/").with(from("192.168.1.20"))).andExpect(status().isForbidden());

        access.startLan();

        mvc.perform(get("/api/health").with(from("127.0.0.1"))).andExpect(status().isOk());
        mvc.perform(get("/api/health").with(from("192.168.1.20"))).andExpect(status().isOk());
        mvc.perform(get("/api/health").with(from("10.1.2.3"))).andExpect(status().isOk());
        mvc.perform(get("/api/health").with(from("172.16.5.9"))).andExpect(status().isOk());
        mvc.perform(get("/api/health").with(from("8.8.8.8"))).andExpect(status().isForbidden());

        access.stopLan();

        mvc.perform(get("/api/health").with(from("127.0.0.1"))).andExpect(status().isOk());
        mvc.perform(get("/api/health").with(from("192.168.1.20"))).andExpect(status().isForbidden());
    }
}
