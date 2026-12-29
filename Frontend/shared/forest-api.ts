import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from './api';
import { gatewayUrl } from './gateway-url';
import { BiodiversityObservation, ForestJobs, ForestSpecies, ForestZone, ForestZoneRequest, ObservationRequest, Species, SpeciesRequest } from './forest-model';

@Injectable({ providedIn: 'root' })
export class ForestApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);
  private url(path: string) { return gatewayUrl(this.gateway.base(), 'forests', path); }

  zones() { return this.get<ForestZone[]>('/api/forest-zones'); }
  createZone(body: ForestZoneRequest) { return this.post<ForestZone>('/api/forest-zones', body); }
  updateZone(id: number, body: ForestZoneRequest) { return this.put<ForestZone>(`/api/forest-zones/${id}`, body); }
  deleteZone(id: number) { return this.delete(`/api/forest-zones/${id}`); }
  species() { return this.get<Species[]>('/api/species'); }
  createSpecies(body: SpeciesRequest) { return this.post<Species>('/api/species', body); }
  updateSpecies(id: number, body: SpeciesRequest) { return this.put<Species>(`/api/species/${id}`, body); }
  deleteSpecies(id: number) { return this.delete(`/api/species/${id}`); }
  zoneSpecies(zoneId: number) { return this.get<ForestSpecies[]>(`/api/forest-zones/${zoneId}/species`); }
  addSpeciesToZone(zoneId: number, speciesId: number) { return this.post<ForestSpecies>(`/api/forest-zones/${zoneId}/species`, { speciesId }); }
  observations(forestZoneId?: number) {
    const query = forestZoneId ? `?forestZoneId=${forestZoneId}` : '';
    return this.get<BiodiversityObservation[]>(`/api/biodiversity-observations${query}`);
  }
  createObservation(body: ObservationRequest) { return this.post<BiodiversityObservation>('/api/biodiversity-observations', body); }
  reviewObservation(id: number, status: 'APPROVED' | 'DENIED') {
    return this.post<BiodiversityObservation>(`/api/biodiversity-observations/${id}/review`, { status });
  }
  forestJobs() { return this.get<ForestJobs>('/api/v1/forest/admin/jobs'); }
  runForestJob(job: string) { return this.post<{ job: string; status: string; message: string }>(`/api/v1/forest/admin/jobs/${job}/run`, {}); }

  private get<T>(path: string) { return firstValueFrom(this.http.get<T>(this.url(path))); }
  private post<T>(path: string, body: unknown) { return firstValueFrom(this.http.post<T>(this.url(path), body)); }
  private put<T>(path: string, body: unknown) { return firstValueFrom(this.http.put<T>(this.url(path), body)); }
  private delete(path: string) { return firstValueFrom(this.http.delete<void>(this.url(path))); }
}

export function apiMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error as { detail?: string; title?: string; errors?: Record<string, string> } | null;
    if (body?.errors && typeof body.errors === 'object') {
      const fields = Object.entries(body.errors).map(([field, message]) => `${field}: ${message}`).join('; ');
      if (fields) return fields;
    }
    return body?.detail || body?.title || error.message || 'The request failed.';
  }
  return error instanceof Error ? error.message : 'The request failed.';
}
