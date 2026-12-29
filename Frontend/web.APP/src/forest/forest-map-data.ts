export interface FireHotspot {
  sourceId: string; detectedAt: string; latitude: number; longitude: number;
  confidence: string | null; satellite: string | null; brightness: number | null;
  frp: number | null; dayNight: string | null; source: string;
}

/** Keep synthetic fixtures separate and reject future/malformed detections. */
export function currentHotspots(records: FireHotspot[], now = Date.now()): FireHotspot[] {
  return records.filter(item => Number.isFinite(item.latitude) && Number.isFinite(item.longitude)
      && Math.abs(item.latitude) <= 90 && Math.abs(item.longitude) <= 180
      && Number.isFinite(Date.parse(item.detectedAt)) && Date.parse(item.detectedAt) <= now)
    .sort((a, b) => Date.parse(b.detectedAt) - Date.parse(a.detectedAt));
}

export function isTestHotspot(item: FireHotspot): boolean { return item.source.startsWith('TEST'); }

