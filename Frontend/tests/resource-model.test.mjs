import test from 'node:test';
import assert from 'node:assert/strict';
import { clean, isAllocatable, problemMessage, projectLabel, projectsProblem, stockLevel, toQuery, utilisation } from '../shared/resource-model.ts';

test('equipment filters become a query string without empty values', () => {
  assert.equal(toQuery({ name: ' pump ', categoryId: 2, condition: '', lowStock: false, page: 0, size: 8 }), '?name=pump&categoryId=2&page=0&size=8');
  assert.equal(toQuery({ status: 'ACTIVE', recoveryProjectId: null }), '?status=ACTIVE');
  assert.equal(toQuery({}), '');
});

test('server problems become one readable message', () => {
  assert.equal(problemMessage(409, { title: 'Insufficient stock', detail: 'Equipment 1 has 2 unit(s) available, 5 requested', available: 2, requested: 5 }),
    'Insufficient stock: 2 units available, 5 requested.');
  assert.equal(problemMessage(400, { title: 'Validation failed', errors: { name: 'must not be blank', quantity: 'must be greater than 0' } }),
    'name: must not be blank · quantity: must be greater than 0');
  assert.equal(problemMessage(409, { detail: "A category named 'Vehicles' already exists" }), "A category named 'Vehicles' already exists");
  assert.match(problemMessage(0, null), /Gateway unreachable/);
  assert.match(problemMessage(503, ''), /Resource service unavailable/);
});

test('only usable equipment can be allocated', () => {
  assert.equal(isAllocatable('NEW'), true);
  assert.equal(isAllocatable('FAIR'), true);
  assert.equal(isAllocatable('NEEDS_REPAIR'), false);
  assert.equal(isAllocatable('OUT_OF_SERVICE'), false);
});

test('dashboard ratios stay between 0 and 100', () => {
  assert.equal(utilisation({ availableUnits: 75, allocatedUnits: 25 }), 25);
  assert.equal(utilisation({ availableUnits: 0, allocatedUnits: 0 }), 0);
  assert.equal(stockLevel({ quantity: 3, minimumStock: 3 }), 50);
  assert.equal(stockLevel({ quantity: 500, minimumStock: 3 }), 100);
  assert.equal(stockLevel({ quantity: 4, minimumStock: 0 }), 100);
});

test('blank text fields are sent as null', () => {
  assert.deepEqual(clean({ name: '  Fire hose ', description: '   ', quantity: 0, location: null }), { name: 'Fire hose', description: null, quantity: 0, location: null });
});

test('recovery projects are shown by name, or by the start of their UUID', () => {
  const projects = [{ id: '3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11', name: 'Tabarka replanting' }];
  assert.equal(projectLabel('3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11', projects), 'Tabarka replanting');
  assert.equal(projectLabel('00000000-0000-0000-0000-000000000099', projects), 'Project 00000000…');
  assert.equal(projectLabel(null, projects), '—');
});

test('an unreadable project list says why: signed out, wrong role, or recovery-service down', () => {
  assert.match(projectsProblem(401, false), /^Sign in/);
  assert.match(projectsProblem(403, true), /officer or administrator role is required/);
  assert.match(projectsProblem(503, true), /recovery-service is not available/);
  assert.match(projectsProblem(0, false), /recovery-service is not available/);
});

test('the PDF export keeps the filters but not the page of the screen', async () => {
  const { exportQuery } = await import('../shared/resource-model.ts');
  assert.equal(exportQuery({ name: 'pump', categoryId: 2, lowStock: false, page: 3, size: 8, sort: 'quantity,asc' }), '?name=pump&categoryId=2&sort=quantity%2Casc');
  assert.equal(exportQuery({ search: 'north side', status: 'ACTIVE', page: 0, size: 8 }), '?search=north+side&status=ACTIVE');
});
