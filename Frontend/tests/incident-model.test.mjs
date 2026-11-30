import test from 'node:test';
import assert from 'node:assert/strict';
import { assessmentValidation, filterIncidents, incidentProblem, incidentValidation, nextStatus } from '../shared/incident-model.ts';

test('incident forms accept zero coordinates and reject invalid dates, zones, and locations', () => {
  const valid = { forestZoneId: 1, fireDate: '2026-11-30', latitude: 0, longitude: 0 };
  assert.equal(incidentValidation(valid, '2026-11-30'), '');
  for (const patch of [{ latitude: null }, { latitude: 91 }, { longitude: -181 }, { forestZoneId: 0 },
    { forestZoneId: 1.2 }, { fireDate: '2026-12-01' }, { fireDate: '2026-02-30' }]) {
    assert.notEqual(incidentValidation({ ...valid, ...patch }, '2026-11-30'), '');
  }
});
test('assessments require an incident and nonnegative area, preserving zero area', () => {
  const valid = { incidentId: 1, burnedAreaHa: 0, severity: 'LOW', notes: '' };
  assert.equal(assessmentValidation(valid), '');
  for (const patch of [{ incidentId: null }, { burnedAreaHa: -1 }, { burnedAreaHa: null }, { severity: ' ' }, { notes: 'a'.repeat(4001) }]) {
    assert.notEqual(assessmentValidation({ ...valid, ...patch }), '');
  }
});
test('UI status actions follow the backend workflow without reopening or skipping verification', () => {
  assert.equal(nextStatus('REPORTED'), 'VERIFIED');
  assert.equal(nextStatus('VERIFIED'), 'CLOSED');
  assert.equal(nextStatus('CLOSED'), null);
});
test('incident search combines status, date range, and zone without changing source records', () => {
  const records = [
    { id: 1, forestZoneId: 12, fireDate: '2026-11-01', status: 'REPORTED' },
    { id: 2, forestZoneId: 12, fireDate: '2026-11-20', status: 'VERIFIED' },
    { id: 3, forestZoneId: 8, fireDate: '2026-11-25', status: 'VERIFIED' }
  ];
  assert.deepEqual(filterIncidents(records, { query: '12', status: 'VERIFIED', from: '2026-11-10', to: '2026-11-30', sort: 'newest' }).map(item => item.id), [2]);
  assert.deepEqual(filterIncidents(records, { query: '', status: '', from: '', to: '', sort: 'newest' }).map(item => item.id), [3, 2, 1]);
  assert.deepEqual(records.map(item => item.id), [1, 2, 3]);
});
test('backend conflict and validation details remain readable to the user', () => {
  assert.equal(incidentProblem(409, { detail: 'Cannot delete an incident with damage assessments' }), 'Cannot delete an incident with damage assessments');
  assert.equal(incidentProblem(400, { errors: { latitude: 'Invalid latitude' } }), 'Invalid latitude');
  assert.match(incidentProblem(503, null), /incident service is unavailable/);
});
