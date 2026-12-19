/* audio.js — tiny WebAudio synth, no assets needed */
(function () {
  'use strict';

  let ctx = null;
  let muted = false;

  function ensure() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return null;
      ctx = new AC();
    }
    if (ctx.state === 'suspended') ctx.resume();
    return ctx;
  }

  function tone(freq, dur, type, gain, when, slideTo) {
    if (muted) return;
    const c = ensure();
    if (!c) return;
    const t0 = c.currentTime + (when || 0);
    const o = c.createOscillator();
    const g = c.createGain();
    o.type = type || 'sine';
    o.frequency.setValueAtTime(freq, t0);
    if (slideTo) o.frequency.exponentialRampToValueAtTime(Math.max(20, slideTo), t0 + dur);
    g.gain.setValueAtTime(0.0001, t0);
    g.gain.exponentialRampToValueAtTime(gain || 0.12, t0 + 0.012);
    g.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
    o.connect(g).connect(c.destination);
    o.start(t0);
    o.stop(t0 + dur + 0.05);
  }

  function noise(dur, gain, when, freq) {
    if (muted) return;
    const c = ensure();
    if (!c) return;
    const t0 = c.currentTime + (when || 0);
    const len = Math.max(1, Math.floor(c.sampleRate * dur));
    const buf = c.createBuffer(1, len, c.sampleRate);
    const d = buf.getChannelData(0);
    for (let i = 0; i < len; i++) d[i] = (Math.random() * 2 - 1) * (1 - i / len);
    const src = c.createBufferSource();
    src.buffer = buf;
    const f = c.createBiquadFilter();
    f.type = 'bandpass';
    f.frequency.value = freq || 800;
    const g = c.createGain();
    g.gain.setValueAtTime(gain || 0.15, t0);
    g.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
    src.connect(f).connect(g).connect(c.destination);
    src.start(t0);
  }

  window.SFX = {
    unlock() { ensure(); },
    setMuted(m) { muted = !!m; },
    isMuted() { return muted; },
    click() { tone(660, 0.06, 'square', 0.05); },
    charge() { noise(0.25, 0.12, 0, 1200); tone(220, 0.25, 'sawtooth', 0.05, 0, 660); },
    kill() { tone(520, 0.1, 'square', 0.09, 0, 780); noise(0.08, 0.06, 0, 2000); },
    mismatch() { tone(160, 0.09, 'triangle', 0.08); },
    castle() { tone(90, 0.3, 'sawtooth', 0.16, 0, 45); noise(0.2, 0.1, 0, 300); },
    tool() { tone(880, 0.12, 'sine', 0.1, 0, 1320); tone(1320, 0.15, 'sine', 0.08, 0.1, 1760); },
    blast() { noise(0.4, 0.22, 0, 500); tone(70, 0.35, 'sine', 0.2, 0, 40); },
    reinf() { tone(440, 0.1, 'square', 0.1); tone(554, 0.1, 'square', 0.1, 0.09); tone(659, 0.16, 'square', 0.12, 0.18); },
    wave() { tone(330, 0.12, 'triangle', 0.09); tone(440, 0.14, 'triangle', 0.09, 0.1); },
    win() { [523, 659, 784, 1046].forEach((f, i) => tone(f, 0.18, 'square', 0.09, i * 0.12)); },
    lose() { [392, 330, 262, 196].forEach((f, i) => tone(f, 0.22, 'sawtooth', 0.09, i * 0.16)); },
  };
})();
