import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { PlantingRecord, RecoveryApi, RecoveryIncidentContext, RecoveryProject } from '../recovery-api';
import { HistoryEntry, Inspection, Page, PlantingDetails, ProjectCreate, ProjectStatus, RecoveryManagementApi, Survival } from './recovery-management-api';
import { RecoveryLinks } from './recovery-links';
import { RecoveryCommunication } from './recovery-communication';
import { RecoveryObservations } from './recovery-observations';
import { IncidentApi } from '../../../shared/incident-api';
import { FireIncident, IncidentForestZone } from '../../../shared/incident-model';
import { ForestApi } from '../../../shared/forest-api';
import { Species, ForestSpecies } from '../../../shared/forest-model';
import { AuthSession } from '../../../shared/auth-session';
import { DamageAssessment } from '../../../shared/incident-model';

type Dialog = 'new-project' | 'edit-project' | 'repair-reference' | 'status' | 'delete-project' | 'new-planting' | 'edit-planting' | 'delete-planting' | 'inspections';
type Tab = 'plantings' | 'history' | 'incident' | 'coordination' | 'observations';
const transitions: Record<ProjectStatus, ProjectStatus[]> = {
  PLANNED: ['IN_PROGRESS', 'CANCELLED'], IN_PROGRESS: ['COMPLETED', 'CANCELLED'], COMPLETED: [], CANCELLED: []
};
const today = () => { const date = new Date(); return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`; };
const emptyProject = (): ProjectCreate => ({ name: '', description: '', incidentId: '', forestZoneId: '', plannedStartDate: '', targetCompletionDate: '' });
const emptyPlanting = (): PlantingDetails => ({ speciesId: '', quantity: 1, plantedOn: '', latitude: null, longitude: null, notes: '' });

@Component({
  selector: 'app-recovery-workspace', standalone: true, imports: [CommonModule, FormsModule, RecoveryLinks, RecoveryCommunication, RecoveryObservations],
  templateUrl: './recovery-workspace.html', styleUrl: './recovery-workspace.css',
  host: { '(document:keydown.escape)': 'closeDialog()' }
})
export class RecoveryWorkspace implements OnInit {
  get currentDate() { return today(); }
  private readonly api = inject(RecoveryManagementApi);
  private readonly readApi = inject(RecoveryApi);
  private readonly incidentApi = inject(IncidentApi);
  private readonly forestApi = inject(ForestApi);
  readonly auth = inject(AuthSession);
  readonly incidents = signal<FireIncident[]>([]);
  readonly incidentPreview = signal<FireIncident | null>(null);
  readonly zones = signal<IncidentForestZone[]>([]);
  readonly species = signal<Species[]>([]);
  readonly zoneSpecies = signal<ForestSpecies[]>([]);
  readonly incidentChoicesState = signal('idle');
  readonly speciesChoicesState = signal('idle');
  private speciesVersion = 0;
  readonly speciesOptions = computed(() => {
    const local = this.zoneSpecies().map(s => ({ id: s.speciesId, commonName: s.commonName, scientificName: s.scientificName, type: s.type }));
    const all = this.species();
    return [...local, ...all.filter(s => !local.some(z => z.id === s.id))];
  });
  readonly pageInsights = computed(() => {
    const projects = this.page()?.content ?? [], date = today();
    return {
      active: projects.filter(p => p.status === 'IN_PROGRESS').length,
      overdue: projects.filter(p => !['COMPLETED', 'CANCELLED'].includes(p.status) && p.targetCompletionDate < date).length,
      planned: projects.filter(p => p.status === 'PLANNED').length
    };
  });
  zoneName(id: number | string) { return this.zones().find(z => String(z.id) === String(id))?.name ?? 'Forest zone ' + id; }
  hasValidReferences(project: RecoveryProject) {
    const valid = (value: string) => /^[1-9][0-9]*$/.test(value?.trim() ?? '') && Number.isSafeInteger(Number(value));
    return valid(project.incidentId) && valid(project.forestZoneId);
  }
  speciesName(id: string) { return this.speciesOptions().find(s => String(s.id) === id)?.commonName ?? 'Species ' + id; }
  async loadIncidentChoices() {
    this.incidentChoicesState.set('loading');
    try {
      const [incidents, zones] = await Promise.all([
        this.incidentApi.incidents(),
        this.incidentApi.forestZones().catch(() => [] as IncidentForestZone[])
      ]);
      this.incidents.set(incidents.filter(i => i.status === 'VERIFIED')); this.zones.set(zones);
      this.incidentChoicesState.set('ready');
    } catch { this.incidentChoicesState.set('error'); }
  }
  chooseIncident(id: string) {
    const incident = this.incidents().find(i => String(i.id) === id);
    this.projectForm.incidentId = id;
    this.projectForm.forestZoneId = incident ? String(incident.forestZoneId) : '';
  }
  async loadSpeciesChoices() {
    const version = ++this.speciesVersion;
    this.speciesChoicesState.set('loading');
    const zone = Number(this.selected()?.forestZoneId);
    try {
      const [all, local] = await Promise.all([
        this.forestApi.species(),
        zone ? this.forestApi.zoneSpecies(zone).catch(() => [] as ForestSpecies[]) : Promise.resolve([] as ForestSpecies[])
      ]);
      if (version === this.speciesVersion) { this.species.set(all); this.zoneSpecies.set(local); this.speciesChoicesState.set('ready'); }
    } catch { if (version === this.speciesVersion) this.speciesChoicesState.set('error'); }
  }
  readonly page = signal<Page<RecoveryProject> | null>(null);
  readonly selected = signal<RecoveryProject | null>(null);
  readonly plantings = signal<PlantingRecord[]>([]);
  readonly survival = signal<Survival | null>(null);
  readonly history = signal<HistoryEntry[]>([]);
  readonly context = signal<RecoveryIncidentContext | null>(null);
  readonly assessments = signal<DamageAssessment[]>([]);
  readonly incidentDetailError = signal('');
  readonly assessmentError = signal('');
  readonly inspections = signal<Inspection[]>([]);
  readonly tab = signal<Tab>('plantings');
  readonly dialog = signal<Dialog | null>(null);
  readonly editingPlanting = signal<PlantingRecord | null>(null);
  readonly loading = signal(false);
  readonly detailLoading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly detailError = signal('');
  readonly dialogError = signal('');
  readonly notice = signal('');
  readonly allowedStatuses = computed(() => {
    const status = this.selected()?.status as ProjectStatus | undefined;
    return status ? transitions[status] ?? [] : [];
  });
  readonly recommendation = computed(() => {
    const project = this.selected(), survival = this.survival();
    if (!project) return null;
    if (['COMPLETED', 'CANCELLED'].includes(project.status)) return { text: 'Review the project history for the final record.', tab: 'history' as Tab };
    if (project.targetCompletionDate < today()) return { text: 'Review the schedule. The target completion date has passed.', tab: 'history' as Tab };
    if (survival && survival.survivalRatePercent !== null && survival.survivalRatePercent < 80)
      return { text: 'Review the latest inspection. Survival is below the 80% review threshold.', tab: 'plantings' as Tab };
    if (survival && survival.plantingRecords === 0) return { text: 'Add a planting record when field work begins.', tab: 'plantings' as Tab };
    if (survival && survival.plantsInspected === 0) return { text: 'Record a follow-up inspection to measure survival.', tab: 'plantings' as Tab };
    return { text: 'Review equipment allocations and volunteer activities for this project.', tab: 'coordination' as Tab };
  });
  filter = { name: '', status: '', sortBy: 'createdAt', direction: 'desc', page: 0 };
  projectForm = emptyProject();
  plantingForm = emptyPlanting();
  statusForm: { status: ProjectStatus | ''; reason: string } = { status: '', reason: '' };
  inspectionForm = { inspectedOn: '', inspectedQuantity: 1, aliveQuantity: 1, deadQuantity: 0, notes: '' };
  private detailVersion = 0;
  private pageVersion = 0;

  ngOnInit() { if (this.auth.canReview()) void this.loadProjects(); }
  message(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      const body = error.error;
      return (typeof body === 'object' && body && (body.detail || body.message || body.error)) ||
        (error.status === 0 ? 'Cannot reach the Gateway. Check that it is running.' : `Request failed (HTTP ${error.status}).`);
    }
    return error instanceof Error ? error.message : 'The request could not be completed.';
  }
  async loadProjects(preferredId = this.selected()?.id) {
    const version = ++this.pageVersion;
    this.loading.set(true); this.error.set('');
    try {
      const page = await this.api.search(this.filter.name, this.filter.status, this.filter.page, this.filter.sortBy, this.filter.direction);
      if (version !== this.pageVersion) return;
      this.page.set(page);
      const project = page.content.find(p => p.id === preferredId) ?? page.content[0] ?? null;
      if (project) await this.select(project);
      else { ++this.detailVersion; this.selected.set(null); this.plantings.set([]); this.survival.set(null); }
    } catch (error) { if (version === this.pageVersion) this.error.set(this.message(error)); }
    finally { if (version === this.pageVersion) this.loading.set(false); }
  }
  search() { this.filter.page = 0; void this.loadProjects(); }
  movePage(delta: number) { this.filter.page = Math.max(0, this.filter.page + delta); void this.loadProjects(); }
  async select(project: RecoveryProject) {
    this.selected.set(project); this.tab.set('plantings'); this.context.set(null); this.assessments.set([]); this.history.set([]);
    this.incidentPreview.set(null); this.zoneSpecies.set([]);
    if (this.hasValidReferences(project)) {
      void this.incidentApi.incident(Number(project.incidentId)).then(incident => {
        if (this.selected()?.id === project.id) this.incidentPreview.set(incident);
      }).catch(() => {});
    }
    if (!this.zones().length) void this.incidentApi.forestZones().then(zones => this.zones.set(zones)).catch(() => {});
    void this.loadSpeciesChoices();
    const version = ++this.detailVersion;
    this.plantings.set([]); this.survival.set(null); this.detailError.set(''); this.detailLoading.set(true);
    try {
      const [plantings, survival] = await Promise.all([this.api.plantings(project.id), this.api.survival(project.id)]);
      if (version === this.detailVersion) { this.plantings.set(plantings); this.survival.set(survival); }
    } catch (error) { if (version === this.detailVersion) this.detailError.set(this.message(error)); }
    finally { if (version === this.detailVersion) this.detailLoading.set(false); }
  }
  async openTab(tab: Tab) {
    const project = this.selected(); if (!project) return;
    this.tab.set(tab); this.detailError.set('');
    const version = ++this.detailVersion;
    if (tab === 'plantings') { await this.select(project); return; }
    if (tab === 'coordination' || tab === 'observations') { this.detailLoading.set(false); return; }
    if (tab === 'incident' && !this.hasValidReferences(project)) { this.detailLoading.set(false); return; }
    this.detailLoading.set(true);
    try {
      if (tab === 'history') {
        const history = await this.api.history(project.id);
        if (version === this.detailVersion) this.history.set(history);
      } else {
        this.incidentDetailError.set(''); this.assessmentError.set('');
        const [context, assessments] = await Promise.allSettled([
          this.readApi.incidentContext(project.id), this.api.assessments(project.id)
        ]);
        if (version === this.detailVersion) {
          if (context.status === 'fulfilled') this.context.set(context.value);
          else this.incidentDetailError.set(this.message(context.reason));
          if (assessments.status === 'fulfilled') this.assessments.set(assessments.value as DamageAssessment[]);
          else this.assessmentError.set(this.message(assessments.reason));
        }
      }
    } catch (error) { if (version === this.detailVersion) this.detailError.set(this.message(error)); }
    finally { if (version === this.detailVersion) this.detailLoading.set(false); }
  }
  openDialog(dialog: Dialog, planting?: PlantingRecord) {
    const project = this.selected();
    this.dialogError.set(''); this.notice.set(''); this.editingPlanting.set(planting ?? null);
    if (dialog === 'new-project' || dialog === 'repair-reference') { this.projectForm = emptyProject(); void this.loadIncidentChoices(); }
    if (dialog === 'new-planting' || dialog === 'edit-planting') void this.loadSpeciesChoices();
    if (dialog === 'edit-project' && project) this.projectForm = { ...emptyProject(), ...project, description: project.description ?? '' };
    if (dialog === 'new-planting') this.plantingForm = { ...emptyPlanting(), plantedOn: today() };
    if (dialog === 'edit-planting' && planting) this.plantingForm = { ...planting };
    if (dialog === 'status') this.statusForm = { status: this.allowedStatuses()[0] ?? '', reason: '' };
    if (dialog === 'inspections' && planting && project) {
      this.inspectionForm = { inspectedOn: today(), inspectedQuantity: planting.quantity, aliveQuantity: planting.quantity, deadQuantity: 0, notes: '' };
      this.inspections.set([]);
      void this.api.inspections(project.id, planting.id).then(items => this.inspections.set(items)).catch(error => this.dialogError.set(this.message(error)));
    }
    this.dialog.set(dialog);
  }
  closeDialog() { if (!this.saving()) { this.dialog.set(null); this.dialogError.set(''); } }
  private async mutate(action: () => Promise<unknown>, success: string, preferred?: string) {
    if (this.saving()) return;
    this.saving.set(true); this.dialogError.set('');
    try {
      const creatingProject = this.dialog() === 'new-project';
      const result = await action();
      this.dialog.set(null); this.notice.set(success);
      if (this.filter.page > 0 && !preferred) this.filter.page = 0;
      await this.loadProjects(preferred ?? (creatingProject && result && typeof result === 'object' && 'id' in result ? String(result.id) : this.selected()?.id));
    } catch (error) { this.dialogError.set(this.message(error)); }
    finally { this.saving.set(false); }
  }
  saveProject() {
    const { name, description, plannedStartDate, targetCompletionDate, incidentId, forestZoneId } = this.projectForm;
    if (targetCompletionDate < plannedStartDate) { this.dialogError.set('Completion must be on or after the start date.'); return; }
    const details = { name, description: description || null, plannedStartDate, targetCompletionDate };
    const project = this.selected();
    if (this.dialog() === 'new-project') {
      this.filter = { ...this.filter, name: '', status: '', page: 0, sortBy: 'createdAt', direction: 'desc' };
      void this.mutate(() => this.api.createProject({ ...details, incidentId, forestZoneId }), 'Project created.');
    } else if (project) void this.mutate(() => this.api.updateProject(project.id, details), 'Project updated.', project.id);
  }
  repairReference() {
    const project = this.selected(), { incidentId, forestZoneId } = this.projectForm;
    if (!project || !incidentId || !forestZoneId) return;
    void this.mutate(() => this.api.repairIncidentReference(project.id, incidentId, forestZoneId),
      'Incident reference repaired.', project.id);
  }
  savePlanting() {
    const project = this.selected(), planting = this.editingPlanting(); if (!project) return;
    const form = this.plantingForm;
    if ((form.latitude === null) !== (form.longitude === null)) { this.dialogError.set('Enter both coordinates or leave both empty.'); return; }
    const body: PlantingDetails = { speciesId: form.speciesId, quantity: form.quantity, plantedOn: form.plantedOn,
      latitude: form.latitude, longitude: form.longitude, notes: form.notes || null };
    void this.mutate(() => planting ? this.api.updatePlanting(project.id, planting.id, body) : this.api.addPlanting(project.id, body),
      planting ? 'Planting record updated.' : 'Planting record added.', project.id);
  }
  saveStatus() {
    const project = this.selected(), status = this.statusForm.status;
    if (project && status) void this.mutate(() => this.api.status(project.id, status, this.statusForm.reason || null), 'Project status updated.', project.id);
  }
  saveInspection() {
    const project = this.selected(), planting = this.editingPlanting(), form = this.inspectionForm;
    if (!project || !planting) return;
    if (form.aliveQuantity + form.deadQuantity !== form.inspectedQuantity) { this.dialogError.set('Alive and dead counts must add up to the inspected quantity.'); return; }
    void this.mutate(() => this.api.inspect(project.id, planting.id, { ...form, notes: form.notes || null }), 'Inspection recorded.', project.id);
  }
  confirmDelete() {
    const project = this.selected(), planting = this.editingPlanting(); if (!project) return;
    if (this.dialog() === 'delete-project') void this.mutate(() => this.api.deleteProject(project.id), 'Project deleted.');
    else if (planting) void this.mutate(() => this.api.deletePlanting(project.id, planting.id), 'Planting record deleted.', project.id);
  }
}
