const { contextBridge, ipcRenderer, webFrame } = require('electron');
contextBridge.exposeInMainWorld('recoinDesktop', {
  releaseUnusedMemory:()=>webFrame.clearCache(),
  minimize: () => ipcRenderer.send('window:minimize'),
  maximize: () => ipcRenderer.send('window:maximize'),
  close: () => ipcRenderer.send('window:close'),
  onMaximized: callback => ipcRenderer.on('window:maximized', (_event, maximized) => callback(maximized)),
  lyrics: { request: payload => ipcRenderer.invoke('lyrics:request',payload), cancel: id => ipcRenderer.send('lyrics:cancel',id) },
  waveform: url => ipcRenderer.invoke('music:waveform',url),
  discord: {state:()=>ipcRenderer.invoke('discord:state'),configure:patch=>ipcRenderer.invoke('discord:configure',patch),refresh:()=>ipcRenderer.invoke('discord:refresh'),publish:track=>ipcRenderer.send('discord:activity',track),openPresenceSetup:()=>ipcRenderer.send('discord:presence-setup'),onState:callback=>{const listener=(_event,state)=>callback(state);ipcRenderer.on('discord:state',listener);return ()=>ipcRenderer.removeListener('discord:state',listener);}},
  playlists: { importURL: async url => {const result=await ipcRenderer.invoke('playlists:import',url);if(!result.ok)throw new Error(result.error);return result.data;}, cancelImport: () => ipcRenderer.send('playlists:cancel'), onImportProgress: callback => {const listener=(_event,progress)=>callback(progress);ipcRenderer.on('playlists:progress',listener);return ()=>ipcRenderer.removeListener('playlists:progress',listener);} },
  soundcloud: {
    search: options => ipcRenderer.invoke('music:search',options),
    metadata: url => ipcRenderer.invoke('soundcloud:metadata',url),
    onOpen: callback => ipcRenderer.on('soundcloud:open',()=>callback()),
  }
});
