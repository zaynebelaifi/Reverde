import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthSession } from '../../../shared/auth-session';
import { LoginPanel } from '../../../shared/login-panel';
import { ResourceApi, ResourceError } from '../../../shared/resource-api';
import {
  Allocation, AllocationRequest, AllocationStatus, AllocationUpdate, CONDITIONS, Category, CategoryRequest, Equipment,
  EquipmentCondition, EquipmentRequest, InventoryStats, Page, RecoveryProjectRef, STATUSES, conditionLabel, emptyAllocation, emptyEquipment,
  isAllocatable, projectLabel, projectsProblem, stockLevel, utilisation
} from '../../../shared/resource-model';

type Tab = 'dashboard' | 'equipment' | 'allocations' | 'categories';
type Dialog =
  | { kind: 'equipment'; id: number | null }
  | { kind: 'stock'; item: Equipment }
  | { kind: 'history'; item: Equipment }
  | { kind: 'allocate' }
  | { kind: 'edit-allocation'; allocation: Allocation }
  | { kind: 'category'; id: number | null }
  | { kind: 'confirm'; title: string; message: string; action: string; run: () => Promise<unknown> };
interface Toast { id: number; tone: 'success' | 'error'; text: string; }

/** Equipment & resources workspace (MS6): dashboard, inventory, allocations and categories. */
@Component({
  selector: 'app-resource-workspace',
  standalone: true,
  imports: [CommonModule, FormsModule, LoginPanel],
  templateUrl: './resource-workspace.html',
  styleUrl: './resource-workspace.css'
})
export class ResourceWorkspace implements OnInit {
  private readonly api = inject(ResourceApi);
  readonly auth = inject(AuthSession);
  readonly conditions = CONDITIONS;
  readonly statuses = STATUSES;
  readonly conditionLabel = conditionLabel;
  readonly stockLevel = stockLevel;
  readonly isAllocatable = isAllocatable;
  readonly tabs: { id: Tab; label: string }[] = [
    { id: 'dashboard', label: 'Dashboard' }, { id: 'equipment', label: 'Equipment' },
    { id: 'allocations', label: 'Allocations' }, { id: 'categories', label: 'Categories' }
  ];

  readonly tab = signal<Tab>('dashboard');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly loadError = signal('');
  readonly formError = signal('');
  readonly toasts = signal<Toast[]>([]);
  readonly dialog = signal<Dialog | null>(null);

  readonly stats = signal<InventoryStats | null>(null);
  readonly lowStock = signal<Equipment[]>([]);
  readonly categories = signal<Category[]>([]);
  /** The Categories tab after search and sort; categories() keeps them all for the selects. */
  readonly shownCategories = signal<Category[]>([]);
  readonly exporting = signal(false);
  readonly equipmentPage = signal<Page<Equipment> | null>(null);
  readonly allocationPage = signal<Page<Allocation> | null>(null);
  readonly history = signal<Allocation[]>([]);
  readonly allocatable = signal<Equipment[]>([]);
  /** Projects read from recovery-service (GET /recovery/projects), used to pick and to name projects. */
  readonly projects = signal<RecoveryProjectRef[]>([]);
  /** Why the list is empty: not signed in, wrong role, or recovery-service down. */
  readonly projectsError = signal('');
  readonly projectName = (id: string | null) => projectLabel(id, this.projects());

  readonly utilisation = computed(() => { const s = this.stats(); return s ? utilisation(s) : 0; });
  readonly maxCategoryUnits = computed(() => Math.max(1, ...(this.stats()?.byCategory ?? []).map(c => c.availableUnits)));
  readonly conditionTotal = computed(() => Object.values(this.stats()?.byCondition ?? {}).reduce((sum, n) => sum + (n ?? 0), 0) || 1);
  readonly selectedForAllocation = computed(() => this.allocatable().find(e => e.id === this.allocationForm.equipmentId) ?? null);

