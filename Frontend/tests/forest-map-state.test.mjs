import test from 'node:test';
import assert from 'node:assert/strict';
import { forestMapHash, parseForestMapHash } from '../web.APP/src/forest/forest-map-state.ts';

test('forest map hash round-trips metric, geography, filter and selection', () => {
  const state = { metric: 'forestCoverPct', mode: 'del', percentile: 'top10', selected: '850e0b73fffffff' };
  assert.deepEqual(parseForestMapHash(forestMapHash(state)), state);
  assert.deepEqual(parseForestMapHash('#m=biodiversityScore&u=hex&f=all'), { metric: 'biodiversityScore', mode: 'hex', percentile: 'all', selected: undefined });
});
