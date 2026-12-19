import { CommonModule } from '@angular/common';
import { Component, Input, OnChanges, signal } from '@angular/core';
import { ResourceApi } from '../../../shared/resource-api';
import { Allocation } from '../../../shared/resource-model';
import { VolunteerApi } from '../../../shared/volunteer-api';
import { Activity, Registration } from '../../../shared/volunteer-model';

@Component({
  selector: 'app-recovery-links', standalone: true, imports: [CommonModule],
  templateUrl: './recovery-links.html', styleUrl: './recovery-links.css'
})
export class RecoveryLinks implements OnChanges {
  @Input({ required: true }) projectId = '';
  readonly allocations = signal<Allocation[]>([]);
  readonly activities = signal<Activity[]>([]);
  readonly registrations = signal<Registration[]>([]);
  readonly resourceState = signal('loading');
  readonly volunteerState = signal('loading');
  private version = 0;
  constructor(private readonly resources: ResourceApi, private readonly volunteers: VolunteerApi) {}
  ngOnChanges() { void this.refresh(); }
  async refresh() {
    const version = ++this.version, id = this.projectId;
    if (!id) return;
    this.allocations.set([]); this.activities.set([]); this.registrations.set([]);
    this.resourceState.set('loading'); this.volunteerState.set('loading');
    await Promise.all([
      (async () => {
        try {
          const items: Allocation[] = [];
          let page = 0;
          while (true) {
            const result = await this.resources.allocations({ recoveryProjectId: id, page, size: 100, sort: 'id,desc' });
            items.push(...result.content);
            if (++page >= result.page.totalPages) break;
          }
          if (version === this.version) { this.allocations.set(items); this.resourceState.set('ready'); }
        } catch { if (version === this.version) this.resourceState.set('error'); }
      })(),
      (async () => {
        try {
          const [activities, registrations] = await Promise.all([this.volunteers.activities(), this.volunteers.registrations()]);
          if (version === this.version) {
            this.activities.set(activities.filter(a => a.recoveryProjectId === id));
            this.registrations.set(registrations.filter(r => r.recoveryProjectId === id));
            this.volunteerState.set('ready');
          }
        } catch { if (version === this.version) this.volunteerState.set('error'); }
      })()
    ]);
  }
  get activeUnits() { return this.allocations().filter(a => a.status === 'ACTIVE').reduce((n, a) => n + a.quantity, 0); }
}
