import { bootstrapApplication } from '@angular/platform-browser';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { TrailMap } from './trail-map';

type Item = Record<string, any>;
@Component({selector:'walky-app',standalone:true,imports:[CommonModule,FormsModule,TrailMap],templateUrl:'./app.html'})
class WalkyApp implements OnInit {
  me: Item | null = null; page='browse'; busy=false; message=''; error='';
  hikes:Item[]=[]; selected:Item|null=null; signups:Item[]=[]; trails:Item[]=[]; managed:Item[]=[]; report:Item[]=[];
  mapPaths:number[][][]=[]; mapCenter:number[]=[45.5,-75.8]; mapMeeting:number[]=[];
  search={trail:'',date:'',difficulty:''};
  credentials={email:'',password:''};
  registration:Item={email:'',password:'',invitationCode:'',firstName:'',lastName:'',phoneNumber:'',homeAddress:'',dateOfBirth:'',emergencyContactName:'',emergencyContactPhone:'',skillLevel:'facile',waiverAccepted:false,legalGuardianName:''};
  profile:Item={}; target=''; membership='active'; cert:Item={certificateNumber:'',issueDate:'',expiryDate:'',organizerLevel:'facile'};
  inviteEmail=''; inviteCode=''; reason:Record<string,string>={}; reportFrom=''; reportTo='';
  create:Item={title:'',description:'',trailName:'',date:'',startTime:'09:00',durationMinutes:120,signUpDeadline:'',capacity:10};
  levels=['facile','modere','difficile','tres difficile'];
  get admin(){return !!this.me?.['roles']?.includes('ADMIN');}
  get hiker(){return !!this.me?.['roles']?.includes('HIKER');}
  get organizer(){return !!this.me?.['roles']?.includes('ORGANIZER');}
  async ngOnInit(){try{this.me=await this.api('/auth/me');}catch{} await this.browse();}
  async api(path:string,method='GET',body?:any,form=false):Promise<any>{
    const headers:Record<string,string>={};
    if(method!=='GET'){const token=await fetch('/api/auth/csrf',{credentials:'same-origin'}).then(r=>{if(!r.ok)throw Error('Session indisponible');return r.json();});headers[token.headerName]=token.token;}
    if(body!==undefined)headers['Content-Type']=form?'application/x-www-form-urlencoded':'application/json';
    const response=await fetch('/api'+path,{method,headers,credentials:'same-origin',body:body===undefined?undefined:form?new URLSearchParams(body).toString():JSON.stringify(body)});
    if(!response.ok){let detail='';try{detail=(await response.json()).error||'';}catch{}throw Error(response.status===401?'Connexion requise ou identifiants invalides':response.status===403?'Accès refusé':detail||'La demande a échoué ('+response.status+')');}
    return response.status===204?null:response.json();
  }
  async run(action:()=>Promise<void>,success=''){this.busy=true;this.error='';this.message='';try{await action();this.message=success;}catch(e){this.error=e instanceof Error?e.message:String(e);}finally{this.busy=false;}}
  go(p:string){if(p==='admin'){this.target='';this.profile={};this.inviteCode='';}this.page=p;this.selected=null;this.error='';this.message='';}
  async browse(mode='open'){this.go('browse');await this.run(async()=>{if(mode==='open'){const q=new URLSearchParams();Object.entries(this.search).forEach(([k,v])=>{if(v)q.set(k,v)});this.hikes=await this.api('/hikes/open?'+q);}else{this.hikes=await this.api('/hikes/'+mode);}});}
  async login(){await this.run(async()=>{await this.api('/auth/login','POST',this.credentials,true);this.me=await this.api('/auth/me');this.credentials.password='';this.go('browse');this.hikes=await this.api('/hikes/open');},'Bienvenue !');}
  async logout(){await this.run(async()=>{await this.api('/auth/logout','POST');this.me=null;this.profile={};this.signups=[];this.managed=[];this.go('browse');this.hikes=await this.api('/hikes/open');},'Vous êtes déconnecté.');}
  async register(){await this.run(async()=>{const data:Item={...this.registration,legalGuardianName:this.registration['legalGuardianName']||null};await this.api('/auth/register','POST',data);this.credentials.email=data.email;this.registration.password='';this.go('login');},'Compte créé. Connectez-vous.');}
  async showDetails(h:Item){this.selected=h;this.mapPaths=[];this.mapCenter=[h['latitude'],h['longitude']];this.mapMeeting=[h['meetingLatitude'],h['meetingLongitude']];try{this.mapPaths=await this.api('/hikes/'+(h['status']==='OPEN'?'open/':'')+encodeURIComponent(h['id'])+'/geometry');}catch{}}
  async chooseTrail(name:string){const trail=this.trails.find(t=>t['name']===name);this.mapPaths=[];if(!trail)return;this.mapCenter=[trail['trailheadLatitude'],trail['trailheadLongitude']];this.chooseMeeting(this.mapCenter);try{this.mapPaths=await this.api('/trails/geometry?'+new URLSearchParams({name:trail['name']}));}catch{}}
  chooseMeeting(point:number[]){this.mapMeeting=point;this.create['meetingLatitude']=point[0];this.create['meetingLongitude']=point[1];}
  async signup(h:Item){await this.run(async()=>{const result=await this.api('/hikes/'+encodeURIComponent(h['id'])+'/signups','POST');this.signups=await this.api('/signups/mine');this.go('signups');this.message=result.status;},'Inscription enregistrée. Consultez votre statut.');}
  async mySignups(){this.go('signups');await this.run(async()=>{this.signups=await this.api('/signups/mine');});}
  async cancelSignup(id:string){await this.run(async()=>{await this.api('/signups/'+encodeURIComponent(id),'DELETE');this.signups=await this.api('/signups/mine');},'Inscription annulée.');}
  async openCreate(){this.go('create');await this.run(async()=>{this.trails=await this.api('/trails');});}
  async createHike(){await this.run(async()=>{await this.api('/hikes','POST',this.create);this.go('managed');this.managed=await this.api('/hikes/managed');},'Randonnée créée.');}
  async manage(){this.go('managed');await this.run(async()=>{this.managed=await this.api('/hikes/managed');});}
  async cancelHike(id:string){await this.run(async()=>{await this.api('/hikes/'+encodeURIComponent(id)+'/cancel','POST',{reason:this.reason[id]||''});this.managed=await this.api('/hikes/managed');},'Randonnée annulée.');}
  async openProfile(){this.go('profile');this.target=this.me?.['email']||'';await this.loadProfile();}
  async loadProfile(){await this.run(async()=>{this.profile=await this.api('/hikers/'+encodeURIComponent(this.target));});}
  async saveProfile(){await this.run(async()=>{const {firstName,lastName,phoneNumber,homeAddress,emergencyContactName,emergencyContactPhone,skillLevel}=this.profile;this.profile=await this.api('/hikers/'+encodeURIComponent(this.target),'PATCH',{firstName,lastName,phoneNumber,homeAddress,emergencyContactName,emergencyContactPhone,skillLevel});},'Profil enregistré.');}
  async invite(){await this.run(async()=>{this.inviteCode=(await this.api('/admin/invitations','POST',{email:this.inviteEmail})).invitationCode;},'Invitation créée.');}
  async setMembership(){await this.run(async()=>{this.profile=await this.api('/admin/hikers/'+encodeURIComponent(this.target)+'/membership','PUT',{status:this.membership});},'Adhésion mise à jour.');}
  async certify(){await this.run(async()=>{this.profile=await this.api('/admin/hikers/'+encodeURIComponent(this.target)+'/certification','PUT',this.cert);},'Certification enregistrée.');}
  async usage(){await this.run(async()=>{this.report=await this.api('/admin/reports/trail-usage?'+new URLSearchParams({from:this.reportFrom,to:this.reportTo}));});}
  async jobs(){await this.run(async()=>{const x=await this.api('/admin/jobs/run','POST');this.message='Fermées : '+x.closed+' · Rappels : '+x.reminders+' · Courriels livrés : '+x.emailsDelivered;});}
  async weather(enabled:boolean){await this.run(async()=>{await this.api('/admin/jobs/weather-failure','POST',{enabled});},enabled?'Panne météo simulée.':'Météo rétablie.');}
  async refreshRoles(){await this.run(async()=>{this.me=await this.api('/auth/me');},'Autorisations actualisées.');}
}
bootstrapApplication(WalkyApp).catch(console.error);
