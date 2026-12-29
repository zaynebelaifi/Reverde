import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FireRiskApi, FireRiskError } from '../../../shared/fire-risk-api';
import { AuthSession, ROLE_LABELS } from '../../../shared/auth-session';
import { LoginPanel } from '../../../shared/login-panel';
import { ForestApi } from '../../../shared/forest-api';
import { ForestZone } from '../../../shared/forest-model';
import {
  RISK_LEVELS, RiskAssessment, RiskAssessmentRequest, RiskLevel, RiskSource, RiskThreshold, RiskThresholdRequest,
  WeatherRecord, WeatherRecordRequest
} from '../../../shared/fire-risk-model';

type Tab = 'dashboard' | 'assessments' | 'weather' | 'thresholds';
type FormTab = Exclude<Tab, 'dashboard'>;
type AssessmentSort = 'newest' | 'highest-risk' | 'lowest-risk' | 'zone';
type HistoryPoint = { row: RiskAssessment; x: number; y: number };
type HistoryBand = { riskLevel: RiskLevel; minimumScore: number; maximumScore: number; y: number; height: number };

@Component({
  selector: 'app-fire-risk-workspace',
  standalone: true,
  imports: [CommonModule, FormsModule, LoginPanel],
  templateUrl: './fire-risk-workspace.html',
  styleUrl: './fire-risk-workspace.css'
})
export class FireRiskWorkspace {
  private readonly api = inject(FireRiskApi);
  private readonly forest = inject(ForestApi);
  /** Reporters view; officers and admins enter weather and risk data; only admins change thresholds. */
  readonly auth = inject(AuthSession);
  readonly roleLabels = ROLE_LABELS;
  readonly riskLevels = RISK_LEVELS;
  readonly tabs: { id: Tab; label: string }[] = [
    { id: 'dashboard', label: 'Dashboard' }, { id: 'assessments', label: 'Risk assessments' },
    { id: 'weather', label: 'Weather records' }, { id: 'thresholds', label: 'Risk thresholds' }
  ];

  readonly tab = signal<Tab>('dashboard');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly loadError = signal('');
  readonly formError = signal('');
  readonly notice = signal('');
  readonly zonesError = signal('');
  readonly zones = signal<ForestZone[]>([]);
  readonly assessments = signal<RiskAssessment[]>([]);
  readonly weatherRecords = signal<WeatherRecord[]>([]);
  readonly thresholds = signal<RiskThreshold[]>([]);
  readonly printingAssessment = signal<RiskAssessment | null>(null);
  readonly printTimestamp = signal(new Date());
  readonly formTab = signal<FormTab | null>(null);
  readonly editingId = signal<number | null>(null);
  readonly assessmentSort = signal<AssessmentSort>('newest');
  readonly assessmentSearch = signal('');
  readonly historyZoneId = signal<number | null>(null);

