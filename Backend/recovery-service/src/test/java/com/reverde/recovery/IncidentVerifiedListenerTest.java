package com.reverde.recovery;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.reverde.recovery.event.IncidentVerifiedEvent;
import com.reverde.recovery.event.IncidentVerifiedListener;
import com.reverde.recovery.service.IncidentNotificationService;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class IncidentVerifiedListenerTest {
    @Test void forwardsIncidentEventToNotificationService() {
        IncidentNotificationService service = mock(IncidentNotificationService.class);
        IncidentVerifiedListener listener = new IncidentVerifiedListener(service);
        IncidentVerifiedEvent event = new IncidentVerifiedEvent("evt-1", "IncidentVerified", Instant.now(),
            42L, 7L, LocalDate.now(), null, null, "officer-1", "Officer");

        listener.onIncidentVerified(event);

        verify(service).receive(event);
    }
}
