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
