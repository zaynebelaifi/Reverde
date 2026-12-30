import test from 'node:test';
import assert from 'node:assert/strict';
import { DEFAULT_SORT, SORT_OPTIONS, activityQuery, projectName, registrationQuery, volunteerQuery } from '../shared/volunteer-model.ts';
import { toQuery } from '../shared/resource-model.ts';

test('activities show the recovery project name received from recovery-service', () => {
  const projects = [{ id: '28012ae7-6c30-499e-b32c-a9f43f8df673', name: 'Tabarka replanting' }];
  assert.equal(projectName('28012ae7-6c30-499e-b32c-a9f43f8df673', projects), 'Tabarka replanting');
  assert.equal(projectName('9a1b2c3d-0000-4000-8000-000000000000', projects), 'Project 9a1b2c3d…');
  assert.equal(projectName(null, projects), 'General forest activity');
});

test('search, choice and sort become the query of volunteer-service', () => {
  assert.equal(toQuery(volunteerQuery({ search: ' amira ', choice: 'LIMITED', sort: 'name,desc' })), '?search=amira&availability=LIMITED&sort=name%2Cdesc');
  assert.equal(toQuery(activityQuery({ search: '', choice: '', sort: 'date,asc' })), '?sort=date%2Casc');
  // 'false' is a real choice (not attended) and must be sent
  assert.equal(toQuery(registrationQuery({ search: '', choice: 'false', sort: 'id,desc' })), '?attended=false&sort=id%2Cdesc');
});

test('the default sort of every list is one of its options', () => {
  for (const [kind, options] of Object.entries(SORT_OPTIONS)) assert.ok(options.some(option => option.value === DEFAULT_SORT[kind]), kind);
});
