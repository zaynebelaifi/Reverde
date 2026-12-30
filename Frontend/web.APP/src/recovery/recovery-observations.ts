import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, Input, OnChanges, inject, signal } from '@angular/core';
import { firstValueFrom, timeout } from 'rxjs';
import { GatewayApi } from '../../../shared/api';
import { gatewayUrl } from '../../../shared/gateway-url';
import { CommunicationPage } from './recovery-communication-api';

interface ZoneObservation {
  id: string; observationId: number; forestZoneId: number; speciesId: number;
  observedAt: string; approvedAt: string; receivedAt: string;
}

@Component({
  selector: 'app-recovery-observations', standalone: true, imports: [CommonModule],
  template: `
    <section class="observations" aria-label="Biodiversity observations">
      <header><div><span class="eyebrow">INCOMING · BIODIVERSITY</span><h3>Zone observations</h3></div>
        <button type="button" class="secondary" (click)="load(data()?.page ?? 0)" [disabled]="loading()">Refresh</button>
      </header>
      <p class="muted">Approved observations received for forest zone #{{zoneId}}. Projects in this zone share these observations.</p>
      @if (loading()) { <p role="status" class="muted">Loading observations…</p> }
      @else if (error()) { <p role="alert" class="alert">{{error()}} <button type="button" class="link" (click)="load(0)">Retry</button></p> }
      @else if (data(); as page) {
        @for (item of page.content; track item.id) {
          <article class="record"><div><strong>Observation #{{item.observationId}}</strong>
            <small>Species #{{item.speciesId}} · Observed {{item.observedAt | date:'medium'}}</small>
            <small>Approved {{item.approvedAt | date:'medium'}}</small></div><span class="badge">Approved</span></article>
        } @empty { <p class="muted">No approved observations received for this zone yet.</p> }
        @if (page.totalElements > 0) {
          <nav class="pagination" aria-label="Observation pages">
            <span>{{page.page * page.size + 1}}–{{page.page * page.size + page.content.length}} of {{page.totalElements}}</span>
            <div><button type="button" class="secondary" (click)="load(page.page - 1)" [disabled]="!page.hasPrevious">Previous</button>
              <button type="button" class="secondary" (click)="load(page.page + 1)" [disabled]="!page.hasNext">Next</button></div>
          </nav>
        }
      }
    </section>`,
  styles: [`header,.pagination,.pagination div{display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap}
    h3{margin:4px 0;color:#254634}.observations{min-width:0}.record{border-top:1px solid #e1e9df;padding:12px 0;display:flex;align-items:center;justify-content:space-between;gap:12px}
    .record small{display:block;margin-top:4px;color:#607568}.eyebrow{font-size:11px;letter-spacing:1.3px;font-weight:700;color:#53715b}
    .badge{background:#e9f2e5;color:#426344;padding:5px 9px;border-radius:16px;font-size:11px}.muted{color:#607568;line-height:1.5}
    .secondary{border:1px solid #b8cdb8;background:white;color:#28523b;border-radius:8px;padding:7px 11px;font-weight:650}.secondary:disabled{opacity:.5}
    .alert{background:#fff0e8;color:#883a25;padding:12px;border-radius:8px}.link{border:0;background:none;color:inherit;text-decoration:underline}`]
})
export class RecoveryObservations implements OnChanges {
  @Input({ required: true }) projectId = '';
  @Input({ required: true }) zoneId = '';
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);
  private version = 0;
  readonly data = signal<CommunicationPage<ZoneObservation> | null>(null);
  readonly loading = signal(false);
  readonly error = signal('');

  ngOnChanges() { this.data.set(null); if (this.projectId) void this.load(0); }

  async load(page: number) {
    const version = ++this.version;
    this.loading.set(true); this.error.set('');
    try {
      const path = `/projects/${encodeURIComponent(this.projectId)}/biodiversity-observations?page=${page}&size=5`;
      const url = gatewayUrl(this.gateway.base(), 'recovery', path);
      const result = await firstValueFrom(this.http.get<CommunicationPage<ZoneObservation>>(url).pipe(timeout(15000)));
      if (version === this.version) this.data.set(result);
    } catch {
      if (version === this.version) { this.data.set(null); this.error.set('Could not load zone observations.'); }
    } finally { if (version === this.version) this.loading.set(false); }
  }
}
