import test from 'node:test';
import assert from 'node:assert/strict';
import { projectName } from '../shared/volunteer-model.ts';

test('activities show the recovery project name received from recovery-service', () => {
  const projects = [{ id: '28012ae7-6c30-499e-b32c-a9f43f8df673', name: 'Tabarka replanting' }];
  assert.equal(projectName('28012ae7-6c30-499e-b32c-a9f43f8df673', projects), 'Tabarka replanting');
  assert.equal(projectName('9a1b2c3d-0000-4000-8000-000000000000', projects), 'Project 9a1b2c3d…');
  assert.equal(projectName(null, projects), 'General forest activity');
});
