import type { CapacitorConfig } from '@capacitor/cli';
const config: CapacitorConfig = {
  appId: 'tn.reverde.field',
  appName: 'Reverde',
  webDir: '../dist/mobile.APP/browser',
  // Local workshop HTTP. Use HTTPS and set false for release builds.
  // allowNavigation keeps the Keycloak sign-in page (on the PC, port 8180) inside the app instead of the system browser.
  server: { androidScheme: 'http', cleartext: true, allowNavigation: ['10.0.2.2', 'localhost', '192.168.*.*'] }
};
export default config;
