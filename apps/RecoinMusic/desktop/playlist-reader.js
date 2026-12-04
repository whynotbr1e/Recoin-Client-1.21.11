window.playlistProgress={loaded:0,total:0};
window.readPlaylist=url=>new Promise((resolve,reject)=>{
 const frame=document.querySelector('#playlistWidget');frame.src='https://w.soundcloud.com/player/?'+new URLSearchParams({url,auto_play:'false',show_artwork:'false',show_user:'false',show_comments:'false',single_active:'false'});
 const widget=SC.Widget(frame),timeout=setTimeout(()=>reject(new Error('Источник плейлиста не ответил. Попробуй ещё раз.')),170000),wait=ms=>new Promise(done=>setTimeout(done,ms));
 const read=()=>new Promise(done=>widget.getSounds(sounds=>done(Array.isArray(sounds)?sounds:[])));
 widget.bind(SC.Widget.Events.ERROR,()=>{clearTimeout(timeout);reject(new Error('Плейлист недоступен. Проверь ссылку и настройки доступа.'));});
 widget.bind(SC.Widget.Events.READY,async()=>{try{widget.setVolume(0);let sounds=await read();const attempted=new Set(),complete=sound=>!!sound.permalink_url&&!!sound.title,report=()=>window.playlistProgress={loaded:sounds.filter(complete).length,total:sounds.length};report();
  while(true){const index=sounds.findIndex((sound,i)=>!complete(sound)&&!attempted.has(i));if(index<0)break;attempted.add(index);widget.skip(index);widget.pause();const before=sounds.filter(complete).length;for(let attempt=0;attempt<24;attempt++){await wait(250);const fresh=await read(),byId=new Map(fresh.map(sound=>[String(sound.id),sound]));sounds=sounds.map(sound=>{const candidate=byId.get(String(sound.id));return candidate&&complete(candidate)?candidate:sound;});report();if(complete(sounds[index])||sounds.filter(complete).length>before)break;}}
  widget.pause();clearTimeout(timeout);resolve(sounds.map(sound=>({permalink_url:sound.permalink_url,title:sound.title,duration:sound.duration,artwork_url:sound.artwork_url,waveform_url:sound.waveform_url,metadata_artist:sound.metadata_artist,publisher_metadata:{artist:sound.publisher_metadata?.artist},user:{username:sound.user?.username,avatar_url:sound.user?.avatar_url}})));
 }catch(error){clearTimeout(timeout);reject(error);}});
});