  readonly orderedAssessments = computed(() => [...this.assessments()].sort((a, b) => Date.parse(b.assessedAt) - Date.parse(a.assessedAt)));
  readonly sortedAssessments = computed(() => {
    const rows = [...this.orderedAssessments()];
    const query = this.assessmentSearch().trim().toLocaleLowerCase();
    let sorted: RiskAssessment[];
    switch (this.assessmentSort()) {
      case 'highest-risk':
        sorted = rows.sort((a, b) => b.riskScore - a.riskScore);
        break;
      case 'lowest-risk':
        sorted = rows.sort((a, b) => a.riskScore - b.riskScore);
        break;
      case 'zone':
        sorted = rows.sort((a, b) => this.zoneName(a.forestZoneId).localeCompare(this.zoneName(b.forestZoneId)));
        break;
      default:
        sorted = rows;
    }
    if (!query) return sorted;
    return sorted.filter(row => {
      const zone = this.zoneFor(row.forestZoneId);
      const fields = [this.zoneName(row.forestZoneId), zone?.governorate, row.riskScore,
        row.riskLevel, this.levelLabel(row.riskLevel), row.source, this.sourceLabel(row.source)];
      return fields.some(value => String(value ?? '').toLocaleLowerCase().includes(query));
    });
  });
  readonly orderedWeather = computed(() => [...this.weatherRecords()].sort((a, b) => Date.parse(b.recordedAt) - Date.parse(a.recordedAt)));
  readonly historyZoneIds = computed(() => [...new Set(this.assessments().map(row => row.forestZoneId))]
    .sort((a, b) => this.zoneName(a).localeCompare(this.zoneName(b))));
  readonly activeHistoryZoneId = computed(() => {
    const zones = this.historyZoneIds();
    const selected = this.historyZoneId();
    return selected !== null && zones.includes(selected) ? selected : zones[0] ?? null;
  });
  readonly historyAssessments = computed(() => {
    const zoneId = this.activeHistoryZoneId();
    if (zoneId === null) return [];
    return this.assessments().filter(row => row.forestZoneId === zoneId)
      .sort((a, b) => Date.parse(a.assessedAt) - Date.parse(b.assessedAt) || a.id - b.id);
  });
  readonly historyPoints = computed<HistoryPoint[]>(() => {
    const rows = this.historyAssessments();
    return rows.map((row, index) => ({
      row,
      x: rows.length < 2 ? 342 : 64 + index * (556 / (rows.length - 1)),
      y: this.historyY(row.riskScore)
    }));
  });
  readonly historyPolyline = computed(() => this.historyPoints().map(point => `${point.x},${point.y}`).join(' '));
  readonly historyBands = computed<HistoryBand[]>(() => {
    const ranges = this.thresholds().length ? this.thresholds() : [
      { riskLevel: 'LOW' as RiskLevel, minimumScore: 0, maximumScore: 25 },
      { riskLevel: 'MODERATE' as RiskLevel, minimumScore: 26, maximumScore: 60 },
      { riskLevel: 'HIGH' as RiskLevel, minimumScore: 61, maximumScore: 80 },
      { riskLevel: 'VERY_HIGH' as RiskLevel, minimumScore: 81, maximumScore: 100 }
    ];
    return ranges.map(range => ({ ...range, y: this.historyY(range.maximumScore),
      height: Math.max(0, (range.maximumScore - range.minimumScore) * 1.8) }));
  });
  readonly severeCount = computed(() => this.assessments().filter(a => a.riskLevel === 'HIGH' || a.riskLevel === 'VERY_HIGH').length);
  readonly averageScore = computed(() => {
    const rows = this.assessments();
    return rows.length ? Math.round(rows.reduce((sum, row) => sum + row.riskScore, 0) / rows.length) : 0;
  });
  readonly levelCounts = computed(() => Object.fromEntries(RISK_LEVELS.map(level => [level.value,
    this.assessments().filter(row => row.riskLevel === level.value).length])) as Record<RiskLevel, number>);
  readonly maxLevelCount = computed(() => Math.max(1, ...Object.values(this.levelCounts())));

  assessmentForm: RiskAssessmentRequest = this.emptyAssessment();
  weatherForm: WeatherRecordRequest = this.emptyWeather();
  thresholdForm: RiskThresholdRequest = { riskLevel: 'LOW', minimumScore: 0, maximumScore: 25 };

  constructor() {
    effect(() => { if (this.auth.user()) untracked(() => { void this.refresh(); }); });
  }

  async open(tab: Tab) {
    this.tab.set(tab);
    this.closeForm();
    await this.refresh();
  }

  async refresh() {
    this.loading.set(true);
    this.loadError.set('');
    try {
      const [assessments, weather, thresholds] = await Promise.all([
        this.api.assessments(), this.api.weatherRecords(), this.api.thresholds()
      ]);
      this.assessments.set(assessments);
      this.weatherRecords.set(weather);
      this.thresholds.set(thresholds);
    } catch (error) {
      this.loadError.set(this.message(error));
    } finally {
      this.loading.set(false);
    }
    await this.loadZones();
  }

