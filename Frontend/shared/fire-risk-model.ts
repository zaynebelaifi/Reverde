export type RiskLevel = 'LOW' | 'MODERATE' | 'HIGH' | 'VERY_HIGH';

export interface WeatherRecord {
  id: number;
  forestZone: string;
  temperatureCelsius: number;
  humidityPercent: number;
  windSpeedKph: number;
  rainfallMm: number;
  recordedAt: string;
}

export interface WeatherRecordRequest {
  forestZone: string;
  temperatureCelsius: number;
  humidityPercent: number;
  windSpeedKph: number;
  rainfallMm: number;
  recordedAt: string;
}

export interface RiskAssessment {
  id: number;
  forestZone: string;
  riskScore: number;
  riskLevel: RiskLevel;
  assessedAt: string;
  weatherRecordId: number | null;
}

export interface RiskAssessmentRequest {
  forestZone: string;
  riskScore: number;
  riskLevel: RiskLevel;
  assessedAt: string;
  weatherRecordId: number | null;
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
