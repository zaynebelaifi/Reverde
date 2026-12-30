// Runs in the job keycloak-setup: copies the .env files of the services into the Secret service-clients.
const fs = require('fs');
const account = '/var/run/secrets/kubernetes.io/serviceaccount/';
const namespace = fs.readFileSync(account + 'namespace', 'utf8');
const url = `https://kubernetes.default.svc/api/v1/namespaces/${namespace}/secrets`;
const stringData = {};
for (const service of ['recovery-service', 'volunteer-service', 'resource-service'])
  stringData[service + '.env'] = fs.readFileSync(`/backend/${service}/.env`, 'utf8');
const send = (method, address, type, body) => fetch(address, {
  method, body: JSON.stringify(body),
  headers: { Authorization: 'Bearer ' + fs.readFileSync(account + 'token', 'utf8'), 'Content-Type': type }
});
(async () => {
  let answer = await send('POST', url, 'application/json', {
    apiVersion: 'v1', kind: 'Secret', metadata: { name: 'service-clients' }, stringData
  });
  if (answer.status === 409)
    answer = await send('PATCH', url + '/service-clients', 'application/merge-patch+json', { stringData });
  if (!answer.ok) throw Error('Kubernetes refused the Secret (' + answer.status + ').');
  console.log('Secret service-clients saved.');
})().catch(error => { console.error(error.message); process.exit(1); });