  /** Forest zones come from Biodiversity; Fire Risk stores only their numeric id. */
  private async loadZones() {
    try {
      this.zones.set(await this.forest.zones());
      this.zonesError.set('');
    } catch {
      this.zones.set([]);
      this.zonesError.set('Forest zones could not be loaded. Check that the Biodiversity service is running.');
    }
  }

  sourceLabel(source: RiskSource) {
    return source === 'ANALYTICS' ? 'Calculated · Analytics' : source === 'RULES' ? 'Calculated · local rules' : 'Manual · officer';
  }

  zoneName(id: number | null) {
    if (id === null) return '';
    return this.zones().find(zone => zone.id === id)?.name ?? `Zone #${id}`;
  }

  zoneFor(id: number) { return this.zones().find(zone => zone.id === id) ?? null; }
  historyY(score: number) { return 220 - Math.max(0, Math.min(100, score)) * 1.8; }
  historyPointLabel(row: RiskAssessment) {
    const weather = this.weatherFor(row.weatherRecordId);
    const temperature = weather ? ` · ${weather.temperatureCelsius} °C` : '';
    return `${new Date(row.assessedAt).toLocaleString()} · ${row.riskScore} / 100 · ${this.levelLabel(row.riskLevel)}${temperature}`;
  }

  /** Asks Analytics (through Fire Risk) for a score and saves the assessment (contract C17). */
  async calculate(row: WeatherRecord) {
    this.saving.set(true);
    this.loadError.set('');
    this.notice.set('');
    try {
      const result = await this.api.calculate(row.id);
      this.notice.set(`Risk calculated for ${this.zoneName(row.forestZoneId)}: score ${result.assessment.riskScore} (${this.levelLabel(result.assessment.riskLevel)}), source ${result.source}.`);
      await this.refresh();
    } catch (error) {
      this.loadError.set(this.message(error));
    } finally { this.saving.set(false); }
  }

  newAssessment() { this.assessmentForm = this.emptyAssessment(); this.showForm('assessments'); }
  editAssessment(row: RiskAssessment) {
    this.assessmentForm = { forestZoneId: row.forestZoneId, riskScore: row.riskScore, riskLevel: row.riskLevel,
      assessedAt: this.toLocalDateTime(row.assessedAt), weatherRecordId: row.weatherRecordId };
    this.showForm('assessments', row.id);
  }
  printAssessment(row: RiskAssessment) {
    this.printTimestamp.set(new Date());
    this.printingAssessment.set(row);
    window.setTimeout(() => window.print(), 100);
  }
  newWeather() { this.weatherForm = this.emptyWeather(); this.showForm('weather'); }
  editWeather(row: WeatherRecord) {
    this.weatherForm = { forestZoneId: row.forestZoneId, temperatureCelsius: row.temperatureCelsius,
      humidityPercent: row.humidityPercent, windSpeedKph: row.windSpeedKph, rainfallMm: row.rainfallMm,
      recordedAt: this.toLocalDateTime(row.recordedAt) };
    this.showForm('weather', row.id);
  }
  newThreshold() { this.thresholdForm = { riskLevel: this.firstUnusedLevel(), minimumScore: 0, maximumScore: 25 }; this.showForm('thresholds'); }
  editThreshold(row: RiskThreshold) {
    this.thresholdForm = { riskLevel: row.riskLevel, minimumScore: row.minimumScore, maximumScore: row.maximumScore };
    this.showForm('thresholds', row.id);
  }

  async saveAssessment() {
    // The risk level is not sent: the server calculates it from the score and the thresholds.
    const { riskLevel: _calculatedByTheServer, ...form } = this.assessmentForm;
    const body = { ...form, forestZoneId: Number(this.assessmentForm.forestZoneId), assessedAt: this.toInstant(this.assessmentForm.assessedAt),
      weatherRecordId: this.assessmentForm.weatherRecordId ? Number(this.assessmentForm.weatherRecordId) : null };
    const id = this.editingId();
    await this.submit(id === null ? this.api.createAssessment(body) : this.api.updateAssessment(id, body), 'Risk assessment saved.');
  }
  async saveWeather() {
    const body = { ...this.weatherForm, forestZoneId: Number(this.weatherForm.forestZoneId), recordedAt: this.toInstant(this.weatherForm.recordedAt) };
    const id = this.editingId();
    await this.submit(id === null ? this.api.createWeatherRecord(body) : this.api.updateWeatherRecord(id, body), 'Weather record saved.');
  }
  async saveThreshold() {
    const id = this.editingId();
    await this.submit(id === null ? this.api.createThreshold(this.thresholdForm) : this.api.updateThreshold(id, this.thresholdForm), 'Risk threshold saved.');
  }

