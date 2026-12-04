const API_HOSTS=['https://api.audius.co','https://discoveryprovider.audius.co'];

export function normalizeTrack(track){
  if(!track?.id||!track.title||track.is_streamable===false||track.is_stream_gated||track.is_delete)return null;
  return {id:'audius:'+track.id,audiusId:String(track.id),title:track.title.trim(),artist:track.user?.name||track.user?.handle||'Audius artist',name:`audius-${track.id}.mp3`,duration:Number(track.duration)||0,online:true,artwork:track.artwork?.['480x480']||track.artwork?.['150x150']||null,genre:track.genre||'',stream:`https://api.audius.co/v1/tracks/${encodeURIComponent(track.id)}/stream?app_name=RecoinMusic`};
}

export async function fetchCatalog({query='',genre='',offset=0,limit=24,signal}={}){
  const path=query?'/v1/tracks/search':'/v1/tracks/trending';
  const params=new URLSearchParams({app_name:'RecoinMusic',limit:String(limit),offset:String(offset)});
  if(query)params.set('query',query);if(genre)params.set('genre',genre);
  let lastError;
  for(const host of API_HOSTS){
    try{
      const response=await fetch(`${host}${path}?${params}`,{signal:signal||AbortSignal.timeout(18000)});
      if(!response.ok)throw new Error(`Audius: HTTP ${response.status}`);
      const result=await response.json();
      if(!Array.isArray(result.data))throw new Error('Некорректный ответ каталога');
      return {tracks:result.data.map(normalizeTrack).filter(Boolean),hasMore:result.data.length>=limit};
    }catch(error){if(signal?.aborted)throw error;lastError=error;}
  }
  throw lastError;
}
