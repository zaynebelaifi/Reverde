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
  speciesScientificName: string; observedAt: string; notes: string | null;
}
export interface ObservationRequest { forestZoneId: number; speciesId: number; observedAt: string; notes: string; }
