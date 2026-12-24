import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ForestApi, apiMessage } from '../../../shared/forest-api';
import { BiodiversityObservation, ForestSpecies, ForestZone, Species } from '../../../shared/forest-model';
import { ForestMap, MapFocus } from './forest-map';

type ForestTab = 'zones' | 'species' | 'observations';

@Component({ selector: 'app-forest-workspace', standalone: true, imports: [CommonModule, FormsModule, ForestMap],
  templateUrl: './forest-workspace.html', styleUrl: './forest-workspace.css' })
export class ForestWorkspace implements OnInit {
  private readonly api = inject(ForestApi);
  readonly tab = signal<ForestTab>('zones');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly notice = signal('');
  readonly zones = signal<ForestZone[]>([]);
  readonly species = signal<Species[]>([]);
  readonly observations = signal<BiodiversityObservation[]>([]);
  readonly mapFocus = signal<MapFocus | null>(null);
  readonly zoneSpecies = signal<ForestSpecies[]>([]);
  readonly selectedZoneId = signal<number | null>(null);
  readonly selectedZone = computed(() => this.zones().find(zone => zone.id === this.selectedZoneId()) ?? null);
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
      const [zones, species, observations] = await Promise.all([this.api.zones(), this.api.species(), this.api.observations()]);
      this.zones.set(zones); this.species.set(species); this.observations.set(observations);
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
    if (!id) { this.zoneSpecies.set([]); return; }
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
      return `${saved.speciesCommonName} observation recorded for ${saved.forestZoneName}.`;
    });
  }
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
