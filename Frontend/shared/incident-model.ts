export type IncidentStatus = 'REPORTED' | 'VERIFIED' | 'CLOSED';
export interface IncidentForestZone {
  id: number; name: string; governorate: string; latitude: number | null; longitude: number | null;
}
export interface FireIncident {
  id: number; forestZoneId: number; fireDate: string; latitude: number; longitude: number; status: IncidentStatus;
}
export interface DamageAssessment {
  id: number; incidentId: number; burnedAreaHa: number; severity: string; notes: string | null;
}
export interface IncidentDraft { forestZoneId: number | null; fireDate: string; latitude: number | null; longitude: number | null; }
export interface AssessmentDraft { incidentId: number | null; burnedAreaHa: number | null; severity: string; notes: string; }
export interface IncidentFilter { query: string; status: IncidentStatus | ''; from: string; to: string; sort: 'newest' | 'oldest'; }
export const INCIDENT_STATUSES: IncidentStatus[] = ['REPORTED', 'VERIFIED', 'CLOSED'];
export function localToday(): string {
  const date = new Date();
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
export function newIncident(): IncidentDraft { return { forestZoneId: null, fireDate: localToday(), latitude: null, longitude: null }; }
export function newAssessment(incidentId: number | null = null): AssessmentDraft { return { incidentId, burnedAreaHa: null, severity: 'LOW', notes: '' }; }
export function nextStatus(status: IncidentStatus): IncidentStatus | null { return status === 'REPORTED' ? 'VERIFIED' : status === 'VERIFIED' ? 'CLOSED' : null; }
export function statusLabel(status: IncidentStatus): string { return status.charAt(0) + status.slice(1).toLowerCase(); }
export function filterIncidents(items: FireIncident[], filter: IncidentFilter): FireIncident[] {
  const query = filter.query.trim().toLowerCase().replace(/^#/, '');
  return items.filter(item => (!query || `${item.id} ${item.forestZoneId}`.includes(query)) &&
    (!filter.status || item.status === filter.status) && (!filter.from || item.fireDate >= filter.from) &&
    (!filter.to || item.fireDate <= filter.to))
    .sort((a, b) => (filter.sort === 'newest' ? -1 : 1) * (a.fireDate.localeCompare(b.fireDate) || a.id - b.id));
}
export function incidentValidation(value: IncidentDraft, today = localToday()): string {
  if (!Number.isSafeInteger(value.forestZoneId) || (value.forestZoneId ?? 0) <= 0) return 'Choose a forest zone.';
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value.fireDate) || !Number.isFinite(Date.parse(value.fireDate)) ||
    new Date(value.fireDate).toISOString().slice(0, 10) !== value.fireDate || value.fireDate > today) return 'Choose a valid fire date, today or earlier.';
  if (value.latitude === null || !Number.isFinite(value.latitude) || value.latitude < -90 || value.latitude > 90) return 'Latitude must be between −90 and 90.';
  if (value.longitude === null || !Number.isFinite(value.longitude) || value.longitude < -180 || value.longitude > 180) return 'Longitude must be between −180 and 180.';
  return '';
}
export function assessmentValidation(value: AssessmentDraft): string {
  if (!Number.isSafeInteger(value.incidentId) || (value.incidentId ?? 0) <= 0) return 'Choose an incident for this assessment.';
  if (value.burnedAreaHa === null || !Number.isFinite(value.burnedAreaHa) || value.burnedAreaHa < 0) return 'Burned area must be zero or greater.';
  if (!value.severity.trim() || value.severity.trim().length > 255) return 'Enter a severity of at most 255 characters.';
  if (value.notes.length > 4000) return 'Notes cannot exceed 4,000 characters.';
  return '';
}
export function incidentProblem(status: number, value: unknown): string {
  const problem = value && typeof value === 'object' ? value as Record<string, unknown> : {};
  if (problem['errors'] && typeof problem['errors'] === 'object') return Object.values(problem['errors']).join(' · ');
  if (typeof problem['detail'] === 'string') return problem['detail'];
  if (typeof problem['message'] === 'string' && problem['message']) return problem['message'];
  if (status === 0) return 'Cannot reach the gateway. Check your connection and try again.';
  if (status === 503) return 'The incident service is unavailable. Start it and check its Eureka registration.';
  if (status === 409) return 'This action conflicts with the current record. Refresh the page and check its status or linked assessments.';
  if (status === 404) return 'This record no longer exists. Refresh to see the latest data.';
  if (status === 400) return 'Check the form values and try again.';
  return 'The request failed. Please try again.';
}
