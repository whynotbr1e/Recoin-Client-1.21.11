const {net}=require('electron');
const cooldowns=new Map();
const pending=new Map(),lastRequests=new Map();
function allowedLyricsURL(input){
 try{const url=new URL(input);if(url.protocol!=='https:'||url.username||url.password||url.port)return false;
  if(url.hostname==='lrclib.net')return /^\/api\/(get(?:\/\d+)?|search)$/.test(url.pathname);
  if(url.hostname==='music.163.com')return ['/api/search/get','/api/song/lyric'].includes(url.pathname);
  if(url.hostname==='api.lyrics.ovh')return /^\/v1\/[^/]+\/[^/]+$/.test(url.pathname);return false;
 }catch{return false;}
}
function lyricsRequest(input,{signal}={}){
 if(!allowedLyricsURL(input))return Promise.reject(new Error('Unsupported lyrics source'));
 const host=new URL(input).hostname;
 const job=(pending.get(host)||Promise.resolve()).catch(()=>{}).then(async()=>{
  if(signal?.aborted)return {status:0,body:null};
  const remaining=(cooldowns.get(host)||0)-Date.now();
  if(remaining>0)return {status:429,body:null,retryAfter:String(Math.ceil(remaining/1000))};
  const delay=250-(Date.now()-(lastRequests.get(host)||0));if(delay>0)await new Promise(resolve=>setTimeout(resolve,delay));if(signal?.aborted)return {status:0,body:null};lastRequests.set(host,Date.now());
  try{const headers={'User-Agent':'RecoinMusic/1.2 (RecoinDLC MediaLyrics)'};if(host==='lrclib.net')headers['Lrclib-Client']='RecoinMusic/1.2';const response=await net.fetch(input,{headers,signal:signal?AbortSignal.any([signal,AbortSignal.timeout(10000)]):AbortSignal.timeout(10000)});
   const retryAfter=response.headers.get('Retry-After');
   if(response.status===429||response.status>=500){const seconds=Number(retryAfter);if(Number.isFinite(seconds)&&seconds>0)cooldowns.set(host,Date.now()+seconds*1000);}
   const body=response.status===200?await response.text():null;return {status:response.status,body,retryAfter};
  }catch{return {status:0,body:null,retryAfter:null};}
 });pending.set(host,job.catch(()=>{}));return job;
}
function createLyricsBridge(){const jobs=new Map();return {
 request(payload,clientId){const {id,url}=typeof payload==='string'?{id:crypto.randomUUID(),url:payload}:payload||{};if(typeof id!=='string'||!/^[\w-]{1,80}$/.test(id)||!allowedLyricsURL(url))return Promise.reject(new Error('Unsupported lyrics request'));const key=clientId+':'+id,controller=new AbortController();jobs.set(key,controller);return lyricsRequest(url,{signal:controller.signal}).finally(()=>jobs.delete(key));},
 cancel(id,clientId){jobs.get(clientId+':'+id)?.abort();}
};}
module.exports={allowedLyricsURL,lyricsRequest,createLyricsBridge};
