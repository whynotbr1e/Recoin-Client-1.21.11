export const posterMarkup=`
<div class="track-view-intro poster-intro"><div><span class="eyebrow">RECOIN MUSIC</span><h2>ТВОЯ МУЗЫКА. КРУПНЫМ ПЛАНОМ.</h2></div><button id="trackToLyrics">Перейти к тексту ↗</button></div>
<article class="track-hero panel music-poster" aria-label="Афиша текущего трека">
 <div class="poster-topline"><div class="poster-edition"><span class="poster-logo" aria-hidden="true"></span><span>RECOIN / MUSIC POSTER</span></div><div class="poster-center-info"><span id="posterCounter" class="poster-counter">01 / 01</span><span class="poster-clock" data-clock-time>00:00</span><span class="poster-weekday" data-clock-weekday></span></div><div class="poster-status"><i aria-hidden="true"></i><span id="posterState" aria-live="polite">НА ПАУЗЕ</span></div></div>
 <div class="poster-stage"><div id="posterArtist" class="poster-artist" aria-hidden="true">RECOIN</div><div id="trackViewArtwork" class="track-view-artwork poster-artwork"></div><div class="poster-copy"><p class="poster-byline" id="trackViewArtist"></p><h2 id="trackViewTitle"></h2><div class="poster-actions"><button class="track-view-play" id="trackViewPlay" aria-label="Воспроизведение или пауза"><svg><use href="#i-play"/></svg></button><span class="poster-action-caption">ТВОЙ ТРЕК.<br><strong>ТВОЙ МОМЕНТ.</strong></span><button class="icon-button" id="trackViewLike" aria-label="В избранное"><svg><use href="#i-heart"/></svg></button></div></div><span class="poster-side-label" aria-hidden="true">SOUND IN YOUR OWN STYLE</span></div>
 <div class="poster-wave-area"><div class="track-waveform" id="trackWaveform"><canvas id="trackWaveCanvas"></canvas><input id="trackWaveSeek" type="range" min="0" max="1" step="0.01" value="0" aria-label="Перемотка по волне"><span class="wave-tooltip" id="waveTooltip" hidden></span><div class="wave-time"><span id="trackWaveTime">0:00</span><span id="trackWaveDuration">0:00</span></div></div><div class="track-view-bottom"><span id="waveHint">Волна трека</span><div class="poster-footer-actions"><button id="posterDiscord" type="button">Discord</button><button id="trackViewLyrics">Слова этой песни <svg><use href="#i-text"/></svg></button></div></div></div>
</article>
<section class="track-next"><div><span class="eyebrow">ПУСТЬ МУЗЫКА ПРОДОЛЖАЕТСЯ</span><h3>Следующие на твоей волне</h3></div><div id="trackNextList"></div></section>`;
const $=selector=>document.querySelector(selector);
let previousTrack=null;
export function refreshPoster(track,index,total,animations){
 const poster=$('.music-poster');if(!poster)return;
 const artist=track.artist||'RecoinMusic';$('#posterArtist').textContent=artist;$('#posterArtist').title=artist;
 $('#posterCounter').textContent=String(Math.max(0,index)+1).padStart(2,'0')+' / '+String(total).padStart(2,'0');
 poster.classList.toggle('poster-long-title',track.title.length>32);$('#trackViewTitle').title=track.title;$('#trackViewArtist').title=track.artist||'';
 const changed=previousTrack!==track.id;previousTrack=track.id;
 if(!changed||$('#trackView').hidden||!animations||matchMedia('(prefers-reduced-motion: reduce)').matches)return;
 for(const node of [$('.poster-copy'),$('#artwork')]){if(!node||node.classList.contains('expanded'))continue;for(const animation of node.getAnimations())animation.cancel();node.animate([{opacity:0,transform:'translateY(12px)'},{opacity:1,transform:'translateY(0)'}],{duration:420,easing:'cubic-bezier(.2,.75,.2,1)'});}
}
export function updatePosterState(playing,loading){const status=$('#posterState');if(!status)return;const state=loading?'loading':playing?'playing':'paused';$('.music-poster').dataset.state=state;status.textContent=loading?'ПОДКЛЮЧАЕМ':playing?'СЕЙЧАС ИГРАЕТ':'НА ПАУЗЕ';}
