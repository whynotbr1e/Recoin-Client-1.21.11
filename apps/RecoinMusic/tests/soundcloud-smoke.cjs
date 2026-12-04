require('./discord-stub.cjs');
const {app,BrowserWindow,ipcMain}=require('electron');
const path=require('node:path');
const fs=require('node:fs/promises');
const fsSync=require('node:fs');
const os=require('node:os');
const assert=require('node:assert/strict');
const {soundcloudMetadata,soundcloudTrackURL}=require('../desktop/soundcloud.cjs');
const {createMusicSearch}=require('../desktop/music-search.cjs');
const {createLyricsBridge}=require('../desktop/lyrics-http.cjs');
const {waveformData}=require('../desktop/waveform.cjs');
let window,browser;
const testProfile=fsSync.mkdtempSync(path.join(os.tmpdir(),'recoin-sc-test-'));app.setPath('userData',testProfile);app.setPath('sessionData',testProfile);
const wait=ms=>new Promise(resolve=>setTimeout(resolve,ms));
const run=code=>window.webContents.executeJavaScript(`(async()=>{${code}})()`,true);
async function until(condition,timeout=20000){const start=Date.now();while(Date.now()-start<timeout){if(await run(`return !!(${condition})`))return;await wait(200);}throw new Error('Timed out: '+condition);}
app.whenReady().then(async()=>{
 try{
  window=new BrowserWindow({width:1440,height:940,show:false,webPreferences:{preload:path.join(__dirname,'../desktop/preload.cjs'),contextIsolation:true,nodeIntegration:false,sandbox:true,offscreen:true,backgroundThrottling:false,autoplayPolicy:'no-user-gesture-required'}});
  browser=createMusicSearch(window);
  ipcMain.handle('music:search',(_event,options)=>browser.search(options));
  ipcMain.handle('soundcloud:metadata',(_event,url)=>soundcloudMetadata(url));
  const lyricsBridge=createLyricsBridge();ipcMain.handle('lyrics:request',(event,payload)=>lyricsBridge.request(payload,event.sender.id));ipcMain.on('lyrics:cancel',(event,id)=>lyricsBridge.cancel(id,event.sender.id));ipcMain.handle('music:waveform',(_event,url)=>waveformData(url));
  assert.equal(soundcloudTrackURL('https://soundcloud.com/search/sounds?q=phonk'),null);
  assert.equal(soundcloudTrackURL('https://soundcloud.com.evil.com/a/b'),null);
  assert.equal(soundcloudTrackURL('https://soundcloud.com/forss/flickermood?si=123'),'https://soundcloud.com/forss/flickermood');
  await window.loadFile(path.join(__dirname,'../dist/index.html'));
  await until(`document.querySelectorAll('#sidebarTracks .sidebar-track').length>=5`);
  await run(`document.querySelector('#navDiscover').click()`);await until(`document.querySelectorAll('#scResults .discovery-card').length>=5`,45000);
  assert.equal(await run(`return document.querySelector('#soundcloudSpace').hidden`),false);
  const nativeViews=window.contentView.children.filter(view=>view.webContents&&view.webContents!==window.webContents);
  assert.equal(nativeViews.length,0);assert.equal(await run(`return document.querySelector('#navDiscover').textContent.includes('SoundCloud')`),false);
  console.log('Custom Recoin catalogue loaded: '+await run(`return document.querySelectorAll('#scResults .discovery-card').length`));
  assert.equal(browser.stats().activeBrowser,false);assert.equal(BrowserWindow.getAllWindows().length,1);
  await fs.mkdir(path.join(__dirname,'../qa'),{recursive:true});
  await wait(900);await fs.writeFile(path.join(__dirname,'../qa/recoin-catalog.png'),(await window.webContents.capturePage()).toPNG());
  await run(`document.querySelector('#scSearchInput').value='https://soundcloud.com/forss/flickermood';document.querySelector('#scSearchForm').requestSubmit();`);
  await until(`document.querySelector('#trackTitle').textContent.toLowerCase().includes('flickermood')`,20000);
  await until(`document.querySelector('#duration').textContent!=='0:00'&&document.documentElement.classList.contains('is-playing')`,60000);
  await until(`document.querySelector('#elapsed').textContent!=='0:00'`,20000);
  await run(`document.querySelector('#playButton').click()`);await until(`!document.documentElement.classList.contains('is-playing')`);
  assert.equal(await run(`return document.querySelector('#providerDialog').open`),false);
  assert.equal(await run(`return document.querySelector('#soundcloudEmbed').closest('[hidden]').id`),'playbackBackend');
  assert.equal(await run(`return document.querySelector('.widgets').hidden`),true);
  await run(`const seek=document.querySelector('#seek');seek.value=30;seek.dispatchEvent(new Event('input',{bubbles:true}));`);await wait(600);
  assert.equal(await run(`return document.querySelector('#elapsed').textContent`),'0:30');
  await fs.writeFile(path.join(__dirname,'../qa/soundcloud-player.png'),(await window.webContents.capturePage()).toPNG());
  const waveform=await run(`return await new Promise(resolve=>SC.Widget(document.querySelector('#soundcloudWidget')).getCurrentSound(sound=>resolve(sound.waveform_url||null)))`);console.log('Waveform metadata available: '+!!waveform);await run(`document.querySelector('.view-switch [data-view="track"]').click()`);await until(`document.querySelector('#waveHint').textContent==='Волна оригинальной записи'`);
  await run(`document.querySelector('#trackViewPlay').click()`);await until(`parseFloat(document.querySelector('#trackView').style.getPropertyValue('--bass'))>.01`);await wait(300);await fs.writeFile(path.join(__dirname,'../qa/stream-track-view.png'),(await window.webContents.capturePage()).toPNG());await run(`document.querySelector('#trackViewPlay').click()`);await until(`parseFloat(document.querySelector('#trackView').style.getPropertyValue('--bass'))===0`);console.log('Online waveform amplitude motion and pause ready');await run(`document.querySelector('.view-switch [data-view="lyrics"]').click()`);
  const kai=await browser.search({query:'Kai Angel',limit:24}),second=kai.tracks.find(track=>/gladiator/i.test(track.title))||kai.tracks[0];assert.ok(second);
  for(const url of [second.permalink,'https://soundcloud.com/forss/flickermood']){
   await run(`document.querySelector('#scSearchInput').value=${JSON.stringify(url)};document.querySelector('#scSearchForm').requestSubmit();`);
   await until(`new URL(document.querySelector('#soundcloudWidget').src).searchParams.get('url')===${JSON.stringify(url)}`,30000);
   await until(`document.querySelector('#duration').textContent!=='—:—'&&document.querySelector('#duration').textContent!=='0:00'&&!document.querySelector('#seek').disabled&&document.documentElement.classList.contains('is-playing')`,45000);
   await run(`document.querySelector('.view-switch [data-view="track"]').click()`);
   await until(`document.querySelector('#waveHint').textContent==='Волна оригинальной записи'&&parseFloat(document.querySelector('#trackView').style.getPropertyValue('--bass'))>.01`,20000);
   assert.equal(await run(`return document.querySelector('#trackWaveDuration').textContent===document.querySelector('#duration').textContent`),true);
   console.log('Sequential stream metadata and waveform ready: '+await run(`return document.querySelector('#trackTitle').textContent+' '+document.querySelector('#duration').textContent`));
   await fs.writeFile(path.join(__dirname,'../qa/stream-switch-'+(url===second.permalink?'kai':'forss')+'.png'),(await window.webContents.capturePage()).toPNG());
  }
  assert.equal(await run(`return document.querySelector('#audioInput,#addMusic,#sidebarImport,#libraryAdd,.sidebar-orbit')===null`),true);
  console.log(JSON.stringify({ok:true,checks:['custom Recoin track cards from public source','official widget playback','pause and seek','metadata and waveform after sequential track changes','compact dock','no local import controls']},null,2));
  browser.close();window.destroy();app.exit(0);
 }catch(error){console.error(error.stack);if(window&&!window.isDestroyed()){try{console.error(await run(`return JSON.stringify({toast:document.querySelector('#toast').textContent,title:document.querySelector('#trackTitle').textContent,duration:document.querySelector('#duration').textContent,elapsed:document.querySelector('#elapsed').textContent,classes:document.documentElement.className,src:document.querySelector('#soundcloudWidget').src})`));await fs.writeFile(path.join(__dirname,'../qa/soundcloud-failure.png'),(await window.webContents.capturePage()).toPNG());}catch{}}app.exit(1);}
});
