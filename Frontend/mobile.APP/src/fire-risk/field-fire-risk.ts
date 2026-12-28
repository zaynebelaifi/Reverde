import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthSession, ROLE_LABELS } from '../../../shared/auth-session';
import { FireRiskApi } from '../../../shared/fire-risk-api';
import { ForestApi } from '../../../shared/forest-api';
import { ForestZone } from '../../../shared/forest-model';
import { CalculatedRisk, RISK_LEVELS, RiskAssessment, RiskLevel, RiskSource } from '../../../shared/fire-risk-model';

type Section = 'risk' | 'check';

/**
 * Field companion for Fire Risk. Everyone signed in sees the latest risk of the forest zones; an officer can also
 * enter the weather seen on site and get a calculated risk (the same flow as the ⚡ button on the web page).
 */
@Component({
  selector: 'app-field-fire-risk',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './field-fire-risk.html',
  styleUrl: './field-fire-risk.css'
})
export class FieldFireRisk {
  private readonly api = inject(FireRiskApi);
  private readonly forest = inject(ForestApi);
  readonly auth = inject(AuthSession);
  readonly roleLabels = ROLE_LABELS;

  readonly section = signal<Section>('risk');
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly zonesError = signal('');
  readonly assessments = signal<RiskAssessment[]>([]);
  readonly zones = signal<ForestZone[]>([]);
  readonly result = signal<CalculatedRisk | null>(null);
  readonly latest = computed(() =>
    [...this.assessments()].sort((a, b) => b.assessedAt.localeCompare(a.assessedAt)).slice(0, 30));

  form = {
    forestZoneId: null as number | null,
    temperatureCelsius: 30 as number | null,
    humidityPercent: 40 as number | null,
    windSpeedKph: 20 as number | null,
    rainfallMm: 0 as number | null
  };

  constructor() {
    effect(() => { if (this.auth.user()) untracked(() => { void this.refresh(); }); });
  }

  async refresh() {
    this.loading.set(true);
    this.error.set('');
    try {
      this.assessments.set(await this.api.assessments());
    } catch (error) {
      this.error.set(this.message(error));
    } finally {
      this.loading.set(false);
    }
    try {
      const zones = await this.forest.zones();
      this.zones.set(zones);
      this.zonesError.set('');
      if (this.form.forestZoneId === null) this.form.forestZoneId = zones[0]?.id ?? null;
    } catch {
      this.zones.set([]);
      this.zonesError.set('Forest zones could not be loaded. Check the connection to the gateway.');
    }
  }

  /** Enters the weather seen on site, then asks for a calculated risk (Fire Risk uses Analytics, or its local rules). */
  async check() {
    const f = this.form;
    if (f.forestZoneId === null) { this.error.set('Choose a forest zone.'); return; }
    if ([f.temperatureCelsius, f.humidityPercent, f.windSpeedKph, f.rainfallMm].some(value => value === null || value === undefined)) {
      this.error.set('Fill in temperature, humidity, wind and rain.');
      return;
    }
    this.saving.set(true);
    this.error.set('');
    this.result.set(null);
    try {
      const weather = await this.api.createWeatherRecord({
        forestZoneId: Number(f.forestZoneId),
        temperatureCelsius: Number(f.temperatureCelsius),
        humidityPercent: Number(f.humidityPercent),
        windSpeedKph: Number(f.windSpeedKph),
        rainfallMm: Number(f.rainfallMm),
        recordedAt: new Date().toISOString()
      });
      this.result.set(await this.api.calculate(weather.id));
      await this.refresh();
    } catch (error) {
      this.error.set(this.message(error));
    } finally {
      this.saving.set(false);
    }
  }

  signIn() { globalThis.location.hash = 'fire-risk'; this.auth.login(); }
  signUp() { globalThis.location.hash = 'fire-risk'; this.auth.register(); }

  zoneName(id: number) { return this.zones().find(zone => zone.id === id)?.name ?? `Zone #${id}`; }
  levelLabel(level: RiskLevel) { return RISK_LEVELS.find(item => item.value === level)?.label ?? level; }
  sourceLabel(source: RiskSource) {
    return source === 'ANALYTICS' ? 'Calculated · Analytics' : source === 'RULES' ? 'Calculated · local rules' : 'Manual · officer';
  }
  private message(error: unknown) { return error instanceof Error ? error.message : 'Something went wrong.'; }
}
