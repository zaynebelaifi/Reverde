import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from './api';
import { gatewayUrl } from './gateway-url';
import { Activity, ActivityRequest, Availability, RecoveryProjectNotice, RecoveryProjectOption, Registration, Volunteer, VolunteerRequest } from './volunteer-model';
import { apiMessage } from './forest-api';

@Injectable({ providedIn: 'root' })
export class VolunteerApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);
  private url(path: string) { return gatewayUrl(this.gateway.base(), 'volunteers', path); }
  volunteers() { return this.get<Volunteer[]>('/api/volunteers'); }
  myVolunteer() { return this.get<Volunteer>('/api/volunteers/me'); }
  joinVolunteer(availability: Availability) { return this.post<Volunteer>('/api/volunteers/me', { availability }); }
  createVolunteer(body: VolunteerRequest) { return this.post<Volunteer>('/api/volunteers', body); }
  updateVolunteer(id: number, body: VolunteerRequest) { return firstValueFrom(this.http.put<Volunteer>(this.url(`/api/volunteers/${id}`), body)); }
  deleteVolunteer(id: number) { return firstValueFrom(this.http.delete<void>(this.url(`/api/volunteers/${id}`))); }
  activities() { return this.get<Activity[]>('/api/activities'); }
  createActivity(body: ActivityRequest) { return this.post<Activity>('/api/activities', body); }
  updateActivity(id: number, body: ActivityRequest) { return firstValueFrom(this.http.put<Activity>(this.url(`/api/activities/${id}`), body)); }
  deleteActivity(id: number) { return firstValueFrom(this.http.delete<void>(this.url(`/api/activities/${id}`))); }
  registrations() { return this.get<Registration[]>('/api/registrations'); }
  myRegistrations() { return this.get<Registration[]>('/api/registrations/me'); }
  register(volunteerId: number, activityId: number) { return this.post<Registration>('/api/registrations', { volunteerId, activityId }); }
  attendance(id: number, attended: boolean) { return firstValueFrom(this.http.put<Registration>(this.url(`/api/registrations/${id}`), { attended })); }
  cancelRegistration(id: number) { return firstValueFrom(this.http.delete<void>(this.url(`/api/registrations/${id}`))); }
  cancelMyRegistration(id: number) { return firstValueFrom(this.http.delete<void>(this.url(`/api/registrations/me/${id}`))); }
  enroll(activityId: number) { return this.post<Registration>('/api/registrations/me', { activityId }); }
  projectNotices() { return this.get<RecoveryProjectNotice[]>('/api/recovery-projects'); }
  /** Projects come from recovery-service itself (GET /projects through the gateway), the same API volunteer-service checks against. */
  recoveryProjects() { return firstValueFrom(this.http.get<RecoveryProjectOption[]>(gatewayUrl(this.gateway.base(), 'recovery', '/projects'))); }
  private get<T>(path: string) { return firstValueFrom(this.http.get<T>(this.url(path))); }
  private post<T>(path: string, body: unknown) { return firstValueFrom(this.http.post<T>(this.url(path), body)); }
}

export { apiMessage };
