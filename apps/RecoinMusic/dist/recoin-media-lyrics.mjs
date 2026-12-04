export const MEDIA_LYRICS_ENGINE='recoin-dlc-v1';
export const LYRICS_LEAD_SECONDS=.25;
export const RETRY_MS=20000;
const API='https://lrclib.net/api/';
const NETEASE_SEARCH='https://music.163.com/api/search/get?type=1&limit=8&s=';
const NETEASE_LYRIC='https://music.163.com/api/song/lyric?lv=-1&id=';
const OVH='https://api.lyrics.ovh/v1/';
const encode=value=>new URLSearchParams({v:String(value)}).toString().slice(2);
export const normalizeClient=value=>String(value||'').toLowerCase().replace(/[^\p{L}\p{N}]/gu,'');
export function cleanClientTitle(value){
 let title=String(value||'').split(/\s+[|/]{1,2}\s+/,1)[0];
 title=title.replace(/\s*[(\[【][^)\]】]*[)\]】]/g,'');
 title=title.replace(/\s+(feat\.?|ft\.?|featuring|prod\.?)\s+.*$/i,'');
 title=title.replace(/\s*(?<![\p{L}\p{N}_])(?:official\s+(?:music\s+)?(?:video|audio|clip)|lyric\s+video|lyrics|visualizer|mood\s+video|премьера\s+клипа|клип|текст\s+песни)(?![\p{L}\p{N}_]).*$/iu,'');
 return title.replace(/["«»“”]/g,'').replace(/\s+/g,' ').trim();
}
export function cleanClientArtist(value){
 let artist=String(value||'').replace(/\s*-\s*topic$/i,'').replace(/vevo$/i,'');
 artist=artist.split(/\s*(?:,|&|\bx\b|\bfeat\.?|\bft\.?)\s*/i,1)[0];
 return artist.replace(/\s+/g,' ').trim();
}
export function buildClientPlan(track){
 const rawTitle=String(track.title||''),rawArtist=String(track.artist||''),duration=Math.max(0,Math.floor(Number(track.duration)||0));
 const title=cleanClientTitle(rawTitle).replace(/\s+[–—]\s+/g,' - '),artist=cleanClientArtist(rawArtist),queries=[];
 const dash=title.indexOf(' - ');
 if(dash>0)queries.push({title:cleanClientTitle(title.slice(dash+3)),artist:cleanClientArtist(title.slice(0,dash))});
 queries.push({title,artist});
 const suffix=duration>0?'&duration='+duration:'';
 const pair=(t,a)=>'track_name='+encode(t)+(a.trim()?'&artist_name='+encode(a):'');
 const urls=new Set();
 if(rawArtist.trim())urls.add(API+'get?'+pair(rawTitle,rawArtist)+suffix);
 for(const q of queries)if(q.artist.trim())urls.add(API+'get?'+pair(q.title,q.artist)+suffix);
 urls.add(API+'search?'+pair(title,artist));
 if(dash>0){urls.add(API+'search?'+pair(queries[0].title,queries[0].artist));urls.add(API+'search?q='+encode(title.replaceAll(' - ',' ')));}
 urls.add(API+'search?q='+encode((artist+' '+title).trim()));
 urls.add(API+'search?track_name='+encode(title));urls.add(API+'search?q='+encode(title));
 for(const q of queries)if(q.artist.trim())urls.add(API+'get?'+pair(q.title,q.artist));
 return {title,artist,duration,queries,urls:[...urls]};
}
export function parseClientLrc(lrc){
 const lines=[];
 for(const raw of String(lrc||'').split(/\r?\n/)){
  const tags=[...raw.matchAll(/\[(\d+):(\d+(?:\.\d+)?)\]/g)],times=[];let textStart=0;
  for(const tag of tags){if(tag.index!==textStart)break;times.push(Number(tag[1])*60000+Math.round(Number(tag[2])*1000));textStart=tag.index+tag[0].length;}
  const text=raw.slice(textStart).trim();if(!times.length||!text)continue;
  for(const time of times)lines.push({time:time/1000,text:text.split(/\s+/).join(' '),timed:true});
 }
 return lines.sort((a,b)=>a.time-b.time);
}
export function parseClientPlain(text,duration=0){
 const rows=String(text||'').split(/\r?\n/).map(row=>row.trim()).filter(Boolean);
 if(!rows.length)return [];
 const seconds=Math.max(0,Math.floor(Number(duration)||0)),step=seconds>0?Math.floor(seconds*1000/rows.length):4000;
 return rows.map((row,i)=>({time:i*step/1000,text:row.split(/\s+/).join(' '),timed:false}));
}
export function durationGap(record,duration){
 if(duration<=0||record?.duration===undefined||record.duration===null)return Infinity;
 return Math.abs(Number(record.duration)-duration);
}
export function selectClientRecord(body,duration=0,timed=true){
 const field=timed?'syncedLyrics':'plainLyrics';
 const has=record=>record&&typeof record==='object'&&!Array.isArray(record)&&typeof record[field]==='string'&&record[field].trim();
 if(Array.isArray(body)){
  const candidates=body.filter(record=>has(record)&&(!timed||!Number.isFinite(durationGap(record,duration))||durationGap(record,duration)<=5));
  if(duration>0)candidates.sort((a,b)=>durationGap(a,duration)-durationGap(b,duration));
  return candidates[0]||null;
 }
 if(!has(body))return null;
 const gap=durationGap(body,duration);
 return !timed||!Number.isFinite(gap)||gap<=5?body:null;
}
export function clientNeteaseMatches(body,query,duration=0){
 const ids=[];
 for(const song of body?.result?.songs||[]){
  if(normalizeClient(query.title)!==normalizeClient(cleanClientTitle(song.name)))continue;
  if(duration>0&&Math.abs(Number(song.duration)/1000-duration)>5)continue;
  if(!(song.artists||[]).some(artist=>normalizeClient(query.artist)===normalizeClient(artist.name)))continue;
  ids.push(song.id);if(ids.length>=3)break;
 }
 return ids;
}
export function clientNeteaseLrc(body){
 return typeof body?.lrc?.lyric==='string'?body.lrc.lyric.replace(/^\[[^\]]*]\s*[\u4e00-\u9fff ]+[:：].*$/gm,''):'';
}
export function clientWordProgress(text,position,start,end){
 const words=String(text||'').trim().split(/\s+/).filter(Boolean);if(!words.length)return 0;
 const chars=words.reduce((sum,word)=>sum+word.length+1,0),length=Math.max(1,Math.round((end-start)*1000));
 const span=Math.min(Math.round(length*.9),Math.max(900,chars*120));
 const progress=Math.max(0,Math.min(1,Math.round((position-start)*1000)/span))*chars;
 let passed=0;for(let i=0;i<words.length;i++){const count=words[i].length+1;if(progress<passed+count)return i+(progress-passed)/count;passed+=count;}return words.length;
}
function makeRecord(record,source,duration,{raw,lines,title,artist}={}){
 const timed=lines?!!lines[0]?.timed:!!record?.syncedLyrics?.trim();
 const text=raw??(timed?record.syncedLyrics:record.plainLyrics);
 const resultLines=lines||(timed?parseClientLrc(text):parseClientPlain(text,duration));
 if(!resultLines.length)return null;
 return {id:record?.id??null,trackName:record?.trackName||title||'',artistName:record?.artistName||artist||'',duration:record?.duration??duration,syncedLyrics:timed?text:null,plainLyrics:timed?(record?.plainLyrics||null):text,source,engine:MEDIA_LYRICS_ENGINE,lines:resultLines,estimated:!timed,automaticMatch:true};
}
const sleep=ms=>new Promise(resolve=>setTimeout(resolve,ms));
export class RecoinMediaLyrics {
 constructor({request,wait=sleep,now=Date.now,cacheSize=64}={}){if(!request)throw new Error('A request transport is required');this.request=request;this.wait=wait;this.now=now;this.cacheSize=cacheSize;this.cache=new Map();}
 resolve(track,{signal}={}){
  const key=String(track.title||'')+'\n'+String(track.artist||''),cached=this.cache.get(key);
  if(cached&&!cached.result?.aborted&&!(cached.controller.signal.aborted&&!cached.result)&&(!cached.result||!cached.result.incomplete||this.now()-cached.completedAt<RETRY_MS)){
   this.cache.delete(key);this.cache.set(key,cached);return cached.promise.then(result=>({...result,retryAfterMs:result.incomplete?Math.max(1,RETRY_MS-(this.now()-cached.completedAt)):0}));
  }
  const controller=new AbortController(),entry={result:null,completedAt:0,promise:null,controller};
  const abort=()=>controller.abort();if(signal?.aborted)abort();else signal?.addEventListener('abort',abort,{once:true});
  entry.promise=this.fetch(track,controller.signal).catch(error=>({records:[],incomplete:true,aborted:error.name==='AbortError'})).then(result=>{entry.result=result;entry.completedAt=this.now();signal?.removeEventListener('abort',abort);return {...result,retryAfterMs:result.incomplete?RETRY_MS:0};});
  this.cache.delete(key);this.cache.set(key,entry);while(this.cache.size>this.cacheSize)this.cache.delete(this.cache.keys().next().value);return entry.promise;
 }
 async send(url,attempt,tries=0){
  if(attempt.signal?.aborted)throw new DOMException('Aborted','AbortError');
  let response;try{response=await this.request(url,{signal:attempt.signal});}catch{response={status:0,body:null};}
  if(attempt.signal?.aborted)throw new DOMException('Aborted','AbortError');
  if(response?.status===200){try{return typeof response.body==='string'?JSON.parse(response.body):response.body;}catch{return null;}}
  const status=Number(response?.status)||0;if(status!==0&&status!==429&&status<500)return null;
  if(tries>=2||attempt.retries--<=0){attempt.failed=true;return null;}
  const retryValue=String(response?.retryAfter??'').trim(),retryAfter=/^[+-]?\d+$/.test(retryValue)?Math.min(Number(retryValue)*1000,8000):0;
  await this.wait(Math.max(1000*(tries+1),retryAfter));return this.send(url,attempt,tries+1);
 }
 async fetch(track,signal){
  const plan=buildClientPlan(track),attempt={retries:6,failed:false,signal};let plain=null;
  for(const url of plan.urls){
   const body=await this.send(url,attempt),timed=selectClientRecord(body,plan.duration,true);
   if(timed){const record=makeRecord(timed,'lrclib',plan.duration);if(record)return {records:[record],incomplete:attempt.failed};}
   if(!plain){const candidate=selectClientRecord(body,plan.duration,false);if(candidate)plain=makeRecord(candidate,'lrclib',plan.duration);}
  }
  for(const query of plan.queries){
   if(!query.artist.trim())continue;
   const matches=clientNeteaseMatches(await this.send(NETEASE_SEARCH+encode(query.artist+' '+query.title),attempt),query,plan.duration);
   for(const id of matches){
    const raw=clientNeteaseLrc(await this.send(NETEASE_LYRIC+id,attempt)),lines=parseClientLrc(raw);
    if(lines.length)return {records:[makeRecord({id},'netease',plan.duration,{raw,lines,title:query.title,artist:query.artist})],incomplete:attempt.failed};
   }
  }
  if(plain)return {records:[plain],incomplete:attempt.failed};
  for(const query of plan.queries){
   if(!query.artist.trim())continue;
   const body=await this.send(OVH+encode(query.artist).replaceAll('+','%20')+'/'+encode(query.title).replaceAll('+','%20'),attempt);
   if(typeof body?.lyrics!=='string')continue;
   const record=makeRecord(null,'lyrics.ovh',plan.duration,{raw:body.lyrics,lines:parseClientPlain(body.lyrics,plan.duration),title:query.title,artist:query.artist});
   if(record)return {records:[record],incomplete:attempt.failed};
  }
  return {records:[],incomplete:attempt.failed};
 }
}
