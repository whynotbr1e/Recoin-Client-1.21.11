import test from 'node:test';
import assert from 'node:assert/strict';
import {rankLyrics,songIdentity,cleanSongTitle} from '../dist/lyrics-service.mjs';
test('repost uploader is replaced by artist in track title',()=>{
  assert.deepEqual(songIdentity({title:'Adele - Hello (Official Audio)',artist:'Repost Channel',duration:295}),{title:'Hello',artist:'Adele',duration:295});
  assert.equal(cleanSongTitle('Песня [Official Video]'),'Песня');
});
test('matching distinguishes artists and duration, and prefers synchronized words',()=>{
  const result=rankLyrics([{id:1,trackName:'Hello',artistName:'Other artist',duration:295,syncedLyrics:'[00:00] wrong'},{id:2,trackName:'Hello',artistName:'Adele',duration:295,syncedLyrics:'[00:00] correct'},{id:3,trackName:'Hello',artistName:'Adele',duration:150,plainLyrics:'Wrong version'}],{title:'Hello',artist:'Adele',duration:295});
  assert.equal(result[0].id,2);assert.equal(result[0].automaticMatch,true);assert.equal(result.find(r=>r.id===3).automaticMatch,false);
});
test('ambiguous title is not silently applied without matching artist or duration',()=>{
  const result=rankLyrics([{trackName:'Hello',artistName:'Unknown band',duration:200,plainLyrics:'A line'}],{title:'Hello',artist:'Adele',duration:0});
  assert.equal(result[0].automaticMatch,false);
});
