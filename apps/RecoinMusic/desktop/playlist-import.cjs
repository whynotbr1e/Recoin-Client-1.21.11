const {BrowserWindow,net}=require('electron');
const path=require('node:path');
const {soundcloudTrackURL}=require('./soundcloud.cjs');
const HOSTS=new Set(['soundcloud.com','www.soundcloud.com','m.soundcloud.com']);
const SHORT_HOSTS=new Set(['on.soundcloud.com','soundcloud.app.goo.gl']);
function playlistURL(input){
 try{const value=String(input).trim(),url=new URL(/^https?:\/\//i.test(value)?value:'https://'+value);if(url.protocol!=='https:'||url.username||url.password||!HOSTS.has(url.hostname))return null;const parts=url.pathname.split('/').filter(Boolean);if(parts.length!==3||parts[1]!=='sets')return null;return 'https://soundcloud.com/'+parts.join('/');}catch{return null;}
}
async function resolvePlaylistURL(input,signal){
 const direct=playlistURL(input);if(direct)return direct;let url;try{url=new URL(String(input).trim());}catch{throw new Error('Вставь ссылку на плейлист вида soundcloud.com/имя/sets/плейлист.');}
 for(let i=0;i<5;i++){
  if(url.protocol!=='https:'||url.username||url.password||!SHORT_HOSTS.has(url.hostname))throw new Error('Нужна ссылка на плейлист. Ссылка на отдельный трек не подойдёт.');
  const response=await net.fetch(url.href,{redirect:'manual',signal}),location=response.headers.get('location');if(!location)break;url=new URL(location,url);const resolved=playlistURL(url.href);if(resolved)return resolved;
 }
 throw new Error('Не удалось раскрыть короткую ссылку. Скопируй полную ссылку на плейлист.');
}
function playlistTrack(sound){
 const permalink=soundcloudTrackURL(sound?.permalink_url);if(!permalink)return null;
 const artwork=[sound.artwork_url,sound.user?.avatar_url].find(value=>typeof value==='string'&&value.startsWith('https://'))||null;
 return {id:'soundcloud:'+permalink,permalink,title:String(sound.title||'Без названия').slice(0,500),artist:String(sound.metadata_artist||sound.publisher_metadata?.artist||sound.user?.username||'Неизвестный исполнитель').slice(0,200),artwork,duration:Math.max(0,Number(sound.duration)||0)/1000,waveformUrl:typeof sound.waveform_url==='string'&&sound.waveform_url.startsWith('https://')?sound.waveform_url:null,soundcloud:true,online:true,name:'soundcloud.mp3'};
}
function createPlaylistImporter(owner){
 let browser=null,active=null;
 function cancel(){active?.abort();if(browser&&!browser.isDestroyed())browser.destroy();browser=null;}
 owner.once('closed',cancel);
 async function importURL(input){
  if(active)throw new Error('Дождись завершения текущего импорта.');
  const controller=new AbortController();active=controller;const timeout=setTimeout(cancel,180000);let monitor=null,progressBusy=false;
  try{
   const url=await resolvePlaylistURL(input,controller.signal);
   const metadata=net.fetch('https://soundcloud.com/oembed?format=json&url='+encodeURIComponent(url),{signal:AbortSignal.any([controller.signal,AbortSignal.timeout(15000)])}).then(response=>response.ok?response.json():null).catch(()=>null);
   browser=new BrowserWindow({show:false,width:850,height:650,webPreferences:{offscreen:true,sandbox:true,nodeIntegration:false,contextIsolation:true,backgroundThrottling:false}});browser.webContents.setAudioMuted(true);browser.webContents.setFrameRate(5);browser.webContents.setWindowOpenHandler(()=>({action:'deny'}));browser.webContents.on('will-navigate',event=>event.preventDefault());
   await browser.loadFile(path.join(__dirname,'playlist-reader.html'));
   monitor=setInterval(()=>{if(progressBusy||!browser||browser.isDestroyed())return;progressBusy=true;browser.webContents.executeJavaScript('window.playlistProgress').then(progress=>{if(progress&&!owner.isDestroyed())owner.webContents.send('playlists:progress',progress);}).catch(()=>{}).finally(()=>progressBusy=false);},500);
   const raw=await browser.webContents.executeJavaScript('readPlaylist('+JSON.stringify(url)+')');
   if(controller.signal.aborted)throw new Error('Импорт отменён.');
   if(!Array.isArray(raw)||!raw.length)throw new Error('Плейлист пустой или недоступен для импорта. Проверь ссылку и доступ к плейлисту.');
   const tracks=raw.map(playlistTrack).filter(Boolean);if(!tracks.length)throw new Error('В этом плейлисте нет доступных треков.');
   const info=await metadata,name=String(info?.title||decodeURIComponent(new URL(url).pathname.split('/').pop()).replace(/-/g,' ')).slice(0,160),author=String(info?.author_name||'');
   return {name:author&&name.endsWith(' by '+author)?name.slice(0,-author.length-4):name,sourceURL:url,artwork:info?.thumbnail_url?.startsWith('https://')?info.thumbnail_url:null,tracks,total:raw.length,skipped:raw.length-tracks.length};
  }catch(error){if(controller.signal.aborted)throw new Error('Импорт отменён или источник слишком долго не отвечал.');throw error;}
  finally{clearTimeout(timeout);clearInterval(monitor);controller.abort();if(browser&&!browser.isDestroyed())browser.destroy();browser=null;active=null;}
 }
 return {importURL,cancel,stats:()=>({active:!!active,windows:browser&&!browser.isDestroyed()?1:0})};
}
module.exports={playlistURL,resolvePlaylistURL,playlistTrack,createPlaylistImporter};
