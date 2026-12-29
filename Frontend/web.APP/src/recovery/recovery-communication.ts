import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import {
  CommunicationPage, IncidentNotification, OutboxEventSummary, RecoveryCommunicationApi
} from './recovery-communication-api';

@Component({
  selector: 'app-recovery-communication', standalone: true, imports: [CommonModule],
  templateUrl: './recovery-communication.html', styleUrl: './recovery-communication.css'
})
export class RecoveryCommunication implements OnInit {
  private readonly api = inject(RecoveryCommunicationApi);
  readonly pageSize = 5;
  readonly expanded = signal(false);
  readonly inbox = signal<CommunicationPage<IncidentNotification> | null>(null);
  readonly outbox = signal<CommunicationPage<OutboxEventSummary> | null>(null);
  readonly inboxLoading = signal(false);
  readonly outboxLoading = signal(false);
  readonly inboxError = signal('');
  readonly outboxError = signal('');

  ngOnInit() { void this.refresh(); }

  async refresh() {
    await Promise.all([this.loadInbox(), this.loadOutbox()]);
  }

  async loadInbox(page = this.inbox()?.page ?? 0) {
    if (this.inboxLoading()) return;
    this.inboxLoading.set(true); this.inboxError.set('');
    try {
      let result = await this.api.incidentNotifications(page, this.pageSize);
      if (page > 0 && !result.content.length) result = await this.api.incidentNotifications(0, this.pageSize);
      this.inbox.set(result);
    } catch (error) {
      this.inbox.set(null); this.inboxError.set(this.message(error, 'incident notifications'));
    } finally { this.inboxLoading.set(false); }
  }

  async loadOutbox(page = this.outbox()?.page ?? 0) {
    if (this.outboxLoading()) return;
    this.outboxLoading.set(true); this.outboxError.set('');
    try {
      let result = await this.api.outgoingEvents(page, this.pageSize);
      if (page > 0 && !result.content.length) result = await this.api.outgoingEvents(0, this.pageSize);
      this.outbox.set(result);
    } catch (error) {
      this.outbox.set(null); this.outboxError.set(this.message(error, 'outgoing events'));
    } finally { this.outboxLoading.set(false); }
  }

  eventLabel(type: string) {
    const words = type.replace(/([a-z])([A-Z])/g, '$1 $2');
    return words.charAt(0).toUpperCase() + words.slice(1).toLowerCase();
  }

  private message(error: unknown, subject: string) {
    if (error instanceof HttpErrorResponse && error.status === 0) return `Cannot reach Recovery to load ${subject}. Try again.`;
    if (error instanceof HttpErrorResponse) return `Could not load ${subject} (HTTP ${error.status}).`;
    return `Could not load ${subject}. Please try again.`;
  }
}
