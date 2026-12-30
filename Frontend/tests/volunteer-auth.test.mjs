import test from 'node:test';
import assert from 'node:assert/strict';
import { ROLE_LABELS, TOKEN_PATHS, userFromToken } from '../shared/keycloak-token.ts';

function token(roles) {
  const payload = Buffer.from(JSON.stringify({ sub: 'kc-volunteer-1', name: 'Amira Volunteer', email: 'amira@example.tn',
    realm_access: { roles } })).toString('base64url');
  return `header.${payload}.signature`;
}

test('volunteer role is recognized and takes precedence over the default reporter role', () => {
  const user = userFromToken(token(['REPORTER', 'VOLUNTEER']));
  assert.equal(user.role, 'VOLUNTEER');
  assert.equal(ROLE_LABELS[user.role], 'Volunteer');
});

test('volunteer gateway requests carry the access token', () => {
  assert.equal(TOKEN_PATHS.test('/volunteers/api/activities'), true);
  assert.equal(TOKEN_PATHS.test('/volunteers/hello'), true);
});

test('resource gateway requests carry the access token', () => {
  assert.equal(TOKEN_PATHS.test('/resources/api/equipment'), true);
});
