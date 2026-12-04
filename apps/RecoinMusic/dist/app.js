import { parseLyrics, cueAt, formatTime } from './lib.mjs';
import { fetchCatalog, normalizeTrack } from './catalog.mjs';
import { findLyrics, songIdentity, resolveMediaLyrics, MEDIA_LYRICS_ENGINE, LYRICS_LEAD_SECONDS, clientWordProgress } from './lyrics-service.mjs';
import {PlaybackClock} from './playback-clock.mjs';
import {mountPlaylists} from './playlists.mjs';
import {streamTrack} from './stream-track.mjs';
import {posterMarkup,refreshPoster,updatePosterState} from './poster.mjs';
import {mountCompanion} from './companion.mjs';
import {createVisualMedia} from './visual-media.mjs';

const $ = selector => document.querySelector(selector);
const $$ = selector => [...document.querySelectorAll(selector)];
const localAudio = $('#audio');
let scLoadToken=0;
let scActive=false,scPaused=true,scPosition=0,scDuration=0,scProgressAt=0,scWidget=null,scReady=false;
const streamClock=new PlaybackClock();let streamClockTimer=null,streamClockBusy=false,lastStreamPoll=0;
const audio=new Proxy(localAudio,{
  get(target,key){
    if(scActive){
      if(key==='paused')return scPaused;
      if(key==='duration')return scDuration;
      if(key==='currentTime')return streamClock.position;
      if(key==='play')return async()=>{scShouldPlay=true;updatePlaying();if(scReady)scWidget.play();};
      if(key==='pause')return ()=>{scShouldPlay=false;scWidget?.pause();streamClock.setPlaying(false);scPaused=true;updatePlaying();};
    }
    const value=Reflect.get(target,key,target);return typeof value==='function'?value.bind(target):value;
  },
  set(target,key,value){
    if(scActive&&key==='currentTime'){streamClock.seek(Number(value)||0);scWidget?.seekTo(streamClock.position*1000);updateProgress();updateLyrics();return true;}
    Reflect.set(target,key,value,target);
    if(scActive&&(key==='volume'||key==='muted'))scWidget?.setVolume(target.muted?0:target.volume*100);
    return true;
  }
});
const root = document.documentElement;
const DEFAULTS = { accent:'#9ee8dd',background:'#0b1016',panelColor:'#18232b',panelOpacity:76,radius:24,backgroundDim:70,backgroundBlur:0,coverFit:'cover',animations:true,rings:true,rainbow:true,wordColor:'#9ee8dd',strokeColor:'#9ee8dd',strokeWidth:0,glow:14,underline:false,wordHighlight:true,lineColor:'#f1f2ec',inactiveColor:'#a9bdc8',inactiveOpacity:40,font:'sans',fontWeight:'700',fontSize:54,lineHeight:1.16,lyricBlur:true };
const FONT_MAP = { sans:"'Inter',Arial,sans-serif",rounded:"'Segoe UI',Arial,sans-serif",serif:"Georgia,'Times New Roman',serif",mono:"'Cascadia Code',Consolas,monospace" };
const DEMO_LRC = `[00:00.00] Каждый день у микро, / ведь я читаю репчик
[00:02.50] Со мной эта дама, / нужен алкоголь покрепче
[00:06.00] Отошли за угол, она / на ухо мне шепчет
[00:09.80] Достаёт купюру, / чтобы удался вечер
[00:13.00] Она не любит алкоголь, / она любит нюхать
[00:16.20] Девчонка с Питера, / она такая шлюха
[00:19.50] Я смотрю на неё, / будто она порнуха
[00:22.80] Меня зацепило / лишь твоё тату
[00:25.60] Шлюха, шлюха, / ну какая ты
[00:28.70] Шлюха, шлюха, / ну какая ты
[00:31.80] Шлюха, шлюха, / ну какая ты
[00:35.00] Шлюха, шлюха, / ну какая ты
[00:38.00] Мы с тобой так / мало знакомы
[00:41.40] Но ты вызываешь / таху до своего дома
[00:44.70] Очень пьяный, / во мне слишком / много алкоголя
[00:49.00] Меня разогнала / эта, я себе заролил
[00:52.30] Мы зашли к тебе домой, / там твои подруги
[00:55.80] Они смотрят на меня / и тянут свои руки
[00:59.00] И мы оба знаем что же / дальше с нами будет
[01:02.40] Обещаю эту ночь / никто не забудет / (ты-ты-ты-ты)
[01:06.40] Шлюха, шлюха, / ну какая ты
[01:09.50] Шлюха, шлюха, / ну какая ты
[01:12.60] Шлюха, шлюха, / ну какая ты
[01:15.80] Шлюха, шлюха, / ну какая ты
[01:19.00] Шлюха, шлюха, / ты-ты-ты-ы-ы
[01:22.10] Шлюха, шлюха, / ну какая ты
[01:25.30] Шлюха, шлюха, / ну какая ты
[01:28.60] Шлюха, шлюха, а-а-а
[01:37.00] Шлюха, шлюха, а-а-а`;
const demo = { id:'recoin-reference',title:'Ну какая ты',artist:'Daybe feat. Rolidozzzer',name:'reference.mp3',builtin:true,duration:101.2,artwork:'./assets/recoin-cover.svg' };
const sessions = [
  {id:'recoin-midnight',title:'После полуночи',artist:'Recoin Sessions',name:'midnight.mp3',duration:92.3,builtin:true,instrumental:true,artwork:'./assets/midnight.svg',genre:'Lo-Fi'},
  {id:'recoin-afterglow',title:'Тёплый свет',artist:'Recoin Sessions',name:'afterglow.mp3',duration:78.3,builtin:true,instrumental:true,artwork:'./assets/afterglow.svg',genre:'Chill'},
  {id:'recoin-slow-motion',title:'Замедлись',artist:'Recoin Sessions',name:'slow-motion.mp3',duration:109.7,builtin:true,instrumental:true,artwork:'./assets/slow-motion.svg',genre:'Downtempo'},
  {id:'recoin-orbital',title:'Нулевая гравитация',artist:'Recoin Sessions',name:'orbital.mp3',duration:66,builtin:true,instrumental:true,artwork:'./assets/orbital.svg',genre:'House'}
];
let tracks = [demo,...sessions], queue = tracks.map(track=>track.id), currentId = demo.id, libraryTab = 'all';
let settings, favorites, playback;
try { settings = {...DEFAULTS,...JSON.parse(localStorage.getItem('recoin:settings') || '{}')}; } catch { settings = {...DEFAULTS}; }
try { favorites = new Set(JSON.parse(localStorage.getItem('recoin:favorites') || '[]')); } catch { favorites = new Set(); }
try { playback = JSON.parse(localStorage.getItem('recoin:playback') || '{}'); } catch { playback = {}; }
let queueCursor=Number.isInteger(playback.queueCursor)?playback.queueCursor:0;
let shuffle = !!playback.shuffle, repeat = ['off','all','one'].includes(playback.repeat) ? playback.repeat : 'off';
let currentCues = [], lyricRaw = DEMO_LRC, lyricSynced = true, lyricOffset = 0, activeLine = -2, activeWord = -2, lyricNodes = [];
let followLyrics = true, lastWordMode = settings.wordHighlight, sourceURL = null, coverURL = null, backgroundURL = null;
let currentDrawer = null, lastFocus = null, toastTimer, sleepEnd = 0, sleepTimer, lastPositionSave = 0;
let customCover = false, lyricScrollTarget = 0, previousScrollTime = 0, smoothScrollActive = false;
let catalogTracks = [], catalogQuery = '', catalogGenre = '', catalogOffset = 0, catalogLoading = false, catalogGeneration = 0, offlineCatalog = false, catalogAbort;
let scShouldPlay=false;
let lyricsLookupAbort=null,lyricsLookupVersion=0,lyricsLookupState='idle',lyricsCandidates=[],lyricsLookupKey='';
let lyricGeneratedCues=null,lyricEstimated=false,lyricAutomatic=false,lyricsRetryTimer=null,lyricsDurationTimer=null;
let musicResults=[],musicQuery='',musicOffset=0,musicLoading=false,musicGeneration=0,musicLoaded=false;
let catalogReleaseTimer=null,catalogScroll=0;
let context, source, analyser, bands = [], analyserData, visualMode = 'eq', liveView = false, lyricLoadGeneration = 0;
let eqGains = Array(8).fill(0), eqPresetIndex = 0, previousVolume = .75;
let trackLoadGeneration=0;
let playlistsUI;
let selectedView='lyrics',trackMode=false,waveSamples=null,waveMediaId='',waveLive=false,waveHover=-1,waveBass=0;
const EQ_FREQUENCIES = [60,170,310,600,1000,3000,6000,12000];
const EQ_PRESETS = [{name:'Flat',gains:[0,0,0,0,0,0,0,0]},{name:'Bass',gains:[7,5,2,0,-1,0,1,2]},{name:'Vocal',gains:[-3,-2,0,3,4,3,1,0]},{name:'Air',gains:[-1,0,0,0,1,3,5,6]}];
const visualMedia=createVisualMedia({coverImage:$('#coverImage'),coverVideo:$('#coverVideo'),backgroundImage:$('#backgroundImage'),backgroundVideo:$('#backgroundVideo'),coverVisible:()=>!$('#playerWorkspace').hidden,animated:()=>settings.animations,releaseUnusedMemory:()=>window.recoinDesktop?.releaseUnusedMemory?.()});
const dbReady = new Promise(resolve => {
  const request = indexedDB.open('RecoinMusic',3);
  request.onupgradeneeded = () => {
    const db=request.result;for(const name of ['tracks','assets','lyrics','audio','playlists'])if(!db.objectStoreNames.contains(name))db.createObjectStore(name);
    const table=request.transaction.objectStore('tracks'),cursor=table.openCursor();cursor.onsuccess=()=>{const row=cursor.result;if(!row)return;const track=row.value;if(track.blob instanceof Blob){request.transaction.objectStore('audio').put(track.blob,track.id);const {blob,...metadata}=track;row.update({...metadata,local:true,size:blob.size,mime:blob.type});}row.continue();};
  };
  request.onsuccess = () => resolve(request.result);
  request.onerror = () => { toast('Локальное хранилище недоступно. Файлы сохранятся только до закрытия.'); resolve(null); };
  request.onblocked = () => toast('Закрой другое окно RecoinMusic, чтобы открыть библиотеку.');
});

