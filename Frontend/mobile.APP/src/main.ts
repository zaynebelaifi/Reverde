import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { authInterceptor, AuthSession } from '../../shared/auth-session';
import { Component, inject, signal, OnInit, provideAppInitializer } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Capacitor } from '@capacitor/core';
import { provideIonicAngular, IonApp, IonHeader, IonToolbar, IonTitle, IonContent, IonButton, IonCard, IonCardContent, IonInput, IonFooter } from '@ionic/angular';
import { GatewayApi, ModuleInfo } from '../../shared/api';
import { FieldResources } from './resources/field-resources';
import { FieldIncidents } from './incidents/field-incidents';
import { FieldForest } from './forest/field-forest';
import { FieldVolunteers } from './volunteers/field-volunteers';
import { FieldFireRisk } from './fire-risk/field-fire-risk';
const WORKSPACES: Record<string,string> = { 'resource-service':'resources', 'incident-service':'incidents', 'forest-biodiversity-service':'forest', 'volunteer-service':'volunteers', 'fire-risk-service':'fire-risk' };
@Component({selector:'app-root',standalone:true,
 imports:[CommonModule,FormsModule,IonApp,IonHeader,IonToolbar,IonTitle,IonContent,IonButton,IonCard,IonCardContent,IonInput,IonFooter,FieldResources,FieldIncidents,FieldForest,FieldVolunteers,FieldFireRisk],
 templateUrl:'./app.html'})
class App implements OnInit {
 readonly api=inject(GatewayApi);
 private readonly auth=inject(AuthSession);
 readonly tab=signal('overview');
 readonly selected=signal<ModuleInfo|undefined>(undefined);
 address='';
 async ngOnInit(){
  const native=Capacitor.isNativePlatform();
  const fallback=native?(Capacitor.getPlatform()==='android'?'http://10.0.2.2:18080':'http://localhost:18080'):'';
  await this.api.configure(fallback);this.address=this.api.base();
  // Back from the Keycloak sign-in page: reopen the screen the user signed in from.
  const back=this.auth.takeReturn();
  if(back==='incidents'||back==='fire-risk')this.tab.set(back);
 }
 save(){this.api.setBase(this.address);}
 inspect(module:ModuleInfo){this.selected.set(module);if(this.hasWorkspace(module)){this.openWorkspace(module);}else{this.api.probe(module);}}
 /** Modules with a business screen in the field companion. */
 hasWorkspace(module:ModuleInfo){return module.id in WORKSPACES;}
 openWorkspace(module:ModuleInfo){if(this.hasWorkspace(module))this.tab.set(WORKSPACES[module.id]);}
}
bootstrapApplication(App,{providers:[provideHttpClient(withInterceptors([authInterceptor])),provideAppInitializer(() => inject(AuthSession).init()),provideIonicAngular()]}).catch(console.error);
