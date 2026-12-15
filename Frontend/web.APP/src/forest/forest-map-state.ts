export type ForestMapState = { metric: string; mode: string; percentile: string; selected?: string };

export function parseForestMapHash(hash: string): ForestMapState {
  const values = new URLSearchParams(hash.replace(/^#/, '').replace(/^.*\?/, ''));
  return { metric: values.get('m') ?? 'biodiversityScore', mode: values.get('u') ?? 'hex', percentile: values.get('f') ?? 'all', selected: values.get('s') ?? undefined };
}

export function forestMapHash(state: ForestMapState): string {
  const values = new URLSearchParams({ m: state.metric, u: state.mode, f: state.percentile });
  if (state.selected) values.set('s', state.selected);
  return `#${values.toString()}`;
}
