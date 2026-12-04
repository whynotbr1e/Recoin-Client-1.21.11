export function parseLyrics(raw) {
  const cues = [];
  const plain = [];
  const offset = Number(raw.match(/\[offset:([+-]?\d+)\]/i)?.[1] || 0) / 1000;
  for (const line of raw.replace(/^\uFEFF/, '').split(/\r?\n/)) {
    const tags = [...line.matchAll(/\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]/g)];
    const text = line.replace(/\[[^\]]*\]/g, '').trim();
    if (!text) continue;
    if (tags.length) {
      for (const tag of tags) {
        if (Number(tag[2]) >= 60) continue;
        const time = Number(tag[1]) * 60 + Number(tag[2]) + Number(`0.${tag[3] || 0}`) + offset;
        cues.push({ time: Math.max(0, time), text: text.replaceAll(' / ', '\n') });
      }
    } else plain.push({ time: null, text });
  }
  return { synced: cues.length > 0, cues: cues.length ? cues.sort((a, b) => a.time - b.time) : plain };
}

export function cueAt(cues, seconds) {
  if (!cues.length || cues[0].time === null) return -1;
  let low = 0, high = cues.length - 1, result = -1;
  while (low <= high) {
    const middle = (low + high) >> 1;
    if (cues[middle].time <= seconds) { result = middle; low = middle + 1; }
    else high = middle - 1;
  }
  return result;
}

export function wordAt(text, fraction) {
  const words = text.match(/\S+\s*/g) || [];
  const weights = words.map(word => Math.max(1, Math.sqrt(word.trim().length)));
  const target = Math.min(.99999, Math.max(0, fraction)) * weights.reduce((a, b) => a + b, 0);
  let sum = 0;
  for (let i = 0; i < weights.length; i++) { sum += weights[i]; if (sum > target) return i; }
  return Math.max(0, words.length - 1);
}

export function formatTime(seconds) {
  if (!Number.isFinite(seconds) || seconds < 0) return '0:00';
  return `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, '0')}`;
}

export function trackName(filename) {
  const name = filename.replace(/\.[^.]+$/, '').replaceAll('_', ' ');
  const parts = name.split(/\s+[—–-]\s+/);
  return parts.length > 1 ? { artist: parts.shift(), title: parts.join(' — ') } : { title: name, artist: 'Твоя музыка' };
}
