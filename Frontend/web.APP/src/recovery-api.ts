import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom, timeout } from 'rxjs';
import { GatewayApi } from '../../shared/api';
import { gatewayUrl } from '../../shared/gateway-url';

export interface RecoveryIncidentContext {
  id: number; status: string; forestZoneId: number; forestZoneName: string;
  fireDate: string; latitude: number; longitude: number;
}

export interface RecoveryProject {
  id: string;
  incidentId: string;
  forestZoneId: string;
  name: string;
  description: string | null;
  status: string;
  plannedStartDate: string;
  targetCompletionDate: string;
  createdAt: string;
  updatedAt: string;
}

export interface PlantingRecord {
  id: string;
  projectId: string;
  speciesId: string;
  quantity: number;
  plantedOn: string;
  latitude: number | null;
  longitude: number | null;
  notes: string | null;
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class RecoveryApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);

  incidentContext(projectId: string): Promise<RecoveryIncidentContext> {
    const url = gatewayUrl(this.gateway.base(), 'recovery', `/projects/${encodeURIComponent(projectId)}/incident-context`);
    return firstValueFrom(this.http.get<RecoveryIncidentContext>(url).pipe(timeout(15000)));
  }

  listProjects(): Promise<RecoveryProject[]> {
    const url = gatewayUrl(this.gateway.base(), 'recovery', '/projects');
    return firstValueFrom(this.http.get<RecoveryProject[]>(url).pipe(timeout(15000)));
  }

  listPlantings(projectId: string): Promise<PlantingRecord[]> {
    const url = gatewayUrl(
      this.gateway.base(),
      'recovery',
      `/projects/${encodeURIComponent(projectId)}/plantings`
    );
    return firstValueFrom(this.http.get<PlantingRecord[]>(url).pipe(timeout(15000)));
  }
}
