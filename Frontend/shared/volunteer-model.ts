export type Availability = 'AVAILABLE' | 'LIMITED' | 'UNAVAILABLE';
export interface Volunteer { id: number; name: string; email: string; availability: Availability; }
export interface VolunteerRequest { name: string; email: string; availability: Availability; }
/** recoveryProjectId is the UUID of a project in recovery-service (MS4), or null for a general activity. */
export interface Activity { id: number; recoveryProjectId: string | null; name: string; date: string; location: string; capacity: number; enrolledCount: number; remainingPlaces: number; }
export interface ActivityRequest { recoveryProjectId: string | null; name: string; date: string; location: string; capacity: number; }
export interface Registration {
  id: number; volunteerId: number; volunteerName: string; activityId: number; activityName: string;
  recoveryProjectId: string | null; activityDate: string; attended: boolean;
}
/** Fields read from recovery-service GET /projects (owned by recovery-service). */
export interface RecoveryProjectOption { id: string; name: string; status?: string; }
export interface RecoveryProjectNotice { id: string; name: string; incidentId: string | null; announcedAt: string; receivedAt: string; }

/** Project name for a UUID, falling back to a short id when recovery-service did not list it. */
export function projectName(id: string | null | undefined, projects: Pick<RecoveryProjectOption, 'id' | 'name'>[] = []): string {
  if (!id) return 'General forest activity';
  return projects.find(project => project.id === id)?.name ?? `Project ${id.slice(0, 8)}…`;
}

// ---- search, sort and PDF of the lists (same parameters for the list and its /export)
export type VolunteerListKind = 'volunteers' | 'activities' | 'registrations';
export interface VolunteerQuery { search?: string; availability?: string; sort?: string; }
export interface ActivityQuery { search?: string; recoveryProjectId?: string; sort?: string; }
export interface RegistrationQuery { search?: string; attended?: string; sort?: string; }
/** choice is the select next to the search: availability, recovery project, or attendance ('true' / 'false'). */
export interface ListFilter { search: string; choice: string; sort: string; }

export const DEFAULT_SORT: Record<VolunteerListKind, string> = { volunteers: 'name,asc', activities: 'date,asc', registrations: 'id,desc' };
export const SORT_OPTIONS: Record<VolunteerListKind, { value: string; label: string }[]> = {
  volunteers: [{ value: 'name,asc', label: 'Name A–Z' }, { value: 'name,desc', label: 'Name Z–A' }, { value: 'availability,asc', label: 'Availability' }, { value: 'id,desc', label: 'Newest' }],
  activities: [{ value: 'date,asc', label: 'Earliest date' }, { value: 'date,desc', label: 'Latest date' }, { value: 'name,asc', label: 'Name A–Z' }, { value: 'capacity,desc', label: 'Most places' }],
  registrations: [{ value: 'id,desc', label: 'Newest' }, { value: 'volunteerName,asc', label: 'Volunteer A–Z' }, { value: 'activityName,asc', label: 'Activity A–Z' }, { value: 'activityDate,asc', label: 'Activity date' }]
};
export function volunteerQuery(f: ListFilter): VolunteerQuery { return { search: f.search, availability: f.choice, sort: f.sort }; }
export function activityQuery(f: ListFilter): ActivityQuery { return { search: f.search, recoveryProjectId: f.choice, sort: f.sort }; }
export function registrationQuery(f: ListFilter): RegistrationQuery { return { search: f.search, attended: f.choice, sort: f.sort }; }
