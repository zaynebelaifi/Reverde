import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, catchError, firstValueFrom, from, timeout } from 'rxjs';
import { GatewayApi } from './api';
import { gatewayUrl } from './gateway-url';
import { savePdf, withJsonError } from './pdf-download';
import {
  Allocation, AllocationFilter, AllocationRequest, AllocationUpdate, Category, CategoryFilter, CategoryRequest, Equipment,
  EquipmentFilter, EquipmentRequest, InventoryStats, Page, RecoveryProjectRef, StockAdjustment, clean, exportQuery, problemMessage, toQuery
} from './resource-model';

/** Thrown for every failed call; message is ready to display. */
export class ResourceError extends Error {
  readonly status: number;
  constructor(status: number, message: string) { super(message); this.status = status; }
}

/** Equipment & resources API (resource-service), always called through the gateway. */
@Injectable({ providedIn: 'root' })
export class ResourceApi {
  private readonly http = inject(HttpClient);
  private readonly gateway = inject(GatewayApi);

  private url(path: string): string { return gatewayUrl(this.gateway.base(), 'resources', path); }

  private async call<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request.pipe(timeout(15000)));
    } catch (error) {
      if (error instanceof HttpErrorResponse) throw new ResourceError(error.status, problemMessage(error.status, error.error));
      throw new ResourceError(0, 'The request timed out. Check the gateway and resource-service.');
    }
  }

  stats() { return this.call(this.http.get<InventoryStats>(this.url('/api/equipment/stats'))); }
  lowStock() { return this.call(this.http.get<Equipment[]>(this.url('/api/equipment/low-stock'))); }

  categories(filter: CategoryFilter = {}) { return this.call(this.http.get<Category[]>(this.url('/api/resource-categories' + toQuery(filter)))); }
  createCategory(body: CategoryRequest) { return this.call(this.http.post<Category>(this.url('/api/resource-categories'), clean(body))); }
  updateCategory(id: number, body: CategoryRequest) { return this.call(this.http.put<Category>(this.url(`/api/resource-categories/${id}`), clean(body))); }
  deleteCategory(id: number) { return this.call(this.http.delete<void>(this.url(`/api/resource-categories/${id}`))); }

  equipment(filter: EquipmentFilter = {}) { return this.call(this.http.get<Page<Equipment>>(this.url('/api/equipment' + toQuery(filter)))); }
  equipmentById(id: number) { return this.call(this.http.get<Equipment>(this.url(`/api/equipment/${id}`))); }
  createEquipment(body: EquipmentRequest) { return this.call(this.http.post<Equipment>(this.url('/api/equipment'), clean(body))); }
  updateEquipment(id: number, body: EquipmentRequest) { return this.call(this.http.put<Equipment>(this.url(`/api/equipment/${id}`), clean(body))); }
  deleteEquipment(id: number) { return this.call(this.http.delete<void>(this.url(`/api/equipment/${id}`))); }
  adjustStock(id: number, body: StockAdjustment) { return this.call(this.http.patch<Equipment>(this.url(`/api/equipment/${id}/stock`), clean(body))); }
  equipmentHistory(id: number) { return this.call(this.http.get<Page<Allocation>>(this.url(`/api/equipment/${id}/allocations?size=50`))); }

  allocations(filter: AllocationFilter = {}) { return this.call(this.http.get<Page<Allocation>>(this.url('/api/resource-allocations' + toQuery(filter)))); }
  allocate(body: AllocationRequest) { return this.call(this.http.post<Allocation>(this.url('/api/resource-allocations'), clean(body))); }
  updateAllocation(id: number, body: AllocationUpdate) { return this.call(this.http.put<Allocation>(this.url(`/api/resource-allocations/${id}`), clean(body))); }
  returnAllocation(id: number) { return this.call(this.http.post<Allocation>(this.url(`/api/resource-allocations/${id}/return`), null)); }
  cancelAllocation(id: number) { return this.call(this.http.post<Allocation>(this.url(`/api/resource-allocations/${id}/cancel`), null)); }
  deleteAllocation(id: number) { return this.call(this.http.delete<void>(this.url(`/api/resource-allocations/${id}`))); }

  exportEquipment(filter: EquipmentFilter = {}) { return this.pdf('/api/equipment/export' + exportQuery(filter), 'equipment.pdf'); }
  exportAllocations(filter: AllocationFilter = {}) { return this.pdf('/api/resource-allocations/export' + exportQuery(filter), 'allocations.pdf'); }
  exportCategories(filter: CategoryFilter = {}) { return this.pdf('/api/resource-categories/export' + toQuery(filter), 'categories.pdf'); }
  private async pdf(path: string, name: string) {
    const file = this.http.get(this.url(path), { responseType: 'blob' }).pipe(catchError(error => from(withJsonError(error).then(e => { throw e; }))));
    savePdf(await this.call(file as Observable<Blob>), name);
  }

  /** Recovery projects, read synchronously from recovery-service's own endpoint (GET /recovery/projects). */
  recoveryProjects() { return this.call(this.http.get<RecoveryProjectRef[]>(gatewayUrl(this.gateway.base(), 'recovery', '/projects'))); }
}
