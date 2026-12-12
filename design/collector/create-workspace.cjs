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

const gear = ['netherite_helmet','netherite_chestplate','netherite_leggings','netherite_boots'];
const catalog = [...gear,'netherite_sword','netherite_pickaxe','trident','elytra','crossbow_standby','firework_rocket','netherite_scrap','sugar','phantom_membrane','wind_charge','dried_kelp','snowball','ender_pearl','totem_of_undying','golden_apple','golden_carrot','chorus_fruit','potion','arrow','spectral_arrow','tipped_arrow_base'];
const potions = ['F45567','63C6FF','58D28C','BB86F3','F7C975','57E8DD','E4EDFF','D47955','79A3EA','B2D95B'];
const contents = ['netherite_sword','crossbow_standby','totem_of_undying','golden_apple','golden_carrot','firework_rocket','wind_charge','splash_potion','ender_pearl','netherite_scrap','sugar','sphere-4','sphere-3','talisman-3'];
const accessoryColors = ['#9E6FE8','#77AA72','#E18A5F','#6D8AF5','#55B6A8','#85CCE7','#E28FBA','#DDBE73'];
const accessories = ['talisman','sphere'].flatMap(kind => accessoryColors.map((_, index) => `${kind}-${index}`));

async function catalogIcon(name, x, y, size, potionColor) {
  const [kind, index] = name.split('-');
  if (kind === 'sphere' || kind === 'talisman') {
    circle(x+size/2,y+size/2,size/2+1,'#242630');
    await item(kind === 'sphere' ? 'ender_pearl' : 'totem_of_undying',x,y,size);
    circle(x+size-2,y+size-2,3,accessoryColors[Number(index)]);
  } else {
    await item(name,x,y,size,potionColor);
  }
}

