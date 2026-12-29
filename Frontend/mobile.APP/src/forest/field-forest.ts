import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ForestApi, apiMessage } from '../../../shared/forest-api';
import { AuthSession } from '../../../shared/auth-session';
import { LoginPanel } from '../../../shared/login-panel';
import { BiodiversityObservation, ForestSpecies, ForestZone, Species } from '../../../shared/forest-model';

type ForestSection = 'zones' | 'species' | 'observations';
@Component({ selector: 'app-field-forest', standalone: true, imports: [CommonModule, FormsModule, LoginPanel],
  templateUrl: './field-forest.html', styleUrl: './field-forest.css' })
export class FieldForest implements OnInit {
  private readonly api = inject(ForestApi);
  readonly auth = inject(AuthSession);
  readonly section = signal<ForestSection>('zones');
  readonly loading = signal(false); readonly saving = signal(false);
  readonly error = signal(''); readonly notice = signal('');
  readonly zones = signal<ForestZone[]>([]); readonly species = signal<Species[]>([]);
  readonly observations = signal<BiodiversityObservation[]>([]); readonly zoneSpecies = signal<ForestSpecies[]>([]);
  readonly selectedZoneId = signal<number | null>(null);
  readonly selectedZone = computed(() => this.zones().find(item => item.id === this.selectedZoneId()) ?? null);
  readonly availableSpecies = computed(() => { const linked = new Set(this.zoneSpecies().map(item => item.speciesId)); return this.species().filter(item => !linked.has(item.id)); });
  readonly zoneForm = { name: '', governorate: '', latitude: null as number | null, longitude: null as number | null };
  readonly speciesForm = { commonName: '', scientificName: '', type: 'Tree' };
  readonly observationForm = { forestZoneId: null as number | null, speciesId: null as number | null, observedAt: this.localNow(), notes: '' };
  linkSpeciesId: number | null = null;
  async ngOnInit() { await this.refresh(); }
  async refresh() {
    this.loading.set(true); this.error.set('');
    try {
      const [zones, species, observations] = await Promise.all([this.api.zones(),
        this.auth.user() ? this.api.species() : Promise.resolve([]), this.auth.user() ? this.api.observations() : Promise.resolve([])]);
      this.zones.set(zones); this.species.set(species); this.observations.set(observations);
      if (!zones.some(item => item.id === this.selectedZoneId())) this.selectedZoneId.set(zones[0]?.id ?? null);
      if (!this.observationForm.forestZoneId) this.observationForm.forestZoneId = zones[0]?.id ?? null;
      if (!this.observationForm.speciesId) this.observationForm.speciesId = species[0]?.id ?? null;
      await this.loadZoneSpecies();
    } catch (error) { this.error.set(apiMessage(error)); } finally { this.loading.set(false); }
  }
  async selectZone(id: number) { this.selectedZoneId.set(id); await this.loadZoneSpecies(); }
  private async loadZoneSpecies() { const id = this.selectedZoneId(); if (!id || !this.auth.user()) { this.zoneSpecies.set([]); return; } try { this.zoneSpecies.set(await this.api.zoneSpecies(id)); } catch (error) { this.error.set(apiMessage(error)); } }
  async createZone() { await this.save(async () => { const saved = await this.api.createZone({ ...this.zoneForm }); Object.assign(this.zoneForm, {name:'',governorate:'',latitude:null,longitude:null}); this.selectedZoneId.set(saved.id); return `${saved.name} added.`; }); }
  async createSpecies() { await this.save(async () => { const saved = await this.api.createSpecies({ ...this.speciesForm }); Object.assign(this.speciesForm,{commonName:'',scientificName:'',type:'Tree'}); return `${saved.commonName} added.`; }); }
  async linkSpecies() { const zoneId=this.selectedZoneId(),speciesId=this.linkSpeciesId;if(!zoneId||!speciesId)return; await this.save(async()=>{await this.api.addSpeciesToZone(zoneId,speciesId);this.linkSpeciesId=null;await this.loadZoneSpecies();return 'Species linked to this zone.';}); }
  async createObservation() { const forestZoneId=this.observationForm.forestZoneId,speciesId=this.observationForm.speciesId;if(!forestZoneId||!speciesId)return; await this.save(async()=>{const item=await this.api.createObservation({forestZoneId,speciesId,observedAt:this.observationForm.observedAt,notes:this.observationForm.notes.trim()});this.observationForm.observedAt=this.localNow();this.observationForm.notes='';return `${item.speciesCommonName} observation saved.`;}); }
  private async save(action:()=>Promise<string>){this.saving.set(true);this.error.set('');this.notice.set('');try{this.notice.set(await action());await this.refresh();}catch(error){this.error.set(apiMessage(error));}finally{this.saving.set(false);}}
  private localNow(){const date=new Date(Date.now()-new Date().getTimezoneOffset()*60000);return date.toISOString().slice(0,16);}
}
