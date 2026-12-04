import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
import {fileURLToPath} from 'node:url';
import {spawnSync} from 'node:child_process';
import assert from 'node:assert/strict';
import {cleanClientTitle,cleanClientArtist,normalizeClient,parseClientLrc,parseClientPlain,selectClientRecord,clientNeteaseMatches,clientNeteaseLrc,clientWordProgress} from '../dist/recoin-media-lyrics.mjs';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../../..');
const javaFile=path.join(root,'src/main/java/ru/recoin/implement/features/draggables/MediaLyrics.java');
const player=await fs.readFile(path.join(root,'src/main/java/ru/recoin/implement/features/draggables/MediaPlayer.java'),'utf8');
const start=player.indexOf('public static float wordProgress(');assert.ok(start>=0);let end=player.indexOf('{',start)+1,depth=1;for(;depth;end++){if(player[end]==='{')depth++;if(player[end]==='}')depth--;}
const wordMethod=player.slice(start,end);
const gsonRoot=path.join(os.homedir(),'.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson');let gson;
for(const version of await fs.readdir(gsonRoot)){for(const hash of await fs.readdir(path.join(gsonRoot,version))){for(const file of await fs.readdir(path.join(gsonRoot,version,hash))){if(/^gson-[\d.]+\.jar$/.test(file))gson=path.join(gsonRoot,version,hash,file);}}}assert.ok(gson);
const temporary=await fs.mkdtemp(path.join(os.tmpdir(),'recoin-dlc-parity-'));
const harness=`import com.google.gson.*;import java.lang.reflect.*;import java.nio.file.*;import java.util.*;import ru.recoin.implement.features.draggables.MediaLyrics;
public class LyricsParity {
 static class MathHelper {static float clamp(float v,float a,float b){return Math.max(a,Math.min(b,v));}}
 ${wordMethod}
 static Object invoke(String name,Class<?>[] types,Object... values)throws Exception{Method m=MediaLyrics.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(null,values);}
 public static void main(String[] args)throws Exception{Gson gson=new Gson();JsonArray output=new JsonArray();for(JsonElement element:JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonArray()){JsonObject c=element.getAsJsonObject();String op=c.get("op").getAsString();long duration=c.has("duration")?c.get("duration").getAsLong():0;Object value;
 if(op.equals("title")||op.equals("artist")||op.equals("normalize"))value=invoke(op.equals("title")?"cleanTitle":op.equals("artist")?"cleanArtist":"normalize",new Class<?>[]{String.class},c.get("text").getAsString());
 else if(op.equals("lrc"))value=invoke("parseLrc",new Class<?>[]{String.class},c.get("text").getAsString());
 else if(op.equals("plain"))value=invoke("parsePlain",new Class<?>[]{String.class,long.class},c.get("text").getAsString(),duration);
 else if(op.equals("body")||op.equals("plainBody"))value=invoke(op.equals("body")?"parseBody":"parsePlainBody",new Class<?>[]{String.class,long.class},gson.toJson(c.get("body")),duration);
 else if(op.equals("netease"))value=invoke("parseNeteaseLyric",new Class<?>[]{String.class},gson.toJson(c.get("body")));
 else if(op.equals("matches")){Class<?> q=Arrays.stream(MediaLyrics.class.getDeclaredClasses()).filter(x->x.getSimpleName().equals("Query")).findFirst().orElseThrow();Constructor<?> constructor=q.getDeclaredConstructor(String.class,String.class);constructor.setAccessible(true);Object query=constructor.newInstance(c.getAsJsonObject("query").get("title").getAsString(),c.getAsJsonObject("query").get("artist").getAsString());value=invoke("neteaseMatches",new Class<?>[]{String.class,q,long.class},gson.toJson(c.get("body")),query,duration);}
 else value=wordProgress(new MediaLyrics.Line(c.get("start").getAsLong(),c.get("text").getAsString().split("\\\\s+"),true),c.get("position").getAsLong(),c.get("end").getAsLong());
 output.add(gson.toJsonTree(value));}Files.writeString(Path.of(args[1]),gson.toJson(output));}}
`;
const cases=[];
for(const text of ['Artist — Song (Official Video) feat. Guest | Channel','Песня текст песни HD','«Название» [Live]','Song prod. Somebody','Песня / Альбом','Song lyrics video','Трек 【ремикс】','А [B) C','Song official music clip'])cases.push({op:'title',text});
for(const text of ['Artist - Topic','ARTISTVEVO','First, Second','First & Second','First x Second','First feat. Second','КсxТест','First Featuring Other'])cases.push({op:'artist',text});
for(const text of ['Ёжик Beyoncé ١_!','Aa-77.аб','１２３'])cases.push({op:'normalize',text});
for(const text of ['[00:01.25][00:02] One   two',' [00:01] Ignored','[00:99.50] Overflow\n[00:05] Earlier','[ar:A]\n[01:00.125] Line'])cases.push({op:'lrc',text});
cases.push({op:'plain',text:' One  two\n\nThree\n Four ',duration:1},{op:'plain',text:'First\nSecond',duration:0});
for(const body of [{syncedLyrics:'[00:00]A',duration:105},{syncedLyrics:'[00:00]A',duration:105.01},{syncedLyrics:'[00:00]A'},[{syncedLyrics:'[00:01]Far',duration:104},{syncedLyrics:'[00:02]Near',duration:100.1}]])cases.push({op:'body',body,duration:100});
cases.push({op:'plainBody',body:[{plainLyrics:'First',duration:104},{plainLyrics:'Second\nThird',duration:101}],duration:100},{op:'netease',body:{lrc:{lyric:'[00:00]作词：Name\n[00:02]Words'}}});
const songs=Array.from({length:5},(_,id)=>({id,name:'Song [Live]',duration:100000,artists:[{name:'Artist'}]}));cases.push({op:'matches',body:{result:{songs}},query:{title:'Song',artist:'Artist'},duration:100},{op:'matches',body:{result:{songs}},query:{title:'Song',artist:'Artist'},duration:106});
for(const position of [0,50,250,500,900,1200,4000,10000])cases.push({op:'word',text:'One lengthy word',start:0,end:10000,position});
await fs.writeFile(path.join(temporary,'LyricsParity.java'),harness);await fs.writeFile(path.join(temporary,'cases.json'),JSON.stringify(cases));
const compile=spawnSync('javac',['-encoding','UTF-8','-cp',gson,'-d',temporary,javaFile,path.join(temporary,'LyricsParity.java')],{encoding:'utf8'});assert.equal(compile.status,0,compile.stderr);
const executed=spawnSync('java',['-cp',temporary+path.delimiter+gson,'LyricsParity',path.join(temporary,'cases.json'),path.join(temporary,'output.json')],{encoding:'utf8'});assert.equal(executed.status,0,executed.stderr);const expected=JSON.parse(await fs.readFile(path.join(temporary,'output.json'),'utf8'));
const lines=value=>value.map(line=>({time:Math.round(line.time*1000),words:line.text.split(/\s+/),timed:line.timed}));
for(let i=0;i<cases.length;i++){const c=cases[i];let actual;if(c.op==='title')actual=cleanClientTitle(c.text);else if(c.op==='artist')actual=cleanClientArtist(c.text);else if(c.op==='normalize')actual=normalizeClient(c.text);else if(c.op==='lrc')actual=lines(parseClientLrc(c.text));else if(c.op==='plain')actual=lines(parseClientPlain(c.text,c.duration));else if(c.op==='body'||c.op==='plainBody'){const record=selectClientRecord(c.body,c.duration,c.op==='body');actual=lines(record?(c.op==='body'?parseClientLrc(record.syncedLyrics):parseClientPlain(record.plainLyrics,c.duration)):[]);}else if(c.op==='netease')actual=lines(parseClientLrc(clientNeteaseLrc(c.body)));else if(c.op==='matches')actual=clientNeteaseMatches(c.body,c.query,c.duration);else actual=clientWordProgress(c.text,c.position/1000,c.start/1000,c.end/1000);if(c.op==='word')assert.ok(Math.abs(actual-expected[i])<.00001,JSON.stringify({case:c,actual,expected:expected[i]}));else assert.deepEqual(actual,expected[i],JSON.stringify(c));}
console.log(`Matched Java MediaLyrics / MediaPlayer on ${cases.length} parity cases.`);
