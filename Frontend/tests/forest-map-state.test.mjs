import test from 'node:test';
import assert from 'node:assert/strict';
import { forestMapHash, parseForestMapHash } from '../web.APP/src/forest/forest-map-state.ts';

test('forest map hash round-trips metric, geography, filter and selection', () => {
  const state = { layer: 'terrain', view: { lng: 9.75, lat: 35.9372, zoom: 6.22 }, metric: 'forestCoverPct', mode: 'del', percentile: 'top10', selected: '850e0b73fffffff' };
  assert.deepEqual(parseForestMapHash(forestMapHash(state)), state);
  assert.deepEqual(parseForestMapHash('#m=biodiversityScore&u=hex&f=all'), { layer: 'standard', view: { lng: 9.75, lat: 35.9372, zoom: 6.22 }, metric: 'biodiversityScore', mode: 'hex', percentile: 'all', selected: undefined });
});
