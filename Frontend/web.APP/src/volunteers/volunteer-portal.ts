import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthSession, ROLE_LABELS } from '../../../shared/auth-session';
import { LoginPanel } from '../../../shared/login-panel';
import { VolunteerApi, apiMessage } from '../../../shared/volunteer-api';
import { Activity, Availability, RecoveryProjectNotice, Registration, SORT_OPTIONS, Volunteer } from '../../../shared/volunteer-model';

@Component({
  selector: 'app-volunteer-portal', standalone: true, imports: [CommonModule, FormsModule, LoginPanel],
  templateUrl: './volunteer-portal.html', styleUrl: './volunteer-portal.css'
})
export class VolunteerPortal implements OnInit {
  readonly auth = inject(AuthSession);
  readonly roleLabels = ROLE_LABELS;
  private readonly api = inject(VolunteerApi);
  readonly loading = signal(false);
  readonly joining = signal(false);
  readonly savingActivity = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly projects = signal<RecoveryProjectNotice[]>([]);
  readonly activities = signal<Activity[]>([]);
  readonly registrations = signal<Registration[]>([]);
  readonly sortOptions = SORT_OPTIONS.activities;
  readonly search = signal('');
  readonly exporting = signal(false);
  sort = 'date,asc';
  private searchTimer?: ReturnType<typeof setTimeout>;
  readonly profile = signal<Volunteer | null>(null);
  readonly availabilityOptions: Availability[] = ['AVAILABLE', 'LIMITED', 'UNAVAILABLE'];
  readonly availability = signal<Availability>('AVAILABLE');

  async ngOnInit() {
    if (this.auth.user()?.role === 'VOLUNTEER') await this.refresh();
  }

  async refresh() {
    this.loading.set(true); this.error.set(''); this.notice.set('');
    try {
      const [profile, projects, activities, registrations] = await Promise.all([
        this.api.myVolunteer(), this.api.projectNotices(), this.api.activities({ search: this.search(), sort: this.sort }), this.api.myRegistrations()
      ]);
      this.profile.set(profile); this.projects.set(projects); this.activities.set(activities); this.registrations.set(registrations);
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.loading.set(false); }
  }

  async join() {
    this.joining.set(true); this.error.set(''); this.notice.set('');
    try {
      await this.api.joinVolunteer(this.availability());
      this.auth.logout('Your volunteer account is ready. Sign in again to open the volunteer portal.');
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.joining.set(false); }
  }

  typed(value: string) { this.search.set(value); clearTimeout(this.searchTimer); this.searchTimer = setTimeout(() => this.findActivities(), 300); }
  async findActivities() {
    const search = this.search();
    try {
      const found = await this.api.activities({ search, sort: this.sort });
      if (search === this.search()) this.activities.set(found);
    } catch (error) { this.error.set(apiMessage(error)); }
  }
  /** While searching, projects without a matching activity are hidden. */
  shownProjects() { return this.search().trim() ? this.projects().filter(project => this.activitiesFor(project.id).length) : this.projects(); }
  async exportPdf() {
    this.exporting.set(true); this.error.set('');
    try { await this.api.exportMyRegistrations(); } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.exporting.set(false); }
  }
  activitiesFor(projectId: string) { return this.activities().filter(item => item.recoveryProjectId === projectId); }
  generalActivities() { return this.activities().filter(item => item.recoveryProjectId === null); }
  enrollment(activityId: number) { return this.registrations().find(item => item.activityId === activityId) ?? null; }
  remainingLabel(item: Activity) { return item.remainingPlaces === 1 ? '1 place left' : `${item.remainingPlaces} places left`; }

  async enroll(item: Activity) {
    if (item.remainingPlaces <= 0 || this.enrollment(item.id)) return;
    this.savingActivity.set(item.id); this.error.set(''); this.notice.set('');
    try {
      const saved = await this.api.enroll(item.id);
      this.notice.set(`You’re enrolled in ${saved.activityName}.`);
      await this.refresh();
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.savingActivity.set(null); }
  }

  async cancel(registration: Registration) {
    this.savingActivity.set(registration.activityId); this.error.set(''); this.notice.set('');
    try {
      await this.api.cancelMyRegistration(registration.id);
      this.notice.set(`Your enrollment in ${registration.activityName} was cancelled.`);
      await this.refresh();
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.savingActivity.set(null); }
  }

  availabilityLabel(value: Availability) { return value === 'AVAILABLE' ? 'Available' : value === 'LIMITED' ? 'Limited' : 'Unavailable'; }
}
