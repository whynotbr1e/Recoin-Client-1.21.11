const fs = require('node:fs');
const path = require('node:path');
const sharp = require(path.join(process.env.TEMP, 'recoin-design-render/node_modules/sharp'));
const root = __dirname;
const out = [];
const esc = s => String(s).replace(/[&<>\"]/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const rect = (x,y,w,h,r,fill,stroke='none',sw=1) => out.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>`);
const text = (x,y,s,size=14,color='#F5F7FF',weight=400,anchor='start') => out.push(`<text x="${x}" y="${y}" font-family="Inter, Segoe UI, Arial, sans-serif" font-size="${size}" font-weight="${weight}" fill="${color}" text-anchor="${anchor}">${esc(s)}</text>`);
const line = (x,y,x2,y2,c='#252936') => out.push(`<path d="M${x} ${y}H${x2}" stroke="${c}"/>`);
const circle=(x,y,r,fill)=>out.push(`<circle cx="${x}" cy="${y}" r="${r}" fill="${fill}"/>`);
const check=(x,y,color='#94B5FF')=>out.push(`<path d="M${x} ${y+3}l3 3 6-7" fill="none" stroke="${color}" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/>`);
function toggle(x,y,on=true){rect(x,y,36,20,10,on?'#2468FF':'#303541');circle(x+(on?26:10),y+10,6,'#FFFFFF');}
function stepper(x,y,n,w=84){rect(x,y,w,32,8,'#171D2B','#2A3244');text(x+15,y+21,'−',17,'#8090AF',500,'middle');text(x+w/2,y+21,n,13,'#ECF1FF',600,'middle');text(x+w-15,y+21,'+',16,'#7CA6FF',500,'middle');}
const iconCache=new Map();
async function icon(name,x,y,size=40,color=null){
  const key=name+(color||'');
  if(!iconCache.has(key)){
    let file=path.join(root,'assets',name+'.png');
    if(!fs.existsSync(file))file=path.join(root,'assets','potion.png');
    const meta=await sharp(file).metadata();
    let png=await sharp(file).extract({left:0,top:0,width:meta.width,height:Math.min(meta.width,meta.height)}).resize(80,80,{kernel:'nearest'}).png().toBuffer();
    if(color){
      const liquid=await sharp(path.join(root,'assets','potion_overlay.png')).tint(color).resize(80,80,{kernel:'nearest'}).png().toBuffer();
      png=await sharp(png).composite([{input:liquid}]).png().toBuffer();
    }
    iconCache.set(key,'data:image/png;base64,'+png.toString('base64'));
  }
  out.push(`<image x="${x}" y="${y}" width="${size}" height="${size}" href="${iconCache.get(key)}"/>`);
}
async function main(){
out.push(`<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="1440" height="1000" viewBox="0 0 1440 1000"><title>Recoin — Collector / Inventory setup</title><defs>
<linearGradient id="canvas" x2="1" y2="1"><stop stop-color="#0E1017"/><stop offset="1" stop-color="#080A10"/></linearGradient>
<linearGradient id="panel" x2=".8" y2="1"><stop stop-color="#111319"/><stop offset=".65" stop-color="#10131E"/><stop offset="1" stop-color="#0E1830"/></linearGradient>
<linearGradient id="blue" x2="1" y2="1"><stop stop-color="#347AFF"/><stop offset="1" stop-color="#1856E4"/></linearGradient>
<linearGradient id="selected" x2="0" y2="1"><stop stop-color="#172746"/><stop offset="1" stop-color="#15203A"/></linearGradient>
<radialGradient id="glow"><stop stop-color="#183E8C" stop-opacity=".19"/><stop offset="1" stop-color="#183E8C" stop-opacity="0"/></radialGradient>
</defs>`);
rect(0,0,1440,1000,0,'url(#canvas)');
out.push('<ellipse cx="920" cy="680" rx="620" ry="390" fill="url(#glow)"/>');
text(160,77,'RECOIN / COLLECTOR',12,'#66718A',600);
text(160,109,'Ваш инвентарь. В один запуск.',23,'#E7ECF8',600);
text(1280,104,'Дизайн интерфейса · 01',12,'#657089',400,'end');
rect(150,145,1140,760,28,'#0000001A');
rect(160,136,1120,748,24,'url(#panel)','#2A2F3D');
// Header
out.push('<g id="Header">');
rect(192,166,48,48,14,'#10234B','#1E3764');
const logo=fs.readFileSync(path.resolve(root,'../../src/main/resources/assets/recoin/textures/logo/recoin_logo.svg'),'utf8').replace(/fill="[^"]*"/g,'fill="#347AFF"');
out.push(`<image x="199" y="179" width="34" height="22" href="data:image/svg+xml;base64,${Buffer.from(logo).toString('base64')}"/>`);
text(256,185,'Collector',23,'#F5F7FF',600);
text(256,207,'Автоматический сбор инвентаря',13,'#8E99B1');
rect(1066,174,138,32,16,'#171E2A','#2B3547');circle(1083,190,3,'#60D4A1');text(1095,195,'SpookyTime',12,'#D6E1F7',500);
rect(1220,174,28,32,8,'#191E2A');
out.push('<path d="M1230 186l8 8m0-8-8 8" stroke="#8A97AE" stroke-width="1.4" stroke-linecap="round"/>');
line(192,234,1248,234);out.push('</g>');
// Catalog
out.push('<g id="Item-catalog">');text(192,264,'Предметы',16,'#F5F7FF',600);
rect(278,246,64,24,7,'#1C2945');text(310,262,'26 / 35',11,'#94B5FF',600,'middle');
text(756,264,'Выбрать всё',12,'#799CDF',500,'end');
rect(192,280,564,38,10,'#161A24','#2A303F');
out.push('<circle cx="211" cy="298" r="5" fill="none" stroke="#6F7D98" stroke-width="1.5"/><path d="m215 302 4 4" stroke="#6F7D98" stroke-width="1.5" stroke-linecap="round"/>');
text(231,304,'Найти предмет…',13,'#73819A');
const chips=[['Все',54],['Экипировка',110],['Расходники',112],['Зелья',72]];let chipx=192;
for(let i=0;i<chips.length;i++){rect(chipx,330,chips[i][1],28,8,i===0?'#203867':'#171B25',i===0?'#33518C':'#252B38');text(chipx+chips[i][1]/2,349,chips[i][0],12,i===0?'#BCD0FF':'#8794AB',500,'middle');chipx+=chips[i][1]+8;}
const names=['netherite_sword','netherite_pickaxe','trident','netherite_helmet','netherite_chestplate','netherite_leggings','netherite_boots','popped_chorus_fruit','glowstone_dust','phantom_membrane','potion','wind_charge','dried_kelp','snowball','ender_pearl','totem_of_undying','crossbow_standby','golden_apple','golden_apple','golden_carrot','chorus_fruit','elytra','firework_rocket','splash_potion','splash_potion','splash_potion','splash_potion','splash_potion','splash_potion','splash_potion','splash_potion','splash_potion','arrow','spectral_arrow','tipped_arrow_base'];
const counts=[1,1,1,1,1,1,1,8,12,4,16,32,16,4,16,1,1,16,8,64,64,1,64,1,1,1,1,1,1,1,1,1,32,64,64];
const inactive=new Set([1,2,4,5,12,15,20,29,34]);
for(let i=0;i<names.length;i++){
 const x=192+i%7*82,y=374+Math.floor(i/7)*82,active=!inactive.has(i),selected=i===6;
 out.push(`<g id="Item-${i+1}-${names[i]}">`);
 rect(x,y,72,72,11,selected?'url(#selected)':active?'#1B2230':'#171B25',selected?'#347AFF':active?'#2B374D':'#252B39',selected?1.5:1);
 if(active){circle(x+58,y+13,5,selected?'#347AFF':'#253B58');check(x+55,y+12,selected?'#FFFFFF':'#80A5D7');}
 const potionColors=['#F43D53','#E8F4FF','#B43A3F','#00DFE0','#45ABC1','#58E337','#638B96','#CFEB64','#F54761'];
 await icon(names[i],x+16,y+14,40,i>=23&&i<=31?potionColors[i-23]:i===10?'#498AFF':null);
 if(i===18){out.push(`<path d="M${x+24} ${y+27}l17 15m-22-9 22 15" stroke="#B68BFF" stroke-opacity=".5" stroke-width="3"/>`);}
 if(counts[i]>1){rect(x+43,y+52,24,16,5,'#0E1420');text(x+55,y+64,counts[i],10,active?'#D8E5FF':'#67758D',600,'middle');}
 if(selected){rect(x+24,y+68,24,2,1,'#347AFF');}
 out.push('</g>');
}
text(192,802,'Синие отметки — предметы для сбора',11,'#707F99');out.push('</g>');
out.push('<path d="M790 258V788" stroke="#262D3D"/>');
// Inspector
out.push('<g id="Selected-item-settings">');
rect(824,254,64,64,14,'#1A2233','#2E3D59');await icon('netherite_boots',832,262,48);
text(906,278,'Незеритовые ботинки',19,'#F3F6FF',600);
text(906,303,'В инвентаре',12,'#7F8DA7');text(1003,303,'0 / 1',12,'#C6D5F4',600);
line(824,342,1248,342);
text(824,381,'Собирать предмет',14,'#DCE5F8',500);toggle(1212,365);
text(824,432,'Количество',14,'#DCE5F8',500);stepper(1120,411,'1',128);
line(824,465,1248,465);
text(824,494,'Зачарования',14,'#F0F4FF',600);text(1248,494,'Мин. уровень',11,'#6F7E99',400,'end');
const rows=[['Защита','V'],['Прочность','V'],['Починка',null],['Подводная ходьба','III']];
for(let i=0;i<rows.length;i++){
 const y=510+i*52;rect(824,y,424,44,9,i%2===0?'#191F2D':'#151B28');text(840,y+27,rows[i][0],13,'#BFCBE1',500);
 if(rows[i][1])stepper(1098,y+6,rows[i][1],84);toggle(1196,y+12);
}
rect(824,735,424,52,10,'#15223A','#253958');circle(845,761,7,'#243F6C');text(845,765,'i',11,'#9EBEFF',600,'middle');
text(861,758,'Купит только подходящие предметы',12,'#A9BFEB',500);text(861,775,'Количество и зачарования будут проверены',11,'#7185A8');out.push('</g>');
// Footer
out.push('<g id="Footer">');line(192,820,1248,820);circle(198,850,3,'#5EC99D');text(210,854,'Готов к запуску',13,'#CAD6ED',500);
text(210,873,'Выбрано 26 предметов для сбора',11,'#6C7D9C');rect(898,836,96,36,9,'#1A2232','#2B374D');text(946,859,'Назад',13,'#B3C1DC',500,'middle');
rect(1010,836,238,36,9,'url(#blue)','#4F8BFF');text(1120,859,'Начать сбор',13,'#FFFFFF',600,'middle');out.push('<path d="m1220 849 6 5-6 5" fill="none" stroke="white" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/>');out.push('</g>');
text(160,933,'Тёмные поверхности · Синий акцент · Inter · Сетка 8 px',12,'#53627E');text(1280,933,'RECOIN',12,'#53627E',600,'end');out.push('</svg>');
const svg=out.join('\n');
fs.writeFileSync(path.join(root,'Collector-Redesign.svg'),svg);
await sharp(Buffer.from(svg)).png().toFile(path.join(root,'Collector-Redesign.png'));
fs.writeFileSync(path.join(root,'README.md'),'# Recoin Collector\n\nРедактируемый SVG-макет и PNG-превью. SVG можно перетащить в Figma: текст, рамки и элементы управления сохраняются отдельными объектами. Иконки Minecraft встроены. Для шрифта используется Inter; при его отсутствии — Segoe UI.\n\nРазмер презентации: 1440 × 1000; панель: 1120 × 748. Палитра следует HudStyle и исходному скриншоту. Поиск и категории предложены как часть дизайна, в Java GUI пока не внедрены.\n\nМакет ещё не создан в облаке Figma — требуется подключение Figma.\n');
console.log(path.join(root,'Collector-Redesign.svg'));
}
main().catch(e=>{console.error(e);process.exitCode=1;});
