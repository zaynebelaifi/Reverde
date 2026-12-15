import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { forestMapHash, parseForestMapHash } from './forest-map-state';

type Metric = 'biodiversityScore' | 'forestCoverPct' | 'observationCount';
type Feature = {
  id: string;
  properties: { governorate: string; biodiversityScore: number | null; forestCoverPct: number | null; observationCount: number; source: string };
  geometry: { coordinates: number[][][] };
};

const DEFAULT_API = 'http://localhost:8081';
const apiBase = () => (globalThis as { __REVERDE_FOREST_API__?: string }).__REVERDE_FOREST_API__ ?? DEFAULT_API;

@Component({ selector: 'app-forest-map', standalone: true, imports: [CommonModule], templateUrl: './forest-map.html', styleUrl: './forest-map.css' })
export class ForestMap implements OnInit {
  readonly features = signal<Feature[]>([]);
  readonly error = signal('');
  readonly selected = signal<Feature | null>(null);
  readonly metric = signal<Metric>('biodiversityScore');
  readonly mode = signal<'hex' | 'gov' | 'del'>('hex');
  readonly percentile = signal<'all' | 'top20' | 'top10' | 'top5'>('all');
  readonly demoData = signal(false);
  readonly loading = signal(false);

  ngOnInit() {
    this.restoreHash();
    void this.load();
    globalThis.addEventListener('hashchange', () => this.restoreHash());
  }

  async load() {
    this.loading.set(true);
    try {
      const params = new URLSearchParams({ res: '5', metric: this.metric(), percentile: this.percentile(), minLng: '7.4', minLat: '30.1', maxLng: '11.7', maxLat: '37.7' });
      const response = await fetch(`${apiBase()}/api/v1/forest/map/hexes?${params}`);
      if (!response.ok) throw new Error(`Map API returned ${response.status}`);
      const data = await response.json();
      this.features.set(data.features ?? []);
      this.demoData.set(Boolean(data.demoData));
      this.error.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'Map data unavailable');
    } finally {
      this.loading.set(false);
    }
  }

  changeMetric(value: string) { this.metric.set(value as Metric); this.writeHash(); void this.load(); }
  changePercentile(value: string) { this.percentile.set(value as 'all' | 'top20' | 'top10' | 'top5'); this.writeHash(); void this.load(); }
  changeMode(value: string) { this.mode.set(value as 'hex' | 'gov' | 'del'); this.writeHash(); }
  select(feature: Feature) { this.selected.set(feature); this.writeHash(feature.id); }
  closeSelection() { this.selected.set(null); this.writeHash(); }

  points(f: Feature) { return f.geometry.coordinates[0].map(([lng, lat]) => `${(lng - 7) * 90},${(37.7 - lat) * 90}`).join(' '); }
  fill(f: Feature) {
    const value = f.properties[this.metric()];
    if (value == null || (this.metric() === 'observationCount' && f.properties.observationCount < 10)) return '#b8beb8';
    return value > 70 ? '#2f6b4f' : value > 50 ? '#78a85a' : '#d99d45';
  }

  private restoreHash() {
    const values = parseForestMapHash(globalThis.location.hash);
    const metric = values.metric;
    const percentile = values.percentile;
    const mode = values.mode;
    if (metric === 'biodiversityScore' || metric === 'forestCoverPct' || metric === 'observationCount') this.metric.set(metric);
    if (percentile === 'all' || percentile === 'top20' || percentile === 'top10' || percentile === 'top5') this.percentile.set(percentile);
    if (mode === 'hex' || mode === 'gov' || mode === 'del') this.mode.set(mode);
  }

  private writeHash(selected = this.selected()?.id) {
    globalThis.history.replaceState(null, '', forestMapHash({ metric: this.metric(), mode: this.mode(), percentile: this.percentile(), selected }));
  }
}
