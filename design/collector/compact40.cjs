const fs = require('node:fs/promises');
const path = require('node:path');
const sharp = require(path.join(process.env.TEMP, 'recoin-design-render/node_modules/sharp'));
const svg = [];
const C = { text:'#E6E7E8', muted:'#A2A3A6', dim:'#85868C', border:'#242527', card:'url(#surface)', slot:'#151618', accent:'#9CBCFF' };
const neutral = {
  '#090B12':'#0C0D0E', '#121722':'#111314', '#171D2A':'#191B1D',
  '#191E2A':'#191B1D', '#171F2E':'#181A1B', '#1A2131':'#202223',
  '#24345B':'#292643', '#3A538A':'#393359', '#B6C7FF':'#B3ABFF',
  '#23335A':'#24203C', '#384F86':'#383158', '#263861':'#2B2843',
  '#789CFF':'#766BD3', '#252D3F':'#202324', '#0F1420':'#1A1C1D',
  '#1B263B':'#1C1E20', '#2D3C57':'#282B2E', '#1A2334':'#202223',
  '#192439':'#1B1E20', '#6B8DF8':'#766BD3', '#0D1321':'#101112',
  '#405A94':'#3D3757'
};
const rect = (x,y,w,h,r,fill,stroke='none') => svg.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${Math.min(r,8)}" fill="${neutral[fill] || fill}" stroke="${neutral[stroke] || stroke}"/>`);
const txt = (x,y,label,size=13,color=C.text,weight=500,anchor='start') => svg.push(`<text x="${x}" y="${y}" font-family="Inter, Segoe UI, sans-serif" font-size="${size}" font-weight="${weight}" fill="${color}" text-anchor="${anchor}">${label}</text>`);
const group = id => svg.push(`<g id="${id}">`);
const end = () => svg.push('</g>');
const circle = (x,y,r,fill) => svg.push(`<circle cx="${x}" cy="${y}" r="${r}" fill="${fill}"/>`);
const stroke = (d,color=C.dim) => svg.push(`<path d="${d}" stroke="${color}" stroke-width="1.5" stroke-linecap="round" fill="none"/>`);
const search = (x,y,w,label) => {
  rect(x,y,w,36,9,'#171D2A',C.border);
  svg.push(`<circle cx="${x+16}" cy="${y+17}" r="5" stroke="${C.dim}" stroke-width="1.5" fill="none"/>`);
  stroke(`M${x+20} ${y+21}l4 4`);
  txt(x+32,y+23,label,12,C.muted);
};
const pill = (x,y,w,label,kind='normal') => {
  rect(x,y,w,36,9,kind==='primary'?'url(#action)':kind==='active'?'url(#selected)':'#1A2131',kind==='active'?'#39578E':kind==='primary'?'#557FEC':C.border);
  txt(x+w/2,y+23,label,12,kind==='active'?'#B6C7FF':C.text,600,'middle');
};
const assets = new Map();
async function item(name,x,y,size,color) {
  const key = name + (color || '');
  if (!assets.has(key)) {
    const source = sharp(path.join(__dirname,'assets',name+'.png'));
    const {width,height} = await source.metadata();
    let pixels = await source.extract({left:0,top:0,width,height:Math.min(width,height)}).resize(64,64,{kernel:'nearest'}).png().toBuffer();
    if (color) {
      const {data,info} = await sharp(path.join(__dirname,'assets','potion_overlay.png')).ensureAlpha().resize(64,64,{kernel:'nearest'}).raw().toBuffer({resolveWithObject:true});
      for (let i=0;i<data.length;i+=4) for(let j=0;j<3;j++) data[i+j]=Math.round(data[i+j]*parseInt(color.slice(j*2,j*2+2),16)/255);
      const overlay = await sharp(data,{raw:info}).png().toBuffer();
      pixels = await sharp(pixels).composite([{input:overlay}]).png().toBuffer();
    }
    assets.set(key,pixels.toString('base64'));
  }
  svg.push(`<image x="${x}" y="${y}" width="${size}" height="${size}" xlink:href="data:image/png;base64,${assets.get(key)}"/>`);
}

