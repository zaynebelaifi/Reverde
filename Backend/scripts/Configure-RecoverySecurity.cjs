// Local development only. Creates missing clients and audience mappers without rotating secrets.
const fs = require('fs');
const path = require('path');
const base = process.env.KEYCLOAK_URL || 'http://localhost:8180';
const realm = 'reverde';
const apply = process.argv.includes('--apply');
const localDefaults = process.argv.includes('--local-defaults');
const username = process.env.KEYCLOAK_ADMIN_USER || (localDefaults ? 'admin' : '');
const password = process.env.KEYCLOAK_ADMIN_PASSWORD || (localDefaults ? 'admin' : '');
async function main() {
  if (!apply || !username || !password) {
    console.log('Set KEYCLOAK_ADMIN_USER and KEYCLOAK_ADMIN_PASSWORD, then run with --apply. For the default local dev admin only, use --apply --local-defaults.');
    process.exitCode = 1;
    return;
  }
  const tokenResponse = await fetch(base + '/realms/master/protocol/openid-connect/token', {
    method: 'POST', body: new URLSearchParams({ grant_type: 'password', client_id: 'admin-cli', username, password }),
    signal: AbortSignal.timeout(15000)
  });
  if (!tokenResponse.ok) throw Error('Keycloak admin login failed (' + tokenResponse.status + ').');
  const token = (await tokenResponse.json()).access_token;
  async function api(method, endpoint, body) {
    const response = await fetch(base + '/admin/realms/' + realm + endpoint, {
      method, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body), signal: AbortSignal.timeout(15000)
    });
    if (!response.ok) throw Error(method + ' ' + endpoint.split('?')[0] + ' failed (' + response.status + ').');
    const text = await response.text();
    return text ? JSON.parse(text) : null;
  }
  async function findClient(clientId) {
    const clients = await api('GET', '/clients?clientId=' + encodeURIComponent(clientId));
    return clients.find(c => c.clientId === clientId);
  }
  async function audience(client, target) {
    const endpoint = '/clients/' + client.id + '/protocol-mappers/models';
    const name = 'reverde-audience-' + target;
    const mappers = await api('GET', endpoint);
    if (mappers.some(m => m.name === name)) return;
    await api('POST', endpoint, { name, protocol: 'openid-connect', protocolMapper: 'oidc-audience-mapper',
      config: { 'included.custom.audience': target, 'access.token.claim': 'true', 'id.token.claim': 'false' } });
  }
  async function ensureRealmRole(name, description) {
    const roles = await api('GET', '/roles');
    let role = roles.find(item => item.name === name);
    if (!role) {
      await api('POST', '/roles', { name, description });
      role = (await api('GET', '/roles')).find(item => item.name === name);
    }
    if (!role) throw Error('Could not create realm role ' + name + '.');
  }
  async function grantUserManagement(client) {
    const management = await findClient('realm-management');
    if (!management) throw Error('Keycloak realm-management client was not found.');
    const serviceUser = await api('GET', '/clients/' + client.id + '/service-account-user');
    const current = await api('GET', '/users/' + serviceUser.id + '/role-mappings/clients/' + management.id);
    const wanted = ['manage-users', 'view-users', 'query-users', 'view-realm'];
    const required = [];
    for (const name of wanted) {
      const role = await api('GET', '/clients/' + management.id + '/roles/' + encodeURIComponent(name));
      required.push(role);
    }
    const missingAssignments = required.filter(role => !current.some(existing => existing.id === role.id));
    if (missingAssignments.length) {
      await api('POST', '/users/' + serviceUser.id + '/role-mappings/clients/' + management.id, missingAssignments);
    }
    // Keycloak omits assigned client roles from client-credentials tokens when a client's
    // scope is restricted. Add the same least-privilege roles to this client's scope so
    // the admin REST API can authorize the service account with its issued token.
    const scope = await api('GET', '/clients/' + client.id + '/scope-mappings/clients/' + management.id);
    const missingScope = required.filter(role => !scope.some(existing => existing.id === role.id));
    if (missingScope.length) {
      await api('POST', '/clients/' + client.id + '/scope-mappings/clients/' + management.id, missingScope);
    }
  }
  function saveSecret(service, secret) {
    if (!secret || /[\r\n]/.test(secret)) throw Error('Invalid client secret.');
    const file = path.join(__dirname, '..', service, '.env');
    const key = service.replace('-service', '').toUpperCase() + '_OAUTH_CLIENT_SECRET';
    let content = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
    const line = key + '=' + secret;
    const re = new RegExp('^' + key + '=.*$', 'm');
    content = re.test(content) ? content.replace(re, line) : content.replace(/\s*$/, '') + '\n' + line + '\n';
    fs.writeFileSync(file, content, { mode: 0o600 });
    // In Docker this script runs as root while the services run as another user, which must be able to read the file.
    if (process.getuid && process.getuid() === 0) fs.chmodSync(file, 0o644);
  }
  const app = await findClient('reverde-app');
  if (!app) throw Error('The reverde-app client was not found.');
  // Cloud deployment (docker-compose.cloud.yml): the public address of the website may use the login page too.
  const web = (process.env.PUBLIC_WEB_URL || '').replace(/\/+$/, '');
  if (web && !app.redirectUris.includes(web + '/*')) {
    await api('PUT', '/clients/' + app.id, { ...app, redirectUris: [...app.redirectUris, web + '/*'] });
  }
  await audience(app, 'recovery-service');
  await audience(app, 'incident-service');
  await ensureRealmRole('VOLUNTEER', 'Can browse recovery activities and manage their own enrollments.');
  for (const [id, target] of [['recovery-service','incident-service'], ['resource-service','recovery-service'],
    ['volunteer-service','recovery-service']]) {
    let client = await findClient(id);
    if (!client) {
      await api('POST', '/clients', { clientId: id, protocol: 'openid-connect', enabled: true, publicClient: false,
        serviceAccountsEnabled: true, standardFlowEnabled: false, directAccessGrantsEnabled: false,
        implicitFlowEnabled: false, fullScopeAllowed: false });
      client = await findClient(id);
    }
    if (!client || client.publicClient || !client.serviceAccountsEnabled || !client.enabled)
      throw Error('Existing client ' + id + ' is not an enabled confidential service-account client. Review it in Keycloak.');
    await audience(client, target);
    if (id === 'volunteer-service') await grantUserManagement(client);
    const credential = await api('GET', '/clients/' + client.id + '/client-secret');
    saveSecret(id, credential.value);
    console.log('Configured ' + id + ' → ' + target + '; local secret saved.');
  }
  console.log('Keycloak configuration complete. Restart the affected services to load the new settings.');
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
