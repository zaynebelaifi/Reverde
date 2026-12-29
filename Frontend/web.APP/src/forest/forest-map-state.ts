export type ForestMapState = {
  layer: string;
  view: { lng: number; lat: number; zoom: number };
  metric: string;
  mode: string;
  percentile: string;
  selected?: string;
};

export function parseForestMapHash(hash: string): ForestMapState {
  const values = new URLSearchParams(hash.replace(/^#/, '').replace(/^.*\?/, ''));
  const view = (values.get('v') ?? '').split(',').map(Number);
  return {
    layer: values.get('l') ?? 'standard',
    view: view.length === 3 && view.every(Number.isFinite) && Math.abs(view[0]) <= 180
      && Math.abs(view[1]) <= 85 && view[2] >= 2 && view[2] <= 18
      ? { lng: view[0], lat: view[1], zoom: view[2] }
      : { lng: 9.75, lat: 35.9372, zoom: 6.22 },
    metric: values.get('m') ?? 'biodiversityScore',
    mode: values.get('u') ?? 'hex',
    percentile: values.get('f') ?? 'all',
    selected: values.get('s') ?? undefined
  };
}

export function forestMapHash(state: ForestMapState): string {
  const values = new URLSearchParams({
    l: state.layer,
    v: `${state.view.lng},${state.view.lat},${state.view.zoom}`,
    m: state.metric,
    u: state.mode,
    f: state.percentile
  });
  if (state.selected) values.set('s', state.selected);
  return `#/forests?${values.toString()}`;
}
