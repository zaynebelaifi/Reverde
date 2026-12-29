export interface ForestZone {
  id: number; name: string; governorate: string; latitude: number | null; longitude: number | null;
}
export interface ForestZoneRequest { name: string; governorate: string; latitude: number | null; longitude: number | null; }
export interface Species {
  id: number; commonName: string; scientificName: string; type: string;
}
export interface SpeciesRequest { commonName: string; scientificName: string; type: string; }
export interface ForestSpecies { id: number; forestZoneId: number; speciesId: number; commonName: string; scientificName: string; type: string; }
export interface BiodiversityObservation {
  id: number; forestZoneId: number; forestZoneName: string; speciesId: number; speciesCommonName: string;
  speciesScientificName: string; observedAt: string; notes: string | null; submittedBy: string | null;
  reviewStatus: 'PENDING' | 'APPROVED' | 'DENIED';
}
export interface ObservationRequest { forestZoneId: number; speciesId: number; observedAt: string; notes: string; }

export interface ForestJobDetail {
  name: string; schedule: string; enabled: boolean; running?: boolean; available?: boolean; message?: string;
}
export interface ForestJobRun {
  job: string; started_at: string; finished_at: string | null; status: string;
  rows_read: number; rows_inserted: number; rows_updated: number; error: string | null;
}
export interface ForestJobs {
  jobs: string[]; jobDetails: ForestJobDetail[]; latestRuns: ForestJobRun[];
}
