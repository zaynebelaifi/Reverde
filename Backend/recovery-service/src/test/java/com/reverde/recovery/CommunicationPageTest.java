package com.reverde.recovery;

import com.reverde.recovery.domain.OutboxEvent;
import com.reverde.recovery.repository.IncidentNotificationRepository;
import com.reverde.recovery.repository.OutboxDeliveryService;
import com.reverde.recovery.repository.OutboxEventRepository;
import com.reverde.recovery.service.IncidentNotificationService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CommunicationPageTest {
    @Test void inboxUsesStableNewestFirstPaging() {
        var repository = mock(IncidentNotificationRepository.class);
        when(repository.findAll(any(Pageable.class))).thenAnswer(call -> Page.empty(call.getArgument(0)));
        var service = new IncidentNotificationService(repository);
        var result = service.page(2, 5);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(5);
        var page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(page.capture());
        assertThat(page.getValue().getSort().getOrderFor("receivedAt")).isNotNull();
        assertThat(page.getValue().getSort().getOrderFor("id")).isNotNull();
        assertThatThrownBy(() -> service.page(-1, 5)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.page(0, 101)).isInstanceOf(ResponseStatusException.class);
    }

    @Test void outboxReturnsSummariesAndTotalCount() {
        var repository = mock(OutboxEventRepository.class);
        var event = new OutboxEvent("event-1", "RecoveryProjectCreated", "recovery.project.created", "{}", Instant.now());
        when(repository.findAll(any(Pageable.class))).thenAnswer(call ->
            new PageImpl<>(List.of(event), call.getArgument(0), 7));
        var service = new OutboxDeliveryService(repository);
        var result = service.page(0, 5);
        assertThat(result.totalElements()).isEqualTo(7);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.content().get(0).eventId()).isEqualTo("event-1");
        assertThat(result.content().get(0).status()).isEqualTo("PENDING");
        assertThatThrownBy(() -> service.page(0, 0)).isInstanceOf(ResponseStatusException.class);
    }
}