  equipmentFilter = { name: '', categoryId: null as number | null, condition: '' as EquipmentCondition | '', location: '', lowStock: false, page: 0, size: 8, sort: 'name,asc' };
  allocationFilter = { status: '' as AllocationStatus | '', recoveryProjectId: null as string | null, equipmentId: null as number | null, search: '', page: 0, size: 8, sort: 'id,desc' };
  categoryFilter = { search: '', sort: 'name,asc' };
  equipmentForm: EquipmentRequest = emptyEquipment();
  categoryForm: CategoryRequest = { name: '', description: '' };
  stockForm = { delta: 1 as number | null, reason: '' };
  allocationForm: AllocationRequest = emptyAllocation();
  allocationEdit: AllocationUpdate = { recoveryProjectId: null, quantity: 1, allocatedOn: '', notes: '' };
  private searchTimer?: ReturnType<typeof setTimeout>;
  private toastId = 0;

  async ngOnInit() { if (this.auth.user()) await this.refresh(); }

  async open(tab: Tab) { this.tab.set(tab); await this.refresh(); }

  /** Reloads what the current tab shows. */
  async refresh() {
    this.loading.set(true); this.loadError.set('');
    try {
      const categories = this.api.categories().then(list => this.categories.set(list));
      switch (this.tab()) {
        case 'dashboard': await Promise.all([categories, this.loadDashboard()]); break;
        case 'equipment': await Promise.all([categories, this.loadEquipment()]); break;
        case 'allocations': await Promise.all([categories, this.loadAllocations(), this.loadAllocatable(), this.loadProjects()]); break;
        case 'categories': await Promise.all([categories, this.loadCategories()]); break;
      }
    } catch (error) { this.loadError.set(this.message(error)); }
    finally { this.loading.set(false); }
  }
  private async loadDashboard() {
    const [stats, low] = await Promise.all([this.api.stats(), this.api.lowStock()]);
    this.stats.set(stats); this.lowStock.set(low);
  }
  private async loadCategories() { this.shownCategories.set(await this.api.categories(this.categoryFilter)); }
  private async loadEquipment() { this.equipmentPage.set(await this.api.equipment(this.equipmentFilter)); }
  private async loadAllocations() { this.allocationPage.set(await this.api.allocations(this.allocationFilter)); }
  /** Optional: the list only helps to choose; a pasted project UUID still works if it is empty. */
  private async loadProjects() {
    try { this.projects.set(await this.api.recoveryProjects()); this.projectsError.set(''); }
    catch (error) {
      this.projects.set([]);
      this.projectsError.set(projectsProblem(error instanceof ResourceError ? error.status : 0, !!this.auth.user()));
    }
  }
  private async loadAllocatable() {
    const page = await this.api.equipment({ size: 200, sort: 'name,asc' });
    this.allocatable.set(page.content.filter(item => isAllocatable(item.condition) && item.quantity > 0));
  }

  // ---- filters and paging
  searchEquipment() { clearTimeout(this.searchTimer); this.searchTimer = setTimeout(() => this.applyEquipmentFilter(), 300); }
  searchAllocations() { clearTimeout(this.searchTimer); this.searchTimer = setTimeout(() => this.applyAllocationFilter(), 300); }
  searchCategories() { clearTimeout(this.searchTimer); this.searchTimer = setTimeout(() => this.refresh(), 300); }
  /** PDF of every record that matches the filters of the tab, made by resource-service. */
  async exportPdf(list: 'equipment' | 'allocations' | 'categories') {
    this.exporting.set(true);
    try {
      if (list === 'equipment') await this.api.exportEquipment(this.equipmentFilter);
      else if (list === 'allocations') await this.api.exportAllocations(this.allocationFilter);
      else await this.api.exportCategories(this.categoryFilter);
    } catch (error) { this.toast('error', this.message(error)); }
    finally { this.exporting.set(false); }
  }
  applyEquipmentFilter() { this.equipmentFilter.page = 0; this.refresh(); }
  resetEquipmentFilter() { this.equipmentFilter = { ...this.equipmentFilter, name: '', categoryId: null, condition: '', location: '', lowStock: false, page: 0 }; this.refresh(); }
  applyAllocationFilter() { this.allocationFilter.page = 0; this.refresh(); }
  resetAllocationFilter() { this.allocationFilter = { ...this.allocationFilter, status: '', recoveryProjectId: null, equipmentId: null, search: '', page: 0 }; this.refresh(); }
  equipmentPageTo(page: number) { this.equipmentFilter.page = page; this.refresh(); }
  allocationPageTo(page: number) { this.allocationFilter.page = page; this.refresh(); }
  showLowStock() { this.equipmentFilter = { ...this.equipmentFilter, name: '', categoryId: null, condition: '', location: '', lowStock: true, page: 0 }; this.open('equipment'); }
  showCategory(category: Category) { this.equipmentFilter = { ...this.equipmentFilter, name: '', categoryId: category.id, condition: '', location: '', lowStock: false, page: 0 }; this.open('equipment'); }

