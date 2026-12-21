package app.billing.channel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NetworkInfoTest {

    @Test
    void loopbackAddresses() {
        assertThat(NetworkInfo.isLoopback("127.0.0.1")).isTrue();
        assertThat(NetworkInfo.isLoopback("127.1.2.3")).isTrue();
        assertThat(NetworkInfo.isLoopback("::1")).isTrue();
        assertThat(NetworkInfo.isLoopback("0:0:0:0:0:0:0:1")).isTrue();
        assertThat(NetworkInfo.isLoopback("::ffff:127.0.0.1")).isTrue();
        assertThat(NetworkInfo.isLoopback("192.168.1.6")).isFalse();
        assertThat(NetworkInfo.isLoopback(null)).isFalse();
    }

    @Test
    void privateLanRanges() {
        assertThat(NetworkInfo.isPrivateLan("192.168.1.6")).isTrue();
        assertThat(NetworkInfo.isPrivateLan("10.0.0.8")).isTrue();
        assertThat(NetworkInfo.isPrivateLan("172.16.0.2")).isTrue();
        assertThat(NetworkInfo.isPrivateLan("172.31.255.1")).isTrue();
        assertThat(NetworkInfo.isPrivateLan("::ffff:192.168.0.10")).isTrue();
        assertThat(NetworkInfo.isPrivateLan("172.15.0.1")).isFalse();
        assertThat(NetworkInfo.isPrivateLan("172.32.0.1")).isFalse();
        assertThat(NetworkInfo.isPrivateLan("8.8.8.8")).isFalse();
        assertThat(NetworkInfo.isPrivateLan("127.0.0.1")).isFalse();
        assertThat(NetworkInfo.isPrivateLan("169.254.1.1")).isFalse();
    }
}
