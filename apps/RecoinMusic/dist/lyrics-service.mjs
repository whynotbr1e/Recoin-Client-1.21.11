import {RecoinMediaLyrics,buildClientPlan,cleanClientTitle} from './recoin-media-lyrics.mjs';
export {MEDIA_LYRICS_ENGINE,LYRICS_LEAD_SECONDS,clientWordProgress} from './recoin-media-lyrics.mjs';
const normalized=value=>String(value||'').toLocaleLowerCase().normalize('NFKD').replace(/[\u0300-\u036f]/g,'').replace(/ё/g,'е').replace(/[^\p{L}\p{N}\s]/gu,' ').replace(/\s+/g,' ').trim();
export const cleanSongTitle=cleanClientTitle;
function similarity(a,b){const left=normalized(a),right=normalized(b);if(!left||!right)return 0;if(left===right)return 1;const l=new Set(left.split(' ')),r=new Set(right.split(' '));const common=[...l].filter(x=>r.has(x)).length;return common/Math.max(l.size,r.size);}
export function songIdentity(track){
  const plan=buildClientPlan(track);return {...plan.queries[0],duration:plan.duration};
}
export function rankLyrics(records,identity){
  return records.map(record=>{
    const titleScore=similarity(cleanSongTitle(record.trackName),identity.title),artistScore=similarity(record.artistName,identity.artist);
    const difference=identity.duration>0&&record.duration>0?Math.abs(identity.duration-record.duration):null;
    const score=titleScore*.65+artistScore*.3+(record.syncedLyrics?.trim()? .04:0)+(difference!==null&&difference<=3?.03:0);
    const exact=titleScore>=.95&&((artistScore>=.6&&(difference===null||difference<=8))||(difference!==null&&difference<=2&&titleScore===1));
    return {...record,matchScore:score,automaticMatch:exact};
  }).filter(record=>record.syncedLyrics?.trim()||record.plainLyrics?.trim()||record.instrumental).sort((a,b)=>b.matchScore-a.matchScore);
}
let pending=Promise.resolve(),lastRequest=0,cooldownUntil=0;
const resultCache=new Map();
async function clientRequest(url,{signal}={}){
  if(globalThis.window?.recoinDesktop?.lyrics?.request){const id=crypto.randomUUID(),abort=()=>window.recoinDesktop.lyrics.cancel(id);signal?.addEventListener('abort',abort,{once:true});try{return await window.recoinDesktop.lyrics.request({id,url});}finally{signal?.removeEventListener('abort',abort);}}
  try{const response=await fetch(url,{headers:{'Lrclib-Client':'RecoinMusic/1.2'},signal:signal?AbortSignal.any([signal,AbortSignal.timeout(10000)]):AbortSignal.timeout(10000)});return {status:response.status,body:response.status===200?await response.text():null,retryAfter:response.headers.get('Retry-After')};}catch{return {status:0,body:null};}
}
const mediaLyrics=new RecoinMediaLyrics({request:clientRequest});
export async function resolveMediaLyrics(track,{signal}={}){
 if(signal?.aborted)throw new DOMException('Aborted','AbortError');
 const pendingResult=mediaLyrics.resolve(track,{signal});if(!signal)return pendingResult;
 return new Promise((resolve,reject)=>{const abort=()=>reject(new DOMException('Aborted','AbortError'));signal.addEventListener('abort',abort,{once:true});pendingResult.then(resolve,reject).finally(()=>signal.removeEventListener('abort',abort));});
}
async function request(path,signal){
  const job=pending.catch(()=>{}).then(async()=>{
    if(signal?.aborted)throw new DOMException('Aborted','AbortError');
    if(Date.now()<cooldownUntil)throw new Error('Сервис текста занят. Попробуй немного позже.');
    const delay=250-(Date.now()-lastRequest);if(delay>0)await new Promise(r=>setTimeout(r,delay));
    lastRequest=Date.now();
    const response=await fetch('https://lrclib.net'+path,{headers:{'Lrclib-Client':'RecoinMusic/1.0 (local desktop player)'},signal:signal?AbortSignal.any([signal,AbortSignal.timeout(10000)]):AbortSignal.timeout(10000)});
    if(response.status===404)return null;
    if(response.status===429||response.status===503){cooldownUntil=Date.now()+Math.max(1,Number(response.headers.get('Retry-After'))||30)*1000;throw new Error('Сервис текста занят. Попробуй немного позже.');}
    if(!response.ok)throw new Error('Не удалось загрузить текст. Проверь интернет и попробуй ещё раз.');
    return response.json();
  });
  pending=job.catch(()=>{});return job;
}
export async function findLyrics(track,{signal,query}={}){
  if(!query)return (await resolveMediaLyrics(track,{signal})).records;
  const identity=songIdentity(track),key=JSON.stringify([identity,query||'']);
  if(resultCache.has(key))return resultCache.get(key);
  const records=await request('/api/search?'+new URLSearchParams({q:query}),signal)||[];
  const result=rankLyrics(records,identity);resultCache.set(key,result);while(resultCache.size>16)resultCache.delete(resultCache.keys().next().value);return result;
}
