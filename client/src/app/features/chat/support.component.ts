import { Component, OnDestroy, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { ToastService } from '../../core/toast.service';

@Component({selector:'app-support',standalone:true,imports:[FormsModule,RouterLink],templateUrl:'./support.component.html',styleUrl:'./support.component.css'})
export class SupportComponent implements OnInit,OnDestroy {
  readonly conversation=signal<Record<string,unknown>|null>(null);readonly messages=signal<Record<string,unknown>[]>([]);readonly loading=signal(true);readonly sending=signal(false);content='';private poll?:ReturnType<typeof setInterval>;
  constructor(readonly auth:AuthService,private readonly api:ApiService,private readonly toast:ToastService){}
  ngOnInit():void{void this.load();this.poll=setInterval(()=>{if(this.auth.user())void this.loadMessages();},7000);}
  ngOnDestroy():void{if(this.poll)clearInterval(this.poll);}
  async load():Promise<void>{if(!this.auth.user()){this.loading.set(false);return;}try{let conversation=await this.api.chatMine();if(!conversation)conversation=await this.api.createChat();this.conversation.set(conversation);await this.loadMessages();}catch(e){this.toast.show(e instanceof Error?e.message:'Không tải được cuộc trò chuyện.','error');}finally{this.loading.set(false);}}
  async loadMessages():Promise<void>{if(!this.conversation())return;try{const result=await this.api.chatMessages({limit:60});this.messages.set(result.items);const id=String(this.conversation()?.['_id']||'');if(id)await this.api.markChatRead(id);}catch{/* Keep the last visible messages while the connection recovers. */}}
  async send(event:Event):Promise<void>{event.preventDefault();const content=this.content.trim();if(!content||this.sending())return;this.sending.set(true);try{const result=await this.api.sendChat(content);this.content='';await this.loadMessages();this.conversation.set(result['conversation'] as Record<string,unknown>);}catch(e){this.toast.show(e instanceof Error?e.message:'Không gửi được tin nhắn.','error');}finally{this.sending.set(false);}}
  time(value:unknown):string{return value?new Intl.DateTimeFormat('vi-VN',{hour:'2-digit',minute:'2-digit'}).format(new Date(String(value))):'';}
  requestLogin():void{this.auth.requestLogin();}
}
