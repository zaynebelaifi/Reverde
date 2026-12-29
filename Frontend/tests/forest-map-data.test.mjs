import test from 'node:test';
import assert from 'node:assert/strict';
import { currentHotspots, isTestHotspot } from '../web.APP/src/forest/forest-map-data.ts';
import { parseForestMapHash, forestMapHash } from '../web.APP/src/forest/forest-map-state.ts';

test('fire data excludes future and invalid coordinates and distinguishes test records', () => {
  const base = { sourceId:'a', source:'NASA FIRMS', detectedAt:'2026-12-29T10:00:00Z', latitude:36, longitude:9 };
  const records = [base, {...base, source:'TEST-FIRMS'}, {...base, latitude:91},
    {...base, detectedAt:'2026-12-30T10:00:00Z'}, {...base, detectedAt:'invalid'}];
  const visible = currentHotspots(records, Date.parse('2026-12-29T11:00:00Z'));
  assert.equal(visible.length,2);
  assert.equal(visible.filter(isTestHotspot).length,1);
  assert.equal(visible.filter(item => !isTestHotspot(item)).length,1);
});

test('shared map links preserve the Forest route and reject impossible viewports', () => {
  const state = parseForestMapHash('#/forests?l=terrain&m=speciesRichness&v=9,36,7');
  assert.ok(forestMapHash(state).startsWith('#/forests?'));
  assert.equal(state.metric,'speciesRichness');
  for (const view of ['999,36,7','9,99,7','9,36,999']) {
    assert.deepEqual(parseForestMapHash(`#/forests?v=${view}`).view,{lng:9.75,lat:35.9372,zoom:6.22});
  }
});
