/**
 * Contract of resource-service (MS6), reached through the gateway prefix /resources.
 * Framework-free so that it can be unit tested with node --test.
 */
export type EquipmentCondition = 'NEW' | 'GOOD' | 'FAIR' | 'NEEDS_REPAIR' | 'OUT_OF_SERVICE';
export type AllocationStatus = 'ACTIVE' | 'RETURNED' | 'CANCELLED';

export const CONDITIONS: { value: EquipmentCondition; label: string; allocatable: boolean }[] = [
  { value: 'NEW', label: 'New', allocatable: true },
  { value: 'GOOD', label: 'Good', allocatable: true },
  { value: 'FAIR', label: 'Fair', allocatable: true },
  { value: 'NEEDS_REPAIR', label: 'Needs repair', allocatable: false },
  { value: 'OUT_OF_SERVICE', label: 'Out of service', allocatable: false }
];
export const STATUSES: AllocationStatus[] = ['ACTIVE', 'RETURNED', 'CANCELLED'];

export interface Category { id: number; name: string; description: string | null; equipmentCount: number; createdAt: string; updatedAt: string; }
export interface CategoryRequest { name: string; description: string | null; }

export interface Equipment {
  id: number; categoryId: number; categoryName: string; name: string; description: string | null;
  quantity: number; minimumStock: number; condition: EquipmentCondition; location: string | null;
  lowStock: boolean; createdAt: string; updatedAt: string;
}
export interface EquipmentRequest {
  categoryId: number | null; name: string; description: string | null; quantity: number | null;
  minimumStock: number | null; condition: EquipmentCondition; location: string | null;
}
export interface StockAdjustment { delta: number; reason: string | null; }

export interface Allocation {
  id: number; equipmentId: number; equipmentName: string; recoveryProjectId: string | null; quantity: number;
  allocatedOn: string; returnedOn: string | null; status: AllocationStatus; notes: string | null;
  createdAt: string; updatedAt: string;
}
export interface AllocationRequest {
  equipmentId: number | null; recoveryProjectId: string | null; quantity: number | null;
  allocatedOn: string | null; notes: string | null;
}
export interface AllocationUpdate { recoveryProjectId: string | null; quantity: number | null; allocatedOn: string; notes: string | null; }

/** Recovery project as returned by recovery-service: GET /recovery/projects (only the fields used here). */
export interface RecoveryProjectRef { id: string; name: string; incidentId: string | null; status: string; }

export interface CategoryStock { category: string; equipmentItems: number; availableUnits: number; }
export interface InventoryStats {
  equipmentItems: number; availableUnits: number; allocatedUnits: number; activeAllocations: number;
  lowStockItems: number; byCategory: CategoryStock[]; byCondition: Partial<Record<EquipmentCondition, number>>;
}
export interface Page<T> { content: T[]; page: { size: number; number: number; totalElements: number; totalPages: number; }; }

export interface EquipmentFilter { name?: string; categoryId?: number | null; condition?: EquipmentCondition | ''; location?: string; lowStock?: boolean; page?: number; size?: number; sort?: string; }
export interface AllocationFilter { equipmentId?: number | null; recoveryProjectId?: string | null; status?: AllocationStatus | ''; search?: string; page?: number; size?: number; sort?: string; }

export interface CategoryFilter { search?: string; sort?: string; }

/** RFC 7807 body returned by resource-service. */
export interface Problem { title?: string; detail?: string; status?: number; errors?: Record<string, string>; available?: number; requested?: number; }

/** Builds a query string, skipping empty values. */
export function toQuery(params: object): string {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === '' || value === false) continue;
    query.set(key, String(value).trim());
  }
  const text = query.toString();
  return text ? `?${text}` : '';
}

/** The PDF has every matching record, so the page of the screen is left out. */
export function exportQuery(filter: EquipmentFilter | AllocationFilter): string {
  const { page, size, ...rest } = filter;
  return toQuery(rest);
}

/** Turns an HTTP failure into one readable sentence for the user. */
export function problemMessage(status: number | undefined, body: unknown): string {
  const problem = (body && typeof body === 'object' ? body : {}) as Problem;
  if (problem.errors && Object.keys(problem.errors).length) {
    return Object.entries(problem.errors).map(([field, message]) => `${field}: ${message}`).join(' · ');
  }
  if (typeof problem.available === 'number' && typeof problem.requested === 'number') {
    return `Insufficient stock: ${problem.available} unit${problem.available === 1 ? '' : 's'} available, ${problem.requested} requested.`;
  }
  if (problem.detail) return problem.detail;
  if (status === 0) return 'Gateway unreachable. Check its address and that the stack is running.';
  if (status === 503) return 'Resource service unavailable. Start it and check Eureka.';
  if (status === 404) return 'Record not found.';
  return problem.title ?? 'The request failed. Please try again.';
}

/** Shows a recovery project by name when it is known, otherwise by the start of its UUID. */
export function projectLabel(id: string | null | undefined, projects: Pick<RecoveryProjectRef, 'id' | 'name'>[] = []): string {
  if (!id) return '—';
  return projects.find(project => project.id === id)?.name ?? `Project ${id.slice(0, 8)}…`;
}

/**
 * Why the project list could not be read from recovery-service, which accepts only signed-in officers and administrators.
 * status is the HTTP status of the failed call (0 when nothing answered).
 */
export function projectsProblem(status: number, signedIn: boolean): string {
  if (status === 401 || (status === 403 && !signedIn)) return 'Sign in as an officer or administrator to see the recovery projects.';
  if (status === 403) return 'Your account cannot see the recovery projects. An officer or administrator role is required.';
  return 'Recovery projects could not be loaded: recovery-service is not available.';
}

export function conditionLabel(condition: EquipmentCondition): string {
  return CONDITIONS.find(item => item.value === condition)?.label ?? condition;
}
export function isAllocatable(condition: EquipmentCondition): boolean {
  return CONDITIONS.some(item => item.value === condition && item.allocatable);
}
/** Share of the units that are out on allocations, in percent (0-100). */
export function utilisation(stats: Pick<InventoryStats, 'availableUnits' | 'allocatedUnits'>): number {
  const total = stats.availableUnits + stats.allocatedUnits;
  return total ? Math.round(stats.allocatedUnits * 100 / total) : 0;
}
/** Stock level relative to twice the minimum, for the gauge bars (0-100). */
export function stockLevel(item: Pick<Equipment, 'quantity' | 'minimumStock'>): number {
  const reference = Math.max(item.minimumStock * 2, 1);
  return Math.min(100, Math.round(item.quantity * 100 / reference));
}
export function today(): string {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
export function emptyEquipment(): EquipmentRequest {
  return { categoryId: null, name: '', description: '', quantity: 0, minimumStock: 0, condition: 'GOOD', location: '' };
}
export function emptyAllocation(): AllocationRequest {
  return { equipmentId: null, recoveryProjectId: null, quantity: 1, allocatedOn: today(), notes: '' };
}
/** Trims text fields and turns blanks into null before sending them. */
export function clean<T extends object>(value: T): T {
  const result: Record<string, unknown> = {};
  for (const [key, field] of Object.entries(value)) {
    const trimmed = typeof field === 'string' ? field.trim() : field;
    result[key] = trimmed === '' ? null : trimmed;
  }
  return result as T;
}
