import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom, timeout } from 'rxjs';
import { GatewayApi } from '../../../shared/api';
import { gatewayUrl } from '../../../shared/gateway-url';

export interface IncidentNotification {
  id: string; eventId: string; incidentId: number; forestZoneId: number;
  fireDate: string; verifiedAt: string; receivedAt: string;
  latitude: number | null; longitude: number | null;
}

export interface OutboxEventSummary {
  eventId: string; eventType: string; routingKey: string; status: 'PENDING' | 'PUBLISHED';
  retryCount: number; createdAt: string; publishedAt: string | null; nextAttemptAt: string | null;
}

export interface CommunicationPage<T> {
  content: T[]; page: number; size: number; totalElements: number;
  totalPages: number; hasNext: boolean; hasPrevious: boolean;
}

@Injectable({ providedIn: 'root' })
export class RecoveryCommunicationApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);

  private get<T>(path: string): Promise<T> {
    const url = gatewayUrl(this.gateway.base(), 'recovery', path);
    return firstValueFrom(this.http.get<T>(url).pipe(timeout(15000)));
  }

  incidentNotifications(page: number, size: number) {
    return this.get<CommunicationPage<IncidentNotification>>(`/notifications/incidents/page?page=${page}&size=${size}`);
  }
  outgoingEvents(page: number, size: number) {
    return this.get<CommunicationPage<OutboxEventSummary>>(`/events/outbox/page?page=${page}&size=${size}`);
  }
}
