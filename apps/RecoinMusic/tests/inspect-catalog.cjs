const {app,BrowserWindow}=require('electron');
const fs=require('node:fs');
const os=require('node:os');
const path=require('node:path');
const profile=fs.mkdtempSync(path.join(os.tmpdir(),'recoin-search-inspect-'));app.setPath('userData',profile);app.setPath('sessionData',profile);
app.whenReady().then(async()=>{const w=new BrowserWindow({show:false,width:1200,height:900,webPreferences:{offscreen:true,backgroundThrottling:false,sandbox:true,nodeIntegration:false,contextIsolation:true}});try{await w.loadURL('https://soundcloud.com/search/sounds?q=phonk');await new Promise(r=>setTimeout(r,3000));console.log(await w.webContents.executeJavaScript(`JSON.stringify({title:document.title,items:document.querySelectorAll('.searchList__item').length,titles:[...document.querySelectorAll('a.soundTitle__title')].slice(0,2).map(a=>({text:a.textContent,href:a.href,row:a.closest('.searchList__item')?.innerHTML.slice(0,14000)}))})`));}catch(e){console.error(e);}w.destroy();app.exit();});
