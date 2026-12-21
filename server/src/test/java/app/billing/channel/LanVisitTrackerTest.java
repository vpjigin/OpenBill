package app.billing.channel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LanVisitTrackerTest {

    @Test
    void ignoresLoopbackAndOwnAddressUntilAnotherDeviceArrives() {
        LanVisitTracker tracker = new LanVisitTracker();
        tracker.note("127.0.0.1");
        tracker.note("::1");
        assertThat(tracker.seen()).isFalse();

        for (String own : NetworkInfo.lanAddresses()) {
            tracker.note(own);
        }
        assertThat(tracker.seen()).isFalse();

        tracker.note("192.168.1.20");
        if (NetworkInfo.lanAddresses().contains("192.168.1.20")) {
            tracker.note("192.168.1.21");
        }
        assertThat(tracker.seen()).isTrue();

        tracker.reset();
        assertThat(tracker.seen()).isFalse();
    }
}
