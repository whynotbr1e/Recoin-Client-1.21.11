const { app, BrowserWindow, ipcMain, shell, session } = require('electron');
const path = require('node:path');
const { soundcloudMetadata } = require('./soundcloud.cjs');
const { createMusicSearch } = require('./music-search.cjs');
const { createLyricsBridge } = require('./lyrics-http.cjs');
const lyricsBridge=createLyricsBridge();
const {waveformData}=require('./waveform.cjs');
const {createPlaylistImporter}=require('./playlist-import.cjs');
const {DiscordBridge}=require('./discord.cjs');

app.setName('RecoinMusic');
app.setAppUserModelId('music.recoin.player');
let window;
let musicSearch;
let playlistImporter;
let discordBridge;

function createWindow() {
  window = new BrowserWindow({
    width: 1440,
    height: 940,
    minWidth: 860,
    minHeight: 650,
    backgroundColor: '#090b0a',
    frame: false,
    show: false,
    title: 'RecoinMusic',
    icon: path.join(__dirname, 'icon.ico'),
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      backgroundThrottling: true,
      autoplayPolicy: 'no-user-gesture-required'
    }
  });
  window.setMenu(null);
  musicSearch = createMusicSearch(window);
  playlistImporter=createPlaylistImporter(window);
  window.webContents.once('did-finish-load',()=>window.webContents.send('soundcloud:open'));
  window.loadFile(path.join(__dirname, '..', 'dist', 'index.html'));
  window.once('ready-to-show', () => window.show());
  window.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://')) shell.openExternal(url);
    return { action: 'deny' };
  });
  window.webContents.on('will-navigate', event => event.preventDefault());
  window.on('maximize', () => window.webContents.send('window:maximized', true));
  window.on('unmaximize', () => window.webContents.send('window:maximized', false));
}

const singleInstance = app.requestSingleInstanceLock();
if (!singleInstance) app.quit();
else {
  app.on('second-instance', () => {
    if (!window) return;
    if (window.isMinimized()) window.restore();
    window.show();
    window.focus();
  });
  app.whenReady().then(() => {
    session.defaultSession.setPermissionRequestHandler((_contents, _permission, callback) => callback(false));
    for(const url of ['https://w.soundcloud.com','https://api-widget.soundcloud.com','https://widget.sndcdn.com'])session.defaultSession.preconnect({url,numSockets:1});
    discordBridge=new DiscordBridge({settingsFile:path.join(app.getPath('userData'),'discord.json')});discordBridge.on('state',state=>{if(window&&!window.isDestroyed())window.webContents.send('discord:state',state);});discordBridge.start();
    createWindow();
    app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
  });
  ipcMain.on('window:minimize', event => { if (event.sender === window?.webContents) window.minimize(); });
  ipcMain.on('window:maximize', event => { if (event.sender === window?.webContents) window.isMaximized() ? window.unmaximize() : window.maximize(); });
  ipcMain.on('window:close', event => { if (event.sender === window?.webContents) window.close(); });
  ipcMain.handle('soundcloud:metadata',(event,url)=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return soundcloudMetadata(url);});
  ipcMain.handle('music:search',(event,options)=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return musicSearch.search(options);});
  ipcMain.handle('playlists:import',async(event,url)=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');try{return {ok:true,data:await playlistImporter.importURL(url)};}catch(error){return {ok:false,error:/[А-Яа-яЁё]/.test(error.message)?error.message.replace(/^Error:\s*/,'').split('\n')[0]:'Не удалось импортировать плейлист. Проверь ссылку и подключение.'};}});
  ipcMain.on('playlists:cancel',event=>{if(event.sender===window?.webContents)playlistImporter.cancel();});
  ipcMain.handle('lyrics:request',(event,payload)=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return lyricsBridge.request(payload,event.sender.id);});
  ipcMain.on('lyrics:cancel',(event,id)=>{if(event.sender===window?.webContents)lyricsBridge.cancel(id,event.sender.id);});
  ipcMain.handle('music:waveform',(event,url)=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return waveformData(url);});
  ipcMain.handle('discord:state',event=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return discordBridge.snapshot();});
  ipcMain.handle('discord:configure',(event,patch)=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return discordBridge.configure(patch);});
  ipcMain.handle('discord:refresh',event=>{if(event.sender!==window?.webContents)throw new Error('Invalid caller');return discordBridge.refresh();});
  ipcMain.on('discord:activity',(event,track)=>{if(event.sender===window?.webContents)discordBridge.setTrack(track);});
  ipcMain.on('discord:presence-setup',event=>{if(event.sender===window?.webContents)void shell.openExternal('https://discord.gg/lanyard');});
  app.on('before-quit',()=>discordBridge?.stop());
  app.on('window-all-closed', () => app.quit());
}
