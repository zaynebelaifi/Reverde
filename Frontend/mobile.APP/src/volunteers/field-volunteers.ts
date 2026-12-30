import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, NgForm } from '@angular/forms';
import { VolunteerApi, apiMessage } from '../../../shared/volunteer-api';
import { VolunteerLists } from '../../../shared/volunteer-lists';
import { Activity, Availability, RecoveryProjectOption, Registration, SORT_OPTIONS, Volunteer, VolunteerListKind, projectName } from '../../../shared/volunteer-model';

type VolunteerSection = 'people' | 'activities' | 'registrations';
@Component({ selector: 'app-field-volunteers', standalone: true, imports: [CommonModule, FormsModule],
  templateUrl: './field-volunteers.html', styleUrl: './field-volunteers.css' })
export class FieldVolunteers implements OnInit {
  private readonly api = inject(VolunteerApi);
  readonly section = signal<VolunteerSection>('people');
  /** What the current section shows after search and sort. The signals below keep every record, for the counters and the sign-up form. */
  readonly lists = new VolunteerLists(this.api); readonly sortOptions = SORT_OPTIONS;
  readonly loading = signal(false); readonly saving = signal(false);
  readonly error = signal(''); readonly notice = signal('');
  readonly volunteers = signal<Volunteer[]>([]); readonly activities = signal<Activity[]>([]); readonly registrations = signal<Registration[]>([]); readonly projects = signal<RecoveryProjectOption[]>([]);
  readonly availabilityOptions: Availability[] = ['AVAILABLE','LIMITED','UNAVAILABLE'];
  readonly volunteerForm = { name: '', email: '', availability: 'AVAILABLE' as Availability };
  readonly activityForm = { recoveryProjectId: null as string | null, name: '', date: '', location: '', capacity: 20 };
  registrationForm = { volunteerId: null as number | null, activityId: null as number | null };
  async ngOnInit(){await this.refresh();}
  async refresh(){this.loading.set(true);this.error.set('');try{const [people,activities,registrations]=await Promise.all([this.api.volunteers(),this.api.activities(),this.api.registrations(),this.lists.load(this.kind())]);this.volunteers.set(people);this.activities.set(activities);this.registrations.set(registrations);if(!this.registrationForm.volunteerId)this.registrationForm.volunteerId=people[0]?.id??null;if(!this.registrationForm.activityId)this.registrationForm.activityId=activities[0]?.id??null;}catch(error){this.error.set(apiMessage(error));}finally{this.loading.set(false);}
    try{this.projects.set(await this.api.recoveryProjects());}catch{this.projects.set([]);}}
  private kind():VolunteerListKind{const section=this.section();return section==='people'?'volunteers':section;}
  open(section:VolunteerSection){this.section.set(section);return this.lists.load(this.kind());}
  projectName(id:string|null){return projectName(id,this.projects());}
  async createVolunteer(form: NgForm){await this.save(async()=>{const saved=await this.api.createVolunteer({...this.volunteerForm});Object.assign(this.volunteerForm,{name:'',email:'',availability:'AVAILABLE'});return `${saved.name} added to the team.`;});if(this.notice())form.resetForm(this.volunteerForm);}
  async createActivity(form: NgForm){await this.save(async()=>{const saved=await this.api.createActivity({...this.activityForm});Object.assign(this.activityForm,{recoveryProjectId:null,name:'',date:'',location:'',capacity:20});return `${saved.name} added to the calendar.`;});if(this.notice())form.resetForm(this.activityForm);}
  async register(){const {volunteerId,activityId}=this.registrationForm;if(!volunteerId||!activityId)return;await this.save(async()=>{const saved=await this.api.register(volunteerId,activityId);return `${saved.volunteerName} registered for ${saved.activityName}.`;});}
  async toggle(item:Registration){await this.save(async()=>{await this.api.attendance(item.id,!item.attended);return `${item.volunteerName}: attendance ${item.attended?'cleared':'recorded'}.`;});}
  availabilityLabel(value:Availability){return value==='AVAILABLE'?'Available':value==='LIMITED'?'Limited':'Unavailable';}
  private async save(action:()=>Promise<string>){this.saving.set(true);this.error.set('');this.notice.set('');try{this.notice.set(await action());await this.refresh();}catch(error){this.error.set(apiMessage(error));}finally{this.saving.set(false);}}
}