async function dbRead(store,key) {
  const db = await dbReady;
  if (!db) return null;
  return new Promise((resolve,reject) => { const request=db.transaction(store).objectStore(store).get(key);request.onsuccess=()=>resolve(request.result);request.onerror=()=>reject(request.error); });
}
async function dbAll(store) {
  const db=await dbReady;
  if (!db) return [];
  return new Promise((resolve,reject)=>{const request=db.transaction(store).objectStore(store).getAll();request.onsuccess=()=>resolve(request.result);request.onerror=()=>reject(request.error);});
}
async function dbWrite(store,key,value) {
  const db=await dbReady;
  if (!db) throw new Error('Нет доступа к локальному хранилищу');
  return new Promise((resolve,reject)=>{const tx=db.transaction(store,'readwrite');const table=tx.objectStore(store);value===undefined?table.delete(key):table.put(value,key);tx.oncomplete=resolve;tx.onerror=()=>reject(tx.error);tx.onabort=()=>reject(tx.error);});
}
function persist(key,value) { try { localStorage.setItem(`recoin:${key}`,JSON.stringify(value)); } catch { toast('Не удалось сохранить настройки: хранилище заполнено.'); } }
function savePlayback() { persist('playback',{currentId,queue,queueCursor,shuffle,repeat,volume:audio.volume,time:audio.currentTime,eqGains}); }
function toast(message) { $('#toast').textContent=message;$('#toast').hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>$('#toast').hidden=true,3600); }
function icon(button,name) { button.querySelector('use').setAttribute('href',`#i-${name}`); }
function rgb(hex) { return /^#[0-9a-f]{6}$/i.test(hex)?[1,3,5].map(n=>parseInt(hex.slice(n,n+2),16)).join(','):'213,245,163'; }
function applySettings() {
  const properties = {'--accent':settings.accent,'--accent-rgb':rgb(settings.accent),'--bg':settings.background,'--panel-rgb':rgb(settings.panelColor),'--panel-opacity':settings.panelOpacity/100,'--radius':`${settings.radius}px`,'--word-color':settings.wordColor,'--line-color':settings.lineColor,'--inactive-color':settings.inactiveColor,'--inactive-opacity':settings.inactiveOpacity/100,'--lyric-size':`${settings.fontSize}px`,'--lyric-weight':settings.fontWeight,'--lyric-height':settings.lineHeight,'--lyric-font':FONT_MAP[settings.font]||FONT_MAP.sans,'--stroke-color':settings.strokeColor,'--stroke-width':`${settings.strokeWidth}px`,'--glow':`${settings.glow}px`,'--bg-dim':settings.backgroundDim/100,'--bg-blur':`${settings.backgroundBlur}px`,'--cover-fit':settings.coverFit};
  for (const [name,value] of Object.entries(properties)) root.style.setProperty(name,value);
  $('#backgroundImage').style.filter=Number(settings.backgroundBlur)>0?'blur(var(--bg-blur))':'none';
  root.classList.toggle('rainbow',settings.rainbow);
  root.classList.toggle('underline-word',settings.underline);
  root.classList.toggle('no-animations',!settings.animations);
  root.classList.toggle('no-rings',!settings.rings);
  root.classList.toggle('no-lyric-blur',!settings.lyricBlur);
  $$('[data-setting]').forEach(input=>{const value=settings[input.dataset.setting];if(input.type==='checkbox')input.checked=!!value;else input.value=value;});
  const units={backgroundDim:'%',backgroundBlur:' px',panelOpacity:'%',radius:' px',strokeWidth:' px',glow:' px',fontSize:' px',lineHeight:'',inactiveOpacity:'%'};
  $$('[data-output]').forEach(output=>output.textContent=settings[output.dataset.output]+(units[output.dataset.output]||''));
  $$('#accentPresets button').forEach(button=>button.classList.toggle('selected',button.dataset.color===settings.accent));
  if (lastWordMode!==settings.wordHighlight) {activeWord=-2;lastWordMode=settings.wordHighlight;}
  visualMedia.sync();queueMicrotask(requestRender);
}

for (const color of ['#d5f5a3','#b9a4f7','#9edce9','#efad96','#f0eee4','#f4a4ca']) {
  const button=document.createElement('button');button.style.backgroundColor=color;button.dataset.color=color;button.title=color;button.setAttribute('aria-label',`Акцент ${color}`);button.onclick=()=>{settings.accent=color;applySettings();persist('settings',settings);};$('#accentPresets').append(button);
}
$$('[data-setting]').forEach(input=>input.addEventListener('input',()=>{
  const key=input.dataset.setting;
  settings[key]=input.type==='checkbox'?input.checked:input.type==='range'?Number(input.value):input.value;
  if(key==='wordColor')settings.rainbow=false;
  applySettings();persist('settings',settings);
  if(['fontSize','fontWeight','font','lineHeight'].includes(key))requestAnimationFrame(()=>scrollToActive(false));
}));
applySettings();

document.body.append($('.player'));
const dockArt=document.createElement('img');dockArt.className='dock-art';dockArt.id='dockArt';dockArt.alt='';dockArt.src=demo.artwork;$('.player').prepend(dockArt);
const dockExtra=document.createElement('div');dockExtra.className='dock-extra';
for (const [name,label,action] of [['moon','Таймер сна',()=>$('#sleepDialog').showModal()],['queue','Очередь',()=>openDrawer('queueDrawer')]]) { const button=document.createElement('button');button.className='icon-button';button.title=label;button.setAttribute('aria-label',label);button.innerHTML=`<svg><use href="#i-${name}"/></svg>`;button.onclick=action;dockExtra.append(button); }$('.player-bottom').append(dockExtra);
const signature=document.createElement('div');signature.className='art-signature';signature.append(document.createTextNode('r.'));const signatureSub=document.createElement('small');signatureSub.textContent='SONIC MATTER / VOL. 01';signature.append(signatureSub);$('#artwork').append(signature);
$('#resetCover').textContent='Вернуть обложку Recoin';
const playbackBackend=document.createElement('div');playbackBackend.hidden=true;playbackBackend.id='playbackBackend';playbackBackend.append($('#soundcloudEmbed'));document.body.append(playbackBackend);
const artworkHome=document.createComment('artwork');$('#artwork').before(artworkHome);
const trackView=document.createElement('section');trackView.id='trackView';trackView.className='track-view';trackView.hidden=true;trackView.innerHTML=posterMarkup;$('#playerWorkspace').append(trackView);
const companion=mountCompanion();
const trackTab=$('.view-switch [data-view="live"]');trackTab.dataset.view='track';trackTab.textContent='АФИША';trackTab.setAttribute('aria-label','Афиша трека');
$('#trackViewPlay').onclick=togglePlay;$('#trackViewLike').onclick=()=>$('#likeButton').click();$('#trackToLyrics').onclick=$('#trackViewLyrics').onclick=()=>setView('lyrics');$('#trackWaveSeek').oninput=event=>{if(audio.duration>0){audio.currentTime=Number(event.target.value);updateProgress();updateLyrics(true);requestRender();}};
$('#trackWaveform').onpointermove=event=>{const rect=$('#trackWaveform').getBoundingClientRect();waveHover=Math.max(0,Math.min(1,(event.clientX-rect.left)/rect.width));$('#waveTooltip').hidden=false;$('#waveTooltip').textContent=formatTime(waveHover*(audio.duration||0));$('#waveTooltip').style.left=waveHover*100+'%';requestRender();};$('#trackWaveform').onpointerleave=()=>{waveHover=-1;$('#waveTooltip').hidden=true;requestRender();};
new ResizeObserver(()=>requestRender()).observe(trackView);
const providerDialog=document.createElement('dialog');providerDialog.id='providerDialog';providerDialog.className='modal';providerDialog.innerHTML='<form method="dialog"><div class="modal-heading"><div><span class="eyebrow">RECOIN MUSIC</span><h2>Информация о треке</h2></div><button class="icon-button" aria-label="Закрыть" value="close"><svg><use href="#i-close"/></svg></button></div></form><div class="track-details"><h3 id="infoTrackTitle"></h3><p id="infoTrackArtist"></p><dl><dt>Продолжительность</dt><dd id="infoTrackDuration"></dd><dt>Формат</dt><dd id="infoTrackFormat"></dd><dt>Текст</dt><dd id="infoTrackLyrics"></dd></dl></div>';document.body.append(providerDialog);
const sourceButton=document.createElement('button');sourceButton.id='trackInfoButton';sourceButton.className='icon-button';sourceButton.title='Информация о треке';sourceButton.setAttribute('aria-label',sourceButton.title);sourceButton.innerHTML='<svg><use href="#i-text"/></svg>';sourceButton.onclick=()=>{$('#infoTrackTitle').textContent=currentTrack().title;$('#infoTrackArtist').textContent=currentTrack().artist;$('#infoTrackDuration').textContent=formatTime(audio.duration||currentTrack().duration||0);$('#infoTrackFormat').textContent=currentTrack().online?'Потоковое аудио':currentTrack().name.split('.').pop().toUpperCase();$('#infoTrackLyrics').textContent=lyricEstimated?'Примерная синхронизация':lyricSynced?'С таймкодами':lyricRaw?'Обычный текст':'Пока не найден';providerDialog.showModal();};dockExtra.prepend(sourceButton);
const findLyricsButton=document.createElement('button');findLyricsButton.id='findLyricsButton';findLyricsButton.className='icon-button';findLyricsButton.title='Найти текст песни';findLyricsButton.setAttribute('aria-label',findLyricsButton.title);findLyricsButton.innerHTML='<svg><use href="#i-search"/></svg>';findLyricsButton.onclick=()=>openLyricsSearch();$('.lyrics-actions').prepend(findLyricsButton);
const lyricsSearchDialog=document.createElement('dialog');lyricsSearchDialog.id='lyricsSearchDialog';lyricsSearchDialog.className='modal lyrics-search-modal';lyricsSearchDialog.innerHTML='<form method="dialog"><div class="modal-heading"><div><span class="eyebrow">RECOIN LYRICS</span><h2>Найди свои строки.</h2></div><button class="icon-button" aria-label="Закрыть" value="close"><svg><use href="#i-close"/></svg></button></div></form><form id="lyricsSearchForm" class="search lyrics-query"><svg><use href="#i-search"/></svg><input id="lyricsSearchQuery" aria-label="Название и исполнитель для поиска текста" placeholder="Исполнитель — название"><button type="submit">Найти</button></form><p class="lyrics-search-status" id="lyricsSearchStatus"></p><div class="lyrics-candidates" id="lyricsCandidates"></div><p class="lyrics-search-foot">Таймкоды строк синхронизируют текст. Обычные тексты показываются без подсветки по времени.</p>';document.body.append(lyricsSearchDialog);
const autoLyricsLabel=document.createElement('label');autoLyricsLabel.className='setting-row';autoLyricsLabel.append(document.createTextNode('Искать текст автоматически'));const autoLyricsInput=document.createElement('input');autoLyricsInput.type='checkbox';autoLyricsInput.className='switch';autoLyricsInput.checked=settings.autoLyrics!==false;autoLyricsInput.onchange=()=>{settings.autoLyrics=autoLyricsInput.checked;persist('settings',settings);if(settings.autoLyrics&&!lyricRaw)void lookupCurrentLyrics(true);};autoLyricsLabel.append(autoLyricsInput);$('#settingsLyrics').before(autoLyricsLabel);
$('.explore-credit').replaceChildren(document.createTextNode('Музыка принадлежит её авторам. Твоя частота — RecoinMusic.'));

if (window.recoinDesktop) {
  root.classList.add('desktop');
  const controls=document.createElement('div');controls.className='window-controls';
  for (const [label,title,fn] of [['−','Свернуть','minimize'],['□','Развернуть','maximize'],['×','Закрыть','close']]) {
    const button=document.createElement('button');button.textContent=label;button.title=title;button.setAttribute('aria-label',title);button.onclick=()=>{if(fn==='close')savePlayback();window.recoinDesktop[fn]();};controls.append(button);
  }
  $('.header-actions').append(controls);
  window.recoinDesktop.onMaximized(maximized=>controls.children[1].textContent=maximized?'❐':'□');
}

function currentTrack() { return tracks.find(track=>track.id===currentId)||demo; }
function refreshTrackInfo() {
  const track=currentTrack();
  for (const selector of ['#trackTitle','#miniTitle','#liveTitle']) $(selector).textContent=track.title;
  for (const selector of ['#trackArtist','#liveArtist']) $(selector).textContent=track.artist;
  $('#audioFormat').textContent=`${track.name.split('.').pop().toUpperCase()} · ${track.online?'STREAM':track.builtin?'STEREO':'LOCAL'}`;
  const liked=favorites.has(currentId);$('#likeButton').setAttribute('aria-pressed',String(liked));$('#likeButton').title=liked?'Убрать из избранного (L)':'В избранное (L)';$('#likeButton').setAttribute('aria-label',$('#likeButton').title);
  $('#trackPosition').replaceChildren(document.createTextNode(String(Math.max(0,queueCursor)+1).padStart(2,'0')+' '));
  const total=document.createElement('span');total.textContent='/ '+String(queue.length).padStart(2,'0');$('#trackPosition').append(total);
  $('#queueCount').textContent=queue.length;
  if ('mediaSession' in navigator) navigator.mediaSession.metadata=new MediaMetadata({title:track.title,artist:track.artist,album:'RecoinMusic'});
  document.title=`${track.title} — RecoinMusic`;
  refreshTrackArt();renderSidebar();
  refreshTrackView();
  renderLists();playlistsUI?.refresh();
}

function refreshTrackThumbnails(){
  const art=currentTrack().artwork||'./assets/recoin-cover.svg';
  for(const image of [$('#miniCover'),$('#dockArt')]){if(image.dataset.artworkSource===art)continue;image.dataset.artworkSource=art;image.onerror=()=>{image.onerror=null;image.src='./assets/recoin-cover.svg';};image.src=art;}
}
function refreshTrackArt(){
  const coverLabel=currentTrack().instrumental?'RECOIN ORIGINAL FREQUENCY':'YOUR FREQUENCY / RECOIN MUSIC';
  $('.cover-tag').replaceChildren(document.createElement('span'),document.createTextNode(coverLabel));
  refreshTrackThumbnails();if(customCover)return;
  const track=currentTrack(),art=track.artwork||'./assets/recoin-cover.svg';
  visualMedia.discard($('#coverVideo'),$('#coverImage'));const video=$('#coverVideo');if(video.hasAttribute('src')){video.pause();video.removeAttribute('src');video.load();}video.hidden=true;$('#coverImage').hidden=false;$('#coverImage').src=art;visualMedia.sync();
  $('#coverImage').onerror=()=>{if($('#coverImage').getAttribute('src')!=='./assets/recoin-cover.svg')$('#coverImage').src='./assets/recoin-cover.svg';};
  $('#artwork').classList.toggle('default-art',!!track.builtin);
}
let lastDiscordAt=0,lastDiscordSignature='',lastDiscordPosition=0,lastDiscordPlaying=false;
function syncDiscordActivity(){const bridge=window.recoinDesktop?.discord,track=currentTrack();if(!bridge||track.pendingMetadata||root.classList.contains('is-loading'))return;const now=performance.now(),playing=!audio.paused,signature=JSON.stringify([track.id,track.title,track.artist,track.artwork,playing,audio.duration||0]),position=audio.currentTime||0,predicted=lastDiscordPosition+(lastDiscordPlaying?(now-lastDiscordAt)/1000:0);if(signature===lastDiscordSignature&&now-lastDiscordAt<15000&&Math.abs(position-predicted)<4)return;lastDiscordAt=now;lastDiscordSignature=signature;lastDiscordPosition=position;lastDiscordPlaying=playing;bridge.publish({title:track.title,artist:track.artist,artwork:track.artwork,url:track.permalink||null,playing,duration:audio.duration||track.duration||0,position});}

async function loadTrack(id,play=false,position=null) {
  const track=tracks.find(item=>item.id===id);if(!track)return;
  const generation=++trackLoadGeneration;
  audio.pause();
  currentId=id;queueCursor=Number.isInteger(position)&&queue[position]===id?position:queue[queueCursor]===id?queueCursor:Math.max(0,queue.indexOf(id));
  waveMediaId=id;waveSamples=null;waveLive=false;waveBass=0;
  if(track.soundcloud){void loadSoundcloudTrack(track,play);refreshTrackInfo();void loadLyrics(id);void loadWaveform(track);savePlayback();return;}
  releaseSoundcloudPlayer();$('#soundcloudEmbed').hidden=true;$('.widgets').hidden=false;root.classList.remove('sc-playing');
  if(sourceURL){URL.revokeObjectURL(sourceURL);sourceURL=null;}
  audio.pause();if(track.online)audio.crossOrigin='anonymous';else audio.removeAttribute('crossorigin');
  if(track.online)audio.src=track.stream;else if(track.builtin)audio.src='./assets/'+track.name;else{const file=await dbRead('audio',id);if(generation!==trackLoadGeneration)return;if(!(file instanceof Blob)){toast('Локальная запись недоступна. Выбери трек из каталога.');return;}audio.src=sourceURL=URL.createObjectURL(file);}audio.load();
  $('#seek').value=0;$('#seek').style.setProperty('--progress','0%');$('#elapsed').textContent='0:00';$('#duration').textContent=formatTime(track.duration||0);
  refreshTrackInfo();void loadLyrics(id);void loadWaveform(track);
  if(generation!==trackLoadGeneration)return;if(play&&currentId===id)await playAudio();savePlayback();
}
async function playAudio() {
  if(scActive){await audio.play();return;}
  try { ensureAudioGraph();if(context.state==='suspended')await context.resume();await audio.play(); }
  catch(error){if(error.name!=='AbortError')toast('Не удалось воспроизвести файл. Попробуй MP3, WAV, FLAC или OGG.');}
}
function togglePlay(){scActive&&scPaused&&scShouldPlay?audio.pause():audio.paused?playAudio():audio.pause();}
function updatePlaying() {
  const pending=scActive&&scPaused&&scShouldPlay;
  root.classList.toggle('is-loading',pending);updatePosterState(!audio.paused,pending);
  root.classList.toggle('is-playing',!audio.paused);
  icon($('#playButton'),audio.paused&&!pending?'play':'pause');
  $('#playButton').setAttribute('aria-label',pending?'Отменить загрузку':audio.paused?'Воспроизвести':'Пауза');$('#playButton').title=(pending?'Отменить загрузку':audio.paused?'Воспроизвести':'Пауза')+' (Пробел)';
  icon($('#trackViewPlay'),audio.paused&&!pending?'play':'pause');requestRender();
  if('mediaSession' in navigator)navigator.mediaSession.playbackState=audio.paused?'paused':'playing';
  if(scActive&&!scPaused){if(!streamClockTimer)streamClockTimer=setInterval(pollStreamClock,500);}else{clearInterval(streamClockTimer);streamClockTimer=null;streamClockBusy=false;}
  syncDiscordActivity();
}
function pollStreamClock(){if(!scActive||scPaused||!scReady||streamClockBusy)return;const started=performance.now();if(document.hidden&&started-lastStreamPoll<2000)return;lastStreamPoll=started;streamClockBusy=true;const id=currentId;const release=setTimeout(()=>streamClockBusy=false,4000);scWidget.getPosition(position=>{clearTimeout(release);streamClockBusy=false;if(!scActive||id!==currentId)return;streamClock.observe(position/1000,{exact:true,latencyMs:performance.now()-started});updateProgress();updateLyrics();});}
function nextTrack(direction=1,ended=false) {
  if(!queue.length)return;
  if(direction<0&&audio.currentTime>3){audio.currentTime=0;return;}
  let index=queue[queueCursor]===currentId?queueCursor:queue.indexOf(currentId);
  if(shuffle&&queue.length>1){let choices=queue.map((id,i)=>i).filter(i=>queue[i]!==currentId);if(!choices.length)choices=queue.map((id,i)=>i).filter(i=>i!==index);const next=choices[Math.floor(Math.random()*choices.length)];loadTrack(queue[next],true,next);return;}
  index+=direction;
  if(index>=queue.length){if(ended&&repeat==='off'){audio.pause();return;}index=0;}
  if(index<0)index=queue.length-1;
  loadTrack(queue[index],true,index);
}
function updateModes() {
  $('#shuffleButton').setAttribute('aria-pressed',String(shuffle));
  $('#repeatButton').setAttribute('aria-pressed',String(repeat!=='off'));
  $('#repeatOne').hidden=repeat!=='one';
  $('#repeatButton').title=repeat==='off'?'Повтор выключен':repeat==='all'?'Повтор очереди':'Повтор трека';$('#repeatButton').setAttribute('aria-label',$('#repeatButton').title);
}
$('#playButton').onclick=togglePlay;$('#previousButton').onclick=()=>nextTrack(-1);$('#nextButton').onclick=()=>nextTrack();
$('#shuffleButton').onclick=()=>{shuffle=!shuffle;updateModes();savePlayback();toast(shuffle?'Случайный порядок включён':'По порядку');};
$('#repeatButton').onclick=()=>{repeat={off:'all',all:'one',one:'off'}[repeat];updateModes();savePlayback();};
$('#likeButton').onclick=()=>{favorites.has(currentId)?favorites.delete(currentId):favorites.add(currentId);persist('favorites',[...favorites]);refreshTrackInfo();};
audio.addEventListener('play',updatePlaying);audio.addEventListener('pause',updatePlaying);
audio.addEventListener('ended',()=>{if(repeat==='one'){audio.currentTime=0;playAudio();}else nextTrack(1,true);});
audio.addEventListener('error',()=>toast(currentTrack().online?'Онлайн-трек недоступен. Выбери другой трек или послушай Recoin Sessions офлайн.':'Формат файла не поддерживается или файл повреждён.'));
audio.addEventListener('loadedmetadata',()=>{if(Number.isFinite(audio.duration)){$('#seek').max=audio.duration;$('#duration').textContent=formatTime(audio.duration);currentTrack().duration=audio.duration;if(!scActive&&!lyricRaw&&!currentTrack().instrumental&&settings.autoLyrics!==false)void lookupCurrentLyrics(true);}});
$('#seek').oninput=event=>{if(Number.isFinite(audio.duration)){audio.currentTime=Number(event.target.value);followLyrics=true;updateLyrics();savePlayback();}};
audio.addEventListener('seeked',()=>updateLyrics(true));
audio.addEventListener('timeupdate',()=>{
  if(scActive)return;
  updateProgress();updateLyrics();if(Date.now()-lastPositionSave>5000){savePlayback();lastPositionSave=Date.now();}
});
function updateProgress(){
  const known=Number.isFinite(audio.duration)&&audio.duration>0;$('#duration').textContent=known?formatTime(audio.duration):'—:—';$('#seek').disabled=!known;$('#seek').max=known?audio.duration:1;$('#elapsed').textContent=formatTime(audio.currentTime);$('#seek').value=known?Math.min(audio.currentTime,audio.duration):0;
  $('#seek').style.setProperty('--progress',`${Number.isFinite(audio.duration)?100*audio.currentTime/audio.duration:0}%`);
  $('#trackWaveSeek').max=Number.isFinite(audio.duration)&&audio.duration>0?audio.duration:1;$('#trackWaveSeek').value=audio.currentTime;$('#trackWaveTime').textContent=formatTime(audio.currentTime);$('#trackWaveDuration').textContent=known?formatTime(audio.duration):'—:—';$('#trackWaveSeek').disabled=!known;
  requestRender();syncDiscordActivity();
}
audio.volume=typeof playback.volume==='number'?Math.max(0,Math.min(1,playback.volume)):.75;
$('#volume').value=audio.volume;
function updateVolume(){ $('#volumeValue').textContent=Math.round(audio.volume*100)+'%';icon($('#muteButton'),audio.muted||audio.volume===0?'mute':'volume'); }
$('#volume').oninput=event=>{audio.volume=Number(event.target.value);audio.muted=false;updateVolume();savePlayback();};
$('#muteButton').onclick=()=>{audio.muted=!audio.muted;updateVolume();};updateVolume();updateModes();

async function loadLyrics(id) {
  clearTimeout(lyricsRetryTimer);clearTimeout(lyricsDurationTimer);
  lyricsLookupAbort?.abort();lyricsLookupVersion++;lyricsLookupState='idle';lyricsCandidates=[];lyricsLookupKey='';
  const generation=++lyricLoadGeneration;
  const saved=await dbRead('lyrics',id).catch(()=>null);
  if(generation!==lyricLoadGeneration)return;
  const accepted=saved&&(!saved.source||saved.automatic===false||saved.engine===MEDIA_LYRICS_ENGINE)?saved:null;
  lyricRaw=accepted?.raw??(id===demo.id?DEMO_LRC:'');lyricOffset=accepted?.offset||0;
  lyricGeneratedCues=accepted?.cues||null;lyricEstimated=!!accepted?.estimated;lyricAutomatic=!!accepted?.automatic;
  renderLyrics();
  if(!lyricRaw&&!currentTrack().instrumental&&settings.autoLyrics!==false)void lookupCurrentLyrics(true);
}
async function lookupCurrentLyrics(automatic=false,query,{retry=false,allowUnknownDuration=false}={}){
 const track={...currentTrack()},identity=songIdentity(track),key=JSON.stringify([track.id,identity,query||'']);
 if(automatic&&((lyricRaw&&!retry)||track.instrumental||(key===lyricsLookupKey&&!retry)))return;
 if(automatic&&!track.duration&&!allowUnknownDuration){lyricsLookupState='loading';if(!lyricRaw)renderLyrics();clearTimeout(lyricsDurationTimer);lyricsDurationTimer=setTimeout(()=>{if(currentId===track.id)void lookupCurrentLyrics(true,undefined,{allowUnknownDuration:true});},3000);return;}
 clearTimeout(lyricsDurationTimer);clearTimeout(lyricsRetryTimer);
 lyricsLookupKey=key;lyricsLookupAbort?.abort();lyricsLookupAbort=new AbortController();const version=++lyricsLookupVersion;
 lyricsLookupState='loading';if(!lyricRaw)renderLyrics();$('#lyricsSearchStatus').textContent='Ищем текст и таймкоды…';$('#lyricsCandidates').replaceChildren();
 try{
  const result=automatic?await resolveMediaLyrics(track,{signal:lyricsLookupAbort.signal}):{records:await findLyrics(track,{query,signal:lyricsLookupAbort.signal}),incomplete:false};
  if(version!==lyricsLookupVersion||track.id!==currentId)return;const records=result.records;
  lyricsCandidates=records;
  if(automatic&&records[0]?.automaticMatch)await applyLyricsRecord(records[0],track.id,version);
  else{lyricsLookupState=result.incomplete?'error':records.length?'choose':'missing';if(!lyricRaw)renderLyrics();renderLyricsCandidates();}
  if(automatic&&result.incomplete)lyricsRetryTimer=setTimeout(()=>{if(currentId===track.id&&settings.autoLyrics!==false&&(!lyricRaw||lyricAutomatic))void lookupCurrentLyrics(true,undefined,{retry:true,allowUnknownDuration:true});},Math.max(1,result.retryAfterMs||20000));
 }catch(error){if(version!==lyricsLookupVersion||track.id!==currentId)return;if(error.name==='AbortError')return;lyricsLookupState='error';if(!lyricRaw)renderLyrics();$('#lyricsSearchStatus').textContent=String(error.message||'Не удалось найти текст.');}
}
function openLyricsSearch(){
 const identity=songIdentity(currentTrack());$('#lyricsSearchQuery').value=[identity.artist,identity.title].filter(Boolean).join(' ');lyricsSearchDialog.showModal();
 if(lyricsCandidates.length)renderLyricsCandidates();else void lookupCurrentLyrics(false,$('#lyricsSearchQuery').value);
}
$('#lyricsSearchForm').onsubmit=event=>{event.preventDefault();void lookupCurrentLyrics(false,$('#lyricsSearchQuery').value.trim());};
function renderLyricsCandidates(){
 $('#lyricsSearchStatus').textContent=lyricsCandidates.length?`Найдено вариантов: ${lyricsCandidates.length}. Выбери свою версию.`:'Точного совпадения нет. Уточни название и исполнителя или добавь свой LRC.';
 $('#lyricsCandidates').replaceChildren(...lyricsCandidates.map(record=>{
  const button=document.createElement('button');button.className='lyrics-candidate';const copy=document.createElement('span'),title=document.createElement('strong'),artist=document.createElement('small');title.textContent=record.trackName;artist.textContent=record.artistName+' · '+formatTime(record.duration);copy.append(title,artist);const type=document.createElement('span');type.className='lyric-match-type';type.textContent=record.instrumental?'Инструментал':record.syncedLyrics?'С таймкодами':'Обычный текст';button.append(copy,type);button.onclick=()=>applyLyricsRecord(record,currentId);return button;
 }));
}
async function applyLyricsRecord(record,id=currentId,expectedVersion){
 if(id!==currentId||(expectedVersion!==undefined&&expectedVersion!==lyricsLookupVersion))return;
 lyricsLookupAbort?.abort();lyricsLookupVersion++;
 if(record.instrumental){currentTrack().instrumental=true;lyricRaw='';lyricGeneratedCues=null;lyricEstimated=false;lyricAutomatic=false;lyricsLookupState='found';renderLyrics();if(lyricsSearchDialog.open)lyricsSearchDialog.close();return;}
 const raw=record.syncedLyrics?.trim()||record.plainLyrics?.trim();if(!raw)return;
 lyricRaw=raw;lyricOffset=0;lyricsLookupState='found';lyricGeneratedCues=record.lines||null;lyricEstimated=!!record.estimated;lyricAutomatic=record.engine===MEDIA_LYRICS_ENGINE;
 try{await dbWrite('lyrics',id,{raw,offset:0,source:record.source||'lrclib',engine:record.engine||'manual',automatic:lyricAutomatic,cues:lyricGeneratedCues,estimated:lyricEstimated,recordId:record.id,trackName:record.trackName,artistName:record.artistName});}catch{toast('Текст загружен. Не удалось сохранить его на устройстве.');}
 if(id!==currentId)return;renderLyrics();if(lyricsSearchDialog.open)lyricsSearchDialog.close();
 $('#lyricsHint').textContent=lyricEstimated?'Примерное время строк · в источнике нет таймкодов':record.syncedLyrics?'Таймкоды загружены · нажми на строку для перемотки':'Текст найден · в этой записи нет таймкодов';
}
function renderLyrics() {
  const parsed=lyricGeneratedCues?.length?{cues:lyricGeneratedCues,synced:true}:parseLyrics(lyricRaw);currentCues=parsed.cues;lyricSynced=parsed.synced;
  $('#lyricsLines').replaceChildren();lyricNodes=[];activeLine=-2;activeWord=-2;
  $('#syncBadge').replaceChildren();const dot=document.createElement('i');$('#syncBadge').append(dot,document.createTextNode(lyricEstimated?'Примерная синхронизация':lyricSynced?'Синхронизировано':currentCues.length?'Текст без таймкодов':'Добавь свой текст'));
  $('#offsetValue').textContent=(lyricOffset>0?'+':'')+lyricOffset+' мс';
  $('#lyricsHint').textContent=lyricEstimated?'Примерное время строк · в источнике нет таймкодов':lyricSynced?'Нажми на строку, чтобы перемотать':currentCues.length?'Текст песни · добавь LRC для синхронизации':'LRC, TXT или собственные строки';
  if(!currentCues.length){
    const track=currentTrack(),empty=document.createElement('div');empty.className='lyrics-empty';
    if(track.instrumental){const orbit=document.createElement('div');orbit.className='instrumental-orbit';orbit.innerHTML='<i></i><i></i><i></i><span>♫</span>';empty.append(orbit);}
    const title=document.createElement('h2');title.textContent=track.instrumental?'Здесь музыка\nговорит за тебя.':lyricsLookupState==='loading'?'Ловим твои\nстроки…':lyricsLookupState==='choose'?'Нашли несколько\nверсий текста.':'Здесь будут\nтвои строки.';const hint=document.createElement('p');hint.textContent=track.instrumental?'Инструментальная сессия Recoin.\nВключи волну и дай мыслям замедлиться.':lyricsLookupState==='loading'?'Ищем текст и таймкоды по названию песни.':lyricsLookupState==='choose'?'Выбери подходящую запись — загрузим текст.':lyricsLookupState==='error'?'Не удалось подключиться к базе текста. Можно повторить поиск или добавить LRC.':lyricsLookupState==='missing'?'В базе пока нет точного совпадения. Уточни название или добавь свой LRC.':'Текст найдётся автоматически, если он есть в базе.';const button=document.createElement('button');button.className='secondary-button';button.textContent=track.instrumental?'Почувствовать волну':lyricsLookupState==='choose'?'Выбрать текст':'Найти текст';button.disabled=lyricsLookupState==='loading';button.onclick=()=>track.instrumental?setView('track'):openLyricsSearch();empty.append(title,hint,button);if(!track.instrumental){const upload=document.createElement('button');upload.className='text-button';upload.textContent='Или загрузить свой LRC / TXT';upload.onclick=()=>$('#lyricsInput').click();empty.append(upload);}$('#lyricsLines').append(empty);return;
  }
  currentCues.forEach((cue,index)=>{
    const line=document.createElement(lyricSynced?'button':'div');line.className='lyric-line';line.dataset.index=index;
    const words=cue.text.match(/\S+\s*/g)||[];
    words.forEach(word=>{const span=document.createElement('span');span.textContent=word;span.dataset.word=word;line.append(span);});
    if(lyricSynced){line.title='Перемотать на '+formatTime(cue.time+lyricOffset/1000);line.onclick=()=>{audio.currentTime=Math.max(0,Math.min(audio.duration||Infinity,cue.time+lyricOffset/1000));followLyrics=true;updateLyrics(true);};}
    else {line.style.opacity='.7';line.style.filter='none';}
    $('#lyricsLines').append(line);lyricNodes.push(line);
  });
  followLyrics=true;$('#followButton').hidden=true;updateLyrics(true);
}
function updateLyrics(force=false) {
  if(!lyricSynced||!currentCues.length)return;
  const time=audio.currentTime+LYRICS_LEAD_SECONDS-lyricOffset/1000;
  const index=cueAt(currentCues,time);
  if(index!==activeLine||force){
    lyricNodes.forEach((line,i)=>{line.classList.toggle('current',i===index);line.classList.toggle('distant',Math.abs(i-index)>1);line.removeAttribute('aria-current');if(i===index)line.setAttribute('aria-current','true');line.querySelectorAll('span').forEach(word=>{word.className='';word.style.removeProperty('--word-progress');});});
    activeLine=index;activeWord=-2;if(followLyrics)scrollToActive(!force);
  }
  if(index<0)return;
  const end=currentCues[index+1]?.time??(currentCues[index].time+5);
  const progress=clientWordProgress(currentCues[index].text,time,currentCues[index].time,end);
  const words=lyricNodes[index]?.children;
  if(!words?.length)return;
  const word=Math.min(Math.floor(progress),words.length-1);
  if(word!==activeWord){
    for(let i=0;i<words.length;i++){const span=words[i];span.classList.toggle('word-active',!settings.wordHighlight||i===word);span.classList.toggle('word-sung',settings.wordHighlight&&i<word);span.style.removeProperty('--word-progress');}activeWord=word;
  }
  if(settings.wordHighlight)words[word].style.setProperty('--word-progress',`${Math.max(0,Math.min(1,progress-word))*100}%`);
}
function scrollToActive(smooth=true) {
  const node=lyricNodes[Math.max(0,activeLine)];if(!node)return;
  lyricScrollTarget=Math.max(0,node.offsetTop-$('#lyricsViewport').clientHeight*.3);
  smoothScrollActive=!!(smooth&&settings.animations);
  if(!smoothScrollActive)$('#lyricsViewport').scrollTop=lyricScrollTarget;else requestRender();
}
$('#lyricsViewport').addEventListener('wheel',()=>{followLyrics=false;$('#followButton').hidden=!lyricSynced;},{passive:true});
$('#lyricsViewport').addEventListener('touchmove',()=>{followLyrics=false;$('#followButton').hidden=!lyricSynced;},{passive:true});
$('#followButton').onclick=()=>{followLyrics=true;$('#followButton').hidden=true;scrollToActive();};
new ResizeObserver(()=>{if(followLyrics)scrollToActive(false);}).observe($('#lyricsViewport'));
$('#offsetButton').onclick=()=>{$('#offsetInput').value=lyricOffset;$('#offsetDialog').showModal();};
$('#offsetDialog').addEventListener('close',async()=>{if($('#offsetDialog').returnValue!=='save')return;lyricOffset=Math.max(-30000,Math.min(30000,Number($('#offsetInput').value)||0));await saveCurrentLyrics();renderLyrics();});
async function saveCurrentLyrics(){clearTimeout(lyricsRetryTimer);lyricsLookupAbort?.abort();lyricsLookupVersion++;try{await dbWrite('lyrics',currentId,{raw:lyricRaw,offset:lyricOffset,cues:lyricGeneratedCues,estimated:lyricEstimated,engine:lyricAutomatic?MEDIA_LYRICS_ENGINE:'manual',automatic:lyricAutomatic});}catch{toast('Не удалось сохранить текст на устройстве.');}}
async function importLyricsFile(file,id=currentId){if(file.size>2*1024*1024){toast('Текст слишком большой. Максимум 2 МБ.');return;}const raw=await file.text();const parsed=parseLyrics(raw);if(!parsed.cues.length){toast('В файле не найдены строки текста.');return;}if(currentId===id){clearTimeout(lyricsRetryTimer);clearTimeout(lyricsDurationTimer);lyricsLookupAbort?.abort();lyricsLookupVersion++;}try{await dbWrite('lyrics',id,{raw,offset:0});if(currentId===id){lyricRaw=raw;lyricOffset=0;lyricGeneratedCues=null;lyricEstimated=false;lyricAutomatic=false;renderLyrics();}toast('Текст добавлен'+(parsed.synced?' · синхронизация включена':''));}catch{toast('Не удалось сохранить текст.');}}
for(const id of ['importLyrics','settingsLyrics'])$('#'+id).onclick=()=>$('#lyricsInput').click();
$('#lyricsInput').onchange=async event=>{if(event.target.files[0])await importLyricsFile(event.target.files[0]);event.target.value='';};
$('#editLyrics').onclick=()=>{$('#lyricsEditor').value=lyricRaw;$('#lyricsDialog').showModal();};
$('#lyricsDialog').addEventListener('close',async()=>{if($('#lyricsDialog').returnValue!=='save')return;lyricRaw=$('#lyricsEditor').value;lyricGeneratedCues=null;lyricEstimated=false;lyricAutomatic=false;await saveCurrentLyrics();renderLyrics();toast('Текст сохранён');});

function ensureAudioGraph() {
  if(context)return;
  context=new AudioContext();source=context.createMediaElementSource(localAudio);analyser=context.createAnalyser();analyser.fftSize=512;analyser.smoothingTimeConstant=.85;analyserData=new Uint8Array(analyser.frequencyBinCount);
  let previous=source;
  bands=EQ_FREQUENCIES.map((frequency,index)=>{const filter=context.createBiquadFilter();filter.type=index===0?'lowshelf':index===7?'highshelf':'peaking';filter.frequency.value=frequency;filter.Q.value=1;filter.gain.value=eqGains[index];previous.connect(filter);previous=filter;return filter;});
  previous.connect(analyser);analyser.connect(context.destination);
}
if(Array.isArray(playback.eqGains)&&playback.eqGains.length===8)eqGains=playback.eqGains.map(gain=>Math.max(-12,Math.min(12,Number(gain)||0)));
EQ_FREQUENCIES.forEach((frequency,index)=>{const band=document.createElement('label');band.className='eq-band';const input=document.createElement('input');Object.assign(input,{type:'range',min:'-12',max:'12',step:'0.5',value:String(eqGains[index])});input.setAttribute('aria-label',`Эквалайзер ${frequency} Гц`);input.title=`${frequency} Гц · ${eqGains[index]} dB`;input.oninput=()=>{eqGains[index]=Number(input.value);if(bands[index])bands[index].gain.setTargetAtTime(eqGains[index],context.currentTime,.05);input.title=`${frequency} Гц · ${input.value} dB`;$('#eqPreset').firstChild.textContent='Custom ';savePlayback();};const label=document.createElement('span');label.textContent=frequency>=1000?frequency/1000+'k':frequency;band.append(input,label);$('#equalizer').append(band);});
function setEq(gains){eqGains=[...gains];$$('.eq-band input').forEach((input,i)=>{input.value=gains[i];input.title=`${EQ_FREQUENCIES[i]} Гц · ${gains[i]} dB`;if(bands[i])bands[i].gain.setTargetAtTime(gains[i],context.currentTime,.05);});savePlayback();}
$('#eqPreset').onclick=()=>{eqPresetIndex=(eqPresetIndex+1)%EQ_PRESETS.length;const preset=EQ_PRESETS[eqPresetIndex];setEq(preset.gains);$('#eqPreset').firstChild.textContent=preset.name+' ';};
$('#eqReset').onclick=()=>{setEq(Array(8).fill(0));eqPresetIndex=0;$('#eqPreset').firstChild.textContent='Flat ';toast('Эквалайзер сброшен');};
function setWidget(mode){visualMode=mode;$('#eqView').hidden=mode!=='eq';$('#smallVisualizer').hidden=mode==='eq';$('#soundToggle').textContent=mode==='eq'?'ЭКВАЛАЙЗЕР':'ВИЗУАЛИЗАТОР';$$('[data-widget]').forEach(button=>button.classList.toggle('selected',button.dataset.widget===mode));}
$$('[data-widget]').forEach(button=>button.onclick=()=>setWidget(button.dataset.widget));$('#soundToggle').onclick=()=>setWidget(visualMode==='eq'?'visualizer':'eq');
function setView(view){const changed=selectedView!==view;selectedView=view;trackMode=view==='track';liveView=view==='live';$('#trackView').hidden=!trackMode;$('.deck').hidden=trackMode;$('#lyricsPanel').hidden=trackMode||liveView;$('#livePanel').hidden=trackMode||!liveView;if(trackMode)$('#trackViewArtwork').append($('#artwork'));else artworkHome.after($('#artwork'));$$('.view-switch button').forEach(button=>button.classList.toggle('selected',button.dataset.view===view));if(view==='lyrics')requestAnimationFrame(()=>scrollToActive(false));refreshTrackView();if(changed)revealView(trackMode?$('#trackView'):$('.deck'));if(changed&&!trackMode)revealView($('#lyricsPanel'));requestRender();}
function refreshTrackView(){
 $('.track-next').hidden=queueCursor>=queue.length-1;const track=currentTrack();$('#trackViewTitle').textContent=track.title;$('#trackViewArtist').textContent=track.artist;$('#trackViewLike').setAttribute('aria-pressed',String(favorites.has(currentId)));
 $('#trackNextList').replaceChildren(...queue.slice(queueCursor+1,queueCursor+4).map((id,index)=>{const track=tracks.find(item=>item.id===id),button=document.createElement('button');button.className='track-next-item';const number=document.createElement('span');number.textContent=String(index+1).padStart(2,'0');const copy=document.createElement('span'),title=document.createElement('strong'),artist=document.createElement('small');title.textContent=track?.title||'';artist.textContent=track?.artist||'';copy.append(title,artist);const play=document.createElement('span');play.textContent='↗';button.append(number,copy,play);button.onclick=()=>chooseTrack(id,queueCursor+1+index);return button;}));
 refreshPoster(track,queueCursor,queue.length,settings.animations);
 if(trackMode&&waveMediaId===currentId&&(!waveSamples||(waveLive&&track.waveformUrl)))void loadWaveform(track);updateProgress();requestRender();
}
async function loadWaveform(track,url=track.waveformUrl){
 if(!trackMode)return;const id=track.id;
 if(url&&window.recoinDesktop?.waveform){try{const result=await window.recoinDesktop.waveform(url);if(id!==currentId)return;if(result?.samples?.length){waveSamples=result.samples;waveLive=false;$('#waveHint').textContent='Волна оригинальной записи';requestRender();return;}}catch{}}
 if(track.builtin){try{const response=await fetch('./assets/'+track.name.replace(/\.mp3$/i,'.wave.json'));if(response.ok){const data=await response.json();if(id!==currentId)return;waveSamples=data.samples;waveLive=false;$('#waveHint').textContent='Волна трека';requestRender();return;}}catch{}}
 if(id===currentId&&!waveSamples){waveSamples=new Float32Array(600);waveLive=true;$('#waveHint').textContent=track.online?'Волна загружается · нажми для перемотки':'Волна строится во время прослушивания';requestRender();}
}
function drawTrackWaveform(){
 if(!trackMode)return;const canvas=$('#trackWaveCanvas'),rect=canvas.getBoundingClientRect();if(!rect.width||!rect.height)return;
 const ratio=Math.min(devicePixelRatio||1,1.5),width=Math.round(rect.width*ratio),height=Math.round(rect.height*ratio);if(canvas.width!==width||canvas.height!==height){canvas.width=width;canvas.height=height;}
 const ctx=canvas.getContext('2d');ctx.clearRect(0,0,width,height);const samples=waveSamples||[],count=Math.max(20,Math.floor(rect.width/4)),gap=1.5*ratio,bar=width/count-gap,center=height*.69,progress=audio.duration>0?Math.max(0,Math.min(1,audio.currentTime/audio.duration)):0,accent=rgb(settings.accent);
 let energy=0;
 if(!audio.paused&&settings.animations){if(!scActive&&analyserData){let total=0;for(let bin=1;bin<=3;bin++)total+=(analyserData[bin]/255)**2;energy=Math.sqrt(total/3);}else if(samples.length){const position=progress*(samples.length-1),index=Math.floor(position),blend=position-index;energy=(Number(samples[index])||0)*(1-blend)+(Number(samples[Math.min(index+1,samples.length-1)])||0)*blend;}}
 waveBass=audio.paused||!settings.animations?0:waveBass+(energy-waveBass)*(energy>waveBass?.55:.18);$('#trackView').style.setProperty('--bass',waveBass.toFixed(3));
 ctx.fillStyle=`rgba(${accent},.32)`;ctx.fillRect(0,center,width,2*ratio);
 for(let i=0;i<count;i++){const start=Math.floor(i*samples.length/count),end=Math.max(start+1,Math.floor((i+1)*samples.length/count));let peak=0;for(let p=start;p<end;p++)peak=Math.max(peak,Number(samples[p])||0);const fraction=(i+.5)/count,focus=Math.exp(-(((fraction-progress)/.055)**2)),h=Math.max(3*ratio,Math.pow(peak,.8)*height*.55+focus*waveBass*height*.12),played=fraction<=progress,hovered=waveHover>=0&&fraction<=waveHover;ctx.fillStyle=`rgba(${accent},${played? .98:hovered? .72:.42+focus*waveBass*.4})`;ctx.fillRect(i*width/count,center-h,Math.max(1,bar),h);ctx.globalAlpha=.28;ctx.fillRect(i*width/count,center+3*ratio,Math.max(1,bar),h*.35);ctx.globalAlpha=1;}
 const cursor=progress*width;ctx.fillStyle=`rgba(${accent},.95)`;ctx.fillRect(cursor,8*ratio,2*ratio,height-16*ratio);
}
$$('[data-view]').forEach(button=>button.onclick=()=>{showSpace('player');setView(button.dataset.view);});
function drawSpectrum(canvas,large){
  const rect=canvas.getBoundingClientRect();if(!rect.width||!rect.height)return;
  const ratio=Math.min(devicePixelRatio||1,2),width=Math.round(rect.width*ratio),height=Math.round(rect.height*ratio);
  if(canvas.width!==width||canvas.height!==height){canvas.width=width;canvas.height=height;}
  const ctx=canvas.getContext('2d');ctx.clearRect(0,0,width,height);const count=large?100:38;
  const color=rgb(settings.accent);
  if(large){
    const cx=width/2,cy=height/2,radius=Math.min(width,height)*.29;
    for(let i=0;i<count;i++){const value=analyserData&&!audio.paused?analyserData[Math.floor(i/count*170)]/255:0;const angle=i/count*Math.PI*2-Math.PI/2;const length=(4+value*70)*ratio;ctx.strokeStyle=`rgba(${color},${.12+value*.65})`;ctx.lineWidth=2*ratio;ctx.lineCap='round';ctx.beginPath();ctx.moveTo(cx+Math.cos(angle)*radius,cy+Math.sin(angle)*radius);ctx.lineTo(cx+Math.cos(angle)*(radius+length),cy+Math.sin(angle)*(radius+length));ctx.stroke();}
    for(let i=0;i<3;i++){ctx.beginPath();ctx.arc(cx,cy,radius-(15+i*22)*ratio,0,Math.PI*2);ctx.strokeStyle=`rgba(${color},${.055-i*.012})`;ctx.lineWidth=ratio;ctx.stroke();}
  }else{
    const gap=2*ratio,bw=(width-gap*(count-1))/count;
    for(let i=0;i<count;i++){const value=analyserData&&!audio.paused?analyserData[Math.floor(i/count*130)]/255:0;const bh=Math.max(2*ratio,value*(height-10*ratio));ctx.fillStyle=`rgba(${color},${.2+value*.65})`;ctx.fillRect(i*(bw+gap),height-3*ratio-bh,bw,bh);}
  }
}
let previousFrame=0,animationFrame=null;
function requestRender(){if(animationFrame===null&&!document.hidden)animationFrame=requestAnimationFrame(animate);}
new ResizeObserver(requestRender).observe($('#trackWaveform'));
function animate(time){
  animationFrame=null;if(document.hidden)return;
  const playerVisible=!$('#playerWorkspace').hidden;
  if(playerVisible&&!trackMode&&!liveView&&!audio.paused)updateLyrics();
  const dt=Math.min(80,time-(previousScrollTime||time));previousScrollTime=time;
  if(playerVisible&&!trackMode&&!liveView&&followLyrics&&smoothScrollActive){const viewport=$('#lyricsViewport'),delta=lyricScrollTarget-viewport.scrollTop;viewport.scrollTop+=delta*(1-Math.exp(-dt/220));if(Math.abs(delta)<.6){viewport.scrollTop=lyricScrollTarget;smoothScrollActive=false;}}else smoothScrollActive=false;
  if(time-previousFrame<(settings.animations?32:200)&&(!audio.paused||smoothScrollActive)&&playerVisible){requestRender();return;}previousFrame=time;
  if(playerVisible){if(analyser&&!audio.paused&&!scActive)analyser.getByteFrequencyData(analyserData);if(scActive&&analyserData)analyserData.fill(0);if(visualMode!=='eq')drawSpectrum($('#smallVisualizer'),false);if(liveView)drawSpectrum($('#liveVisualizer'),true);if(trackMode){if(waveLive&&waveSamples&&analyserData&&!scActive&&!audio.paused&&audio.duration>0){const index=Math.min(waveSamples.length-1,Math.floor(audio.currentTime/audio.duration*waveSamples.length));let energy=0;for(const value of analyserData)energy+=value*value;waveSamples[index]=Math.max(waveSamples[index],Math.sqrt(energy/analyserData.length)/255);}drawTrackWaveform();}if(!audio.paused&&scActive)updateProgress();}
  if(playerVisible&&(!audio.paused||smoothScrollActive))requestRender();
}
requestRender();window.addEventListener('resize',requestRender);document.addEventListener('visibilitychange',()=>{visualMedia.sync();if(document.hidden){if(animationFrame!==null)cancelAnimationFrame(animationFrame);animationFrame=null;}else{pollStreamClock();requestRender();}});

function openDrawer(id){
  if(currentDrawer===id){closeDrawer();return;}lastFocus=document.activeElement;
  $$('.drawer').forEach(drawer=>drawer.hidden=drawer.id!==id);$('#scrim').hidden=false;currentDrawer=id;
  syncSoundcloudBrowser();
  requestAnimationFrame(()=>$('#'+id).querySelector('button').focus());renderLists();
}
function closeDrawer(){ $$('.drawer').forEach(drawer=>drawer.hidden=true);$('#scrim').hidden=true;currentDrawer=null;$('#libraryList').replaceChildren();$('#queueList').replaceChildren();lastFocus?.focus();syncSoundcloudBrowser(); }
$('#libraryButton').onclick=()=>openDrawer('libraryDrawer');$('#queueButton').onclick=$('#nowPill').onclick=()=>openDrawer('queueDrawer');$('#settingsButton').onclick=$('#customizeButton').onclick=()=>openDrawer('settingsDrawer');$('#scrim').onclick=closeDrawer;$$('.close-drawer').forEach(button=>button.onclick=closeDrawer);
$$('[data-settings-tab]').forEach(button=>button.onclick=()=>{$$('[data-settings-tab]').forEach(b=>b.classList.toggle('selected',b===button));$$('[data-settings-page]').forEach(page=>page.hidden=page.dataset.settingsPage!==button.dataset.settingsTab);revealView($('[data-settings-page="'+button.dataset.settingsTab+'"]'));});
$$('[data-library]').forEach(button=>button.onclick=()=>{libraryTab=button.dataset.library;$$('[data-library]').forEach(b=>b.classList.toggle('selected',b===button));renderLists();});$('#librarySearch').oninput=renderLists;
function makeRow(track,index,queueMode=false){
  const row=document.createElement('div');row.className='track-row'+(track.id===currentId?' current-track':'');
  const number=document.createElement('span');number.className='row-number';number.textContent=track.id===currentId?'≋':String(index+1).padStart(2,'0');
  const art=document.createElement('button');art.className='row-art';art.title='Воспроизвести';art.setAttribute('aria-label','Воспроизвести '+track.title);art.onclick=()=>chooseTrack(track.id,queueMode?index:null);
  if(track.artwork){const img=document.createElement('img');img.src=track.artwork;img.alt='';img.loading='lazy';img.decoding='async';img.onerror=()=>img.remove();art.append(img);}else art.textContent='♫';
  const copy=document.createElement('button');copy.className='row-copy';copy.onclick=()=>chooseTrack(track.id,queueMode?index:null);const title=document.createElement('strong');title.textContent=track.title;const subtitle=document.createElement('small');subtitle.textContent=track.artist+(track.instrumental?' · OFFLINE':'');copy.append(title,subtitle);
  const plus=document.createElement('button');plus.className='icon-button';plus.title=queueMode?'Убрать из очереди':'Добавить в очередь';plus.setAttribute('aria-label',plus.title);plus.innerHTML=`<svg><use href="#i-${queueMode?'close':'plus'}"/></svg>`;plus.onclick=()=>{
    if(queueMode){if(index===queueCursor){toast('Текущий трек остаётся в очереди.');return;}queue.splice(index,1);if(index<queueCursor)queueCursor--;}
    else {if(queue.includes(track.id)){toast('Этот трек уже в очереди');return;}queue.push(track.id);toast('Добавлено в очередь');}
    refreshTrackInfo();savePlayback();
  };
  row.append(number,art,copy,plus);
  const playlistButton=document.createElement('button');playlistButton.className='icon-button row-playlist';playlistButton.title='В плейлист';playlistButton.setAttribute('aria-label','В плейлист');playlistButton.innerHTML='<svg><use href="#i-queue"/></svg>';playlistButton.onclick=()=>playlistsUI?.pick(track);row.append(playlistButton);
  if(!queueMode){const like=document.createElement('button');like.className='icon-button';like.title=favorites.has(track.id)?'Убрать из избранного':'В избранное';like.setAttribute('aria-label',like.title);like.setAttribute('aria-pressed',String(favorites.has(track.id)));like.innerHTML='<svg><use href="#i-heart"/></svg>';like.onclick=()=>{favorites.has(track.id)?favorites.delete(track.id):favorites.add(track.id);persist('favorites',[...favorites]);refreshTrackInfo();};row.append(like);
    if(!track.builtin){const remove=document.createElement('button');remove.className='icon-button row-delete';remove.title='Удалить с этого устройства';remove.setAttribute('aria-label',remove.title);remove.innerHTML='<svg><use href="#i-trash"/></svg>';remove.onclick=()=>deleteTrack(track.id);row.append(remove);}
  }return row;
}
function chooseTrack(id,position=null){if(!queue.includes(id))queue.push(id);loadTrack(id,true,position);}
function renderLists(){
  if(currentDrawer!=='libraryDrawer'&&currentDrawer!=='queueDrawer')return;
  const query=$('#librarySearch').value.trim().toLocaleLowerCase();
  const filtered=tracks.filter(track=>(libraryTab!=='liked'||favorites.has(track.id))&&(`${track.title} ${track.artist}`.toLocaleLowerCase().includes(query)));
  $('#libraryCount').textContent=tracks.length;$('#likedCount').textContent=tracks.filter(track=>favorites.has(track.id)).length;
  if(currentDrawer==='libraryDrawer'){
  $('#libraryList').replaceChildren(...filtered.map((track,index)=>makeRow(track,index)));
  if(!filtered.length){const empty=document.createElement('p');empty.className='empty-library';empty.textContent=query?'Ничего не нашлось. Попробуй другое название.':libraryTab==='liked'?'Треки, которые зацепили. Нажми на сердечко — и они будут здесь.':'Добавь свою музыку кнопкой + или перетащи файлы в окно.';$('#libraryList').append(empty);}
  }else{$('#queueList').replaceChildren(...queue.map((id,index)=>{const track=tracks.find(track=>track.id===id);return track?makeRow(track,index,true):null;}).filter(Boolean));$('#queueTotal').textContent=`${queue.length} трек${queue.length===1?'':queue.length<5?'а':'ов'}`;}
}

function renderSidebar(){
  const recent=[currentTrack(),...tracks.filter(track=>track.id!==currentId).slice(-7).reverse()];
  $('#sidebarTracks').replaceChildren(...recent.map(track=>{
    const button=document.createElement('button');button.className='sidebar-track'+(track.id===currentId?' current-track':'');button.title=`${track.artist} — ${track.title}`;
    const art=document.createElement('img');art.src=track.artwork||'./assets/recoin-cover.svg';art.alt='';art.onerror=()=>{art.onerror=null;art.src='./assets/recoin-cover.svg';};
    const copy=document.createElement('span'),title=document.createElement('strong'),artist=document.createElement('small');title.textContent=track.title;artist.textContent=track.artist;copy.append(title,artist);
    button.append(art,copy);if(track.id===currentId){const wave=document.createElement('i');wave.textContent='≋';button.append(wave);}
    button.onclick=()=>{showSpace('player');chooseTrack(track.id);};return button;
  }));
}
function revealView(element){if(!element||element.hidden||!settings.animations||matchMedia('(prefers-reduced-motion: reduce)').matches)return;for(const animation of element.getAnimations())animation.cancel();element.animate([{opacity:0,transform:'translateY(8px)'},{opacity:1,transform:'translateY(0)'}],{duration:260,easing:'cubic-bezier(.2,.75,.2,1)'});}
function showSpace(space){
  if(space!=='soundcloud'&&!$('#soundcloudSpace').hidden)catalogScroll=$('#soundcloudSpace').scrollTop;
  const target=space==='playlists'?$('#playlistsSpace'):space==='player'?$('#playerWorkspace'):space==='discover'?$('#discoverSpace'):$('#soundcloudSpace'),changed=target.hidden;
  $('#playerWorkspace').hidden=space!=='player';$('#discoverSpace').hidden=space!=='discover';$('#soundcloudSpace').hidden=space!=='soundcloud';
  if($('#playlistsSpace'))$('#playlistsSpace').hidden=space!=='playlists';if($('#navPlaylists'))$('#navPlaylists').classList.toggle('selected',space==='playlists');if(space==='playlists')closeDrawer();playlistsUI?.refresh();
  $('#navLibrary').classList.remove('selected');$('#navFavorites').classList.remove('selected');
  $('#navPlayer').classList.toggle('selected',space==='player');$('#navDiscover').classList.toggle('selected',space==='discover'||space==='soundcloud');
  clearTimeout(catalogReleaseTimer);if(space==='soundcloud'){if(musicResults.length&&!$('#scResults .discovery-card'))renderMusicResults();requestAnimationFrame(()=>$('#soundcloudSpace').scrollTop=catalogScroll);}else{catalogReleaseTimer=setTimeout(()=>{if($('#soundcloudSpace').hidden){$('#scResults').replaceChildren();window.recoinDesktop?.releaseUnusedMemory?.();}},1500);}
  syncSoundcloudBrowser();if(changed)revealView(target);
  visualMedia.sync();if(space==='player'){requestAnimationFrame(()=>{updateLyrics(true);scrollToActive(false);requestRender();});lastStreamPoll=0;pollStreamClock();}
}
$('#navPlayer').onclick=()=>showSpace('player');
$('#navDiscover').replaceChildren();const scNavIcon=document.createElement('span');scNavIcon.textContent='✦';$('#navDiscover').append(scNavIcon,document.createTextNode('Открывай'));
$('#navDiscover').onclick=()=>showSpace('soundcloud');
$('#scOtherSources').onclick=()=>{showSpace('discover');$('#discoverSpace .discover-hero .eyebrow').textContent='RECOIN SESSIONS / ALWAYS WITH YOU';$('#discoverSpace .discover-hero h2').innerHTML='Музыка для<br><em>твоего настроения.</em>';$('#discoverSpace .discover-hero p').textContent='Четыре оригинальные сессии. Всегда на твоём устройстве.';$('#discoverSearchForm').hidden=true;$$('#discoverSpace [data-genre]').forEach(button=>button.hidden=true);$('#discoverSpace .catalog-credit').textContent='Оригинальные инструментальные композиции Recoin. Работают без интернета.';$('#offlineCollection').click();};
$('#navLibrary').onclick=()=>{libraryTab='all';$$('[data-library]').forEach(button=>button.classList.toggle('selected',button.dataset.library==='all'));openDrawer('libraryDrawer');};
$('#navFavorites').onclick=()=>{libraryTab='liked';$$('[data-library]').forEach(button=>button.classList.toggle('selected',button.dataset.library==='liked'));openDrawer('libraryDrawer');};
$('#sidebarStyle').onclick=()=>openDrawer('settingsDrawer');

function renderCatalog(){
  $('#discoveryGrid').replaceChildren(...catalogTracks.map(track=>{
    const card=document.createElement('article');card.className='discovery-card'+(track.id===currentId?' current-track':'');
    const cover=document.createElement('button');cover.className='discovery-card-art';cover.title=`Слушать ${track.title}`;cover.setAttribute('aria-label',cover.title);
    const img=document.createElement('img');img.src=track.artwork||'./assets/recoin-cover.svg';img.alt='';img.loading='lazy';img.onerror=()=>{img.onerror=null;img.src='./assets/recoin-cover.svg';};
    const tag=document.createElement('span');tag.className='discovery-card-tag';tag.textContent=track.online?'AUDIUS':track.instrumental?'RECOIN ORIGINAL':'ТВОЙ РЕФЕРЕНС';
    const play=document.createElement('span');play.className='discovery-card-play';play.innerHTML='<svg><use href="#i-play"/></svg>';cover.append(img,tag,play);
    cover.onclick=async()=>{await addCatalogTrack(track,false);chooseTrack(track.id);renderCatalog();};
    const title=document.createElement('strong');title.textContent=track.title;title.title=track.title;
    const subtitle=document.createElement('small'),artist=document.createElement('span'),duration=document.createElement('span');artist.textContent=track.artist;duration.textContent=formatTime(track.duration);subtitle.append(artist,duration);
    const save=document.createElement('button');save.className='icon-button discovery-card-save';save.title=tracks.some(item=>item.id===track.id)?'Уже в медиатеке':'В мою медиатеку';save.setAttribute('aria-label',save.title);save.innerHTML=`<svg><use href="#i-${tracks.some(item=>item.id===track.id)?'check':'plus'}"/></svg>`;save.onclick=async()=>{await addCatalogTrack(track,true);renderCatalog();};
    card.append(cover,title,subtitle,save);return card;
  }));
}
async function addCatalogTrack(track,notify=true){
  if(!tracks.some(item=>item.id===track.id)){
    tracks.push(track);if(!queue.includes(track.id))queue.push(track.id);
    try{await dbWrite('tracks',track.id,track);}catch{toast('Трек доступен в этой сессии. Не удалось сохранить в медиатеке.');}
    refreshTrackInfo();savePlayback();
  }
  if(notify)toast('Трек в твоей медиатеке');
}
function catalogState(text,retry=false){
  const state=document.createElement('div');state.className='catalog-state';const copy=document.createElement('span');copy.textContent=text;state.append(copy);
  if(retry){const button=document.createElement('button');button.textContent='Попробовать ещё раз ↗';button.onclick=()=>loadCatalog(true);state.append(button);const offline=document.createElement('button');offline.textContent='Слушать Recoin Sessions офлайн';offline.onclick=()=>$('#offlineCollection').click();state.append(offline);}
  $('#discoveryGrid').replaceChildren(state);
}
async function loadCatalog(reset=true){
  if(catalogLoading&&!reset)return;
  catalogAbort?.abort();catalogAbort=new AbortController();const generation=++catalogGeneration;
  offlineCatalog=false;catalogLoading=true;$('#loadMoreTracks').hidden=true;
  if(reset){catalogOffset=0;catalogTracks=[];catalogState('Ищем твою следующую любимую песню…');}
  $('#discoveryStatus').textContent='Находим музыку…';
  try{
    const result=await fetchCatalog({query:catalogQuery,genre:catalogGenre,offset:catalogOffset,signal:AbortSignal.any([catalogAbort.signal,AbortSignal.timeout(22000)])});
    if(generation!==catalogGeneration)return;
    const existing=new Set(catalogTracks.map(track=>track.id));catalogTracks.push(...result.tracks.filter(track=>!existing.has(track.id)));catalogOffset+=24;
    $('#discoveryTitle').textContent=catalogQuery?`Поиск: ${catalogQuery}`:catalogGenre||'Новая частота';
    $('#discoveryStatus').textContent=`${catalogTracks.length} треков · полные версии`;
    if(catalogTracks.length)renderCatalog();else catalogState('Ничего не нашли. Попробуй другое название или исполнителя.');
    $('#loadMoreTracks').hidden=!result.hasMore;
  }catch(error){
    if(generation!==catalogGeneration)return;
    $('#discoveryStatus').textContent='Каталог недоступен';
    if(!catalogTracks.length)catalogState('Не удалось подключиться к Audius. Свои файлы и встроенные сессии по-прежнему доступны.',true);else toast('Не удалось загрузить ещё треки. Попробуй снова.');
  }finally{if(generation===catalogGeneration)catalogLoading=false;}
}
$('#discoverSearchForm').onsubmit=event=>{event.preventDefault();catalogQuery=$('#discoverSearch').value.trim();catalogGenre='';$$('[data-genre]').forEach(button=>button.classList.toggle('selected',button.dataset.genre===''));$('#offlineCollection').classList.remove('selected');loadCatalog(true);};
$$('[data-genre]').forEach(button=>button.onclick=()=>{catalogGenre=button.dataset.genre;catalogQuery='';$('#discoverSearch').value='';$$('[data-genre]').forEach(chip=>chip.classList.toggle('selected',chip===button));$('#offlineCollection').classList.remove('selected');loadCatalog(true);});
$('#loadMoreTracks').onclick=()=>loadCatalog(false);
$('#offlineCollection').onclick=()=>{catalogAbort?.abort();catalogGeneration++;catalogLoading=false;offlineCatalog=true;catalogTracks=[...sessions,demo];$$('[data-genre]').forEach(button=>button.classList.remove('selected'));$('#offlineCollection').classList.add('selected');$('#discoveryTitle').textContent='Recoin Sessions';$('#discoveryStatus').textContent='4 оригинальные сессии + твой референс';$('#loadMoreTracks').hidden=true;renderCatalog();};

function syncSoundcloudBrowser(){
  if(!$('#soundcloudSpace').hidden&&!musicLoaded&&!musicLoading){$('#scSearchInput').value='Kai Angel';musicQuery='Kai Angel';void searchMusic(true);}
}
$('#scSearchForm').onsubmit=async event=>{event.preventDefault();const query=$('#scSearchInput').value.trim();if(/^https:\/\//i.test(query)){if(/\/sets\/|https:\/\/on\.soundcloud\.com\//i.test(query)){playlistsUI?.openImport(query);return;}await selectSoundcloudURL(query);return;}musicQuery=query;void searchMusic(true);};
$$('[data-music-query]').forEach(button=>button.onclick=()=>{$('#scSearchInput').value=button.dataset.musicQuery;musicQuery=button.dataset.musicQuery;$$('[data-music-query]').forEach(chip=>chip.classList.toggle('selected',chip===button));void searchMusic(true);});
$('#scLoadMore').onclick=()=>searchMusic(false);
window.recoinDesktop?.soundcloud?.onOpen(()=>showSpace('soundcloud'));
function musicState(message,retry=false){const container=document.createElement('div');container.className='catalog-state';const text=document.createElement('span');text.textContent=message;container.append(text);if(retry){const button=document.createElement('button');button.textContent='Попробовать снова ↗';button.onclick=()=>searchMusic(true);container.append(button);}$('#scResults').replaceChildren(container);}
function renderMusicResults(){
 if($('#soundcloudSpace').hidden)return;
 $('#scResults').replaceChildren(...musicResults.map(track=>{
  const card=document.createElement('article');card.className='discovery-card'+(track.id===currentId?' current-track':'');
  const cover=document.createElement('button');cover.className='discovery-card-art';cover.setAttribute('aria-label','Слушать '+track.title);const img=document.createElement('img');img.src=track.artwork||'./assets/recoin-cover.svg';img.alt='';img.loading='lazy';img.onerror=()=>{img.onerror=null;img.src='./assets/recoin-cover.svg';};const play=document.createElement('span');play.className='discovery-card-play';play.innerHTML='<svg><use href="#i-play"/></svg>';cover.append(img,play);cover.onclick=()=>selectSoundcloudURL(track.permalink);
  const title=document.createElement('strong');title.textContent=track.title;title.title=track.title;const subtitle=document.createElement('small');subtitle.textContent=track.artist;
  const save=document.createElement('button');save.className='icon-button discovery-card-save';save.setAttribute('aria-label','В медиатеку');save.title='В медиатеку';save.innerHTML='<svg><use href="#i-plus"/></svg>';save.onclick=async()=>{await addCatalogTrack(track);save.innerHTML='<svg><use href="#i-check"/></svg>';};const playlistButton=document.createElement('button');playlistButton.className='icon-button playlist-to-button';playlistButton.title='В плейлист';playlistButton.setAttribute('aria-label','В плейлист');playlistButton.innerHTML='<svg><use href="#i-queue"/></svg>';playlistButton.onclick=()=>playlistsUI?.pick(track);card.append(cover,title,subtitle,save,playlistButton);return card;
 }));
}
async function searchMusic(reset=true){
 const bridge=window.recoinDesktop?.soundcloud;if(!bridge?.search){musicState('Каталог доступен в приложении RecoinMusic для Windows.');return;}
 if(musicLoading&&!reset)return;const generation=++musicGeneration;musicLoading=true;musicLoaded=true;
 if(reset){musicOffset=0;musicResults=[];catalogScroll=0;musicState('Настраиваемся на твою частоту…');$('#scResultsTitle').textContent=musicQuery?'Поиск: '+musicQuery:'Найди свою музыку';}
 $('#scBrowserStatus').textContent='Ищем треки…';$('#scLoadMore').hidden=true;
 try{const result=await bridge.search({query:musicQuery,offset:musicOffset,limit:24});if(generation!==musicGeneration)return;const known=new Set(musicResults.map(track=>track.id));musicResults.push(...result.tracks.filter(track=>!known.has(track.id)));musicOffset+=result.tracks.length;$('#scBrowserStatus').textContent=musicResults.length+' треков';if(musicResults.length)renderMusicResults();else musicState('Не нашли совпадений. Попробуй другое название или исполнителя.');$('#scLoadMore').hidden=!result.hasMore;}
 catch{if(generation===musicGeneration){$('#scBrowserStatus').textContent='Не удалось загрузить';if(!musicResults.length)musicState('Источник музыки временно недоступен. Попробуй ещё раз.',true);else toast('Не удалось загрузить ещё треки.');}}
 finally{if(generation===musicGeneration)musicLoading=false;}
}
async function selectSoundcloudURL(url){
  if(!window.recoinDesktop?.soundcloud){toast('Онлайн-треки доступны в Windows-приложении.');return;}
  $('#scBrowserStatus').textContent='Открываем трек…';
  try{
    const track=streamTrack(url,[...tracks,...musicResults]);
    if(track.id===currentId&&scActive){showSpace('player');setView(selectedView);await playAudio();return;}
    const existing=tracks.find(item=>item.id===track.id);if(!existing)tracks.push(track);if(!queue.includes(track.id))queue.push(track.id);
    showSpace('player');setView(selectedView);const loading=loadTrack(track.id,true);
    if(!track.pendingMetadata)void dbWrite('tracks',track.id,existing||track).catch(()=>toast('Трек будет доступен до закрытия приложения.'));
    await loading;
  }catch{toast('Не удалось открыть трек. Проверь ссылку и подключение к интернету.');syncSoundcloudBrowser();}
}
function releaseSoundcloudPlayer(){
 const frame=$('#soundcloudWidget');scActive=false;scReady=false;scPaused=true;scShouldPlay=false;scLoadToken++;streamClock.setPlaying(false);clearInterval(streamClockTimer);streamClockTimer=null;streamClockBusy=false;
 if(frame.hasAttribute('src')){scWidget?.pause();frame.removeAttribute('src');window.recoinDesktop?.releaseUnusedMemory?.();}
}
async function loadSoundcloudTrack(track,play){
  const token=++scLoadToken,id=track.id;
  const ready=()=>{if(!scActive||currentId!==id||token!==scLoadToken)return;scReady=true;scWidget.setVolume(localAudio.muted?0:localAudio.volume*100);if(scShouldPlay)scWidget.play();else scWidget.pause();hydrateStreamMetadata(id,token);for(const delay of [500,1500,3500])setTimeout(()=>{if(scActive&&currentId===id&&token===scLoadToken&&(!scDuration||!currentTrack().waveformUrl))hydrateStreamMetadata(id,token);},delay);};
  localAudio.pause();scActive=true;scReady=false;scPaused=true;scPosition=0;scDuration=track.duration||0;streamClock.reset(scDuration);scShouldPlay=play;
  if(localAudio.hasAttribute('src')){localAudio.removeAttribute('src');localAudio.load();}if(sourceURL){URL.revokeObjectURL(sourceURL);sourceURL=null;}if(context?.state==='running')void context.suspend();
  $('#soundcloudEmbed').hidden=false;$('.widgets').hidden=true;$('#scOriginalLink').href=track.permalink;root.classList.add('sc-playing');
  $('#duration').textContent=formatTime(scDuration);$('#seek').max=scDuration||1;updateProgress();updatePlaying();
  if(!window.SC?.Widget){scShouldPlay=false;updatePlaying();toast('Не удалось загрузить аудиодвижок. Проверь интернет.');return;}
  const options={auto_play:false,color:settings.accent.replace('#',''),show_artwork:false,show_user:false,show_comments:false,show_playcount:false,buying:false,sharing:false,download:false,single_active:true,visual:false};
  if(!scWidget){
    const frame=$('#soundcloudWidget');frame.src='https://w.soundcloud.com/player/?'+new URLSearchParams({url:track.permalink,...Object.fromEntries(Object.entries(options).map(([key,value])=>[key,String(value)]))});
    scWidget=SC.Widget(frame);
    scWidget.bind(SC.Widget.Events.READY,ready);
    scWidget.bind(SC.Widget.Events.PLAY,()=>{if(!scActive||!scShouldPlay){scWidget.pause();return;}if(!scReady)return;scPaused=false;streamClock.setPlaying(true);updatePlaying();pollStreamClock();});
    scWidget.bind(SC.Widget.Events.PAUSE,()=>{if(!scActive)return;streamClock.setPlaying(false);scPaused=true;updatePlaying();savePlayback();});
    const progress=(event,force=false)=>{if(!scActive||!scReady)return;if(Number.isFinite(event.currentPosition))streamClock.observe(event.currentPosition/1000,{force});updateProgress();updateLyrics();if(Date.now()-lastPositionSave>5000){savePlayback();lastPositionSave=Date.now();}};
    scWidget.bind(SC.Widget.Events.PLAY_PROGRESS,event=>progress(event));scWidget.bind(SC.Widget.Events.SEEK,event=>progress(event,true));
    scWidget.bind(SC.Widget.Events.FINISH,()=>{if(!scActive||!scReady)return;scPaused=true;streamClock.setPlaying(false);if(repeat==='one'){audio.currentTime=0;scWidget.play();}else{scShouldPlay=false;updatePlaying();nextTrack(1,true);}});
    scWidget.bind(SC.Widget.Events.ERROR,()=>{if(!scActive)return;scPaused=true;scShouldPlay=false;streamClock.setPlaying(false);updatePlaying();toast('Трек сейчас недоступен. Попробуй другую запись.');});
  }else{const frame=$('#soundcloudWidget');if(!frame.hasAttribute('src'))frame.src='https://w.soundcloud.com/player/?url=';scWidget.load(track.permalink,{...options,callback:ready});}
}
function hydrateStreamMetadata(id,token){
 const valid=()=>scActive&&currentId===id&&token===scLoadToken;
 const applyDuration=value=>{if(!valid()||!(value>0))return;scDuration=value/1000;streamClock.duration=scDuration;currentTrack().duration=scDuration;updateProgress();if(!lyricRaw&&settings.autoLyrics!==false)void lookupCurrentLyrics(true);};
 scWidget.getDuration(applyDuration);
 scWidget.getCurrentSound(sound=>{if(!valid()||!sound)return;const current=currentTrack();if(sound.permalink_url&&sound.permalink_url.replace(/\/$/,'')!==current.permalink)return;current.title=sound.title||current.title;current.artist=sound.metadata_artist||sound.publisher_metadata?.artist||sound.user?.username||current.artist;applyDuration(sound.duration);const artwork=sound.artwork_url||sound.user?.avatar_url;if(artwork?.startsWith('https://'))current.artwork=artwork;if(sound.waveform_url?.startsWith('https://')){current.waveformUrl=sound.waveform_url;void loadWaveform(current);}delete current.pendingMetadata;refreshTrackInfo();updateProgress();dbWrite('tracks',id,current).catch(()=>{});});
}
async function deleteTrack(id){
  try{await dbWrite('tracks',id,undefined);await dbWrite('audio',id,undefined);await dbWrite('lyrics',id,undefined);tracks=tracks.filter(track=>track.id!==id);await playlistsUI?.pruneTrack(id);queue=queue.filter(trackId=>trackId!==id);favorites.delete(id);persist('favorites',[...favorites]);if(!queue.length)queue=[demo.id];if(currentId===id)await loadTrack(queue[0],!audio.paused);refreshTrackInfo();savePlayback();toast('Трек удалён из медиатеки');}catch{toast('Не удалось удалить трек.');}
}
async function applyAsset(kind,blob){
  if(kind==='cover'){
    visualMedia.discard($('#coverVideo'),$('#coverImage'));
    customCover=!!blob;$('#artwork').classList.toggle('default-art',!blob&&!!currentTrack().builtin);
    if(coverURL)URL.revokeObjectURL(coverURL);coverURL=blob?URL.createObjectURL(blob):null;
    const video=$('#coverVideo'),image=$('#coverImage');video.pause();video.removeAttribute('src');video.load();
    if(!blob){refreshTrackArt();return;}
    if(blob.type.startsWith('video/')){video.hidden=false;image.hidden=true;image.removeAttribute('src');video.src=coverURL;if(settings.animations)video.play().catch(()=>{});}
    else {video.hidden=true;video.removeAttribute('src');image.hidden=false;image.src=coverURL;}
    refreshTrackThumbnails();
  }else{
    visualMedia.discard($('#backgroundVideo'),$('#backgroundImage'));
    const video=$('#backgroundVideo');video.pause();video.removeAttribute('src');video.load();video.hidden=true;
    if(backgroundURL)URL.revokeObjectURL(backgroundURL);backgroundURL=blob?URL.createObjectURL(blob):null;
    const isVideo=blob?.type.startsWith('video/');$('#backgroundImage').style.backgroundImage=blob&&!isVideo?`url("${backgroundURL}")`:'none';
    if(isVideo){video.muted=true;video.src=backgroundURL;video.hidden=false;}
  }
  visualMedia.sync();
}
$('#backgroundVideo').addEventListener('error',()=>{if($('#backgroundVideo').hasAttribute('src'))toast('Не удалось открыть видеофайл. Попробуй MP4 с кодеком H.264 или WebM.');});
async function setCustomAsset(kind,file){
  if(file.size>150*1024*1024){toast('Выбери обложку или фон до 150 МБ.');return;}
  if((!file.type||file.type==='application/octet-stream')&&/\.(mp4|webm)$/i.test(file.name))file=new File([file],file.name,{type:/\.mp4$/i.test(file.name)?'video/mp4':'video/webm'});
  if(!file.type.startsWith('image/')&&!file.type.startsWith('video/')){toast('Выбери картинку, GIF, MP4 или WebM.');return;}
  try{await dbWrite('assets',kind,file);await applyAsset(kind,file);toast(kind==='cover'?'Твоя обложка установлена':'Твой фон установлен');}catch{toast('Не удалось сохранить файл. Проверь свободное место.');}
}
$('#coverUpload').onclick=$('#settingsCover').onclick=()=>$('#coverInput').click();$('#settingsBackground').onclick=()=>$('#backgroundInput').click();
$('#coverInput').onchange=async event=>{if(event.target.files[0])await setCustomAsset('cover',event.target.files[0]);event.target.value='';};
$('#backgroundInput').onchange=async event=>{if(event.target.files[0])await setCustomAsset('background',event.target.files[0]);event.target.value='';};
$('#resetCover').onclick=async()=>{try{await dbWrite('assets','cover',undefined);await applyAsset('cover',null);toast('Обложка восстановлена');}catch{toast('Не удалось сбросить обложку.');}};
$('#resetBackground').onclick=async()=>{try{await dbWrite('assets','background',undefined);await applyAsset('background',null);toast('Фон убран');}catch{toast('Не удалось сбросить фон.');}};
$('#resetSettings').onclick=()=>{settings={...DEFAULTS};applySettings();persist('settings',settings);requestAnimationFrame(()=>scrollToActive(false));toast('Оформление сброшено. Свои файлы сохранены.');};
$('#expandCover').onclick=()=>{const expanded=$('#artwork').classList.toggle('expanded');$('#expandCover').setAttribute('aria-label',expanded?'Свернуть обложку':'Развернуть обложку');};
document.addEventListener('dragover',event=>{event.preventDefault();if(event.dataTransfer)event.dataTransfer.dropEffect='none';});
document.addEventListener('drop',event=>event.preventDefault());

function updateClock(){
  const now=new Date(),time=now.toLocaleTimeString('ru-RU',{hour:'2-digit',minute:'2-digit'});companion.updateTime(now);
  $('#headerTime').textContent=$('#widgetTime').textContent=time;
  $('#headerDate').textContent=now.toLocaleDateString('ru-RU',{day:'numeric',month:'long'})+' · '+now.toLocaleDateString('ru-RU',{weekday:'short'}).toUpperCase();
  $('#widgetDate').textContent=now.toLocaleDateString('ru-RU',{weekday:'short',day:'numeric',month:'short'});
  $('#clockHour').style.transform=`rotate(${now.getHours()%12*30+now.getMinutes()*.5}deg)`;$('#clockMinute').style.transform=`rotate(${now.getMinutes()*6}deg)`;$('#clockSecond').style.transform=`rotate(${now.getSeconds()*6}deg)`;
  if(sleepEnd){const left=Math.max(0,Math.ceil((sleepEnd-Date.now())/1000));$('#sleepLabel').textContent='Сон через '+formatTime(left);}
}
updateClock();setInterval(updateClock,1000);
$('#sleepButton').onclick=()=>$('#sleepDialog').showModal();
$('#sleepDialog').addEventListener('close',()=>{const value=$('#sleepDialog').returnValue;if(!['15','30','60','off'].includes(value))return;clearTimeout(sleepTimer);sleepEnd=value==='off'?0:Date.now()+Number(value)*60000;$('#sleepButton').classList.toggle('active',!!sleepEnd);if(sleepEnd){sleepTimer=setTimeout(()=>{audio.pause();sleepEnd=0;$('#sleepLabel').textContent='Хороший момент для музыки';$('#sleepButton').classList.remove('active');toast('Таймер сна остановил музыку');},Number(value)*60000);toast(`Музыка остановится через ${value} минут`);}else{$('#sleepLabel').textContent='Хороший момент для музыки';toast('Таймер сна выключен');}updateClock();});

document.addEventListener('keydown',event=>{
  if(event.key==='Escape'){if($('#artwork').classList.contains('expanded')){$('#artwork').classList.remove('expanded');return;}if(currentDrawer)closeDrawer();return;}
  if(currentDrawer&&event.key==='Tab'&&!$('dialog[open]')){const items=$$('#'+currentDrawer+' button, #'+currentDrawer+' input, #'+currentDrawer+' select').filter(el=>el.getClientRects().length&&!el.disabled);const first=items[0],last=items.at(-1);if(event.shiftKey&&document.activeElement===first){last.focus();event.preventDefault();}else if(!event.shiftKey&&document.activeElement===last){first.focus();event.preventDefault();}return;}
  if(event.target.matches('input,textarea,select')||event.target.isContentEditable||$('dialog[open]')||event.ctrlKey||event.altKey||event.metaKey)return;
  const key=event.key.toLowerCase();
  if(event.code==='Space'&&!event.target.matches('button')){event.preventDefault();togglePlay();}
  else if(key==='arrowright'){event.preventDefault();audio.currentTime=Math.min(audio.duration||0,audio.currentTime+5);}
  else if(key==='arrowleft'){event.preventDefault();audio.currentTime=Math.max(0,audio.currentTime-5);}
  else if(key==='s')openDrawer('settingsDrawer');else if(key==='b')openDrawer('libraryDrawer');else if(key==='q')openDrawer('queueDrawer');else if(key==='m')$('#muteButton').click();else if(key==='l')$('#likeButton').click();
});
if('mediaSession' in navigator){for(const [action,handler] of Object.entries({play:playAudio,pause:()=>audio.pause(),previoustrack:()=>nextTrack(-1),nexttrack:()=>nextTrack(),seekto:event=>{if(Number.isFinite(event.seekTime))audio.currentTime=event.seekTime;},seekbackward:()=>audio.currentTime=Math.max(0,audio.currentTime-10),seekforward:()=>audio.currentTime=Math.min(audio.duration||0,audio.currentTime+10)})){try{navigator.mediaSession.setActionHandler(action,handler);}catch{}}}
window.addEventListener('beforeunload',savePlayback);

async function initialize(){
  try{
    const stored=await dbAll('tracks');tracks.push(...stored.filter(track=>track.local||(track.soundcloud&&/^https:\/\/soundcloud\.com\/[^/]+\/[^/?]+$/.test(track.permalink))||(track.online&&/^https:\/\/(api|discoveryprovider)\.audius\.co\/v1\/tracks\//.test(track.stream))));
    const validIds=new Set(tracks.map(track=>track.id));queue=Array.isArray(playback.queue)?playback.queue.filter(id=>validIds.has(id)):tracks.map(track=>track.id);if(!queue.length)queue=[demo.id];
    const id=validIds.has(playback.currentId)?playback.currentId:demo.id;if(!queue.includes(id))queue.unshift(id);
    await loadTrack(id,false,queue[queueCursor]===id?queueCursor:queue.indexOf(id));
    const restoreTime=Number(playback.time)||0;
    if(restoreTime>0){const restore=()=>{audio.currentTime=Math.min(restoreTime,Number.isFinite(audio.duration)?audio.duration:restoreTime);};if(audio.readyState>=1)restore();else audio.addEventListener('loadedmetadata',restore,{once:true});}
    const [cover,background]=await Promise.all([dbRead('assets','cover'),dbRead('assets','background')]);if(cover)await applyAsset('cover',cover);if(background)await applyAsset('background',background);
  }catch(error){toast('Не удалось восстановить часть библиотеки. Можно добавить файлы заново.');refreshTrackInfo();lyricRaw=DEMO_LRC;renderLyrics();}
}
playlistsUI=mountPlaylists({dbReady,getTracks:()=>tracks,getCurrent:currentTrack,onImported:incoming=>{for(const track of incoming){const existing=tracks.find(item=>item.id===track.id);if(existing)Object.assign(existing,track);else tracks.push(track);}refreshTrackInfo();},onPlay:(ids,index)=>{const valid=ids.filter(id=>tracks.some(track=>track.id===id));if(!valid.length){toast('В плейлисте пока нет треков.');return;}queue=valid;shuffle=false;updateModes();showSpace('player');void loadTrack(valid[Math.min(index,valid.length-1)],true,Math.min(index,valid.length-1));savePlayback();},showSpace,toast,reveal:revealView});
initialize();

const welcome=$('#welcomeScreen');let welcomeClosing=false;
function closeWelcome(){if(welcomeClosing)return;welcomeClosing=true;const animation=welcome.animate([{opacity:1},{opacity:0}],{duration:settings.animations?400:0,easing:'ease-out',fill:'forwards'});animation.onfinish=()=>welcome.remove();}
welcome.onpointerdown=closeWelcome;setTimeout(closeWelcome,settings.animations&&!matchMedia('(prefers-reduced-motion: reduce)').matches?3000:500);
