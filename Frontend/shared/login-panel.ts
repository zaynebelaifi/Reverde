import { Component, inject, input } from '@angular/core';
import { AuthSession } from './auth-session';

/**
 * Sign in or create an account on the ReVerde login page (Keycloak). The password is typed there, never in the app.
 * New accounts are reporters; an administrator gives the officer role in Keycloak.
 */
@Component({
  selector: 'app-login-panel', standalone: true,
  template: `
  <section class="login" aria-labelledby="login-title">
    <div class="eyebrow">{{eyebrow()}}</div>
    <h1 id="login-title">Sign in</h1>
    <p class="muted">Sign in to {{purpose()}} Officers sign in to review and manage shared records.
      You will continue on the ReVerde login page, then come back here.</p>
    @if(auth.endedReason()){<p class="info" role="status">{{auth.endedReason()}}</p>}
    <button class="primary" type="button" (click)="auth.login()" [disabled]="auth.busy()">{{auth.busy() ? 'Please wait…' : 'Sign in'}}</button>
    <p class="switch">No account yet?
      <button type="button" class="link" (click)="auth.register()" [disabled]="auth.busy()">Create one</button></p>
    <p class="note">{{note()}}</p>
  </section>`,
  styles: [`
  .login{max-width:420px;margin:48px auto;padding:30px;border:1px solid #dfe6de;border-radius:14px;background:#fff;box-shadow:0 10px 30px rgba(16,37,27,.06);display:flex;flex-direction:column}
  .eyebrow{font-size:11px;letter-spacing:.12em;color:#77867c;font-weight:650}
  h1{font-size:26px;margin:8px 0 6px;color:#10251b}.muted{font-size:13px;color:#77867c;line-height:1.6;margin:0 0 18px}
  .primary{border:0;background:#214e36;color:#fff;border-radius:8px;padding:12px;font-size:14px;font-weight:650;cursor:pointer}
  .primary:disabled{opacity:.55;cursor:not-allowed}
  .info{background:#f3f6ee;border:1px solid #dfe6de;padding:10px 13px;color:#33463a;font-size:12px;border-radius:7px;margin:0 0 14px}
  .switch{font-size:13px;color:#77867c;margin:18px 0 0;text-align:center}
  .note{font-size:11px;color:#77867c;margin:10px 0 0;text-align:center;line-height:1.6}
  .link{border:0;background:none;color:#214e36;font-weight:650;cursor:pointer;padding:0 0 0 4px;font-size:13px}`]
})
export class LoginPanel {
  readonly auth = inject(AuthSession);
  readonly purpose = input('report fires and follow your reports.');
  readonly note = input('Anyone can create a REPORTER account. Officer accounts are given by an administrator.');
  readonly eyebrow = input('FIRE INCIDENTS · REVERDE');
}
