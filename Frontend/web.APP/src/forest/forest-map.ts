import { Component, Input, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ForestZone, Species } from '../../../shared/forest-model';
import { forestMapHash, parseForestMapHash } from './forest-map-state';

type Metric = 'biodiversityScore' | 'forestCoverPct' | 'observationCount' | 'protectedAreaPct' | 'treeCoverLossHa' | 'speciesRichness' | 'threatenedSpeciesCount' | 'firePressure' | 'speciesAtRisk';
type Point = { x: number; y: number };
type Boundary = { properties: { gouv_fr: string; gouv_ar?: string }; geometry: { type: string; coordinates: number[][][] } };
type Feature = { id: string; properties: { governorate: string; biodiversityScore: number | null; forestCoverPct: number | null; observationCount: number; protectedAreaPct?: number | null; treeCoverLossHa?: number | null; speciesRichness?: number | null; threatenedSpeciesCount?: number | null; firePressure?: number | null; speciesAtRisk?: number | null; source: string }; geometry: { coordinates: number[][][] } };
type LiveSpecies = { key: number; scientificName: string; commonName?: string; latitude?: number; longitude?: number; license?: string; source: string };
export type MapFocus = { kind: 'forest' | 'species' | 'observation'; name: string; emoji: string; latitude: number; longitude: number };

const DEFAULT_API = 'http://localhost:8081';
const apiBase = () => {
  const runtime = (globalThis as { __REVERDE_FOREST_API__?: string }).__REVERDE_FOREST_API__;
  const build = (import.meta as ImportMeta & { env?: { VITE_API_BASE?: string } }).env?.VITE_API_BASE;
  return runtime ?? build ?? DEFAULT_API;
};

@Component({ selector: 'app-forest-map', standalone: true, imports: [CommonModule], templateUrl: './forest-map.html', styleUrl: './forest-map.css' })
export class ForestMap implements OnInit {
  @Input() zones: ForestZone[] = [];
  @Input() focus: MapFocus | null = null;
  readonly features = signal<Feature[]>([]);
  readonly boundaries = signal<Boundary[]>([]);
  readonly error = signal('');
  readonly selected = signal<Feature | null>(null);
  readonly selectedZone = signal<ForestZone | null>(null);
  readonly metric = signal<Metric>('biodiversityScore');
  readonly mode = signal<'hex' | 'gov' | 'del'>('hex');
  readonly layer = signal<'terrain' | 'standard' | 'satellite'>('standard');
  readonly view = signal({ lng: 9.75, lat: 35.9372, zoom: 6.22 });
  readonly percentile = signal<'all' | 'top20' | 'top10' | 'top5'>('all');
  readonly demoData = signal(false);
  readonly loading = signal(false);
  readonly liveSpecies = signal<LiveSpecies[]>([]);

  ngOnInit() { this.restoreHash(); void this.load(); globalThis.addEventListener('hashchange', () => this.restoreHash()); }

  async load() {
    this.loading.set(true);
    try {
      const params = new URLSearchParams({ res: '5', metric: this.metric(), percentile: this.percentile(), minLng: '7.4', minLat: '30.1', maxLng: '11.7', maxLat: '37.7' });
      const [mapResponse, boundaryResponse] = await Promise.all([
        fetch(`${apiBase()}/api/v1/forest/map/hexes?${params}`),
        fetch(`${apiBase()}/api/v1/forest/map/boundaries`)
      ]);
      if (!mapResponse.ok || !boundaryResponse.ok) throw new Error('Map data is unavailable');
      const map = await mapResponse.json();
      const boundary = await boundaryResponse.json();
      this.features.set(map.features ?? []);
      this.boundaries.set(boundary.features ?? []);
      try { const speciesResponse = await fetch(`${apiBase()}/api/v1/forest/map/live-species?limit=12`); if (speciesResponse.ok) this.liveSpecies.set((await speciesResponse.json()).records ?? []); } catch { this.liveSpecies.set([]); }
      this.demoData.set(Boolean(map.demoData));
      this.error.set('');
    } catch (e) { this.error.set(e instanceof Error ? e.message : 'Map data unavailable'); }
    finally { this.loading.set(false); }
  }

  changeMetric(value: string) { this.metric.set(value as Metric); this.writeHash(); void this.load(); }
  changePercentile(value: string) { this.percentile.set(value as 'all' | 'top20' | 'top10' | 'top5'); this.writeHash(); void this.load(); }
  changeMode(value: string) { this.mode.set(value as 'hex' | 'gov' | 'del'); this.writeHash(); }
  changeLayer(value: string) { this.layer.set(value as 'terrain' | 'standard' | 'satellite'); this.writeHash(); }
  select(feature: Feature) { this.selected.set(feature); this.selectedZone.set(null); this.writeHash(feature.id); }
  selectZone(zone: ForestZone) { this.selectedZone.set(zone); this.selected.set(null); this.writeHash(String(zone.id)); }
  closeSelection() { this.selected.set(null); this.selectedZone.set(null); this.writeHash(); }

  rings(feature: Boundary) { return feature.geometry.coordinates; }
  points(ring: number[][]) { return ring.map(([lng, lat]) => { const p = this.project(lng, lat); return `${p.x},${p.y}`; }).join(' '); }
  pointForZone(zone: ForestZone): Point { return this.project(zone.longitude ?? 9.75, zone.latitude ?? 35.9372); }
  pointForSpecies(species: LiveSpecies): Point { return this.project(species.longitude ?? 9.75, species.latitude ?? 35.9372); }
  focusPoint(): Point | null { return this.focus ? this.project(this.focus.longitude, this.focus.latitude) : null; }
  fill(f: Feature) {
    const value = f.properties[this.metric()];
    if (value == null || (this.metric() === 'observationCount' && f.properties.observationCount < 10)) return '#aeb9b1';
    return value > 70 ? '#246b4b' : value > 50 ? '#7ca85a' : '#d69b42';
  }

  private project(lng: number, lat: number): Point {
    const x = ((lng - 7.4) / (11.7 - 7.4)) * 430;
    const y = ((37.7 - lat) / (37.7 - 30.1)) * 620 + 35;
    return { x, y };
  }
  private restoreHash() {
    const values = parseForestMapHash(globalThis.location.hash);
    if (values.layer === 'terrain' || values.layer === 'standard' || values.layer === 'satellite') this.layer.set(values.layer);
    this.view.set(values.view);
    const metrics = ['biodiversityScore', 'forestCoverPct', 'observationCount', 'protectedAreaPct', 'treeCoverLossHa', 'speciesRichness', 'threatenedSpeciesCount', 'firePressure', 'speciesAtRisk'];
    if (metrics.includes(values.metric)) this.metric.set(values.metric as Metric);
    if (['all', 'top20', 'top10', 'top5'].includes(values.percentile)) this.percentile.set(values.percentile as 'all' | 'top20' | 'top10' | 'top5');
    if (['hex', 'gov', 'del'].includes(values.mode)) this.mode.set(values.mode as 'hex' | 'gov' | 'del');
  }
  private writeHash(selected = this.selected()?.id) { globalThis.history.replaceState(null, '', forestMapHash({ layer: this.layer(), view: this.view(), metric: this.metric(), mode: this.mode(), percentile: this.percentile(), selected })); }
}
