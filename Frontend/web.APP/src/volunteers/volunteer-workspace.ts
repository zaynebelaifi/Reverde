import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, NgForm } from '@angular/forms';
import { VolunteerApi, apiMessage } from '../../../shared/volunteer-api';
import { VolunteerLists } from '../../../shared/volunteer-lists';
import { Activity, Availability, RecoveryProjectOption, Registration, SORT_OPTIONS, Volunteer, VolunteerListKind, projectName } from '../../../shared/volunteer-model';

@Component({ selector: 'app-volunteer-workspace', standalone: true, imports: [CommonModule, FormsModule],
  templateUrl: './volunteer-workspace.html', styleUrl: './volunteer-workspace.css' })
export class VolunteerWorkspace implements OnInit {
  private readonly api = inject(VolunteerApi);
  readonly tab = signal<VolunteerListKind>('volunteers');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly notice = signal('');
  /** What the current tab shows after search and sort. The signals below keep every record, for the counters and the sign-up form. */
  readonly lists = new VolunteerLists(this.api);
  readonly sortOptions = SORT_OPTIONS;
  readonly volunteers = signal<Volunteer[]>([]);
  readonly activities = signal<Activity[]>([]);
  readonly registrations = signal<Registration[]>([]);
  readonly projects = signal<RecoveryProjectOption[]>([]);
  readonly availabilityOptions: Availability[] = ['AVAILABLE', 'LIMITED', 'UNAVAILABLE'];
  readonly volunteerForm = { name: '', email: '', availability: 'AVAILABLE' as Availability };
  readonly activityForm = { recoveryProjectId: null as string | null, name: '', date: '', location: '', capacity: 20 };
  registrationForm = { volunteerId: null as number | null, activityId: null as number | null };

  async ngOnInit() { await this.refresh(); }
  async refresh() {
    this.loading.set(true); this.error.set('');
    try {
      const [volunteers, activities, registrations] = await Promise.all([this.api.volunteers(), this.api.activities(), this.api.registrations(), this.lists.load(this.tab())]);
      this.volunteers.set(volunteers); this.activities.set(activities); this.registrations.set(registrations);
      if (!this.registrationForm.volunteerId) this.registrationForm.volunteerId = volunteers[0]?.id ?? null;
      if (!this.registrationForm.activityId) this.registrationForm.activityId = activities[0]?.id ?? null;
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.loading.set(false); }
    // Optional: without recovery-service the page still works, activities just show short project ids.
    try { this.projects.set(await this.api.recoveryProjects()); } catch { this.projects.set([]); }
  }
  open(tab: VolunteerListKind) { this.tab.set(tab); return this.lists.load(tab); }
  projectName(id: string | null) { return projectName(id, this.projects()); }
  async createVolunteer(form: NgForm) {
    await this.save(async () => {
      const item = await this.api.createVolunteer({ ...this.volunteerForm });
      this.volunteerForm.name = ''; this.volunteerForm.email = ''; this.volunteerForm.availability = 'AVAILABLE';
      return `${item.name} added to the volunteer team.`;
    });
    if (this.notice()) form.resetForm(this.volunteerForm);
  }
  async createActivity(form: NgForm) {
    await this.save(async () => {
      const item = await this.api.createActivity({ ...this.activityForm });
      this.activityForm.name = ''; this.activityForm.recoveryProjectId = null; this.activityForm.date = ''; this.activityForm.location = ''; this.activityForm.capacity = 20;
      return `${item.name} added to the activity calendar.`;
    });
    if (this.notice()) form.resetForm(this.activityForm);
  }
  async register() {
    const { volunteerId, activityId } = this.registrationForm;
    if (!volunteerId || !activityId) return;
    await this.save(async () => {
      const item = await this.api.register(volunteerId, activityId);
      return `${item.volunteerName} registered for ${item.activityName}.`;
    });
  }
  async toggleAttendance(item: Registration) {
    await this.save(async () => { await this.api.attendance(item.id, !item.attended); return `${item.volunteerName}: attendance ${item.attended ? 'cleared' : 'recorded'}.`; });
  }
  async cancel(item: Registration) {
    if (!confirm(`Cancel ${item.volunteerName}'s registration for ${item.activityName}?`)) return;
    await this.save(async () => { await this.api.cancelRegistration(item.id); return 'Registration cancelled.'; });
  }
  private async save(action: () => Promise<string>) {
    this.saving.set(true); this.error.set(''); this.notice.set('');
    try { this.notice.set(await action()); await this.refresh(); }
    catch (error) { this.error.set(apiMessage(error)); }
    finally { this.saving.set(false); }
  }
  tabLabel(tab: VolunteerListKind) { return tab === 'volunteers' ? 'Volunteers' : tab === 'activities' ? 'Activities' : 'Registrations'; }
  availabilityLabel(value: Availability) { return value === 'AVAILABLE' ? 'Available' : value === 'LIMITED' ? 'Limited' : 'Unavailable'; }
}
