const {net,nativeImage}=require('electron');
const cache=new Map();
async function waveformData(input){
 let url;try{url=new URL(input);}catch{return null;}
 if(url.protocol!=='https:'||!['wave.sndcdn.com','wis.sndcdn.com','w1.sndcdn.com','w2.sndcdn.com'].includes(url.hostname)||url.username||url.password||!/^\/[^/]+\.(json|png)$/.test(url.pathname))return null;
 if(cache.has(url.href))return cache.get(url.href);
 const job=(async()=>{try{const response=await net.fetch(url.href,{signal:AbortSignal.timeout(7000)});if(!response.ok)return null;
  if(url.pathname.endsWith('.png')){const image=nativeImage.createFromBuffer(Buffer.from(await response.arrayBuffer())),{width,height}=image.getSize();if(!width||!height||width*height>4000000)return null;const pixels=image.toBitmap(),background=[...pixels.subarray(0,4)],count=Math.min(800,width);const samples=Array.from({length:count},(_,i)=>{const x=Math.min(width-1,Math.floor((i+.5)*width/count));let top=height,bottom=-1;for(let y=0;y<height;y++){const p=(y*width+x)*4,alpha=pixels[p+3],different=background[3]<20?alpha>20:alpha>20&&Math.abs(pixels[p]-background[0])+Math.abs(pixels[p+1]-background[1])+Math.abs(pixels[p+2]-background[2])>40;if(different){top=Math.min(top,y);bottom=y;}}return bottom>=top?(bottom-top+1)/height:0;});return {samples};}
  const body=await response.json(),raw=Array.isArray(body.samples)?body.samples:Array.isArray(body)?body:null;if(!raw?.length)return null;const maximum=Math.max(Number(body.height)||0,...raw.slice(0,10000).map(Number),1);const count=Math.min(1000,raw.length),samples=Array.from({length:count},(_,i)=>{const a=Math.floor(i*raw.length/count),b=Math.max(a+1,Math.floor((i+1)*raw.length/count));let peak=0;for(let p=a;p<b;p++)peak=Math.max(peak,Number(raw[p])||0);return Math.max(0,Math.min(1,peak/maximum));});return {samples};}catch{return null;}})();
 cache.set(url.href,job);while(cache.size>16)cache.delete(cache.keys().next().value);return job;
}
module.exports={waveformData};
