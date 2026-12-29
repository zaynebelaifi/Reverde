import { AfterViewInit, OnDestroy, Component, ElementRef, inject, Input, OnChanges, OnInit, SimpleChanges, ViewChild, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import * as L from 'leaflet';
import { ForestZone } from '../../../shared/forest-model';
import { GatewayApi } from '../../../shared/api';
import { forestMapHash, parseForestMapHash } from './forest-map-state';
import { FireHotspot, currentHotspots, isTestHotspot } from './forest-map-data';

type Metric = 'biodiversityScore' | 'forestCoverPct' | 'observationCount' | 'protectedAreaPct' | 'treeCoverLossHa' | 'speciesRichness' | 'threatenedSpeciesCount' | 'firePressure' | 'speciesAtRisk';
type Point = { x: number; y: number };
type Boundary = { properties: { gouv_fr?: string; gouv_ar?: string; name?: string }; geometry: { type: string; coordinates: number[][][] | number[][][][] } };
type Feature = { id: string; properties: { governorate: string; biodiversityScore: number | null; forestCoverPct: number | null; observationCount: number; protectedAreaPct?: number | null; treeCoverLossHa?: number | null; speciesRichness?: number | null; threatenedSpeciesCount?: number | null; firePressure?: number | null; speciesAtRisk?: number | null; source: string }; geometry: { coordinates: number[][][] } };
type LiveSpecies = { key: string | number; scientificName: string; commonName?: string; latitude?: number; longitude?: number; license?: string; source: string; category: string };
type CellDetail = { h3Index: string; governorate: string; delegation: string | null; forestCoverPct: number | null; biodiversityScore: number | null; protectedAreaPct: number | null; treeCoverLossHa: number | null; speciesRichness: number | null; threatenedSpeciesCount: number | null; firePressure: number | null; speciesAtRisk: number | null; observationCount: number; source: string; sourceId: string; metricMetadata?: Record<string, { dataset: string; method: string; period?: string; sampleGrid?: number }> };
export type MapFocus = { kind: 'forest' | 'species' | 'observation'; name: string; emoji: string; latitude: number; longitude: number };

type ForestSpot = {
  id: string; name: string; governorate: string; latitude: number; longitude: number;
  kind: string; description: string; source: string;
};

const FOREST_SPOTS: ForestSpot[] = [
  { id:'ichkeul', name:'Ichkeul National Park', governorate:'Bizerte', latitude:37.1423527, longitude:9.6586803, kind:'National park', description:'Large freshwater lake and mountain landscape with important wetland and forest habitat.', source:'OpenStreetMap' },
  { id:'bou-hedma', name:'Bou Hedma National Park', governorate:'Sidi Bouzid', latitude:34.5119092, longitude:9.4875831, kind:'National park', description:'Protected dry forest and savanna ecosystem in central Tunisia.', source:'OpenStreetMap' },
  { id:'chambi', name:'Chambi National Park', governorate:'Kasserine', latitude:35.1939714, longitude:8.6670448, kind:'National park', description:'Mountain forest and highland habitat around Jebel Chambi.', source:'OpenStreetMap' },
  { id:'ain-draham', name:'Ain Draham forest', governorate:'Jendouba', latitude:36.7774877, longitude:8.6879509, kind:'Forest town', description:'Kroumirie woodland and a major forest landscape in northwest Tunisia.', source:'OpenStreetMap' },
  { id:'tabarka', name:'Tabarka forest coast', governorate:'Jendouba', latitude:36.9545614, longitude:8.7573829, kind:'Forest coast', description:'Coastal forest and mountain landscape near the Tunisian-Algerian border.', source:'OpenStreetMap' },
  { id:'djebel-zaghouan', name:'Djebel Zaghouan', governorate:'Zaghouan', latitude:36.3519188, longitude:10.1121530, kind:'Mountain forest', description:'Mountain ridge and woodland around the Zaghouan massif.', source:'OpenStreetMap' },
  { id:'beni-mtir', name:'Beni Mtir forest lake', governorate:'Jendouba', latitude:36.7541756, longitude:8.7437118, kind:'Forest lake', description:'Forest and reservoir landscape in the Kroumirie region.', source:'OpenStreetMap' },
  { id:'bulla-regia', name:'Bulla Regia woodland', governorate:'Jendouba', latitude:36.5529350, longitude:8.7727827, kind:'Woodland', description:'Woodland and rural landscape near the Bulla Regia archaeological area.', source:'OpenStreetMap' }
];


@Component({ selector: 'app-forest-map', standalone: true, imports: [CommonModule], templateUrl: './forest-map.html', styleUrl: './forest-map.css', styles: ['.leaflet-map{position:absolute;inset:0;z-index:0}.map-stage>svg{display:none}.leaflet-container{font:11px "DM Sans",sans-serif;background:#dcebe1}.forest-focus-marker{border:0;background:transparent}.forest-focus-marker span{display:grid;place-items:center;width:42px;height:42px;border-radius:50%;background:#fff7d7;border:2px solid #fff;box-shadow:0 8px 24px #173d29aa;font-size:22px}.leaflet-popup-content-wrapper{border-radius:12px}.leaflet-popup-content{margin:10px 12px;font:11px "DM Sans",sans-serif}.leaflet-popup-content strong{display:block;margin-bottom:3px;color:#214d35}'] })
export class ForestMap implements OnInit, AfterViewInit, OnChanges, OnDestroy {
  @ViewChild('leafletMap') private leafletMap?: ElementRef<HTMLDivElement>;
  @Input() zones: ForestZone[] = [];
  @Input() focus: MapFocus | null = null;
  readonly features = signal<Feature[]>([]);
  readonly boundaries = signal<Boundary[]>([]);
  readonly error = signal('');
  readonly selected = signal<Feature | null>(null);
  readonly selectedZone = signal<ForestZone | null>(null);
  readonly selectedSpecies = signal<LiveSpecies | null>(null);
  readonly selectedDetail = signal<CellDetail | null>(null);
  readonly selectedForestSpot = signal<ForestSpot | null>(null);
  readonly forestSpots = signal<ForestSpot[]>(FOREST_SPOTS);
  readonly forestSpotsVisible = signal(true);
  readonly metric = signal<Metric>('biodiversityScore');
  readonly mode = signal<'hex' | 'gov' | 'del'>('hex');
  readonly layer = signal<'terrain' | 'standard' | 'satellite'>('standard');
  readonly view = signal({ lng: 9.75, lat: 35.9372, zoom: 6.22 });
  readonly percentile = signal<'all' | 'top20' | 'top10' | 'top5'>('all');
  readonly demoData = signal(false);
  readonly publicFallback = signal(false);
  readonly loading = signal(false);
  readonly liveSpecies = signal<LiveSpecies[]>([]);
  readonly uniqueSpeciesCount = computed(() => new Set(this.liveSpecies().map(item => item.scientificName)).size);
  readonly speciesCategories = computed(() => {
    const counts = new Map<string, number>();
    for (const species of this.liveSpecies()) {
      const category = species.category || 'Other';
      counts.set(category, (counts.get(category) ?? 0) + 1);
    }
    return Array.from(counts.entries()).map(([category, count]) => ({ category, count, emoji: this.categoryEmoji(category) }));
  });
  readonly fireHotspots = signal<FireHotspot[]>([]);
  readonly showTestFires = signal(false);
  readonly realFires = computed(() => this.fireHotspots().filter(item => !isTestHotspot(item)));
  readonly testFires = computed(() => this.fireHotspots().filter(isTestHotspot));
  readonly fireAlertCount = computed(() => this.realFires().length);
  readonly visibleFires = computed(() => this.showTestFires() ? [...this.realFires(), ...this.testFires()] : this.realFires());
  readonly primaryFire = computed(() => this.realFires()[0] ?? (this.showTestFires() ? this.testFires()[0] : undefined));
  readonly metricHasData = computed(() => this.features().some(item => item.properties[this.metric()] != null));
  readonly fireAlertsVisible = signal(true);
  readonly selectedFire = signal<FireHotspot | null>(null);
  readonly fireStatus = signal<'loading' | 'live' | 'empty' | 'unavailable'>('loading');
  private map?: L.Map;
  private mapLayer = L.layerGroup();
  private tileLayer?: L.TileLayer;
  private focusMarker?: L.Marker;

  private readonly gateway = inject(GatewayApi);
  private apiBase() { return `${this.gateway.base()}/forests`; }
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private selectionFrame?: number;
  private pendingSelection?: string;
  private destroyed = false;
  private loadVersion = 0;
  private feedVersion = 0;
  private requests = new Set<AbortController>();
  private resizeObserver?: ResizeObserver;
  private refreshTimer?: ReturnType<typeof setInterval>;
  private readonly hashListener = () => {
    if (!/^#\/?forests(?:\?|$)/.test(location.hash)) return;
    this.restoreHash(); void this.load(false);
  };

  ngOnInit() {
    this.restoreHash();
    void this.load();
    globalThis.addEventListener('hashchange', this.hashListener);
    this.refreshTimer = setInterval(() => { void this.refreshFeeds(); }, 60000);
  }
  ngAfterViewInit() {
    if (!this.leafletMap) return;
    this.map = L.map(this.leafletMap.nativeElement, { zoomControl: true, scrollWheelZoom: false, zoomSnap: .25, zoomDelta: .5 })
      .setView([this.view().lat, this.view().lng], this.view().zoom);
    this.map.on('moveend zoomend', () => this.captureView());
    if (!new URLSearchParams(location.hash.split('?')[1] ?? '').has('v')) {
      this.map.fitBounds([[30.1, 7.4], [37.7, 11.7]], { padding: [16, 16] });
    }
    this.setTileLayer();
    this.mapLayer.addTo(this.map); this.syncRealMap();
    this.syncFocus();
    this.resizeObserver = new ResizeObserver(() => this.map?.invalidateSize({ pan: false }));
    this.resizeObserver.observe(this.leafletMap.nativeElement);
  }
  ngOnDestroy() {
    this.destroyed = true; this.loadVersion++; this.feedVersion++;
    globalThis.removeEventListener('hashchange', this.hashListener);
    if (this.refreshTimer) clearInterval(this.refreshTimer);
    this.resizeObserver?.disconnect();
    if (this.selectionFrame) cancelAnimationFrame(this.selectionFrame);
    for (const request of this.requests) request.abort();
    this.map?.remove(); this.map = undefined;
  }
  ngOnChanges(changes: SimpleChanges) {
    if (changes['zones']) this.syncRealMap();
    if (changes['focus']) this.syncFocus();
  }

  async load(refreshFeeds = true) {
    const version = ++this.loadVersion;
    this.loading.set(true); this.error.set('');
    if (refreshFeeds) void this.refreshFeeds();
    try {
      const params = new URLSearchParams({ res: '5', metric: this.metric(), percentile: this.percentile(), minLng: '7.4', minLat: '30.1', maxLng: '11.7', maxLat: '37.7' });
      const result = await this.loadMapData(params, this.mode() === 'del' ? 'delegation' : 'governorate');
      if (this.destroyed || version !== this.loadVersion) return;
      this.features.set(result.map.features ?? []); this.boundaries.set(result.boundary.features ?? []);
      this.demoData.set(Boolean(result.map.demoData)); this.publicFallback.set(result.fallback);
      const selectedId = this.pendingSelection ?? parseForestMapHash(location.hash).selected;
      if (selectedId) {
        const restored = this.features().find(item => item.id === selectedId);
        this.selected.set(restored ?? null); this.pendingSelection = undefined;
        if (restored) void this.loadCellDetail(restored.id);
      }
      this.syncRealMap();
    } catch (error) {
      if (!this.destroyed && version === this.loadVersion) this.error.set('Map data could not be loaded. Check the Forest connection and retry.');
    } finally { if (!this.destroyed && version === this.loadVersion) this.loading.set(false); }
  }

  private async refreshFeeds() {
    const version = ++this.feedVersion;
    const [species, fires] = await Promise.allSettled([
      this.liveSpecies().length ? Promise.resolve(this.liveSpecies()) : this.loadLiveSpecies(), this.loadFireHotspots()
    ]);
    if (this.destroyed || version !== this.feedVersion) return;
    if (species.status === 'fulfilled') this.liveSpecies.set(species.value);
    if (fires.status === 'fulfilled') {
      this.fireHotspots.set(currentHotspots(fires.value.records ?? []));
      this.fireStatus.set(fires.value.status ?? 'empty');
    } else { this.fireStatus.set('unavailable'); }
    this.syncRealMap();
  }

  private async loadMapData(params: URLSearchParams, areaLevel: string) {
    try {
      const [mapResponse, boundaryResponse] = await Promise.all([
        this.fetchJson(`${this.apiBase()}/api/v1/forest/map/hexes?${params}`, 7000),
        this.fetchJson(`${this.apiBase()}/api/v1/forest/map/areas?level=${areaLevel}`, 7000)
      ]);
      return {
        map: mapResponse as { features?: Feature[]; demoData?: boolean },
        boundary: boundaryResponse as { features?: Boundary[] },
        fallback: false
      };
    } catch {
      const boundary = await this.fetchJson('/tunisia-governorates.geojson', 7000) as { features?: Boundary[] };
      return { map: { features: [] }, boundary, fallback: true };
    }
  }

  private async loadLiveSpecies(): Promise<LiveSpecies[]> {
    try {
      const body = await this.fetchJson('https://api.gbif.org/v1/occurrence/search?' + new URLSearchParams({
        country: 'TN', hasCoordinate: 'true', hasGeospatialIssue: 'false', limit: '200', offset: '0'
      }), 12000) as { results?: Array<Record<string, unknown>> };
      const direct = (body.results ?? []).flatMap(result => {
      const latitude = Number(result.decimalLatitude);
      const longitude = Number(result.decimalLongitude);
      if (!Number.isFinite(latitude) || !Number.isFinite(longitude) || !result.scientificName) return [];
      return [{
        key: String(result.key ?? `${latitude}-${longitude}-${result.scientificName}`),
        scientificName: String(result.scientificName),
        commonName: result.vernacularName ? String(result.vernacularName) : undefined,
        latitude, longitude,
        license: result.license ? String(result.license) : undefined,
        source: 'GBIF',
        category: this.gbifCategory(result)
      }];
      });
      if (direct.length) return direct;
    } catch {
      // Fall through to the Forest API when the public GBIF endpoint is unavailable.
    }
    const body = await this.fetchJson(`${this.apiBase()}/api/v1/forest/map/live-species?limit=50`, 5000) as { records?: LiveSpecies[] };
    return (body.records ?? []).map(species => ({ ...species, category: species.category || 'Other' }));
  }

  private gbifCategory(result: Record<string, unknown>): string {
    const taxonClass = String(result.class ?? '').toLowerCase();
    if (taxonClass === 'aves') return 'Bird';
    if (taxonClass === 'mammalia') return 'Mammal';
    if (taxonClass === 'reptilia') return 'Reptile';
    if (taxonClass === 'amphibia') return 'Amphibian';
    if (taxonClass === 'insecta') return 'Insect';
    if (taxonClass === 'actinopterygii') return 'Fish';
    if (taxonClass === 'arachnida') return 'Arachnid';
    if (taxonClass === 'malacostraca') return 'Crustacean';
    if (taxonClass === 'gastropoda' || taxonClass === 'bivalvia') return 'Mollusc';
    if (['magnoliopsida', 'liliopsida', 'pinopsida', 'polypodiopsida'].includes(taxonClass)) return 'Plant';
    return 'Other';
  }

  categoryEmoji(category: string): string {
    return ({
      Bird: '🐦', Mammal: '🦌', Reptile: '🦎', Amphibian: '🐸', Insect: '🦋',
      Fish: '🐟', Plant: '🌿', Arachnid: '🕷️', Crustacean: '🦀', Mollusc: '🐚', Other: '🔎'
    } as Record<string, string>)[category] ?? '🔎';
  }

  private async fetchJson(url: string, timeoutMs: number): Promise<unknown> {
    const controller = new AbortController();
    this.requests.add(controller);
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const response = await fetch(url, { signal: controller.signal });
      if (!response.ok) throw new Error(`Map request failed (${response.status})`);
      return await response.json();
    } finally {
      clearTimeout(timer); this.requests.delete(controller);
    }
  }

  changeMetric(value: string) { this.metric.set(value as Metric); this.writeHash(); void this.load(false); }
  changePercentile(value: string) { this.percentile.set(value as 'all' | 'top20' | 'top10' | 'top5'); this.writeHash(); void this.load(false); }
  changeMode(value: string) { this.mode.set(value as 'hex' | 'gov' | 'del'); this.writeHash(); void this.load(false); }
  changeLayer(value: string) { this.layer.set(value as 'terrain' | 'standard' | 'satellite'); this.writeHash(); this.setTileLayer(); }
  toggleTestFires() { this.showTestFires.update(value => !value); this.syncRealMap(); }
  metricAvailable(metric: string) { return this.features().some(item => item.properties[metric as Metric] != null); }
  selectedProvenance() {
    const metadata = this.selectedDetail()?.metricMetadata;
    return metadata?.[this.metric()];
  }
  toggleFireAlerts() { this.fireAlertsVisible.update(value => !value); this.syncRealMap(); }
  toggleForestSpots() { this.forestSpotsVisible.update(value => !value); this.syncRealMap(); }
  select(feature: Feature) {
    this.pendingSelection = undefined;
    this.selected.set(feature); this.selectedZone.set(null); this.selectedSpecies.set(null);
    this.selectedDetail.set(null); this.selectedFire.set(null); this.selectedForestSpot.set(null); this.writeHash(feature.id);
    this.syncRealMap(); this.revealSelection(); void this.loadCellDetail(feature.id);
  }
  selectZone(zone: ForestZone) { this.pendingSelection = undefined; this.selectedZone.set(zone); this.selected.set(null); this.selectedSpecies.set(null); this.selectedDetail.set(null); this.selectedFire.set(null); this.selectedForestSpot.set(null); this.writeHash(); this.revealSelection(); }
  selectSpecies(species: LiveSpecies) { this.pendingSelection = undefined; this.selectedSpecies.set(species); this.selected.set(null); this.selectedZone.set(null); this.selectedDetail.set(null); this.selectedFire.set(null); this.selectedForestSpot.set(null); this.writeHash(); this.revealSelection(); }
  selectForestSpot(spot: ForestSpot) {
    this.pendingSelection = undefined;
    this.selectedForestSpot.set(spot); this.selected.set(null); this.selectedZone.set(null);
    this.selectedSpecies.set(null); this.selectedDetail.set(null); this.selectedFire.set(null);
    this.revealSelection();
    this.map?.flyTo([spot.latitude, spot.longitude], Math.max(this.map.getZoom(), 10), { duration: .8 });
  }
  selectFire(hotspot: FireHotspot) {
    this.pendingSelection = undefined;
    this.selectedFire.set(hotspot); this.selected.set(null); this.selectedZone.set(null);
    this.selectedSpecies.set(null); this.selectedDetail.set(null); this.selectedForestSpot.set(null);
    this.revealSelection();
    this.map?.flyTo([hotspot.latitude, hotspot.longitude], Math.max(this.map.getZoom(), 10), { duration: .8 });
  }
  closeSelection() { this.pendingSelection = undefined; this.selected.set(null); this.selectedZone.set(null); this.selectedSpecies.set(null); this.selectedDetail.set(null); this.selectedFire.set(null); this.selectedForestSpot.set(null); this.writeHash(); this.syncRealMap(); }
  private revealSelection() {
    if (this.selectionFrame) cancelAnimationFrame(this.selectionFrame);
    this.selectionFrame = requestAnimationFrame(() => {
      if (!this.destroyed) this.host.nativeElement.querySelector('.map-side')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    });
  }
  confidenceLabel(value: string | null) {
    return value === 'h' ? 'High' : value === 'n' ? 'Nominal' : value === 'l' ? 'Low' : 'Not supplied';
  }
  isTestFire(hotspot: FireHotspot): boolean {
    return isTestHotspot(hotspot);
  }

  rings(feature: Boundary) { return feature.geometry.type === 'MultiPolygon'
    ? (feature.geometry.coordinates as number[][][][]).flat()
    : feature.geometry.coordinates as number[][][]; }
  points(ring: number[][]) { return ring.map(([lng, lat]) => { const p = this.project(lng, lat); return `${p.x},${p.y}`; }).join(' '); }
  pointForZone(zone: ForestZone): Point { return this.project(zone.longitude ?? 9.75, zone.latitude ?? 35.9372); }
  pointForSpecies(species: LiveSpecies): Point { return this.project(species.longitude ?? 9.75, species.latitude ?? 35.9372); }
  focusPoint(): Point | null { return this.focus ? this.project(this.focus.longitude, this.focus.latitude) : null; }
  fill(f: Feature) {
    const value = f.properties[this.metric()];
    if (value == null) return '#aeb9b1';
    const values = this.features().map(item => item.properties[this.metric()]).filter((item): item is number => item != null);
    const low = Math.min(...values), high = Math.max(...values);
    const position = high === low ? (value === 0 ? 0 : .5) : (value - low) / (high - low);
    const palette = this.metric() === 'treeCoverLossHa' ? ['#4f8664','#d4ad55','#b94736'] : ['#d69b42','#7ca85a','#246b4b'];
    return palette[position > .66 ? 2 : position > .33 ? 1 : 0];
  }

  private project(lng: number, lat: number): Point {
    const x = ((lng - 7.4) / (11.7 - 7.4)) * 430;
    const y = ((37.7 - lat) / (37.7 - 30.1)) * 620 + 35;
    return { x, y };
  }
  private restoreHash() {
    const values = parseForestMapHash(globalThis.location.hash);
    this.pendingSelection = values.selected;
    this.selected.set(null); this.selectedDetail.set(null); this.selectedZone.set(null);
    this.selectedSpecies.set(null); this.selectedFire.set(null); this.selectedForestSpot.set(null);
    if (values.layer === 'terrain' || values.layer === 'standard' || values.layer === 'satellite') this.layer.set(values.layer);
    this.view.set(values.view);
    const metrics = ['biodiversityScore', 'forestCoverPct', 'observationCount', 'protectedAreaPct', 'treeCoverLossHa', 'speciesRichness', 'threatenedSpeciesCount', 'firePressure', 'speciesAtRisk'];
    if (metrics.includes(values.metric)) this.metric.set(values.metric as Metric);
    if (['all', 'top20', 'top10', 'top5'].includes(values.percentile)) this.percentile.set(values.percentile as 'all' | 'top20' | 'top10' | 'top5');
    if (['hex', 'gov', 'del'].includes(values.mode)) this.mode.set(values.mode as 'hex' | 'gov' | 'del');
    this.map?.setView([values.view.lat, values.view.lng], values.view.zoom);
    this.setTileLayer();
    this.syncRealMap();
  }
  private writeHash(selected = this.selected()?.id ?? this.pendingSelection) {
    if (this.destroyed || !/^#\/?forests(?:\?|$)/.test(location.hash)) return;
    globalThis.history.replaceState(null, '', forestMapHash({ layer: this.layer(), view: this.view(), metric: this.metric(), mode: this.mode(), percentile: this.percentile(), selected })); }
  private captureView() {
    if (!this.map) return;
    const center = this.map.getCenter();
    this.view.set({ lng: center.lng, lat: center.lat, zoom: this.map.getZoom() });
    this.writeHash();
  }
  private syncRealMap() {
    if (!this.map) return;
    this.mapLayer.clearLayers();
    if (this.mode() !== 'hex') for (const boundary of this.boundaries()) for (const ring of this.rings(boundary))
      L.polygon(ring.map(([lng, lat]) => [lat, lng] as [number, number]), { color: '#477856', weight: 1, fillColor: '#8fb58a', fillOpacity: .16 })
        .bindPopup(this.popup(boundary.properties.gouv_fr || boundary.properties.name || 'Administrative area', this.mode() === 'del' ? 'Delegation' : 'Governorate'))
        .addTo(this.mapLayer);
    if (this.mode() === 'hex') for (const feature of this.features())
      L.polygon(feature.geometry.coordinates[0].map(([lng, lat]) => [lat, lng] as [number, number]), { color: this.selected()?.id === feature.id ? '#fff0b0' : '#315e44', weight: this.selected()?.id === feature.id ? 3 : 1, fillColor: this.fill(feature), fillOpacity: .56 })
        .bindPopup(this.popup(feature.properties.governorate || 'Unassigned area', `${this.metric()}: ${feature.properties[this.metric()] ?? 'insufficient data'}`))
        .on('click', () => this.select(feature))
        .addTo(this.mapLayer);
    for (const zone of this.zones) if (zone.latitude !== null && zone.longitude !== null)
      L.circleMarker([zone.latitude, zone.longitude], { radius: 7, color: '#fff', weight: 2, fillColor: '#1f7048', fillOpacity: 1 })
        .bindPopup(this.popup(zone.name, zone.governorate))
        .on('click', () => this.selectZone(zone))
        .addTo(this.mapLayer);
    if (this.forestSpotsVisible()) for (const spot of this.forestSpots()) {
      const icon = L.divIcon({
        className: 'forest-spot-marker',
        html: '<span>🌲</span>',
        iconSize: [42, 42],
        iconAnchor: [21, 21]
      });
      L.marker([spot.latitude, spot.longitude], { icon, zIndexOffset: 800 })
        .bindPopup(this.popup(spot.name, spot.kind))
        .on('click', () => this.selectForestSpot(spot))
        .addTo(this.mapLayer);
    }
    for (const species of this.liveSpecies()) if (species.latitude != null && species.longitude != null) {
      const icon = L.divIcon({
        className: 'live-species-marker',
        html: `<span>${this.categoryEmoji(species.category)}</span>`,
        iconSize: [34, 34],
        iconAnchor: [17, 17]
      });
      L.marker([species.latitude, species.longitude], { icon, zIndexOffset: 600 })
        .bindPopup(this.popup(species.commonName || species.scientificName, `${species.category} · GBIF occurrence · ${species.source}`))
        .on('click', () => this.selectSpecies(species))
        .addTo(this.mapLayer);
    }
    if (this.fireAlertsVisible()) for (const hotspot of this.visibleFires()) {
      const icon = L.divIcon({
        className: 'fire-alert-marker',
        html: '<span><i></i><b>🔥</b></span>',
        iconSize: [46, 46],
        iconAnchor: [23, 23]
      });
      L.marker([hotspot.latitude, hotspot.longitude], { icon, zIndexOffset: 1500 })
        .bindPopup(this.popup('Satellite fire alert', `${this.confidenceLabel(hotspot.confidence)} confidence · ${hotspot.satellite || 'VIIRS'}`))
        .on('click', () => this.selectFire(hotspot))
        .addTo(this.mapLayer);
    }
  }
  private async loadFireHotspots() {
    return await this.fetchJson(`${this.apiBase()}/api/v1/forest/map/fire-hotspots?days=2`, 8000) as {
      status?: 'live' | 'empty' | 'unavailable'; records?: FireHotspot[]
    };
  }
  private async loadCellDetail(h3Index: string) {
    try {
      const detail = await this.fetchJson(`${this.apiBase()}/api/v1/forest/map/cell/${h3Index}`, 8000) as CellDetail;
      if (!this.destroyed && this.selected()?.id === h3Index) this.selectedDetail.set(detail);
    } catch { if (!this.destroyed && this.selected()?.id === h3Index) this.selectedDetail.set(null); }
  }
  private popup(title: string, detail: string) {
    const content = document.createElement('div');
    const heading = document.createElement('strong');
    heading.textContent = title;
    content.append(heading, document.createElement('br'), document.createTextNode(detail));
    return content;
  }
  private syncFocus() {
    if (!this.map) return;
    this.focusMarker?.removeFrom(this.map);
    this.focusMarker = undefined;
    if (!this.focus) return;
    const icon = L.divIcon({
      className: 'forest-focus-marker',
      html: `<span>${this.focus.emoji}</span>`,
      iconSize: [42, 42],
      iconAnchor: [21, 21]
    });
    this.focusMarker = L.marker([this.focus.latitude, this.focus.longitude], { icon, zIndexOffset: 1000 })
      .bindPopup(this.popup(this.focus.name, this.focus.kind === 'observation' ? 'Field observation' : 'Forest record'))
      .addTo(this.map);
    this.map.flyTo([this.focus.latitude, this.focus.longitude], Math.max(this.map.getZoom(), 9), { duration: .8 });
  }
  private setTileLayer() {
    if (!this.map) return;
    this.tileLayer?.removeFrom(this.map);
    const layers = {
      standard: ['https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', '&copy; OpenStreetMap contributors', 18],
      terrain: ['https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png', '&copy; OpenStreetMap contributors, SRTM | OpenTopoMap', 18],
      satellite: ['https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/VIIRS_SNPP_CorrectedReflectance_TrueColor/default/GoogleMapsCompatible_Level9/{z}/{y}/{x}.jpg', 'NASA GIBS · VIIRS true color', 9]
    } as const;
    const [url, attribution, maxNativeZoom] = layers[this.layer()];
    this.tileLayer = L.tileLayer(url, { maxZoom: 18, maxNativeZoom, attribution }).addTo(this.map);
  }
}