  // ---- dialogs
  close() { this.dialog.set(null); this.formError.set(''); }
  newEquipment() { this.equipmentForm = emptyEquipment(); this.equipmentForm.categoryId = this.categories()[0]?.id ?? null; this.openDialog({ kind: 'equipment', id: null }); }
  editEquipment(item: Equipment) {
    this.equipmentForm = { categoryId: item.categoryId, name: item.name, description: item.description ?? '', quantity: item.quantity, minimumStock: item.minimumStock, condition: item.condition, location: item.location ?? '' };
    this.openDialog({ kind: 'equipment', id: item.id });
  }
  adjust(item: Equipment, delta = 1) { this.stockForm = { delta, reason: '' }; this.openDialog({ kind: 'stock', item }); }
  async showHistory(item: Equipment) {
    this.history.set([]); this.openDialog({ kind: 'history', item });
    try { this.history.set((await this.api.equipmentHistory(item.id)).content); } catch (error) { this.formError.set(this.message(error)); }
  }
  async newAllocation(item?: Equipment) {
    if (!this.allocatable().length || item) await this.loadAllocatable().catch(error => this.toast('error', this.message(error)));
    await this.loadProjects();
    this.allocationForm = emptyAllocation();
    this.allocationForm.equipmentId = item && this.allocatable().some(e => e.id === item.id) ? item.id : this.allocatable()[0]?.id ?? null;
    this.openDialog({ kind: 'allocate' });
  }
  editAllocation(allocation: Allocation) {
    this.allocationEdit = { recoveryProjectId: allocation.recoveryProjectId, quantity: allocation.quantity, allocatedOn: allocation.allocatedOn, notes: allocation.notes ?? '' };
    this.openDialog({ kind: 'edit-allocation', allocation });
  }
  newCategory() { this.categoryForm = { name: '', description: '' }; this.openDialog({ kind: 'category', id: null }); }
  editCategory(category: Category) { this.categoryForm = { name: category.name, description: category.description ?? '' }; this.openDialog({ kind: 'category', id: category.id }); }
  private openDialog(dialog: Dialog) { this.formError.set(''); this.dialog.set(dialog); }

