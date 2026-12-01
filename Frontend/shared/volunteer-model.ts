export type Availability = 'AVAILABLE' | 'LIMITED' | 'UNAVAILABLE';
export interface Volunteer { id: number; name: string; email: string; availability: Availability; }
export interface VolunteerRequest { name: string; email: string; availability: Availability; }
export interface Activity { id: number; recoveryProjectId: number | null; name: string; date: string; }
export interface ActivityRequest { recoveryProjectId: number | null; name: string; date: string; }
export interface Registration {
  id: number; volunteerId: number; volunteerName: string; activityId: number; activityName: string;
  recoveryProjectId: number | null; activityDate: string; attended: boolean;
}
