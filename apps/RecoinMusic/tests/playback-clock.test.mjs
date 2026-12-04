import test from 'node:test';
import assert from 'node:assert/strict';
import {PlaybackClock} from '../dist/playback-clock.mjs';
test('repeated coarse position events never reset the running clock',()=>{let t=0;const clock=new PlaybackClock({now:()=>t});clock.reset(60);clock.observe(10,{force:true});clock.setPlaying(true);t=250;clock.observe(10);t=500;clock.observe(10);assert.equal(clock.position,10.5);});
test('seek ignores late pre-seek events and pause freezes position',()=>{let t=0;const clock=new PlaybackClock({now:()=>t});clock.reset(100);clock.setPlaying(true);clock.seek(50);t=200;clock.observe(5,{exact:true});assert.equal(clock.position,50.2);clock.setPlaying(false);t=2000;assert.equal(clock.position,50.2);clock.seek(3);assert.equal(clock.position,3);});
test('fresh position compensates round-trip delay and duration bounds extrapolation',()=>{let t=0;const clock=new PlaybackClock({now:()=>t});clock.reset(10);clock.setPlaying(true);t=4000;clock.observe(5,{exact:true,latencyMs:100});assert.ok(clock.position>4);t=30000;assert.equal(clock.position,10);});
