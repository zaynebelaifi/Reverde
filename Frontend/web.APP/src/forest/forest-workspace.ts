import { Component, OnInit, OnDestroy, viewChild, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ForestApi, apiMessage } from '../../../shared/forest-api';
import { BiodiversityObservation, ForestJobDetail, ForestJobRun, ForestSpecies, ForestZone, Species } from '../../../shared/forest-model';
import { ForestMap, MapFocus } from './forest-map';
import { AuthSession } from '../../../shared/auth-session';
import { LoginPanel } from '../../../shared/login-panel';

type ForestTab = 'zones' | 'species' | 'observations';

@Component({ selector: 'app-forest-workspace', standalone: true, imports: [CommonModule, FormsModule, ForestMap, LoginPanel],
  host: { '[class.anonymous]': 'auth.user() === null', '[class.reporter]': "auth.user()?.role === 'REPORTER'" },
  styles: [':host(.anonymous) .fw-workspace > :not(#forest-map-card):not(.anonymous-login){display:none}:host(.reporter) .fw-zone-form,:host(.reporter) .fw-inline-form,:host(.reporter) .fw-species-layout > .fw-form{display:none}.forest-admin-dashboard{margin:24px 0;padding:24px;border:1px solid #dce8dc;border-radius:18px;background:linear-gradient(135deg,#f7fbf5,#eef6ee);box-shadow:0 12px 35px rgba(28,72,44,.07)}.admin-dashboard-head{display:flex;justify-content:space-between;gap:20px;align-items:flex-start}.admin-dashboard-head h2{margin:7px 0 5px;color:#183a29;font:800 23px Manrope,sans-serif}.admin-dashboard-head p{margin:0;color:#718275;font-size:12px}.admin-role{padding:7px 10px;border-radius:999px;background:#dcebd8;color:#396245;font-size:10px;font-weight:800;letter-spacing:.1em}.admin-kpis{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;margin:20px 0}.admin-kpis div{padding:14px 16px;border-radius:12px;background:#fff;border:1px solid #e3ece1}.admin-kpis strong{display:block;color:#214f35;font:800 25px Manrope,sans-serif}.admin-kpis span{color:#819083;font-size:10px}.admin-review-list{display:grid;gap:10px}.admin-review-item{display:flex;justify-content:space-between;gap:18px;align-items:center;padding:15px;border-radius:12px;background:#fff;border:1px solid #e3ece1}.admin-review-item h3{margin:7px 0 5px;font-size:13px;color:#244433}.admin-review-item h3 small{font-weight:500;color:#77877b}.admin-review-item p{margin:0 0 7px;color:#68786c;font-size:11px}.admin-review-item>div:first-child>small{color:#95a296;font-size:9px}.status{display:inline-block;padding:4px 7px;border-radius:999px;font-size:8px;font-weight:800;letter-spacing:.08em}.status.pending{background:#fff0d1;color:#9a6b17}.admin-review-actions{display:flex;gap:7px;flex-shrink:0}.admin-review-actions button{border:0;border-radius:8px;padding:9px 11px;font-size:10px;font-weight:700;cursor:pointer}.admin-review-actions .approve{background:#286644;color:#fff}.admin-review-actions .deny{background:#fff0ed;color:#a34e43}.admin-review-actions button:disabled{opacity:.5;cursor:wait}.admin-empty{margin:0;padding:12px;color:#708274;font-size:11px}@media(max-width:650px){.admin-review-item{align-items:stretch;flex-direction:column}.admin-review-actions{justify-content:flex-end}}'],
  templateUrl: './forest-workspace.html', styleUrl: './forest-workspace.css' })