  async deleteAssessment(row: RiskAssessment) {
    if (!window.confirm(`Delete the ${this.levelLabel(row.riskLevel).toLowerCase()} assessment for ${this.zoneName(row.forestZoneId)}?`)) return;
    await this.mutate(this.api.deleteAssessment(row.id));
  }
  async deleteWeather(row: WeatherRecord) {
    if (!window.confirm(`Delete the weather record for ${this.zoneName(row.forestZoneId)}?`)) return;
    await this.mutate(this.api.deleteWeatherRecord(row.id));
  }
  async deleteThreshold(row: RiskThreshold) {
    if (!window.confirm(`Delete the ${this.levelLabel(row.riskLevel).toLowerCase()} risk threshold?`)) return;
    await this.mutate(this.api.deleteThreshold(row.id));
  }

  private async submit(request: Promise<unknown>, success: string) {
    this.saving.set(true);
    this.formError.set('');
    try {
      await request;
      this.formTab.set(null);
      await this.refresh();
    } catch (error) {
      this.formError.set(this.message(error));
    } finally { this.saving.set(false); }
  }

  private async mutate(request: Promise<unknown>) {
    this.loadError.set('');
    try { await request; await this.refresh(); }
    catch (error) { this.loadError.set(this.message(error)); }
  }

  private showForm(tab: FormTab, id: number | null = null) {
    this.formError.set('');
    this.editingId.set(id);
    this.formTab.set(tab);
  }
  closeForm() { this.formTab.set(null); this.editingId.set(null); this.formError.set(''); }
  private emptyAssessment(): RiskAssessmentRequest {
    return { forestZoneId: this.zones()[0]?.id ?? null, riskScore: 0, riskLevel: 'LOW', assessedAt: this.nowLocal(), weatherRecordId: null };
  }
  private emptyWeather(): WeatherRecordRequest {
    return { forestZoneId: this.zones()[0]?.id ?? null, temperatureCelsius: 25, humidityPercent: 50, windSpeedKph: 0, rainfallMm: 0, recordedAt: this.nowLocal() };
  }
  private nowLocal() { const date = new Date(); date.setMinutes(date.getMinutes() - date.getTimezoneOffset()); return date.toISOString().slice(0, 16); }
  private toLocalDateTime(value: string) { const date = new Date(value); date.setMinutes(date.getMinutes() - date.getTimezoneOffset()); return date.toISOString().slice(0, 16); }
  private toInstant(value: string) { return new Date(value).toISOString(); }
  private firstUnusedLevel(): RiskLevel { return RISK_LEVELS.find(level => !this.thresholds().some(row => row.riskLevel === level.value))?.value ?? 'LOW'; }
  private message(error: unknown) { return error instanceof FireRiskError || error instanceof Error ? error.message : 'Unexpected error.'; }

  levelLabel(level: RiskLevel) { return RISK_LEVELS.find(option => option.value === level)?.label ?? level; }
  scoreWidth(score: number) { return Math.max(0, Math.min(100, score)); }
  scoreClass(score: number) { return score >= 81 ? 'very-high' : score >= 61 ? 'high' : score >= 26 ? 'moderate' : 'low'; }
  levelWidth(level: RiskLevel) { return Math.round(this.levelCounts()[level] * 100 / this.maxLevelCount()); }
  weatherFor(id: number | null) { return id === null ? null : this.weatherRecords().find(row => row.id === id) ?? null; }
  weatherInUse(id: number) { return this.assessments().some(row => row.weatherRecordId === id); }
}
