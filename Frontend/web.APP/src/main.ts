import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { authInterceptor, AuthSession } from '../../shared/auth-session';
import { Component, inject, signal, OnInit, provideAppInitializer } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GatewayApi, ModuleInfo } from '../../shared/api';
import { FireRiskWorkspace } from './fire-risk/fire-risk-workspace';
import { RecoveryWorkspace } from './recovery/recovery-workspace';
import { ResourceWorkspace } from './resources/resource-workspace';
import { IncidentWorkspace } from './incidents/incident-workspace';
import { ForestWorkspace } from './forest/forest-workspace';
import { VolunteerWorkspace } from './volunteers/volunteer-workspace';
import { VolunteerPortal } from './volunteers/volunteer-portal';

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
  imports: [CommonModule, FormsModule, FireRiskWorkspace, ResourceWorkspace, IncidentWorkspace, ForestWorkspace, VolunteerWorkspace, VolunteerPortal, RecoveryWorkspace],
  templateUrl: './app.html'
})
class App implements OnInit {
  readonly api = inject(GatewayApi);
  readonly auth = inject(AuthSession);
  readonly recovery = this.api.modules.find(module => module.id === 'recovery-service')!;
  readonly selected = signal<ModuleInfo>(this.api.modules[2]);
  readonly view = signal<View>('overview');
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
    const fragment = location.hash.replace(/^#\/?/, '');
    // Keep map query parameters inside the Forest route; support older shared map links.
    const prefix = /^[lmv]=/.test(fragment) ? 'forests' : fragment.split('?')[0];
    const module = this.api.modules.find(item => item.prefix === prefix && item.id in WORKSPACES);
    if (module) {
      this.selected.set(module);
      this.view.set(WORKSPACES[module.id]);
    } else {
      this.view.set('overview');
    }
    window.scrollTo({ top: 0 });
  }


}

bootstrapApplication(App, { providers: [provideHttpClient(withInterceptors([authInterceptor])),provideAppInitializer(() => inject(AuthSession).init())] }).catch(console.error);
