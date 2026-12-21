package app.billing.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.fasterxml.jackson.databind.ObjectMapper;

import app.billing.channel.AccessService;
import app.billing.channel.FirewallInspector;
import app.billing.channel.LanSelfTest;
import app.billing.channel.LanVisitTracker;

@SpringBootTest(properties = {"app.admin-port=0", "app.billing-port=0", "app.public-port=0"})
@AutoConfigureMockMvc
class LanStatusApiTest {

    @DynamicPropertySource
    static void dataDir(DynamicPropertyRegistry r) throws Exception {
        Path dir = Files.createTempDirectory("billing-lan-status");
        Files.createDirectories(dir.resolve("logs"));
        r.add("app.data-dir", dir::toString);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Autowired
    AccessService access;

    @Autowired
    LanVisitTracker visits;

    @MockitoBean
    LanSelfTest selfTest;

    @MockitoBean
    FirewallInspector firewall;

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

    @BeforeEach
    void defaults() {
        when(selfTest.check(any(), anyInt())).thenReturn(LanSelfTest.Outcome.ok());
        when(firewall.inspect(anyInt())).thenReturn(FirewallInspector.Outcome.clear());
        visits.reset();
    }

    @Test
    void reportsBlockedUnverifiedAndConnected() throws Exception {
        mvc.perform(post("/api/setup").with(asAdmin()).contentType(MediaType.APPLICATION_JSON).content("""
                {"shopName":"Lan Shop","gstin":"","stateCode":"32",
                 "adminName":"Owner","username":"owner","password":"secret1"}"""))
                .andExpect(status().isOk());
        String token = login();

        access.startLan();

        when(selfTest.check(any(), anyInt()))
                .thenReturn(LanSelfTest.Outcome.fail("This computer could not reach OpenBill on the Wi-Fi address."));
        mvc.perform(auth(get("/api/admin/lan-status"), token).with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("BLOCKED"))
                .andExpect(jsonPath("$.os").isString())
                .andExpect(jsonPath("$.reasons").isArray());

        when(selfTest.check(any(), anyInt())).thenReturn(LanSelfTest.Outcome.ok());
        when(firewall.inspect(anyInt()))
                .thenReturn(FirewallInspector.Outcome.block("This computer's firewall is blocking OpenBill."));
        mvc.perform(auth(get("/api/admin/lan-status"), token).with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("BLOCKED"))
                .andExpect(jsonPath("$.reasons[0]").value("This computer's firewall is blocking OpenBill."));

        when(firewall.inspect(anyInt())).thenReturn(FirewallInspector.Outcome.clear());
        mvc.perform(auth(get("/api/admin/lan-status"), token).with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("UNVERIFIED"))
                .andExpect(jsonPath("$.reasons[0]")
                        .value("Scan the QR with a phone on the same Wi-Fi to confirm"));

        mvc.perform(get("/api/health").with(from("192.168.1.20"))).andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/lan-status"), token).with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CONNECTED"));
    }

    @Test
    void lanStatusRequiresAdminPort() throws Exception {
        mvc.perform(get("/api/admin/lan-status").with(asAdmin())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/lan-status")).andExpect(status().isNotFound());
    }

    private String login() throws Exception {
        String res = mvc.perform(post("/api/auth/login").with(asAdmin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"owner\",\"password\":\"secret1\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(res).get("token").asText();
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }
}
