package com.reverde.recovery;

import com.reverde.recovery.domain.OutboxEvent;
import com.reverde.recovery.dto.OutboxEventSummary;
import com.reverde.recovery.repository.OutboxDeliveryService;
import com.reverde.recovery.repository.OutboxEventRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OutboxSummaryTest {
    @Test void reportsPendingRetriesAndBrokerConfirmedPublication() {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        OutboxEvent event = new OutboxEvent("event-1", "RecoveryProjectCreated", "recovery.project.created", "{}", now);
        event.scheduleRetry(now.plusSeconds(2), "Broker unavailable");
        OutboxEventSummary pending = OutboxEventSummary.from(event);
        assertThat(pending.status()).isEqualTo("PENDING");
        assertThat(pending.retryCount()).isEqualTo(1);
        assertThat(pending.nextAttemptAt()).isEqualTo(now.plusSeconds(2));
        assertThat(pending.publishedAt()).isNull();
        event.markPublished(now.plusSeconds(3));
        OutboxEventSummary published = OutboxEventSummary.from(event);
        assertThat(published.status()).isEqualTo("PUBLISHED");
        assertThat(published.publishedAt()).isEqualTo(now.plusSeconds(3));
        assertThat(published.nextAttemptAt()).isNull();
    }

    @Test void limitsAndOrdersTheRecentEventList() {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        when(repository.findAll(any(Pageable.class))).thenReturn(org.springframework.data.domain.Page.empty());
        OutboxDeliveryService service = new OutboxDeliveryService(repository);
        assertThat(service.latest(20)).isEqualTo(List.of());
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(20);
        assertThat(page.getValue().getSort().getOrderFor("createdAt")).isNotNull();
        assertThatThrownBy(() -> service.latest(0)).isInstanceOfSatisfying(ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.latest(101)).isInstanceOf(ResponseStatusException.class);
    }
}
