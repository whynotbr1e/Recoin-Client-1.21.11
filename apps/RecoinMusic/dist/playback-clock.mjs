export class PlaybackClock {
 constructor({now=()=>performance.now()}={}){this.now=now;this.anchor=0;this.at=now();this.playing=false;this.duration=Infinity;this.lastRaw=null;this.seekUntil=0;}
 get position(){return Math.max(0,Math.min(this.duration,this.anchor+(this.playing?(this.now()-this.at)/1000:0)));}
 setPlaying(playing){const position=this.position;this.anchor=position;this.at=this.now();this.playing=!!playing;}
 seek(position){this.anchor=Math.max(0,Math.min(this.duration,Number(position)||0));this.at=this.now();this.seekUntil=this.at+1000;this.lastRaw=this.anchor;}
 reset(duration=Infinity){this.anchor=0;this.at=this.now();this.duration=duration>0?duration:Infinity;this.playing=false;this.lastRaw=null;this.seekUntil=0;}
 observe(position,{force=false,exact=false,latencyMs=0}={}){
  if(!Number.isFinite(position)||position<0)return false;
  const now=this.now(),predicted=this.position,observed=Math.min(this.duration,position+(this.playing?Math.min(400,Math.max(0,latencyMs))/2000:0));
  if(!force&&now<this.seekUntil&&Math.abs(observed-predicted)>.75)return false;
  if(!force&&!exact&&position===this.lastRaw)return false;
  this.lastRaw=position;
  const drift=observed-predicted;
  if(force||!this.playing||Math.abs(drift)>1.15){this.anchor=observed;this.at=now;return true;}
  if(exact){this.anchor=predicted+drift*.4;this.at=now;return true;}
  if(drift>.15){this.anchor=observed;this.at=now;return true;}
  return false;
 }
}