async function main() {
  svg.push('<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="1440" height="900" viewBox="0 0 1440 900"><title>Recoin Collector · Сборки</title><defs><linearGradient id="action" x1="0%" y1="0%" x2="100%" y2="100%"><stop stop-color="#416FEC"/><stop offset="1" stop-color="#304BB9"/></linearGradient><linearGradient id="selected" x1="0%" y1="0%" x2="0%" y2="100%"><stop stop-color="#26395F"/><stop offset="1" stop-color="#1B263F"/></linearGradient><linearGradient id="surface" x1="0%" y1="0%" x2="100%" y2="100%"><stop stop-color="#1B1D21"/><stop offset="1" stop-color="#15171B"/></linearGradient></defs>');
  rect(0,0,1440,900,0,'#090B12');
  rect(20,20,1400,860,8,'#111213',C.border);
  group('Header');
  rect(42,40,44,44,12,'#23335A','#384F86');
  const logo = (await fs.readFile(path.join(__dirname,'../../src/main/resources/assets/recoin/textures/logo/recoin_logo.svg'),'utf8')).replace(/fill="[^"]*"/g,'fill="#A79AFF"');
  const raster = await sharp(Buffer.from(logo)).resize(120,76,{fit:'contain',background:'#00000000'}).png().toBuffer();
  svg.push(`<image x="49" y="52" width="30" height="20" xlink:href="data:image/png;base64,${raster.toString('base64')}"/>`);
  txt(100,61,'Collector',20,C.text,700);
  txt(100,80,'Закупка инвентаря',12,C.muted);
  txt(358,60,'Все сборки',21,C.text,700);
  txt(358,80,'Создавайте наборы и запускайте сбор на аукционе.',12,C.muted);
  rect(1217,45,115,34,17,'#171F2E',C.border);
  circle(1233,62,3,'#60D4A1'); txt(1244,66,'SpookyTime',12,C.muted,600);
  rect(1344,45,40,34,9,'#171D2A',C.border); stroke('M1359 57l10 10m0-10-10 10');
  stroke('M21 104H1419',C.border); end();
  group('Catalog');
  stroke('M333 105V879',C.border);
  txt(58,157,'Добавление предметов',16,C.text,650);
  txt(316,157,'51',12,C.dim,600,'end');
  search(58,174,258,'Поиск предметов');
  pill(58,224,48,'Все','active'); pill(112,224,79,'Сферы'); pill(197,224,119,'Талисманы');
  const entries = [...catalog,...potions.map(()=> 'splash_potion'),...accessories];
  for(let i=0;i<entries.length;i++) {
    const x=58+(i%7)*37, y=274+Math.floor(i/7)*42;
    group('Catalog-item-'+(i+1));
    rect(x,y,34,36,6,i===11?'url(#selected)':C.slot,i===11?'#668AEA':'#202124');
    await catalogIcon(entries[i],x+6,y+7,22,i>=catalog.length?potions[i-catalog.length]:i===21?'669FFF':null);
    end();
  }
  stroke('M58 625H316',C.border);
  await item('sugar',62,643,28);
  txt(101,663,'Явная пыль',13,C.text,650);
  txt(58,706,'Количество',12,C.muted);
  rect(231,685,85,32,6,C.slot,C.border);
  txt(247,707,'−',15,C.dim,500,'middle');
  txt(273,707,'12',12,C.text,600,'middle');
  txt(300,707,'+',15,C.accent,500,'middle');
  pill(58,731,258,'＋  Добавить в сборку');
  end();
  group('Workspace');
  group('Editor');
  svg.push('<g transform="translate(0 -63)">');
  rect(358,196,1026,390,8,'url(#surface)',C.border);
  txt(380,224,'Создать сборку',18,C.text,650);
  txt(380,243,'Дайте набору имя и добавьте нужные предметы.',11,C.muted);
  txt(1362,230,'18 из 40 ячеек занято',12,C.muted,500,'end');
  stroke('M380 250H1362',C.border);
  txt(380,276,'Название',11,C.muted,600);
  rect(380,287,282,37,8,'#0F1420',C.border);
  txt(392,311,'Штурмовой набор',13);
  txt(380,352,'Броня',11,C.muted,600);
  for(let i=0;i<gear.length;i++) {
    const x=380+i*59;
    rect(x,365,51,50,9,'#1B263B','#2D3C57');
    await item(gear[i],x+9,374,33);
  }
  txt(380,445,'Рекомендуемые предметы',11,C.muted,600);
  for(let i=0;i<5;i++){
    const x=380+i*53;
    rect(x,458,45,44,8,C.slot,C.border);
    await item(['totem_of_undying','ender_pearl','golden_apple','firework_rocket','elytra'][i],x+9,466,27);
  }
  stroke('M690 266V512',C.border);
  txt(717,276,'Инвентарь',12,C.muted,600);
  txt(1362,276,'Перетащите предмет из каталога',11,C.dim,400,'end');
  for(let i=0;i<36;i++){
    const x=717+(i%9)*72,y=288+Math.floor(i/9)*55;
    rect(x,y,63,48,8,i===10?'url(#selected)':i<contents.length?'#192439':C.slot,i===10?'#668AEA':C.border);
    if(i<contents.length){
      await catalogIcon(contents[i],x+15,y+7,34,i===7?'ED5575':null);
      if(i>=3 && i<=10) {
        rect(x+41,y+30,18,14,4,'#0D1321');
        txt(x+50,y+41,[16,32,64,16,4,16,8,12][i-3],9,C.text,650,'middle');
      }
    }else{
      stroke(`M${x+27} ${y+24}h9m-4.5-4.5v9`,'#3A465F');
    }
  }
  stroke('M380 523H1362',C.border);
  txt(380,558,'Черновик',12,C.muted);
  pill(1218,537,144,'Сохранить сборку','primary');
  end(); end();
  group('Saved-loadouts');
  txt(358,563,'Ваши сборки',18,C.text,700);
  txt(358,583,'Откройте сохранённый набор, чтобы изменить предметы или начать сбор.',11,C.muted);
  search(1001,547,224,'Найти сборку');
  pill(1237,547,147,'＋  Новая сборка');
  svg.push('<g transform="translate(0 -63)">');
  const saved = [
    {name:'Гидра + Арес',tag:'16 предметов',icons:['sphere-4','sphere-3','talisman-3',...gear,'netherite_sword','golden_apple','ender_pearl']},
    {name:'Рейдовый комплект',tag:'12 предметов',icons:['elytra','crossbow_standby','firework_rocket','wind_charge','golden_carrot','splash_potion']},
    {name:'Стартовый набор',tag:'8 предметов',icons:['netherite_sword','netherite_boots','golden_apple','snowball','ender_pearl']},
  ];
  for(let i=0;i<saved.length;i++){
    const set=saved[i],x=358+i*346;
    group('Loadout-'+(i+1));
    rect(x,659,334,250,8,C.card,C.border);
    txt(x+18,690,set.name,16,C.text,650);
    txt(x+18,713,set.tag,12,C.muted);
    txt(x+312,692,'⋯',20,C.dim,600,'end');
    const preview = set.icons.slice(0,7);
    for(let j=0;j<preview.length;j++){
      const sx=x+18+j*38,sy=732;
      rect(sx,sy,33,33,6,C.slot,C.border);
      await catalogIcon(preview[j],sx+5,sy+5,23,preview[j]==='splash_potion'?'73CF99':null);
    }
    stroke(`M${x+18} 784H${x+316}`,C.border);
    txt(x+18,810,'Стоимость набора',12,C.muted,500);
    txt(x+316,810,'Не рассчитана',12,C.text,600,'end');
    if (i===0) pill(x+18,823,134,'Рассчитать цену','active');
    else txt(x+18,847,'Рассчитать цену',12,C.accent,600);
    stroke(`M${x+18} 866H${x+316}`,C.border);
    txt(x+18,892,'Открыть',12,C.muted,600);
    pill(x+190,873,126,'Начать сбор',i===0?'primary':'normal');
    end();
  }
  end(); end(); end();
  svg.push('</svg>');
  const output = svg.join('\n');
  const basename = path.join(__dirname,'Collector-Complete');
  await fs.writeFile(basename+'.svg',output);
  await sharp(Buffer.from(output)).png().toFile(basename+'.png');
}
main().catch(error=>{console.error(error); process.exitCode=1;});
