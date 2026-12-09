import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, firstValueFrom, timeout } from 'rxjs';
import { GatewayApi } from './api';
import { gatewayUrl } from './gateway-url';
import { AssessmentDraft, DamageAssessment, FireIncident, IncidentDraft, IncidentForestZone, IncidentStatus, incidentProblem } from './incident-model';

@Injectable({ providedIn: 'root' })
export class IncidentApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);
  private url(path: string) { return gatewayUrl(this.gateway.base(), 'incidents', path); }
  private async call<T>(request: Observable<T>): Promise<T> {
    try { return await firstValueFrom(request.pipe(timeout(15000))); }
    catch (error) { throw new Error(error instanceof HttpErrorResponse ? incidentProblem(error.status, error.error) : 'The request timed out. Please try again.'); }
  }
  incidents() { return this.call(this.http.get<FireIncident[]>(this.url('/fire-incidents'))); }
  forestZones() { return this.call(this.http.get<IncidentForestZone[]>(this.url('/api/forest-zones'))); }
  incident(id: number) { return this.call(this.http.get<FireIncident>(this.url(`/fire-incidents/${id}`))); }
  createIncident(body: IncidentDraft) { return this.call(this.http.post<FireIncident>(this.url('/fire-incidents'), body)); }
  updateIncident(id: number, body: IncidentDraft) { return this.call(this.http.put<FireIncident>(this.url(`/fire-incidents/${id}`), body)); }
  updateStatus(id: number, status: IncidentStatus) { return this.call(this.http.patch<FireIncident>(this.url(`/fire-incidents/${id}/status`), { status })); }
  deleteIncident(id: number) { return this.call(this.http.delete<void>(this.url(`/fire-incidents/${id}`))); }
  assessments() { return this.call(this.http.get<DamageAssessment[]>(this.url('/damage-assessments'))); }
  createAssessment(body: AssessmentDraft) { return this.call(this.http.post<DamageAssessment>(this.url('/damage-assessments'), { ...body, severity: body.severity.trim(), notes: body.notes.trim() || null })); }
  updateAssessment(id: number, body: AssessmentDraft) { return this.call(this.http.put<DamageAssessment>(this.url(`/damage-assessments/${id}`), { ...body, severity: body.severity.trim(), notes: body.notes.trim() || null })); }
  deleteAssessment(id: number) { return this.call(this.http.delete<void>(this.url(`/damage-assessments/${id}`))); }
}
