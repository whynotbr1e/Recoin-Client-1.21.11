const RESERVED=new Set(['search','you','discover','stream','upload','charts','stations','settings','connect','pages','terms-of-use','privacy-policy','signin','signup','login','logout','oauth','premium','pro','jobs','people','tags','messages','notifications','activate','go','artists']);
export function streamTrack(input,candidates=[]){
 let url;try{url=new URL(input);}catch{throw new Error('Нужна полная ссылка на трек.');}
 const parts=url.pathname.split('/').filter(Boolean);
 if(url.protocol!=='https:'||url.username||url.password||!['soundcloud.com','www.soundcloud.com','m.soundcloud.com'].includes(url.hostname)||parts.length!==2||RESERVED.has(parts[0])||parts[1]==='sets')throw new Error('Нужна ссылка на отдельный трек.');
 const permalink='https://soundcloud.com/'+parts.join('/'),id='soundcloud:'+permalink,known=candidates.find(track=>track.id===id||track.permalink===permalink);if(known)return known;
 let title=parts[1];try{title=decodeURIComponent(title);}catch{}
 return {id,permalink,title:title.replace(/-/g,' '),artist:'',artwork:null,name:'soundcloud.mp3',soundcloud:true,online:true,duration:0,pendingMetadata:true};
}