export class ForestWorkspace implements OnInit, OnDestroy {
  private readonly api = inject(ForestApi);
  private readonly mapComponent = viewChild(ForestMap);
  private jobTimer?: ReturnType<typeof setTimeout>;
  private destroyed = false;
  readonly auth = inject(AuthSession);
  readonly tab = signal<ForestTab>('zones');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly reviewingId = signal<number | null>(null);
  readonly runningJob = signal<string | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly zones = signal<ForestZone[]>([]);
  readonly species = signal<Species[]>([]);
  readonly observations = signal<BiodiversityObservation[]>([]);
  readonly jobDetails = signal<ForestJobDetail[]>([]);
  readonly jobRuns = signal<ForestJobRun[]>([]);
  readonly mapFocus = signal<MapFocus | null>(null);
  readonly zoneSpecies = signal<ForestSpecies[]>([]);
  readonly selectedZoneId = signal<number | null>(null);
  readonly selectedZone = computed(() => this.zones().find(zone => zone.id === this.selectedZoneId()) ?? null);
  readonly pendingObservations = computed(() => this.observations().filter(item => item.reviewStatus === 'PENDING'));
  readonly approvedObservations = computed(() => this.observations().filter(item => item.reviewStatus === 'APPROVED'));
  readonly deniedObservations = computed(() => this.observations().filter(item => item.reviewStatus === 'DENIED'));
  readonly availableSpecies = computed(() => {
    const linked = new Set(this.zoneSpecies().map(link => link.speciesId));
    return this.species().filter(item => !linked.has(item.id));
  });
  readonly zoneForm = { name: '', governorate: '', latitude: null as number | null, longitude: null as number | null };
  readonly speciesForm = { commonName: '', scientificName: '', type: 'Tree' };
  readonly observationForm = { forestZoneId: null as number | null, speciesId: null as number | null, observedAt: this.localNow(), notes: '' };
  linkSpeciesId: number | null = null;

