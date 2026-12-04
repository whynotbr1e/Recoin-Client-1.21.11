export function createVisualMedia({coverImage,coverVideo,backgroundImage,backgroundVideo,coverVisible,visible=()=>!document.hidden,animated,releaseUnusedMemory=()=>{},delay=1500}){
 const suspended=new Map();let timer=null;
 const resources=[{node:coverImage,cover:true,read:()=>coverImage.getAttribute('src'),write:value=>value?coverImage.setAttribute('src',value):coverImage.removeAttribute('src')},{node:coverVideo,cover:true,video:true},{node:backgroundVideo,video:true},{node:backgroundImage,read:()=>backgroundImage.style.backgroundImage==='none'?'':backgroundImage.style.backgroundImage,write:value=>backgroundImage.style.backgroundImage=value||'none'}];
 for(const resource of resources)if(resource.video){resource.read=()=>resource.node.getAttribute('src');resource.write=value=>{resource.node.pause();if(value)resource.node.setAttribute('src',value);else resource.node.removeAttribute('src');resource.node.load();};}
 const active=resource=>visible()&&(!resource.cover||coverVisible());
 function sync(){
  clearTimeout(timer);let inactive=false;
  for(const resource of resources){const node=resource.node;if(active(resource)){const saved=suspended.get(node);if(saved){suspended.delete(node);if(!resource.read()){resource.write(saved.source);if(resource.video&&saved.time)try{node.currentTime=saved.time;}catch{}}}if(resource.video&&!node.hidden&&resource.read()&&animated())node.play().catch(()=>{});else if(resource.video)node.pause();}else{inactive=true;if(resource.video)node.pause();}}
  if(inactive)timer=setTimeout(()=>{let released=false;for(const resource of resources){if(active(resource)||suspended.has(resource.node))continue;const source=resource.read();if(!source)continue;suspended.set(resource.node,{source,time:resource.video?resource.node.currentTime:0});resource.write('');released=true;}if(released)releaseUnusedMemory();},delay);
 }
 function discard(...nodes){for(const node of nodes)suspended.delete(node);}
 return {sync,discard};
}
