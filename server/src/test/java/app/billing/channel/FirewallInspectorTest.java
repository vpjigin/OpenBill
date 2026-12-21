package app.billing.channel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FirewallInspectorTest {

    @Test
    void macFirewallOffAndBlockAll() {
        assertThat(FirewallInspector.macFirewallOff("Firewall is disabled. (State = 0)")).isTrue();
        assertThat(FirewallInspector.macFirewallOff("Firewall is enabled. (State = 1)")).isFalse();
        assertThat(FirewallInspector.macBlockAllOn("Firewall has block all state set to enabled.")).isTrue();
        assertThat(FirewallInspector.macBlockAllOn("Firewall has block all state set to disabled.")).isFalse();
        assertThat(FirewallInspector.macAppBlocked("Incoming connection to /usr/bin/java is blocked.")).isTrue();
        assertThat(FirewallInspector.macAppBlocked("Incoming connection to /usr/bin/java is permitted.")).isFalse();
    }

    @Test
    void windowsPublicAndRules() {
        assertThat(FirewallInspector.windowsPublicNetwork("Wi-Fi|Public")).isTrue();
        assertThat(FirewallInspector.windowsPublicNetwork("Wi-Fi|Private")).isFalse();
        assertThat(FirewallInspector.windowsFirewallOn("Private|True|Block")).isTrue();
        assertThat(FirewallInspector.windowsFirewallOn("Private|False|Block")).isFalse();
        assertThat(FirewallInspector.windowsHasAllowRule("Inbound|Allow|True|8080", 8080)).isTrue();
        assertThat(FirewallInspector.windowsHasBlockRule("Inbound|Block|True|Any")).isTrue();
    }

    @Test
    void linuxUfwNeedsVisibleRules() {
        assertThat(FirewallInspector.linuxUfwActive("Status: active")).isTrue();
        assertThat(FirewallInspector.linuxUfwBlocksPort("Status: active", 8080)).isFalse();
        assertThat(FirewallInspector.linuxUfwBlocksPort("""
                Status: active

                To                         Action      From
                --                         ------      ----
                22/tcp                     ALLOW       Anywhere
                """, 8080)).isTrue();
        assertThat(FirewallInspector.linuxUfwBlocksPort("""
                Status: active

                To                         Action      From
                --                         ------      ----
                8080/tcp                   ALLOW       Anywhere
                """, 8080)).isFalse();
        assertThat(FirewallInspector.linuxUfwBlocksPort("ERROR: You need to be root to run this script", 8080))
                .isFalse();
    }

    @Test
    void macInspectDoesNotThrow() {
        if (!"mac".equals(FirewallInspector.osFamily())) {
            return;
        }
        FirewallInspector.Outcome out = new FirewallInspector().inspectMac();
        assertThat(out).isNotNull();
    }
}
