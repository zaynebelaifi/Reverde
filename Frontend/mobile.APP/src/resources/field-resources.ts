import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IonButton, IonInput, IonSearchbar, IonTextarea } from '@ionic/angular';
import { AuthSession } from '../../../shared/auth-session';
import { LoginPanel } from '../../../shared/login-panel';
import { ResourceApi, ResourceError } from '../../../shared/resource-api';
import {
  Allocation, AllocationRequest, Equipment, InventoryStats, RecoveryProjectRef, conditionLabel, emptyAllocation, isAllocatable, projectLabel,
  projectsProblem, stockLevel, utilisation
} from '../../../shared/resource-model';

type Section = 'stock' | 'allocations';
type Sheet = { kind: 'equipment'; item: Equipment } | { kind: 'allocate'; item: Equipment } | { kind: 'stock'; item: Equipment } | null;

/** Field companion for equipment: check stock, allocate to a recovery project, restock, and return equipment. */
@Component({
  selector: 'app-field-resources',
  standalone: true,
  imports: [CommonModule, FormsModule, LoginPanel, IonButton, IonInput, IonSearchbar, IonTextarea],
  templateUrl: './field-resources.html',
  styleUrl: './field-resources.css'
})
export class FieldResources implements OnInit {
  private readonly api = inject(ResourceApi);
  readonly auth = inject(AuthSession);
  readonly conditionLabel = conditionLabel;
  readonly stockLevel = stockLevel;
  readonly isAllocatable = isAllocatable;

  readonly section = signal<Section>('stock');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly sheetError = signal('');
  readonly notice = signal('');
  readonly stats = signal<InventoryStats | null>(null);
  readonly items = signal<Equipment[]>([]);
  readonly active = signal<Allocation[]>([]);
  readonly sheet = signal<Sheet>(null);
  /** Projects read from recovery-service (GET /recovery/projects). */
  readonly projects = signal<RecoveryProjectRef[]>([]);
  /** Why the list is empty: not signed in, wrong role, or recovery-service down. */
  readonly projectsError = signal('');
  readonly projectName = (id: string | null) => projectLabel(id, this.projects());
  readonly utilisation = () => { const s = this.stats(); return s ? utilisation(s) : 0; };

  query = '';
  lowOnly = false;
  sort = 'name,asc';
  allocationQuery = '';
  allocationSort = 'allocatedOn,desc';
  readonly exporting = signal(false);
  allocation: AllocationRequest = emptyAllocation();
  stock = { delta: 1 as number | null, reason: '' };
  private timer?: ReturnType<typeof setTimeout>;
  private noticeTimer?: ReturnType<typeof setTimeout>;

  async ngOnInit() { if (this.auth.user()) await this.load(); }

  async load() {
    this.loading.set(true); this.error.set('');
    try {
      const [stats, items, active] = await Promise.all([
        this.api.stats(),
        this.api.equipment({ name: this.query, lowStock: this.lowOnly, size: 100, sort: this.sort }),
        this.api.allocations({ status: 'ACTIVE', search: this.allocationQuery, size: 50, sort: this.allocationSort })
      ]);
      this.stats.set(stats); this.items.set(items.content); this.active.set(active.content);
      void this.loadProjects();
    } catch (error) { this.error.set(error instanceof Error ? error.message : 'Could not load equipment.'); }
    finally { this.loading.set(false); }
  }
  private async loadProjects() {
    try { this.projects.set(await this.api.recoveryProjects()); this.projectsError.set(''); }
    catch (error) {
      this.projects.set([]);
      this.projectsError.set(projectsProblem(error instanceof ResourceError ? error.status : 0, !!this.auth.user()));
    }
  }
  search() { clearTimeout(this.timer); this.timer = setTimeout(() => this.load(), 300); }
  /** PDF of the records that match the search of the section, made by resource-service. */
  async exportPdf(list: 'equipment' | 'allocations') {
    this.exporting.set(true); this.error.set('');
    try {
      if (list === 'equipment') await this.api.exportEquipment({ name: this.query, lowStock: this.lowOnly, sort: this.sort });
      else await this.api.exportAllocations({ status: 'ACTIVE', search: this.allocationQuery, sort: this.allocationSort });
    } catch (error) { this.error.set(error instanceof Error ? error.message : 'The PDF could not be made.'); }
    finally { this.exporting.set(false); }
  }
  toggleLow() { this.lowOnly = !this.lowOnly; this.load(); }

  open(item: Equipment) { this.sheetError.set(''); this.sheet.set({ kind: 'equipment', item }); }
  startAllocation(item: Equipment) { this.allocation = { ...emptyAllocation(), equipmentId: item.id }; this.sheetError.set(''); this.sheet.set({ kind: 'allocate', item }); }
  startRestock(item: Equipment) { this.stock = { delta: Math.max(1, item.minimumStock * 2 - item.quantity), reason: '' }; this.sheetError.set(''); this.sheet.set({ kind: 'stock', item }); }
  close() { this.sheet.set(null); }

  async allocate() {
    await this.run(async () => {
      const saved = await this.api.allocate(this.allocation);
      return `${saved.quantity} × ${saved.equipmentName} allocated${saved.recoveryProjectId ? ' to ' + this.projectName(saved.recoveryProjectId) : ''}.`;
    });
  }
  async restock(item: Equipment) {
    await this.run(async () => {
      const saved = await this.api.adjustStock(item.id, { delta: this.stock.delta ?? 0, reason: this.stock.reason });
      return `${saved.name}: ${saved.quantity} units in stock.`;
    });
  }
  async giveBack(allocation: Allocation) {
    await this.run(async () => { await this.api.returnAllocation(allocation.id); return `${allocation.quantity} × ${allocation.equipmentName} returned to stock.`; });
  }
  private async run(action: () => Promise<string>) {
    this.saving.set(true); this.sheetError.set('');
    try {
      const message = await action();
      this.sheet.set(null); this.flash(message); await this.load();
    } catch (error) {
      const message = error instanceof Error ? error.message : 'The request failed.';
      if (this.sheet()) this.sheetError.set(message); else this.error.set(message);
    } finally { this.saving.set(false); }
  }
  private flash(message: string) {
    this.notice.set(message); clearTimeout(this.noticeTimer);
    this.noticeTimer = setTimeout(() => this.notice.set(''), 4000);
  }
}
