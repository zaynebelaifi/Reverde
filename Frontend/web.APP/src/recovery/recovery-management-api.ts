import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom, timeout } from 'rxjs';
import { GatewayApi } from '../../../shared/api';
import { gatewayUrl } from '../../../shared/gateway-url';
import { PlantingRecord, RecoveryProject } from '../recovery-api';

export type ProjectStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export interface ProjectDetails {
  name: string; description: string | null; plannedStartDate: string; targetCompletionDate: string;
}
export interface ProjectCreate extends ProjectDetails { incidentId: string; forestZoneId: string; }
export interface PlantingDetails {
  speciesId: string; quantity: number; plantedOn: string; latitude: number | null;
  longitude: number | null; notes: string | null;
}
export interface InspectionRequest {
  inspectedOn: string; inspectedQuantity: number; aliveQuantity: number; deadQuantity: number; notes: string | null;
}
export interface Inspection extends InspectionRequest { id: string; inspectorId: string | null; createdAt: string; }
export interface HistoryEntry {
  id: string; action: string; previousStatus: ProjectStatus | null; newStatus: ProjectStatus | null;
  details: string | null; actorId: string | null; occurredAt: string;
}
export interface Survival {
  plantingRecords: number; plantsPlanted: number; plantsInspected: number; alivePlants: number;
  deadPlants: number; survivalRatePercent: number | null; asOf: string | null;
}
export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number; hasNext: boolean; hasPrevious: boolean; }

@Injectable({ providedIn: 'root' })
export class RecoveryManagementApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);

  private request<T>(method: string, path: string, body?: unknown): Promise<T> {
    const url = gatewayUrl(this.gateway.base(), 'recovery', path);
    return firstValueFrom(this.http.request<T>(method, url, { body }).pipe(timeout(15000)));
  }
  private project(id: string) { return `/projects/${encodeURIComponent(id)}`; }
  private planting(projectId: string, id: string) { return `${this.project(projectId)}/plantings/${encodeURIComponent(id)}`; }
  search(name: string, status: string, page: number, sortBy: string, direction: string) {
    const query = new URLSearchParams({ page: String(page), size: '10', sortBy, direction });
    if (name.trim()) query.set('name', name.trim());
    if (status) query.set('status', status);
    return this.request<Page<RecoveryProject>>('GET', `/projects/search?${query}`);
  }
  createProject(body: ProjectCreate) { return this.request<RecoveryProject>('POST', '/projects', body); }
  updateProject(id: string, body: ProjectDetails) { return this.request<RecoveryProject>('PUT', this.project(id), body); }
  repairIncidentReference(id: string, incidentId: string, forestZoneId: string) {
    return this.request<RecoveryProject>('PATCH', this.project(id) + '/incident-reference', { incidentId, forestZoneId });
  }
  deleteProject(id: string) { return this.request<void>('DELETE', this.project(id)); }
  status(id: string, status: ProjectStatus, reason: string | null) {
    return this.request<RecoveryProject>('PATCH', `${this.project(id)}/status`, { status, reason });
  }
  plantings(id: string) { return this.request<PlantingRecord[]>('GET', `${this.project(id)}/plantings`); }
  addPlanting(id: string, body: PlantingDetails) { return this.request<PlantingRecord>('POST', `${this.project(id)}/plantings`, body); }
  updatePlanting(projectId: string, id: string, body: PlantingDetails) { return this.request<PlantingRecord>('PUT', this.planting(projectId, id), body); }
  deletePlanting(projectId: string, id: string) { return this.request<void>('DELETE', this.planting(projectId, id)); }
  inspections(projectId: string, id: string) { return this.request<Inspection[]>('GET', `${this.planting(projectId, id)}/inspections`); }
  inspect(projectId: string, id: string, body: InspectionRequest) { return this.request<Inspection>('POST', `${this.planting(projectId, id)}/inspections`, body); }
  history(id: string) { return this.request<HistoryEntry[]>('GET', `${this.project(id)}/history`); }
  survival(id: string) { return this.request<Survival>('GET', `${this.project(id)}/planting-survival`); }
  assessments(id: string) { return this.request<unknown[]>('GET', `${this.project(id)}/damage-assessments`); }
}
