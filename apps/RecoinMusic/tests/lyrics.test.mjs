import test from 'node:test';
import assert from 'node:assert/strict';
import { parseLyrics, cueAt, wordAt, formatTime, trackName } from '../dist/lib.mjs';
import { normalizeTrack } from '../dist/catalog.mjs';

test('LRC: multiple timestamps, sorting, milliseconds, offset and metadata',()=>{
  const result=parseLyrics('[ar:Artist]\n[offset:-500]\n[00:20.125][00:10.50] Second / line\n[00:01.00] First\n[00:99.00] Invalid');
  assert.equal(result.synced,true);
  assert.deepEqual(result.cues,[{time:.5,text:'First'},{time:10,text:'Second\nline'},{time:19.625,text:'Second\nline'}]);
});
test('TXT stays unsynchronized; empty LRC rows and metadata are omitted',()=>{
  assert.deepEqual(parseLyrics('[ti:Title]\n\nПервая строка\nВторая строка'),{synced:false,cues:[{time:null,text:'Первая строка'},{time:null,text:'Вторая строка'}]});
  assert.deepEqual(parseLyrics('[00:00.00]\n[ar:Artist]').cues,[]);
});
test('timeline lookup handles lead-in, exact boundaries, seeks and track ending',()=>{
  const cues=[{time:2},{time:5},{time:12}];
  for(const [time,index] of [[0,-1],[2,0],[4.99,0],[5,1],[12,2],[500,2]])assert.equal(cueAt(cues,time),index);
  assert.equal(cueAt([],0),-1);
});
test('word highlighting clamps at boundaries and progresses across a line',()=>{
  assert.equal(wordAt('Твоя музыка, твои правила.',-1),0);
  assert.equal(wordAt('Твоя музыка, твои правила.',2),3);
  assert.equal(wordAt('Твоя музыка, твои правила.',.6),2);
});
test('track import names and duration formatting',()=>{
  assert.deepEqual(trackName('Исполнитель - Мой_трек.flac'),{artist:'Исполнитель',title:'Мой трек'});
  assert.deepEqual(trackName('Без_названия.mp3'),{artist:'Твоя музыка',title:'Без названия'});
  assert.equal(formatTime(NaN),'0:00');assert.equal(formatTime(101.9),'1:41');assert.equal(formatTime(3600),'60:00');
});
test('catalog excludes gated music and creates a complete stream URL',()=>{
  assert.equal(normalizeTrack({id:'locked',title:'Locked',is_stream_gated:true}),null);
  assert.equal(normalizeTrack({id:'hidden',title:'Hidden',is_streamable:false}),null);
  const track=normalizeTrack({id:'abc123',title:' A track ',user:{name:'Artist'},duration:180,artwork:{'480x480':'https://example.com/cover.jpg'}});
  assert.equal(track.title,'A track');assert.equal(track.artist,'Artist');assert.equal(track.online,true);
  assert.equal(track.stream,'https://api.audius.co/v1/tracks/abc123/stream?app_name=RecoinMusic');
});
