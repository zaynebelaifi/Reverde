import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient } from '@angular/common/http';
import { Component, computed, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GatewayApi, ModuleInfo } from '../../shared/api';
import { FireRiskWorkspace } from './fire-risk/fire-risk-workspace';
import { PlantingRecord, RecoveryApi, RecoveryProject } from './recovery-api';
import { ResourceWorkspace } from './resources/resource-workspace';
import { IncidentWorkspace } from './incidents/incident-workspace';
import { ForestWorkspace } from './forest/forest-workspace';
import { VolunteerWorkspace } from './volunteers/volunteer-workspace';

type View = 'overview' | 'recovery' | 'resources' | 'fire-risk' | 'incidents' | 'forest' | 'volunteers';
/** Modules that already ship a business workspace, keyed by service id. */
const WORKSPACES: Record<string, View> = {
  'fire-risk-service': 'fire-risk',
  'recovery-service': 'recovery',
  'resource-service': 'resources',
  'incident-service': 'incidents',
  'forest-biodiversity-service': 'forest',
  'volunteer-service': 'volunteers'
};

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule, FireRiskWorkspace, ResourceWorkspace, IncidentWorkspace, ForestWorkspace, VolunteerWorkspace],
  templateUrl: './app.html'
})
class App implements OnInit {
  readonly api = inject(GatewayApi);
  readonly recoveryApi = inject(RecoveryApi);
  readonly recovery = this.api.modules.find(module => module.id === 'recovery-service')!;
  readonly selected = signal<ModuleInfo>(this.api.modules[2]);
  readonly view = signal<View>('overview');
  readonly recoveryProjects = signal<RecoveryProject[]>([]);
  readonly activeRecoveryProject = signal<RecoveryProject | null>(null);
  readonly plantingRecords = signal<PlantingRecord[]>([]);
  readonly recoveryLoading = signal(false);
  readonly plantingsLoading = signal(false);
  readonly recoveryError = signal('');
  readonly totalPlanted = computed(() => this.plantingRecords().reduce((total, record) => total + record.quantity, 0));
  address = '';

  async ngOnInit() {
    await this.api.configure();
    this.address = this.api.base();
    this.route();
    window.addEventListener('hashchange', () => this.route());
  }

  select(module: ModuleInfo) { this.selected.set(module); }
  hasWorkspace(module: ModuleInfo) { return module.id in WORKSPACES; }

  openWorkspace(module: ModuleInfo) {
    this.selected.set(module);
    const hash = `#/${module.prefix}`;
    if (location.hash === hash) this.route();
    else location.hash = `/${module.prefix}`;
  }

  openRecovery() { this.openWorkspace(this.recovery); }

  overview() {
    if (location.hash) location.hash = '';
    else this.route();
  }

  navigate(module: ModuleInfo) {
    if (this.hasWorkspace(module)) this.openWorkspace(module);
    else {
      this.select(module);
      this.overview();
    }
  }

  save() { this.api.setBase(this.address); }

  private route() {
    const prefix = location.hash.replace(/^#\/?/, '');
    const module = this.api.modules.find(item => item.prefix === prefix && item.id in WORKSPACES);
    if (module) {
      this.selected.set(module);
      this.view.set(WORKSPACES[module.id]);
      if (module.id === 'recovery-service') void this.loadRecoveryProjects();
    } else {
      this.view.set('overview');
    }
    window.scrollTo({ top: 0 });
  }

  async loadRecoveryProjects() {
    this.recoveryLoading.set(true);
    this.recoveryError.set('');
    try {
      const projects = await this.recoveryApi.listProjects();
      this.recoveryProjects.set(projects);
      const previousId = this.activeRecoveryProject()?.id;
      const active = projects.find(project => project.id === previousId) ?? projects[0] ?? null;
      this.activeRecoveryProject.set(active);
      if (active) await this.loadPlantings(active);
      else this.plantingRecords.set([]);
    } catch (error) {
      this.recoveryError.set(error instanceof Error ? error.message : 'Could not load Recovery projects. Check the Gateway and Recovery service.');
    } finally {
      this.recoveryLoading.set(false);
    }
  }

  async selectRecoveryProject(project: RecoveryProject) {
    this.activeRecoveryProject.set(project);
    await this.loadPlantings(project);
  }

  private async loadPlantings(project: RecoveryProject) {
    this.plantingsLoading.set(true);
    this.recoveryError.set('');
    try {
      this.plantingRecords.set(await this.recoveryApi.listPlantings(project.id));
    } catch (error) {
      this.recoveryError.set(error instanceof Error ? error.message : 'Could not load planting records for this project.');
    } finally {
      this.plantingsLoading.set(false);
    }
  }
}

bootstrapApplication(App, { providers: [provideHttpClient()] }).catch(console.error);
