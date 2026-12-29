export type RiskLevel = 'LOW' | 'MODERATE' | 'HIGH' | 'VERY_HIGH';

export interface WeatherRecord {
  id: number;
  forestZoneId: number;
  temperatureCelsius: number;
  humidityPercent: number;
  windSpeedKph: number;
  rainfallMm: number;
  recordedAt: string;
}

export interface WeatherRecordRequest {
  forestZoneId: number | null;
  temperatureCelsius: number;
  humidityPercent: number;
  windSpeedKph: number;
  rainfallMm: number;
  recordedAt: string;
}

/** Where an assessment came from: typed by an officer, calculated by Analytics, or by the local rules. */
export type RiskSource = 'MANUAL' | 'ANALYTICS' | 'RULES';

export interface RiskAssessment {
  id: number;
  forestZoneId: number;
  riskScore: number;
  riskLevel: RiskLevel;
  assessedAt: string;
  weatherRecordId: number | null;
  source: RiskSource;
}

export interface RiskAssessmentRequest {
  forestZoneId: number | null;
  riskScore: number;
  /** Optional: the server calculates the level from the score and the thresholds. */
  riskLevel?: RiskLevel;
  assessedAt: string;
  weatherRecordId: number | null;
}

/** Result of POST /risk-assessments/calculate: source is ANALYTICS, or RULES when Analytics was unavailable. */
export interface CalculatedRisk {
  assessment: RiskAssessment;
  source: 'ANALYTICS' | 'RULES';
  modelVersion: string | null;
}

export interface RiskThreshold {
  id: number;
  riskLevel: RiskLevel;
  minimumScore: number;
  maximumScore: number;
}

export interface RiskThresholdRequest {
  riskLevel: RiskLevel;
  minimumScore: number;
  maximumScore: number;
}

export const RISK_LEVELS: { value: RiskLevel; label: string }[] = [
  { value: 'LOW', label: 'Low' },
  { value: 'MODERATE', label: 'Moderate' },
  { value: 'HIGH', label: 'High' },
  { value: 'VERY_HIGH', label: 'Very high' }
];
