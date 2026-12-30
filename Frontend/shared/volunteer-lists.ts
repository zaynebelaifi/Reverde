import { signal } from '@angular/core';
import { VolunteerApi, apiMessage } from './volunteer-api';
import { Activity, DEFAULT_SORT, Registration, Volunteer, VolunteerListKind, activityQuery, registrationQuery, volunteerQuery } from './volunteer-model';

/** Searched and sorted lists of the web and mobile officer screens. volunteer-service does the search, the sort and the PDF. */
export class VolunteerLists {
  readonly volunteers = signal<Volunteer[]>([]);
  readonly activities = signal<Activity[]>([]);
  readonly registrations = signal<Registration[]>([]);
  readonly error = signal('');
  readonly exporting = signal(false);
  readonly filters = {
    volunteers: { search: '', choice: '', sort: DEFAULT_SORT.volunteers },
    activities: { search: '', choice: '', sort: DEFAULT_SORT.activities },
    registrations: { search: '', choice: '', sort: DEFAULT_SORT.registrations }
  };
  private timer?: ReturnType<typeof setTimeout>;
  private latest = 0;
  private readonly api: VolunteerApi;
  constructor(api: VolunteerApi) { this.api = api; }

  /** Waits for a pause in the typing. */
  typed(kind: VolunteerListKind) { clearTimeout(this.timer); this.timer = setTimeout(() => this.load(kind), 300); }
  active(kind: VolunteerListKind) { const f = this.filters[kind]; return !!f.search.trim() || !!f.choice; }
  reset(kind: VolunteerListKind) { this.filters[kind] = { search: '', choice: '', sort: DEFAULT_SORT[kind] }; return this.load(kind); }

  async load(kind: VolunteerListKind) {
    clearTimeout(this.timer);
    const call = ++this.latest; // an older, slower answer must not replace a newer one
    const show = <T>(list: { set(value: T): void }, value: T) => { if (call === this.latest) list.set(value); };
    this.error.set('');
    try {
      if (kind === 'volunteers') show(this.volunteers, await this.api.volunteers(volunteerQuery(this.filters.volunteers)));
      else if (kind === 'activities') show(this.activities, await this.api.activities(activityQuery(this.filters.activities)));
      else show(this.registrations, await this.api.registrations(registrationQuery(this.filters.registrations)));
    } catch (error) { if (call === this.latest) this.error.set(apiMessage(error)); }
  }

  async exportPdf(kind: VolunteerListKind) {
    this.exporting.set(true); this.error.set('');
    try {
      if (kind === 'volunteers') await this.api.exportVolunteers(volunteerQuery(this.filters.volunteers));
      else if (kind === 'activities') await this.api.exportActivities(activityQuery(this.filters.activities));
      else await this.api.exportRegistrations(registrationQuery(this.filters.registrations));
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.exporting.set(false); }
  }
}
