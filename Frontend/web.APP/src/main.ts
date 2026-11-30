import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient } from '@angular/common/http';
import { Component, computed, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GatewayApi, ModuleInfo } from '../../shared/api';
import { PlantingRecord, RecoveryApi, RecoveryProject } from './recovery-api';
@Component({selector:'app-root',standalone:true,imports:[CommonModule,FormsModule],templateUrl:'./app.html'})
class App implements OnInit {
 readonly api=inject(GatewayApi);
 readonly recoveryApi=inject(RecoveryApi);
 readonly recovery=this.api.modules.find(module=>module.id==='recovery-service')!;
 readonly page=signal<'overview'|'recovery'>('overview');
 readonly selected=signal<ModuleInfo>(this.api.modules[2]);
 readonly recoveryProjects=signal<RecoveryProject[]>([]);
 readonly activeRecoveryProject=signal<RecoveryProject|null>(null);
 readonly plantingRecords=signal<PlantingRecord[]>([]);
 readonly recoveryLoading=signal(false);
 readonly plantingsLoading=signal(false);
 readonly recoveryError=signal('');
 readonly totalPlanted= computed(()=>this.plantingRecords().reduce((total,record)=>total+record.quantity,0));
 address='';
 async ngOnInit(){await this.api.configure();this.address=this.api.base();}
 select(module:ModuleInfo){this.selected.set(module);this.page.set('overview');}
 showOverview(){this.page.set('overview');}
 async openRecovery(){this.selected.set(this.recovery);this.page.set('recovery');await Promise.all([this.api.probe(this.recovery),this.loadRecoveryProjects()]);}
 save(){this.api.setBase(this.address);}

 async loadRecoveryProjects(){
  this.recoveryLoading.set(true);this.recoveryError.set('');
  try{
   const projects=await this.recoveryApi.listProjects();
   this.recoveryProjects.set(projects);
   const previousId=this.activeRecoveryProject()?.id;
   const active=projects.find(project=>project.id===previousId)??projects[0]??null;
   this.activeRecoveryProject.set(active);
   this.recoveryLoading.set(false);
   if(active)await this.loadPlantings(active);
   else this.plantingRecords.set([]);
  }catch(error){this.recoveryError.set(error instanceof Error?error.message:'Could not load Recovery projects. Check the Gateway and Recovery service.');}
  finally{this.recoveryLoading.set(false);}
 }

 async selectRecoveryProject(project:RecoveryProject){
  this.activeRecoveryProject.set(project);
  await this.loadPlantings(project);
 }

 private async loadPlantings(project:RecoveryProject){
  this.plantingsLoading.set(true);this.recoveryError.set('');
  try{this.plantingRecords.set(await this.recoveryApi.listPlantings(project.id));}
  catch(error){this.recoveryError.set(error instanceof Error?error.message:'Could not load planting records for this project.');}
  finally{this.plantingsLoading.set(false);}
 }
}
bootstrapApplication(App,{providers:[provideHttpClient()]}).catch(console.error);