const push=s=>svg.push(s), white='#f2f4fc', dim='#959cae', blue='#a5bdff',line='#292c35',panel='#17191f'
const box=(x,y,w,h,c=panel,b=line,r=7)=>rect(x,y,w,h,r,c,b)
const t=(x,y,s,z=12,c=white,b=500,a='start')=>txt(x,y,s,z,c,b,a)
const btn=(x,y,w,s,active=false)=>{box(x,y,w,34,active?'url(#cta)':'#22252e',active?'#618eff':'#303441');t(x+w/2,y+22,s,12,white,600,'middle')}
const gear=['netherite_helmet','netherite_chestplate','netherite_leggings','netherite_boots']
const colors=['65efc7','ff727f','b784ff','ffb34c','74caff','ec83de','b9db61','999cff']
const inv=['bundle','bundle','bag','elytra','firework_rocket:64','wind_charge:32','totem_of_undying','totem_of_undying','crossbow_standby',
'p0','p0','p0','p0','p1','p1','p2','p2','p2',
'o0','o1','p2','phantom_membrane:4','golden_carrot:64','arrow:32','trident','snowball:16','p3',
'netherite_sword','mace','ender_pearl:16','golden_apple:40','apple:12','netherite_scrap:8','sugar:12','p3','p3']
const cat=[...new Set([...gear,...inv.map(s=>s.split(':')[0]),'dried_kelp','chorus_fruit','p4','p5','spectral_arrow','p6','p7','tipped_arrow_base','p8','p9','p10','p11'])].filter(s=>!s.startsWith('o')).slice(0,36)
async function icon(s,x,y,d){
 let [n,q]=s.split(':'),r=d/16
 if(/^[ot]\d/.test(n)){
 let c='#'+colors[+n[1]]
 push('<g transform="translate('+x+' '+y+') scale('+r+')">')
 if(n[0]=='o'){
 push('<path fill="'+c+'" d="M5 1h6v2h3v3h1v5h-2v2h-2v2H5v-2H3v-2H1V6h1V3h3Z"/><path fill="#171b36" d="M5 3h6v2h2v6h-3v2H5v-2H3V5h2Z"/><path fill="'+c+'" d="M4 9h2V7h2V5h4v2h-2v2H8v2H4Z"/>')
 }else push('<path fill="'+c+'" d="M6 1h4v3h5v4h-2v2h-3v3H9v2H7v-2H6v-3H3V8H1V4h5Z"/><path fill="#342039" d="M3 5h3v2H3Zm7 0h3v2h-3ZM6 8h4v2H6Z"/>')
 push('<path fill="#fff" d="M6 2h3v2H6Z"/></g>')
 }else{
 let col=n[0]=='p'&&/^p\d/.test(n)?[...colors,'ebedff','5786ff','adffca','edef71'][+n.slice(1)]:null
 await item(col?'splash_potion':n=='bag'?'bundle':n=='apple'?'golden_apple':n,x,y,d,col)
 if(['bundle','bag','apple'].includes(n))circle(x+d*.65,y+d*.65,d*.16,n=='bag'?'#68dcff':n=='apple'?'#ce81ff':'#a6ef67')
 }
 if(q&&d>=22){box(x+d-8,y+d-6,18,13,'#0b0c10','none',3);t(x+d+1,y+d+4,q,10,white,700,'middle')}
}
async function main(){
push('<svg width="1080" height="660" viewBox="0 0 1080 660" xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink"><defs>')
for(let [id,a,b] of [['cta','#497efa','#274bd0'],['shade','#1c2232','#15171d'],['sel','#2e477e','#1e2942']])push('<linearGradient id="'+id+'" x1="0%" y1="0%" x2="35%" y2="100%"><stop stop-color="'+a+'"/><stop offset="1" stop-color="'+b+'"/></linearGradient>')
push('</defs>')
box(1,1,1078,658,'#101115','#333642',8)
group('Header')
box(19,15,34,34,'url(#sel)','#394d76')
push('<path fill="#aac4ff" d="M23 29Q68 16 40 33L49 40L34 34L43 28ZM23 41L33 31L30 37L36 36Z"/>')
t(64,38,'Collector',18,white,700)
t(276,37,'Все инвентари',13,white,600);rect(276,62,104,2,1,'#5488ff')
t(407,37,'Избранное',13,dim)
circle(912,32,3,'#57dbaf');t(924,36,'SpookyTime',12,dim)
stroke('M1044 27l10 10m0 -10l-10 10',dim)
end()
for(let [x,y,w,h] of [[1,64,1078,1],[252,65,1,593],[751,65,1,593]])rect(x,y,w,h,0,line)
group('Каталог')
t(20,98,'Добавление предмета',15,white,600)
search(20,113,212,'Название предмета')
for(let i=0;i<3;i++){if(!i)box(20,161,48,26,'url(#sel)','#3b5183');t([44,105,187][i],178,['Все','Сферы','Талисманы'][i],12,i?dim:blue,600,'middle')}
for(let i=0;i<48;i++){
 let x=20+i%6*36,y=201+Math.floor(i/6)*36,n=i<32?cat[i]:i<40?'o'+(i-32):'t'+(i-40)
 if(!n)continue
 let sel=n=='o0'
 box(x,y,31,31,sel?'url(#sel)':'#191b21',sel?'#6791fb':'#22242c',5)
 await icon(n,x+5.5,y+5.5,20)
}
rect(20,501,212,1,0,line)
await icon('o0',20,520,28);t(57,531,'Сфера Гидры',14,white,600);t(57,548,'В инвентаре  ·  0',11,dim)
t(20,581,'Количество',12,dim);box(132,560,100,30);t(145,580,'−     1     +',14)
btn(20,605,212,'+   Добавить в сборку')
end()
group('Редактор')
t(276,98,'Создать инвентарь',16,white,600);t(727,98,'40 / 40 ячеек',12,blue,600,'end')
box(276,113,451,36);t(289,136,'Гидра+Ареса',14,white,600);stroke('M699 136l2 -5 8 -8 3 3 -8 8Z',dim)
t(276,179,'Броня',12,dim)
t(502,179,'Рекомендуемые предметы',12,dim)
for(let [i,n] of [...gear,'totem_of_undying','ender_pearl','apple','firework_rocket','elytra'].entries()){
 let x=276+i*49+(i>=4?17:0);box(x,191,42,42);await icon(n,x+9,200,24)
}
t(276,264,'Инвентарь',13,white,600);t(727,264,'Перетащи предмет из каталога',11,dim,500,'end')
for(let [i,n] of inv.entries()){
 let x=276+i%9*50.5,y=278+Math.floor(i/9)*50+(i>=27?13:0)
 box(x,y,45,45,i===18?'url(#sel)':i>=27?'#1c2230':panel,i===18?'#6993ff':i>=27?'#323d56':line)
 await icon(n,x+10,y+10,24)
}
t(276,521,'Мешки',12,dim);await icon('bundle',345,503,22);t(374,520,'Опыт  ×2');await icon('bag',462,503,22);t(490,520,'Зелья Паладина  ×1')
rect(276,543,451,1,0,line)
t(276,574,'Стоимость набора',12,dim);t(727,574,'Не рассчитана',12,white,600,'end')
btn(276,605,135,'Узнать цену');btn(420,605,137,'Сохранить');btn(566,605,161,'Начать сбор',true)
end()
t(772,98,'Твои инвентари',15,white,600);t(1057,98,'+   Новый',12,blue,600,'end')
search(772,113,286,'Найти инвентарь')
for(let j=0;j<2;j++){
 let y=165+j*244
 group(j?'Хаоса+Ярость':'Гидра+Ареса')
 box(772,y,286,230,j?panel:'url(#shade)',j?line:'#3b5993')
 t(786,y+24,j?'Хаоса+Ярость':'Гидра+Ареса',15,white,600);t(1043,y+23,'От Recoin',11,blue,600,'end')
 for(let [i,n] of gear.entries())await icon(n,789+i*26,y+37,18)
 t(1043,y+51,'40 / 40',11,dim,600,'end')
 for(let [i,n] of inv.entries()){
 let x=786+i%9*29,h=y+65+Math.floor(i/9)*29
 box(x,h,25,25,i>=27?'#212838':'#101218','none',4)
 await icon(j&&i===18?'o2':j&&i===19?'t3':n,x+4.5,h+4.5,16)
 }
 btn(786,y+185,104,j?'Открыть':'В редакторе');btn(899,y+185,144,'Начать сбор',true);end()
}
push('</svg>')
const data=svg.join('\n')
await fs.writeFile('Collector-40.svg',data)
await sharp(Buffer.from(data)).png().toFile('Collector-40.png')
}
main()
