package app.billing.channel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LanFixServiceTest {

    @Test
    void quotingKeepsPathsInsideTheAdminCommand() {
        assertThat(LanFixService.shQuote("/tmp/Open Bill/java")).isEqualTo("'/tmp/Open Bill/java'");
        assertThat(LanFixService.shQuote("a'b")).isEqualTo("'a'\\''b'");
        assertThat(LanFixService.appleQuote("say \"hi\"")).isEqualTo("\"say \\\"hi\\\"\"");
    }
}
