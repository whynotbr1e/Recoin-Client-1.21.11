const net=require('node:net');
const fs=require('node:fs');
const path=require('node:path');
const crypto=require('node:crypto');
const {EventEmitter}=require('node:events');
const {net:electronNet}=require('electron');
const DEFAULT_CLIENT_ID='1426534625882279976';
function encodeFrame(op,value){const body=Buffer.isBuffer(value)?value:Buffer.from(JSON.stringify(value)),header=Buffer.alloc(8);header.writeUInt32LE(op,0);header.writeUInt32LE(body.length,4);return Buffer.concat([header,body]);}
function activityFor(track,now=Date.now()){
 if(!track?.title)return null;const playing=!!track.playing,artist=String(track.artist||'RecoinMusic').slice(0,110),activity={name:'RecoinMusic',type:2,status_display_type:0,details:String(track.title).slice(0,128),state:(playing?artist:'На паузе · '+artist).slice(0,128),assets:{large_image:typeof track.artwork==='string'&&track.artwork.startsWith('https://')?track.artwork.slice(0,512):'recoin',large_text:String(track.title).slice(0,128)}};
 if(playing&&track.duration>0){const start=Math.floor(now/1000-Math.max(0,Number(track.position)||0));activity.timestamps={start,end:start+Math.max(1,Math.round(track.duration))};}
 if(typeof track.url==='string'&&/^https:\/\/soundcloud\.com\/[^/?#]+\/[^/?#]+$/.test(track.url))activity.buttons=[{label:'Открыть трек',url:track.url}];return activity;
}
class DiscordBridge extends EventEmitter{
 constructor({settingsFile=null,paths=null,fetchPresence=null,minUpdateMs=5000,retryMs=15000,presenceIntervalMs=30000}={}){
  super();this.settingsFile=settingsFile;this.paths=paths||Array.from({length:10},(_,i)=>'\\\\?\\pipe\\discord-ipc-'+i);this.minUpdateMs=minUpdateMs;this.retryMs=retryMs;this.presenceIntervalMs=presenceIntervalMs;this.fetchPresence=fetchPresence||((url,options)=>electronNet?electronNet.fetch(url,options):fetch(url,options));this.config={enabled:true,presenceEnabled:true,clientId:DEFAULT_CLIENT_ID};try{if(settingsFile){const saved=JSON.parse(fs.readFileSync(settingsFile,'utf8'));this.config={...this.config,...saved};}}catch{}
  if(!/^\d{15,22}$/.test(this.config.clientId))this.config.clientId=DEFAULT_CLIENT_ID;this.socket=null;this.buffer=Buffer.alloc(0);this.user=null;this.connected=false;this.stopped=true;this.track=null;this.lastSent=0;this.timer=null;this.retry=null;this.presenceTimer=null;this.connectTimer=null;this.presenceBusy=false;this.presenceAbort=null;this.presence='unknown';this.customStatus='';this.presenceNeedsSetup=false;this.activitySent=false;this.activityName='';this.lastError='';this.generation=0;
 }
 snapshot(){return {connected:this.connected,user:this.user,presence:this.presence,customStatus:this.customStatus,presenceNeedsSetup:this.presenceNeedsSetup,activitySent:this.activitySent,activityName:this.activityName,error:this.lastError,config:{...this.config}};}
 notify(){this.emit('state',this.snapshot());}
 start(){this.stopped=false;if(this.config.enabled||this.config.presenceEnabled)this.connect(0,++this.generation);return this.snapshot();}
 connect(index,generation){
  if(this.stopped||generation!==this.generation)return;if(index>=this.paths.length){this.retry=setTimeout(()=>this.connect(0,generation),this.retryMs);this.retry.unref?.();this.notify();return;}
  const socket=net.createConnection(this.paths[index]);this.socket=socket;this.buffer=Buffer.alloc(0);let ready=false;
  const connectTimer=setTimeout(()=>socket.destroy(),1500);this.connectTimer=connectTimer;connectTimer.unref?.();
  socket.on('connect',()=>socket.write(encodeFrame(0,{v:1,client_id:this.config.clientId})));
  socket.on('data',bytes=>{if(generation!==this.generation)return;this.buffer=Buffer.concat([this.buffer,bytes]);if(this.buffer.length>1024*1024){socket.destroy();return;}while(this.buffer.length>=8){const op=this.buffer.readUInt32LE(0),length=this.buffer.readUInt32LE(4);if(length>1024*1024){socket.destroy();return;}if(this.buffer.length<length+8)return;const body=this.buffer.subarray(8,8+length);this.buffer=this.buffer.subarray(8+length);if(op===3){socket.write(encodeFrame(4,body));continue;}if(op===2){socket.destroy();return;}if(op!==1)continue;let payload;try{payload=JSON.parse(body.toString('utf8'));}catch{continue;}
   if(payload.evt==='READY'){clearTimeout(connectTimer);ready=true;this.connected=true;this.lastError='';const user=payload.data?.user;this.user=user&&/^\d{15,22}$/.test(String(user.id))?{id:String(user.id),username:String(user.username||'Discord').slice(0,80),displayName:String(user.global_name||user.username||'Discord').slice(0,80),avatar:typeof user.avatar==='string'?user.avatar:null}:null;this.notify();this.flush();void this.pollPresence();clearInterval(this.presenceTimer);this.presenceTimer=setInterval(()=>void this.pollPresence(),this.presenceIntervalMs);this.presenceTimer.unref?.();}
   else if(payload.cmd==='SET_ACTIVITY'&&payload.evt!=='ERROR'){this.activitySent=!!payload.data;this.activityName=String(payload.data?.name||'');this.lastError='';this.notify();}
   else if(payload.evt==='ERROR'&&payload.cmd==='SET_ACTIVITY'){this.activitySent=false;this.lastError='Discord не принял музыкальный статус';this.notify();}
  }});
  socket.on('error',()=>{});
  socket.on('close',()=>{clearTimeout(connectTimer);if(generation!==this.generation)return;this.socket=null;this.connected=false;this.activitySent=false;this.user=null;this.presence='unknown';this.presenceNeedsSetup=false;clearInterval(this.presenceTimer);this.presenceAbort?.abort();this.notify();if(this.stopped)return;if(ready){this.retry=setTimeout(()=>this.connect(0,generation),this.retryMs);this.retry.unref?.();}else this.connect(index+1,generation);});
 }
 setTrack(track){this.track=track&&typeof track.title==='string'?{title:track.title.slice(0,500),artist:String(track.artist||'').slice(0,200),playing:!!track.playing,duration:Math.max(0,Math.min(86400,Number(track.duration)||0)),position:Math.max(0,Math.min(86400,Number(track.position)||0)),artwork:typeof track.artwork==='string'?track.artwork:null,url:typeof track.url==='string'?track.url:null}:null;this.flush();}
 flush(){
  clearTimeout(this.timer);if(!this.connected||!this.socket||this.stopped)return;if(!this.config.enabled){if(this.activitySent){this.socket.write(encodeFrame(1,{cmd:'SET_ACTIVITY',args:{pid:process.pid,activity:null},nonce:crypto.randomUUID()}));this.activitySent=false;this.notify();}return;}if(!this.track)return;
  const delay=Math.max(0,this.minUpdateMs-(Date.now()-this.lastSent));if(delay){this.timer=setTimeout(()=>this.flush(),delay);this.timer.unref?.();return;}this.lastSent=Date.now();this.socket.write(encodeFrame(1,{cmd:'SET_ACTIVITY',args:{pid:process.pid,activity:activityFor(this.track)},nonce:crypto.randomUUID()}));
 }
 async pollPresence(){
  if(!this.config.presenceEnabled||!this.user||this.presenceBusy||this.stopped)return;const id=this.user.id,generation=this.generation;this.presenceBusy=true;const abort=new AbortController();this.presenceAbort=abort;
  const current=()=>this.config.presenceEnabled&&!abort.signal.aborted&&this.user?.id===id&&generation===this.generation&&!this.stopped;
  try{const response=await this.fetchPresence('https://api.lanyard.rest/v1/users/'+id,{signal:AbortSignal.any([abort.signal,AbortSignal.timeout(6000)])});if(!current())return;if(response.status===404){this.presence='unknown';this.customStatus='';this.presenceNeedsSetup=true;}else if(response.ok){const body=await response.json();if(!current())return;const status=body.data?.discord_status;this.presence=body.success&&['online','idle','dnd','offline'].includes(status)?status:'unknown';this.presenceNeedsSetup=false;this.customStatus=this.presence==='unknown'?'':String(body.data?.activities?.find(item=>item.type===4)?.state||'').slice(0,140);}else{this.presence='unknown';this.customStatus='';}this.notify();}catch{if(current()){this.presence='unknown';this.customStatus='';this.notify();}}finally{if(this.presenceAbort===abort){this.presenceBusy=false;this.presenceAbort=null;}}
 }
 configure(patch){
  const previous=this.config.clientId;this.config={enabled:typeof patch?.enabled==='boolean'?patch.enabled:this.config.enabled,presenceEnabled:typeof patch?.presenceEnabled==='boolean'?patch.presenceEnabled:this.config.presenceEnabled,clientId:typeof patch?.clientId==='string'&&/^\d{15,22}$/.test(patch.clientId.trim())?patch.clientId.trim():this.config.clientId};if(this.settingsFile){fs.mkdirSync(path.dirname(this.settingsFile),{recursive:true});fs.writeFileSync(this.settingsFile,JSON.stringify(this.config));}
  if(previous!==this.config.clientId||(!this.config.enabled&&!this.config.presenceEnabled)){this.stop();if(this.config.enabled||this.config.presenceEnabled)this.start();}else{if(this.stopped)this.start();if(!this.config.presenceEnabled){this.presenceAbort?.abort();this.presence='unknown';this.customStatus='';this.presenceNeedsSetup=false;}this.flush();void this.pollPresence();}this.notify();return this.snapshot();
 }
 refresh(){if(!this.connected&&!this.socket&&!this.stopped){clearTimeout(this.retry);this.connect(0,++this.generation);}else void this.pollPresence();return this.snapshot();}
 stop(){this.stopped=true;this.generation++;clearTimeout(this.timer);clearTimeout(this.retry);clearTimeout(this.connectTimer);clearInterval(this.presenceTimer);this.presenceAbort?.abort();if(this.socket){if(this.connected&&this.activitySent)this.socket.end(encodeFrame(1,{cmd:'SET_ACTIVITY',args:{pid:process.pid,activity:null},nonce:crypto.randomUUID()}));else this.socket.destroy();}this.socket=null;this.connected=false;this.activitySent=false;this.presence='unknown';this.user=null;this.customStatus='';this.presenceNeedsSetup=false;this.notify();}
}
module.exports={DiscordBridge,encodeFrame,activityFor,DEFAULT_CLIENT_ID};