  // ---- mutations
  saveEquipment(id: number | null) {
    return this.submit(id === null ? this.api.createEquipment(this.equipmentForm) : this.api.updateEquipment(id, this.equipmentForm),
      saved => `${saved.name} ${id === null ? 'added to the inventory' : 'updated'}.`);
  }
  saveStock(item: Equipment) {
    return this.submit(this.api.adjustStock(item.id, { delta: this.stockForm.delta ?? 0, reason: this.stockForm.reason }),
      saved => `${saved.name}: stock is now ${saved.quantity} unit${saved.quantity === 1 ? '' : 's'}.`);
  }
  saveAllocation() {
    return this.submit(this.api.allocate(this.allocationForm),
      saved => `${saved.quantity} × ${saved.equipmentName} allocated${saved.recoveryProjectId ? ' to ' + this.projectName(saved.recoveryProjectId) : ''}.`);
  }
  saveAllocationEdit(allocation: Allocation) {
    return this.submit(this.api.updateAllocation(allocation.id, this.allocationEdit), saved => `Allocation #${saved.id} updated.`);
  }
  saveCategory(id: number | null) {
    return this.submit(id === null ? this.api.createCategory(this.categoryForm) : this.api.updateCategory(id, this.categoryForm),
      saved => `Category ${saved.name} ${id === null ? 'created' : 'updated'}.`);
  }
  returnAllocation(allocation: Allocation) {
    this.confirm('Mark as returned', `${allocation.quantity} × ${allocation.equipmentName} will go back to stock.`, 'Mark returned',
      () => this.api.returnAllocation(allocation.id), `Allocation #${allocation.id} returned, stock released.`);
  }
  cancelAllocation(allocation: Allocation) {
    this.confirm('Cancel allocation', `Allocation #${allocation.id} will be cancelled and its ${allocation.quantity} unit(s) released.`, 'Cancel allocation',
      () => this.api.cancelAllocation(allocation.id), `Allocation #${allocation.id} cancelled.`);
  }
  deleteAllocation(allocation: Allocation) {
    this.confirm('Delete allocation', `Allocation #${allocation.id} will be permanently removed from the history.`, 'Delete',
      () => this.api.deleteAllocation(allocation.id), `Allocation #${allocation.id} deleted.`);
  }
  deleteEquipment(item: Equipment) {
    this.confirm('Delete equipment', `${item.name} will be permanently removed from the inventory. Equipment with allocation history cannot be deleted.`, 'Delete',
      () => this.api.deleteEquipment(item.id), `${item.name} deleted.`);
  }
  deleteCategory(category: Category) {
    this.confirm('Delete category', `${category.name} will be permanently removed. Only empty categories can be deleted.`, 'Delete',
      () => this.api.deleteCategory(category.id), `Category ${category.name} deleted.`);
  }
  async runConfirmed(run: () => Promise<unknown>, success: string) {
    await this.submit(run(), () => success);
  }
  private confirm(title: string, message: string, action: string, run: () => Promise<unknown>, success: string) {
    this.openDialog({ kind: 'confirm', title, message, action, run: () => this.runConfirmed(run, success) });
  }
  async confirmNow(dialog: Dialog) { if (dialog.kind === 'confirm') await dialog.run(); }

  private async submit<T>(request: Promise<T>, success: (saved: T) => string) {
    this.saving.set(true); this.formError.set('');
    try {
      const saved = await request;
      this.dialog.set(null);
      this.toast('success', success(saved));
      await this.refresh();
    } catch (error) {
      this.formError.set(this.message(error));
    } finally { this.saving.set(false); }
  }

  toast(tone: Toast['tone'], text: string) {
    const id = ++this.toastId;
    this.toasts.update(list => [...list, { id, tone, text }]);
    setTimeout(() => this.toasts.update(list => list.filter(t => t.id !== id)), 4500);
  }
  dismiss(id: number) { this.toasts.update(list => list.filter(t => t.id !== id)); }
  private message(error: unknown) { return error instanceof ResourceError || error instanceof Error ? error.message : 'Unexpected error.'; }

  conditionShare(condition: EquipmentCondition) { return Math.round((this.stats()?.byCondition[condition] ?? 0) * 100 / this.conditionTotal()); }
  dialogTitle(d: Dialog): string {
    switch (d.kind) {
      case 'equipment': return d.id === null ? 'Add equipment' : 'Edit equipment';
      case 'stock': return 'Adjust stock';
      case 'history': return 'Allocation history';
      case 'allocate': return 'Allocate equipment';
      case 'edit-allocation': return 'Edit allocation';
      case 'category': return d.id === null ? 'New category' : 'Edit category';
      case 'confirm': return d.title;
    }
  }
  pages(page: Page<unknown> | null) { return Array.from({ length: page?.page.totalPages ?? 0 }, (_, i) => i); }
}
