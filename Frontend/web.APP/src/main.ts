import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient } from '@angular/common/http';
import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GatewayApi, ModuleInfo } from '../../shared/api';
import { ResourceWorkspace } from './resources/resource-workspace';
import { FireRiskWorkspace } from './fire-risk/fire-risk-workspace';
type View = 'overview' | 'resources' | 'fire-risk';
/** Modules that already ship a business workspace, keyed by service id. */
const WORKSPACES: Record<string, View> = { 'resource-service': 'resources', 'fire-risk-service': 'fire-risk' };
@Component({selector:'app-root',standalone:true,imports:[CommonModule,FormsModule,ResourceWorkspace,FireRiskWorkspace],templateUrl:'./app.html'})
class App implements OnInit {
 readonly api=inject(GatewayApi);
 readonly selected=signal<ModuleInfo>(this.api.modules[2]);
 readonly view=signal<View>('overview');
 address='';
 async ngOnInit(){
  await this.api.configure();this.address=this.api.base();
  this.route();window.addEventListener('hashchange',()=>this.route());
 }
 select(module:ModuleInfo){this.selected.set(module);}
 hasWorkspace(module:ModuleInfo){return module.id in WORKSPACES;}
 openWorkspace(module:ModuleInfo){this.selected.set(module);location.hash=`/${module.prefix}`;}
 overview(){location.hash='';}
 /** Sidebar navigation: workspace modules open their page, others are inspected on the overview. */
 navigate(module:ModuleInfo){if(this.hasWorkspace(module)){this.openWorkspace(module);}else{this.select(module);this.overview();}}
 save(){this.api.setBase(this.address);}
 /** A module prefix opens its live workspace when one is available. */
 private route(){
  const prefix=location.hash.replace(/^#\/?/,'');
  const module=this.api.modules.find(m=>m.prefix===prefix&&this.hasWorkspace(m));
  if(module){this.selected.set(module);this.view.set(WORKSPACES[module.id]);}else{this.view.set('overview');}
  window.scrollTo({top:0});
 }
}
bootstrapApplication(App,{providers:[provideHttpClient()]}).catch(console.error);