  async ngOnInit() { await this.refresh(); }
  async refresh() {
    this.loading.set(true); this.error.set('');
    try {
      const [zones, species, observations, jobs] = await Promise.all([
        this.api.zones(),
        // Guests only get the map: the server refuses the rest without a login.
        this.auth.user() ? this.api.species() : Promise.resolve([]),
        this.auth.user() ? this.api.observations() : Promise.resolve([]),
        this.auth.canReview() ? this.api.forestJobs() : Promise.resolve(null)
      ]);
      this.zones.set(zones); this.species.set(species); this.observations.set(observations);
      if (jobs) {
        this.jobDetails.set(jobs.jobDetails); this.jobRuns.set(jobs.latestRuns);
        if (jobs.jobDetails.some(job => job.running)) this.scheduleJobPoll();
      }
      if (!zones.some(zone => zone.id === this.selectedZoneId())) this.selectedZoneId.set(zones[0]?.id ?? null);
      if (!this.observationForm.forestZoneId) this.observationForm.forestZoneId = zones[0]?.id ?? null;
      if (!this.observationForm.speciesId) this.observationForm.speciesId = species[0]?.id ?? null;
      await this.loadZoneSpecies();
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.loading.set(false); }
  }
  async selectZone(id: number) { this.selectedZoneId.set(id); await this.loadZoneSpecies(); }
  private async loadZoneSpecies() {
    const id = this.selectedZoneId();
    if (!id || !this.auth.user()) { this.zoneSpecies.set([]); return; }
    try { this.zoneSpecies.set(await this.api.zoneSpecies(id)); } catch (error) { this.error.set(apiMessage(error)); }
  }
  async createZone() {
    await this.save(async () => {
      const saved = await this.api.createZone({ ...this.zoneForm });
      this.zoneForm.name = ''; this.zoneForm.governorate = ''; this.zoneForm.latitude = null; this.zoneForm.longitude = null;
      this.selectedZoneId.set(saved.id); this.focusForest(saved); return `${saved.name} added to forest zones.`;
    });
  }
  async createSpecies() {
    await this.save(async () => {
      const saved = await this.api.createSpecies({ ...this.speciesForm });
      this.speciesForm.commonName = ''; this.speciesForm.scientificName = ''; this.speciesForm.type = 'Tree';
      const zone = this.selectedZone() ?? this.zones()[0];
      if (zone) this.focusSpecies(saved, zone);
      return `${saved.commonName} added to the species catalog.`;
    });
  }
  async linkSpecies() {
    const zone = this.selectedZoneId(), speciesId = this.linkSpeciesId;
    if (!zone || !speciesId) return;
    await this.save(async () => {
      await this.api.addSpeciesToZone(zone, speciesId); this.linkSpeciesId = null;
      await this.loadZoneSpecies(); const forest = this.zones().find(item => item.id === zone); const species = this.species().find(item => item.id === speciesId); if (forest && species) this.focusSpecies(species, forest); return 'Species recorded in this zone.';
    });
  }
  async createObservation() {
    const forestZoneId = this.observationForm.forestZoneId, speciesId = this.observationForm.speciesId;
    if (!forestZoneId || !speciesId) return;
    await this.save(async () => {
      const saved = await this.api.createObservation({ forestZoneId, speciesId, observedAt: this.observationForm.observedAt, notes: this.observationForm.notes.trim() });
      this.observationForm.observedAt = this.localNow(); this.observationForm.notes = '';
      const forest = this.zones().find(item => item.id === forestZoneId); const species = this.species().find(item => item.id === speciesId); if (forest && species) this.focusSpecies(species, forest, 'observation');
      return saved.reviewStatus === 'PENDING'
        ? `${saved.speciesCommonName} observation submitted for officer review.`
        : `${saved.speciesCommonName} observation recorded for ${saved.forestZoneName}.`;
    });
  }
  async reviewObservation(id: number, status: 'APPROVED' | 'DENIED') {
    this.reviewingId.set(id); this.error.set(''); this.notice.set('');
    try {
      const reviewed = await this.api.reviewObservation(id, status);
      this.notice.set(`${reviewed.speciesCommonName} observation ${status === 'APPROVED' ? 'approved' : 'denied'}.`);
      await this.refresh();
    } catch (error) { this.error.set(apiMessage(error)); }
    finally { this.reviewingId.set(null); }
  }
  ngOnDestroy() { this.destroyed = true; if (this.jobTimer) clearTimeout(this.jobTimer); }
  private scheduleJobPoll() {
    if (this.destroyed) return;
    if (this.jobTimer) clearTimeout(this.jobTimer);
    this.jobTimer = setTimeout(() => { void this.pollJobs(); }, 2000);
  }
  private async pollJobs() {
    try {
      const jobs = await this.api.forestJobs();
      if (this.destroyed) return;
      this.jobDetails.set(jobs.jobDetails); this.jobRuns.set(jobs.latestRuns);
      if (jobs.jobDetails.some(job => job.running)) this.scheduleJobPoll();
      else { await this.refresh(); void this.mapComponent()?.load(); }
    } catch (error) { if (!this.destroyed) this.error.set(apiMessage(error)); }
  }
  async runJob(job: string) {
    this.runningJob.set(job); this.error.set(''); this.notice.set('');
    try {
      const result = await this.api.runForestJob(job);
      if (this.destroyed) return;
      this.notice.set(`${result.job}: ${result.message}`);
      await this.pollJobs();
    } catch (error) { if (!this.destroyed) this.error.set(apiMessage(error)); }
    finally { if (!this.destroyed) this.runningJob.set(null); }
  }
  jobRun(job: string) { return this.jobRuns().find(run => run.job === job) ?? null; }
  private async save(action: () => Promise<string>) {
    this.saving.set(true); this.error.set(''); this.notice.set('');
    try { this.notice.set(await action()); await this.refresh(); }
    catch (error) { this.error.set(apiMessage(error)); }
    finally { this.saving.set(false); }
  }
  tabLabel(tab: ForestTab) { return tab === 'zones' ? 'Forest zones' : tab === 'species' ? 'Species catalog' : 'Observations'; }
  private focusForest(zone: ForestZone) { if (zone.latitude !== null && zone.longitude !== null) this.setMapFocus({ kind: 'forest', name: zone.name, emoji: '🌲', latitude: zone.latitude, longitude: zone.longitude }); }
  private focusSpecies(species: Species, zone: ForestZone, kind: 'species' | 'observation' = 'species') { if (zone.latitude !== null && zone.longitude !== null) this.setMapFocus({ kind, name: species.commonName, emoji: this.speciesEmoji(species), latitude: zone.latitude, longitude: zone.longitude }); }
  private speciesEmoji(species: Species) { return species.type === 'Bird' ? '🦅' : species.type === 'Mammal' ? '🦌' : species.type === 'Reptile' ? '🦎' : species.type === 'Tree' ? '🌳' : '🌿'; }
  private setMapFocus(focus: MapFocus) { this.mapFocus.set(null); setTimeout(() => { this.mapFocus.set(focus); document.getElementById('forest-map-card')?.scrollIntoView({ behavior: 'smooth', block: 'center' }); }, 40); }
  private localNow() { const date = new Date(Date.now() - new Date().getTimezoneOffset() * 60000); return date.toISOString().slice(0, 16); }
}
