const {BrowserWindow}=require('electron');
const {soundcloudTrackURL}=require('./soundcloud.cjs');
const wait=ms=>new Promise(resolve=>setTimeout(resolve,ms));
const READ_CARDS=`(()=>[...document.querySelectorAll('a.soundTitle__title')].map(link=>{const row=link.closest('.searchList__item')||link.closest('.sound');const artist=row?.querySelector('.soundTitle__usernameText')?.textContent.trim()||'';const art=row?.querySelector('.sound__artwork .image__full');const image=row?.querySelector('.sound__artwork img');const background=art?(art.style.backgroundImage||getComputedStyle(art).backgroundImage):'';const artwork=background.match(/url\\(["']?(.*?)["']?\\)/)?.[1]||image?.currentSrc||image?.src||null;return {url:link.href,title:link.textContent.trim(),artist,artwork};}).filter(track=>track.title))()`;
function createMusicSearch(owner){
 let browser,pending=Promise.resolve();const cache=new Map();
 const release=()=>{if(browser&&!browser.isDestroyed())browser.destroy();browser=null;};owner.once('closed',release);
 function ensure(){if(browser&&!browser.isDestroyed())return;browser=new BrowserWindow({show:false,width:1280,height:1000,webPreferences:{sandbox:true,nodeIntegration:false,contextIsolation:true,offscreen:true,backgroundThrottling:false}});browser.webContents.setAudioMuted(true);browser.webContents.setFrameRate(5);browser.webContents.setWindowOpenHandler(()=>({action:'deny'}));}
 function search({query='',offset=0,limit=24}={}){
  const job=pending.catch(()=>{}).then(async()=>{
   query=String(query).trim().slice(0,250);offset=Math.max(0,Math.min(500,Number(offset)||0));limit=Math.max(1,Math.min(40,Number(limit)||24));if(!query)return {tracks:[],hasMore:false};
   const entry=cache.get(query)||{tracks:[],complete:false},wanted=offset+limit;
   cache.delete(query);cache.set(query,entry);while(cache.size>4)cache.delete(cache.keys().next().value);
   if(entry.tracks.length>=wanted||entry.complete)return {tracks:entry.tracks.slice(offset,offset+limit),hasMore:!entry.complete||entry.tracks.length>wanted};
   try{
    ensure();await browser.loadURL('https://soundcloud.com/search/sounds?q='+encodeURIComponent(query));let unchanged=0,previousCount=-1;const artworkAttempts=new Map();
    for(let attempt=0;attempt<24;attempt++){
     const raw=await browser.webContents.executeJavaScript(READ_CARDS),known=new Map(entry.tracks.map(track=>[track.id,track]));
     for(const item of raw){const permalink=soundcloudTrackURL(item.url);if(!permalink)continue;const id='soundcloud:'+permalink,artwork=item.artwork?.startsWith('https://')?item.artwork:null,existing=known.get(id);if(existing){if(artwork)existing.artwork=artwork;continue;}const track={id,title:String(item.title).slice(0,500),artist:String(item.artist||'Неизвестный исполнитель').slice(0,200),artwork,name:'soundcloud.mp3',permalink,soundcloud:true,online:true,duration:0};known.set(id,track);entry.tracks.push(track);}
     if(entry.tracks.length>=wanted||entry.complete){const missing=entry.tracks.slice(offset,wanted).find(track=>!track.artwork&&(artworkAttempts.get(track.id)||0)<2);if(!missing)break;artworkAttempts.set(missing.id,(artworkAttempts.get(missing.id)||0)+1);const found=await browser.webContents.executeJavaScript(`(()=>{const link=[...document.querySelectorAll('a.soundTitle__title')].find(link=>link.href.replace(/\\/$/,'')===${JSON.stringify(missing.permalink)});if(!link)return false;(link.closest('.searchList__item')||link).scrollIntoView({block:'center'});return true;})()`);if(found){await wait(400);continue;}}
     const count=raw.length;unchanged=count===previousCount?unchanged+1:0;previousCount=count;
     if(unchanged>=5&&entry.tracks.length){entry.complete=true;continue;}
     const pageText=await browser.webContents.executeJavaScript('document.body.innerText.slice(0,2500)');if(/verify you are human|captcha|access denied|just a moment|unusual traffic/i.test(pageText))throw new Error('Источник временно не отвечает. Попробуй позже.');
     await browser.webContents.executeJavaScript('window.scrollTo(0,document.body.scrollHeight)');await wait(650);
    }
    return {tracks:entry.tracks.slice(offset,offset+limit),hasMore:!entry.complete||entry.tracks.length>wanted};
   }catch(error){cache.delete(query);throw error;}finally{release();}
  });pending=job.catch(()=>{});return job;
 }
 return {search,close:release,stats:()=>({activeBrowser:!!browser&&!browser.isDestroyed(),cachedQueries:cache.size,cachedTracks:[...cache.values()].reduce((total,entry)=>total+entry.tracks.length,0)})};
}
module.exports={createMusicSearch};
