const { net }=require('electron');

const RESERVED=new Set(['search','you','discover','stream','upload','charts','stations','settings','connect','pages','terms-of-use','privacy-policy','signin','signup','login','logout','oauth','premium','pro','jobs','people','tags','messages','notifications','activate','go','artists']);
function soundcloudTrackURL(input){
  try{const url=new URL(input);if(url.protocol!=='https:'||!['soundcloud.com','www.soundcloud.com','m.soundcloud.com'].includes(url.hostname))return null;const parts=url.pathname.split('/').filter(Boolean);if(parts.length!==2||RESERVED.has(parts[0])||parts[1]==='sets')return null;return `https://soundcloud.com/${parts.join('/')}`;}catch{return null;}
}
function allowedSoundcloudURL(input){try{const url=new URL(input);return url.protocol==='https:'&&(url.hostname==='soundcloud.com'||url.hostname.endsWith('.soundcloud.com'));}catch{return false;}}

async function soundcloudMetadata(input){
  const url=soundcloudTrackURL(input);if(!url)throw new Error('Нужна полная ссылка на трек');
  const response=await net.fetch(`https://soundcloud.com/oembed?format=json&url=${encodeURIComponent(url)}`,{signal:AbortSignal.timeout(15000)});
  if(!response.ok)throw new Error('Не удалось открыть трек. Возможно, запись закрыта или недоступна.');
  const info=await response.json();
  const artwork=typeof info.thumbnail_url==='string'&&info.thumbnail_url.startsWith('https://')?info.thumbnail_url:null;
  return {id:'soundcloud:'+url,soundcloud:true,online:true,permalink:url,title:String(info.title||'Без названия').replace(new RegExp(' by '+String(info.author_name||'').replace(/[.*+?^${}()|[\]\\]/g,'\\$&')+'$'),''),artist:String(info.author_name||'Неизвестный исполнитель'),artwork,name:'soundcloud.mp3',duration:0};
}
module.exports={soundcloudMetadata,soundcloudTrackURL,allowedSoundcloudURL};
