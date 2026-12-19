/* main.js — Castle Arrow Defense
 * An original browser puzzle-defense game: tap heroes to charge along their
 * arrow routes, match colors to destroy enemies, protect the castle.
 * Modes: Story (20 stages + bosses) and Endless Dungeon.
 */
(function () {
  'use strict';

  // ---------------------------------------------------------------- constants
  var W = 420, H = 740;
  var CASTLE_TARGET = { x: 210, y: 664 };

  var COLORS = {
    red: '#ff5a5a', blue: '#4aa8ff', green: '#5fd35f', yellow: '#ffd24a', purple: '#b06bff'
  };
  var DARK = {
    red: '#a82626', blue: '#1f5fa8', green: '#2f7a2f', yellow: '#a8841f', purple: '#6a33a8'
  };
  var ALL_COLORS = ['red', 'blue', 'green', 'yellow', 'purple'];

  var HERO_DEFS = [
    { id: 'red',    color: 'red',    x: 210, y: 600, dx: 0,       dy: -1,      nameKey: 'heroRed' },
    { id: 'blue',   color: 'blue',   x: 18,  y: 404, dx: 1,       dy: 0,       nameKey: 'heroBlue' },
    { id: 'green',  color: 'green',  x: 402, y: 300, dx: -1,      dy: 0,       nameKey: 'heroGreen' },
    { id: 'yellow', color: 'yellow', x: 64,  y: 600, dx: 0.7071,  dy: -0.7071, nameKey: 'heroYellow' },
    { id: 'purple', color: 'purple', x: 356, y: 600, dx: -0.7071, dy: -0.7071, nameKey: 'heroPurple' }
  ];

  var ENEMY_TYPES = {
    grunt:  { hp: 2,  speed: 34, r: 15, dmg: 1, gold: 3,  score: 10  },
    runner: { hp: 1,  speed: 62, r: 12, dmg: 1, gold: 4,  score: 15  },
    brute:  { hp: 7,  speed: 20, r: 21, dmg: 2, gold: 8,  score: 30  },
    boss:   { hp: 26, speed: 13, r: 30, dmg: 5, gold: 40, score: 200 }
  };

  var UPGRADES = {
    plating:  { base: 40, max: 5 },
    training: { base: 50, max: 5 },
    boots:    { base: 45, max: 5 },
    pouch:    { base: 35, max: 3 }
  };

  var BASE_CASTLE_HP = 20;
  var BASE_HERO_DMG = 3;
  var BASE_COOLDOWN = 2.8;
  var METER_MAX = 100;

  // ---------------------------------------------------------------- helpers
  function el(id) { return document.getElementById(id); }
  function rand(a, b) { return a + Math.random() * (b - a); }
  function clamp(v, a, b) { return v < a ? a : (v > b ? b : v); }
  function dist(x1, y1, x2, y2) { return Math.hypot(x2 - x1, y2 - y1); }

  function rr(x, y, w, h, r) {
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.arcTo(x + w, y, x + w, y + h, r);
    ctx.arcTo(x + w, y + h, x, y + h, r);
    ctx.arcTo(x, y + h, x, y, r);
    ctx.arcTo(x, y, x + w, y, r);
    ctx.closePath();
  }

  function rayLen(x, y, dx, dy) {
    var t = Infinity;
    if (dx > 0.0001) t = Math.min(t, (W + 24 - x) / dx);
    else if (dx < -0.0001) t = Math.min(t, (-24 - x) / dx);
    if (dy > 0.0001) t = Math.min(t, (H + 24 - y) / dy);
    else if (dy < -0.0001) t = Math.min(t, (-24 - y) / dy);
    return t;
  }

  // ---------------------------------------------------------------- save
  var SAVE_KEY = 'castleArrowDefense.v1';
  function defaultSave() {
    return {
      v: 1, gold: 0, unlocked: 1, stars: {},
      best: { floor: 0, score: 0 },
      lang: null, muted: false,
      upgrades: { plating: 0, training: 0, boots: 0, pouch: 0 }
    };
  }
  var save = defaultSave();
  try {
    var raw = localStorage.getItem(SAVE_KEY);
    if (raw) {
      var p = JSON.parse(raw);
      save = Object.assign(defaultSave(), p);
      save.upgrades = Object.assign(defaultSave().upgrades, p.upgrades || {});
      save.best = Object.assign({ floor: 0, score: 0 }, p.best || {});
    }
  } catch (e) { /* ignore */ }
  function persist() {
    try { localStorage.setItem(SAVE_KEY, JSON.stringify(save)); } catch (e) { /* ignore */ }
  }

  var lang = save.lang || window.I18N.detectLang();
  window.I18N.setLang(lang);
  window.SFX.setMuted(!!save.muted);
  function t(key, vars) { return window.I18N.t(key, vars); }

  // ---------------------------------------------------------------- canvas
  var canvas = el('game');
  var ctx = canvas.getContext('2d');
  var app = el('app');
  var DPR = Math.min(2, window.devicePixelRatio || 1);
  canvas.width = W * DPR;
  canvas.height = H * DPR;
  ctx.setTransform(DPR, 0, 0, DPR, 0, 0);

  function fit() {
    var s = Math.min(window.innerWidth / W, window.innerHeight / H);
    app.style.transform = 'scale(' + s + ')';
  }
  window.addEventListener('resize', fit);
  fit();

  // stars for the background
  var stars = [];
  for (var i = 0; i < 70; i++) {
    stars.push({ x: Math.random() * W, y: Math.random() * H * 0.7, r: rand(0.5, 1.6), ph: Math.random() * 6.28 });
  }

  // ---------------------------------------------------------------- state
  var S = {
    inBattle: false, paused: false, over: false,
    mode: 'story', stage: 1, floor: 1,
    cfg: null, waveIdx: 0, queue: [], waveTime: 0, phase: 'wave', phaseTimer: 0,
    heroes: [], enemies: [], particles: [], floats: [],
    castleHp: BASE_CASTLE_HP, castleMax: BASE_CASTLE_HP,
    score: 0, kills: 0, goldEarned: 0,
    combo: 0, comboTimer: 0, meter: 0,
    tools: { slow: 1, blast: 1, rainbow: 1 },
    slowTimer: 0, blastArmed: false,
    pointer: { x: W / 2, y: H / 2 },
    shake: 0, flashRed: 0, rainbowFlash: 0, reinfFlash: 0,
    time: 0
  };
  var eidCounter = 1;
  var bannerTimeout = null;

  function heroDmg() { return BASE_HERO_DMG + save.upgrades.training; }
  function cooldownMax() { return BASE_COOLDOWN * Math.pow(0.92, save.upgrades.boots); }
  function castleMaxHp() { return BASE_CASTLE_HP + 4 * save.upgrades.plating; }
  function upgCost(k) { return UPGRADES[k].base * (save.upgrades[k] + 1); }

  // ---------------------------------------------------------------- configs
  function colorPool(n) {
    if (n < 3) return ['red', 'blue', 'green'];
    if (n < 5) return ['red', 'blue', 'green', 'yellow'];
    return ALL_COLORS.slice();
  }
  function randEdge() {
    var r = Math.random();
    if (r < 0.55) return 'top';
    if (r < 0.775) return 'left';
    return 'right';
  }

  function storyConfig(n) {
    var waves = 2 + Math.floor((n - 1) / 2);
    var hpMul = 1 + 0.16 * (n - 1);
    var spMul = Math.min(1.5, 1 + 0.03 * (n - 1));
    var interval = Math.max(0.45, 1.15 - 0.03 * n);
    var pool = colorPool(n);
    var hazards = [];
    if (n >= 6) hazards.push('swift');
    if (n >= 9) hazards.push('iron');
    if (n >= 13) hazards.push('swarm');
    if (n >= 16) hazards.push('doom');
    if (hazards.indexOf('swift') >= 0) spMul *= 1.15;
    if (hazards.indexOf('iron') >= 0) hpMul *= 1.25;
    if (hazards.indexOf('swarm') >= 0) interval *= 0.75;

    var waveList = [];
    for (var w = 0; w < waves; w++) {
      var count = 3 + n + w * 2;
      var q = [];
      for (var i = 0; i < count; i++) {
        var type = 'grunt';
        var r = Math.random();
        if (n >= 4 && r < 0.18) type = 'brute';
        else if (n >= 2 && r < 0.45) type = 'runner';
        q.push({
          delay: i * interval,
          type: type,
          color: pool[Math.floor(Math.random() * pool.length)],
          edge: randEdge()
        });
      }
      var isBoss = (n % 5 === 0) && (w === waves - 1);
      if (isBoss) {
        q.push({ delay: count * interval + 1.2, type: 'boss', color: pool[Math.floor(Math.random() * pool.length)], edge: 'top' });
        for (var e = 0; e < 3; e++) {
          q.push({ delay: count * interval + 2.2 + e, type: 'grunt', color: pool[Math.floor(Math.random() * pool.length)], edge: randEdge() });
        }
      }
      q.sort(function (a, b) { return a.delay - b.delay; });
      waveList.push({ queue: q, boss: isBoss });
    }
    return { waves: waveList, hpMul: hpMul, spMul: spMul, interval: interval, hazards: hazards, doom: hazards.indexOf('doom') >= 0 };
  }

  function endlessConfig(f) {
    var n = f * 2; // scale like a story stage twice the floor
    var waves = 2 + Math.floor(f / 2);
    var hpMul = 1 + 0.22 * f;
    var spMul = Math.min(1.8, 1 + 0.05 * f);
    var interval = Math.max(0.4, 1.0 - 0.04 * f);
    var waveList = [];
    for (var w = 0; w < waves; w++) {
      var count = 4 + f * 2 + w;
      var q = [];
      for (var i = 0; i < count; i++) {
        var type = 'grunt';
        var r = Math.random();
        if (r < 0.16) type = 'brute';
        else if (r < 0.45) type = 'runner';
        q.push({
          delay: i * interval,
          type: type,
          color: ALL_COLORS[Math.floor(Math.random() * ALL_COLORS.length)],
          edge: randEdge()
        });
      }
      var isBoss = (f % 5 === 0) && (w === waves - 1);
      if (isBoss) {
        q.push({ delay: count * interval + 1.2, type: 'boss', color: ALL_COLORS[Math.floor(Math.random() * ALL_COLORS.length)], edge: 'top' });
      }
      q.sort(function (a, b) { return a.delay - b.delay; });
      waveList.push({ queue: q, boss: isBoss });
    }
    return { waves: waveList, hpMul: hpMul, spMul: spMul, interval: interval, hazards: [], doom: false };
  }

  function spawnPos(edge) {
    if (edge === 'top') return { x: rand(30, 390), y: -24 };
    if (edge === 'left') return { x: -24, y: rand(80, 540) };
    return { x: W + 24, y: rand(80, 540) };
  }

  function makeEnemy(spec) {
    var base = ENEMY_TYPES[spec.type];
    var pos = spawnPos(spec.edge);
    var dx = CASTLE_TARGET.x - pos.x, dy = CASTLE_TARGET.y - pos.y;
    var len = Math.hypot(dx, dy) || 1;
    var hp = Math.max(1, Math.round(base.hp * S.cfg.hpMul));
    return {
      id: eidCounter++,
      type: spec.type, color: spec.color,
      hp: hp, maxHp: hp,
      speed: base.speed * S.cfg.spMul * rand(0.9, 1.1),
      r: base.r,
      dmg: base.dmg + (S.cfg.doom ? 1 : 0),
      gold: base.gold, score: base.score,
      x: pos.x, y: pos.y, dx: dx / len, dy: dy / len,
      flash: 0, wob: Math.random() * 6.28, dead: false
    };
  }

  // ---------------------------------------------------------------- battle flow
  function startBattle(mode, n) {
    S.inBattle = true; S.paused = false; S.over = false;
    S.mode = mode;
    S.stage = mode === 'story' ? n : 1;
    S.floor = 1;
    S.score = 0; S.kills = 0; S.goldEarned = 0;
    S.combo = 0; S.comboTimer = 0; S.meter = 0;
    S.castleMax = castleMaxHp();
    S.castleHp = S.castleMax;
    S.tools = { slow: 1 + save.upgrades.pouch, blast: 1 + save.upgrades.pouch, rainbow: 1 + save.upgrades.pouch };
    S.slowTimer = 0; S.blastArmed = false;
    S.enemies = []; S.particles = []; S.floats = [];
    S.shake = 0; S.flashRed = 0; S.rainbowFlash = 0; S.reinfFlash = 0;
    S.cfg = mode === 'story' ? storyConfig(n) : endlessConfig(1);

    S.heroes = HERO_DEFS.map(function (d) {
      return {
        def: d, color: d.color,
        bx: d.x, by: d.y, dx: d.dx, dy: d.dy,
        len: rayLen(d.x, d.y, d.dx, d.dy),
        state: 'ready', t: 0, cd: 0, cdMax: cooldownMax(),
        px: d.x, py: d.y, hitSet: null
      };
    });

    showScreen(null);
    startWave(0, t('tapHero'));
    updateToolButtons();
    updateHUD(true);
  }

  function startWave(i, sub) {
    S.waveIdx = i;
    var wv = S.cfg.waves[i];
    S.queue = wv.queue.slice();
    S.waveTime = 0;
    S.phase = 'wave';
    var total = S.cfg.waves.length;
    var main;
    if (wv.boss) main = t('bossWarning');
    else if (i === total - 1 && total > 1) main = t('finalWave');
    else main = t('waveIncoming') + ' ' + (i + 1) + '/' + total;
    showBanner(main, sub);
    window.SFX.wave();
  }

  function waveCleared() {
    var bonus = 25 * (S.waveIdx + 1);
    S.score += bonus;
    if (S.waveIdx + 1 < S.cfg.waves.length) {
      S.phase = 'inter';
      S.phaseTimer = 2.0;
    } else if (S.mode === 'endless') {
      var g = 15 + 5 * S.floor;
      save.gold += g; S.goldEarned += g;
      persist();
      showBanner(t('floorClear'), '+ ' + g + ' ' + t('gold'));
      window.SFX.win();
      S.phase = 'floorclear';
      S.phaseTimer = 2.4;
    } else {
      victory();
    }
  }

  function nextFloor() {
    S.floor++;
    S.cfg = endlessConfig(S.floor);
    // small recovery between floors
    S.castleHp = Math.min(S.castleMax, S.castleHp + Math.ceil(S.castleMax * 0.15));
    S.enemies = []; S.particles = []; S.floats = [];
    S.heroes.forEach(function (h) { h.state = 'ready'; h.cd = 0; h.t = 0; h.px = h.bx; h.py = h.by; });
    S.blastArmed = false;
    startWave(0);
    showBanner(t('floor') + ' ' + S.floor);
    updateToolButtons();
  }

  function victory() {
    S.over = true;
    var n = S.stage;
    var bonus = 20 + 8 * n;
    save.gold += bonus; S.goldEarned += bonus;
    var stars = 1;
    var frac = S.castleHp / S.castleMax;
    if (frac > 0.8) stars = 3; else if (frac > 0.4) stars = 2;
    save.unlocked = Math.max(save.unlocked, Math.min(20, n + 1));
    save.stars[n] = Math.max(save.stars[n] || 0, stars);
    persist();
    window.SFX.win();
    showResult(true, stars);
  }

  function gameOver() {
    S.over = true;
    if (S.mode === 'endless') {
      if (S.floor > save.best.floor || S.score > save.best.score) {
        save.best.floor = Math.max(save.best.floor, S.floor);
        save.best.score = Math.max(save.best.score, S.score);
        persist();
      }
    }
    window.SFX.lose();
    showResult(false, 0);
  }

  // ---------------------------------------------------------------- combat
  function chargeHero(h) {
    h.state = 'charging';
    h.t = 0;
    h.hitSet = {};
    window.SFX.charge();
    for (var i = 0; i < 6; i++) {
      S.particles.push({
        x: h.bx, y: h.by, vx: rand(-40, 40), vy: rand(-70, -10),
        t: 0, life: 0.4, color: COLORS[h.color], size: rand(2, 4)
      });
    }
  }

  function damageEnemy(e, dmg, matched, hx, hy) {
    if (e.dead) return;
    e.hp -= dmg;
    e.flash = 0.12;
    if (e.hp <= 0) {
      killEnemy(e, hx, hy);
    } else {
      if (!matched) window.SFX.mismatch();
    }
  }

  function killEnemy(e, hx, hy) {
    if (e.dead) return;
    e.dead = true;
    S.kills++;
    // combo
    if (S.comboTimer > 0) S.combo++; else S.combo = 1;
    S.comboTimer = 2.5;
    var mult = Math.min(S.combo, 8);
    var pts = e.score * mult;
    S.score += pts;
    save.gold += e.gold; S.goldEarned += e.gold;
    S.meter = Math.min(METER_MAX, S.meter + (e.type === 'boss' ? 30 : 7));
    // fx
    var c = COLORS[e.color];
    for (var i = 0; i < 12; i++) {
      S.particles.push({
        x: e.x, y: e.y, vx: rand(-130, 130), vy: rand(-160, 60),
        t: 0, life: rand(0.3, 0.6), color: c, size: rand(2, 5)
      });
    }
    S.floats.push({ x: e.x, y: e.y - e.r - 6, text: '+' + pts, color: '#ffd24a', t: 0, life: 0.9 });
    if (mult > 1) {
      S.floats.push({ x: e.x, y: e.y - e.r - 22, text: 'x' + mult, color: '#7bd0ff', t: 0, life: 0.9 });
    }
    window.SFX.kill();
  }

  function castleHit(e) {
    e.dead = true;
    S.castleHp -= e.dmg;
    S.shake = 0.3;
    S.flashRed = 0.4;
    window.SFX.castle();
    S.floats.push({ x: CASTLE_TARGET.x, y: CASTLE_TARGET.y - 60, text: '-' + e.dmg, color: '#ff8a7a', t: 0, life: 0.9 });
    if (S.castleHp <= 0) {
      S.castleHp = 0;
      gameOver();
    }
  }

  function useSlow() {
    if (!S.inBattle || S.paused || S.over) return;
    if (S.tools.slow <= 0 || S.slowTimer > 0) return;
    S.tools.slow--;
    S.slowTimer = 6;
    window.SFX.tool();
    updateToolButtons();
  }

  function toggleBlast() {
    if (!S.inBattle || S.paused || S.over) return;
    if (S.tools.blast <= 0 && !S.blastArmed) return;
    S.blastArmed = !S.blastArmed;
    el('targetHint').classList.toggle('hidden', !S.blastArmed);
    if (S.blastArmed) el('targetHint').textContent = t('targetHint') + ' · ' + t('cancel');
    window.SFX.click();
    updateToolButtons();
  }

  function useRainbow() {
    if (!S.inBattle || S.paused || S.over) return;
    if (S.tools.rainbow <= 0) return;
    S.tools.rainbow--;
    S.rainbowFlash = 0.6;
    S.enemies.forEach(function (e) { damageEnemy(e, 3, true, e.x, e.y); });
    window.SFX.tool();
    updateToolButtons();
  }

  function explodeBlast(x, y) {
    S.tools.blast--;
    S.blastArmed = false;
    el('targetHint').classList.add('hidden');
    var R = 95;
    S.enemies.forEach(function (e) {
      if (dist(x, y, e.x, e.y) <= R + e.r) damageEnemy(e, 6, true, e.x, e.y);
    });
    for (var i = 0; i < 26; i++) {
      S.particles.push({
        x: x, y: y, vx: rand(-260, 260), vy: rand(-260, 260),
        t: 0, life: rand(0.3, 0.7), color: i % 2 ? '#ffb066' : '#ff6b4a', size: rand(2, 6)
      });
    }
    S.floats.push({ x: x, y: y - 20, text: 'BOOM', color: '#ffb066', t: 0, life: 0.7 });
    S.shake = Math.max(S.shake, 0.15);
    window.SFX.blast();
    updateToolButtons();
  }

  function useReinforcement() {
    if (!S.inBattle || S.paused || S.over) return;
    if (S.meter < METER_MAX) return;
    S.meter = 0;
    S.reinfFlash = 0.5;
    S.heroes.forEach(function (h) { h.state = 'ready'; h.cd = 0; h.t = 0; h.px = h.bx; h.py = h.by; });
    S.enemies.forEach(function (e) { damageEnemy(e, 2, true, e.x, e.y); });
    window.SFX.reinf();
  }

  // ---------------------------------------------------------------- update
  function update(dt) {
    S.time += dt;
    if (S.shake > 0) S.shake = Math.max(0, S.shake - dt);
    if (S.flashRed > 0) S.flashRed = Math.max(0, S.flashRed - dt);
    if (S.rainbowFlash > 0) S.rainbowFlash = Math.max(0, S.rainbowFlash - dt);
    if (S.reinfFlash > 0) S.reinfFlash = Math.max(0, S.reinfFlash - dt);
    if (S.slowTimer > 0) S.slowTimer = Math.max(0, S.slowTimer - dt);
    if (S.comboTimer > 0) { S.comboTimer -= dt; if (S.comboTimer <= 0) S.combo = 0; }

    // waves
    if (S.phase === 'wave') {
      S.waveTime += dt;
      while (S.queue.length && S.queue[0].delay <= S.waveTime) {
        var spec = S.queue.shift();
        S.enemies.push(makeEnemy(spec));
      }
      if (S.queue.length === 0 && S.enemies.length === 0) waveCleared();
    } else if (S.phase === 'inter') {
      S.phaseTimer -= dt;
      if (S.phaseTimer <= 0) startWave(S.waveIdx + 1);
    } else if (S.phase === 'floorclear') {
      S.phaseTimer -= dt;
      if (S.phaseTimer <= 0) nextFloor();
    }

    // heroes
    S.heroes.forEach(function (h) {
      if (h.state === 'charging') {
        h.t += 950 * dt;
        if (h.t >= h.len) {
          h.state = 'cooldown';
          h.cd = cooldownMax();
          h.cdMax = h.cd;
          h.px = h.bx; h.py = h.by;
        } else {
          h.px = h.bx + h.dx * h.t;
          h.py = h.by + h.dy * h.t;
          var hx = h.px, hy = h.py;
          S.enemies.forEach(function (e) {
            if (e.dead || h.hitSet[e.id]) return;
            if (dist(hx, hy, e.x, e.y) <= e.r + 18) {
              h.hitSet[e.id] = true;
              if (e.color === h.color) {
                damageEnemy(e, heroDmg(), true, hx, hy);
              } else {
                damageEnemy(e, 1, false, hx, hy);
              }
            }
          });
        }
      } else if (h.state === 'cooldown') {
        h.cd -= dt;
        if (h.cd <= 0) { h.state = 'ready'; h.cd = 0; }
      }
    });

    // enemies
    var slowFactor = S.slowTimer > 0 ? 0.55 : 1;
    S.enemies.forEach(function (e) {
      if (e.dead) return;
      if (e.flash > 0) e.flash -= dt;
      e.x += e.dx * e.speed * slowFactor * dt;
      e.y += e.dy * e.speed * slowFactor * dt;
      if (dist(e.x, e.y, CASTLE_TARGET.x, CASTLE_TARGET.y) < 46) castleHit(e);
    });
    S.enemies = S.enemies.filter(function (e) { return !e.dead; });

    // particles
    S.particles.forEach(function (p) {
      p.t += dt;
      p.x += p.vx * dt; p.y += p.vy * dt;
      p.vy += 320 * dt;
    });
    S.particles = S.particles.filter(function (p) { return p.t < p.life; });

    // floats
    S.floats.forEach(function (f) { f.t += dt; f.y -= 34 * dt; });
    S.floats = S.floats.filter(function (f) { return f.t < f.life; });
  }

  // ---------------------------------------------------------------- render
  function drawBg() {
    var g = ctx.createLinearGradient(0, 0, 0, H);
    g.addColorStop(0, '#0b1026');
    g.addColorStop(0.6, '#14204a');
    g.addColorStop(1, '#1b2a52');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, W, H);
    ctx.fillStyle = '#ffffff';
    stars.forEach(function (s) {
      ctx.globalAlpha = 0.25 + 0.3 * (0.5 + 0.5 * Math.sin(S.time * 2 + s.ph));
      ctx.fillRect(s.x, s.y, s.r, s.r);
    });
    ctx.globalAlpha = 1;
    // ground
    ctx.fillStyle = '#0d1428';
    ctx.fillRect(0, 712, W, H - 712);
  }

  function drawRoutes() {
    S.heroes.forEach(function (h) {
      if (h.state !== 'ready') return;
      var ex = h.bx + h.dx * h.len, ey = h.by + h.dy * h.len;
      var pulse = 0.12 + 0.08 * Math.sin(S.time * 3);
      ctx.save();
      ctx.strokeStyle = COLORS[h.color];
      ctx.globalAlpha = pulse;
      ctx.lineWidth = 2;
      ctx.setLineDash([5, 9]);
      ctx.beginPath();
      ctx.moveTo(h.bx, h.by);
      ctx.lineTo(ex, ey);
      ctx.stroke();
      ctx.setLineDash([]);
      // arrowhead
      var a = Math.atan2(h.dy, h.dx);
      ctx.globalAlpha = pulse + 0.1;
      ctx.fillStyle = COLORS[h.color];
      ctx.beginPath();
      ctx.moveTo(ex + Math.cos(a) * 10, ey + Math.sin(a) * 10);
      ctx.lineTo(ex + Math.cos(a + 2.5) * 8, ey + Math.sin(a + 2.5) * 8);
      ctx.lineTo(ex + Math.cos(a - 2.5) * 8, ey + Math.sin(a - 2.5) * 8);
      ctx.closePath();
      ctx.fill();
      ctx.restore();
    });
  }

  function drawCastle() {
    var cx = 210, top = 634;
    // glow behind castle
    var g = ctx.createRadialGradient(cx, top + 40, 10, cx, top + 40, 150);
    g.addColorStop(0, 'rgba(120,160,255,0.20)');
    g.addColorStop(1, 'rgba(120,160,255,0)');
    ctx.fillStyle = g;
    ctx.fillRect(cx - 150, top - 110, 300, 220);

    ctx.fillStyle = '#46587f';
    // towers
    rr(116, top - 22, 36, 98, 5); ctx.fill();
    rr(268, top - 22, 36, 98, 5); ctx.fill();
    // battlements
    ctx.fillStyle = '#54689a';
    for (var x = 116; x <= 146; x += 12) ctx.fillRect(x, top - 32, 8, 10);
    for (x = 268; x <= 298; x += 12) ctx.fillRect(x, top - 32, 8, 10);
    for (x = 146; x <= 266; x += 14) ctx.fillRect(x, top - 8, 9, 8);
    // main wall
    ctx.fillStyle = '#46587f';
    rr(146, top, 128, 78, 5); ctx.fill();
    ctx.fillStyle = '#54689a';
    rr(146, top, 128, 12, 4); ctx.fill();
    // gate
    ctx.fillStyle = '#1a2340';
    ctx.beginPath();
    ctx.moveTo(cx - 16, top + 78);
    ctx.lineTo(cx - 16, top + 44);
    ctx.arc(cx, top + 44, 16, Math.PI, 0);
    ctx.lineTo(cx + 16, top + 78);
    ctx.closePath();
    ctx.fill();
    ctx.fillStyle = 'rgba(123,240,178,0.25)';
    ctx.beginPath();
    ctx.arc(cx, top + 50, 9, Math.PI, 0);
    ctx.fill();
    // windows
    ctx.fillStyle = 'rgba(255,210,74,0.85)';
    ctx.fillRect(130, top + 18, 7, 10);
    ctx.fillRect(283, top + 18, 7, 10);
    // flag
    var wave = Math.sin(S.time * 4) * 3;
    ctx.strokeStyle = '#8fa0cf';
    ctx.lineWidth = 2;
    ctx.beginPath(); ctx.moveTo(cx, top - 8); ctx.lineTo(cx, top - 44); ctx.stroke();
    ctx.fillStyle = '#ff5a5a';
    ctx.beginPath();
    ctx.moveTo(cx, top - 44);
    ctx.lineTo(cx + 20, top - 38 + wave);
    ctx.lineTo(cx, top - 32);
    ctx.closePath(); ctx.fill();
  }

  function drawEnemies() {
    S.enemies.forEach(function (e) {
      var c = COLORS[e.color], d = DARK[e.color];
      var wob = 1 + 0.05 * Math.sin(S.time * 3 + e.wob);
      var r = e.r * wob;
      // shadow
      ctx.fillStyle = 'rgba(0,0,0,0.3)';
      ctx.beginPath();
      ctx.ellipse(e.x, e.y + r * 0.85, r * 0.9, r * 0.35, 0, 0, 6.29);
      ctx.fill();
      // body
      ctx.fillStyle = c;
      ctx.beginPath();
      ctx.arc(e.x, e.y, r, 0, 6.29);
      ctx.fill();
      ctx.strokeStyle = d;
      ctx.lineWidth = 2.5;
      ctx.stroke();
      // highlight
      ctx.fillStyle = 'rgba(255,255,255,0.25)';
      ctx.beginPath();
      ctx.arc(e.x - r * 0.3, e.y - r * 0.35, r * 0.4, 0, 6.29);
      ctx.fill();
      // eyes (look toward movement)
      var ex = e.dx * r * 0.25, ey = e.dy * r * 0.25;
      var px = -e.dy, py = e.dx;
      ctx.fillStyle = '#fff';
      ctx.beginPath(); ctx.arc(e.x + ex + px * r * 0.35, e.y + ey + py * r * 0.35, r * 0.22, 0, 6.29); ctx.fill();
      ctx.beginPath(); ctx.arc(e.x + ex - px * r * 0.35, e.y + ey - py * r * 0.35, r * 0.22, 0, 6.29); ctx.fill();
      ctx.fillStyle = '#101528';
      ctx.beginPath(); ctx.arc(e.x + ex * 1.4 + px * r * 0.35, e.y + ey * 1.4 + py * r * 0.35, r * 0.11, 0, 6.29); ctx.fill();
      ctx.beginPath(); ctx.arc(e.x + ex * 1.4 - px * r * 0.35, e.y + ey * 1.4 - py * r * 0.35, r * 0.11, 0, 6.29); ctx.fill();
      // brute horns
      if (e.type === 'brute') {
        ctx.fillStyle = d;
        ctx.beginPath();
        ctx.moveTo(e.x - r * 0.7, e.y - r * 0.5);
        ctx.lineTo(e.x - r * 1.05, e.y - r * 1.1);
        ctx.lineTo(e.x - r * 0.25, e.y - r * 0.8);
        ctx.closePath(); ctx.fill();
        ctx.beginPath();
        ctx.moveTo(e.x + r * 0.7, e.y - r * 0.5);
        ctx.lineTo(e.x + r * 1.05, e.y - r * 1.1);
        ctx.lineTo(e.x + r * 0.25, e.y - r * 0.8);
        ctx.closePath(); ctx.fill();
      }
      // boss crown
      if (e.type === 'boss') {
        ctx.fillStyle = '#ffd24a';
        ctx.beginPath();
        ctx.moveTo(e.x - r * 0.7, e.y - r * 0.75);
        ctx.lineTo(e.x - r * 0.45, e.y - r * 1.25);
        ctx.lineTo(e.x - r * 0.15, e.y - r * 0.8);
        ctx.lineTo(e.x + r * 0.15, e.y - r * 1.3);
        ctx.lineTo(e.x + r * 0.45, e.y - r * 0.8);
        ctx.lineTo(e.x + r * 0.7, e.y - r * 1.2);
        ctx.lineTo(e.x + r * 0.7, e.y - r * 0.7);
        ctx.closePath(); ctx.fill();
      }
      // hit flash
      if (e.flash > 0) {
        ctx.fillStyle = 'rgba(255,255,255,' + (e.flash * 4) + ')';
        ctx.beginPath();
        ctx.arc(e.x, e.y, r, 0, 6.29);
        ctx.fill();
      }
      // hp bar
      if (e.hp < e.maxHp) {
        var w = Math.max(30, e.r * 2);
        var frac = clamp(e.hp / e.maxHp, 0, 1);
        ctx.fillStyle = 'rgba(0,0,0,0.55)';
        ctx.fillRect(e.x - w / 2, e.y - e.r - 12, w, 5);
        ctx.fillStyle = frac > 0.4 ? '#7bf0b2' : '#ff8a7a';
        ctx.fillRect(e.x - w / 2, e.y - e.r - 12, w * frac, 5);
      }
    });
  }

  function drawHeroes() {
    S.heroes.forEach(function (h) {
      var c = COLORS[h.color], d = DARK[h.color];
      // floating rock base
      if (h.state !== 'charging') {
        ctx.fillStyle = '#232f56';
        ctx.beginPath();
        ctx.ellipse(h.bx, h.by + 16, 22, 8, 0, 0, 6.29);
        ctx.fill();
        ctx.fillStyle = '#2e3d6b';
        ctx.beginPath();
        ctx.ellipse(h.bx, h.by + 13, 20, 6, 0, 0, 6.29);
        ctx.fill();
      }
      var x = h.px, y = h.py;
      // charging trail
      if (h.state === 'charging') {
        var grad = ctx.createLinearGradient(h.bx, h.by, x, y);
        grad.addColorStop(0, 'rgba(255,255,255,0)');
        grad.addColorStop(1, c);
        ctx.strokeStyle = grad;
        ctx.lineWidth = 7;
        ctx.lineCap = 'round';
        ctx.globalAlpha = 0.55;
        ctx.beginPath();
        ctx.moveTo(h.bx, h.by);
        ctx.lineTo(x, y);
        ctx.stroke();
        ctx.globalAlpha = 1;
      }
      // ready pulse ring
      if (h.state === 'ready') {
        var pr = 21 + 3 * Math.sin(S.time * 3.2);
        ctx.strokeStyle = c;
        ctx.globalAlpha = 0.35;
        ctx.lineWidth = 2;
        ctx.beginPath();
        ctx.arc(x, y, pr, 0, 6.29);
        ctx.stroke();
        ctx.globalAlpha = 1;
      }
      // body
      ctx.fillStyle = c;
      ctx.beginPath();
      ctx.arc(x, y, 17, 0, 6.29);
      ctx.fill();
      ctx.strokeStyle = h.state === 'cooldown' ? '#6a7392' : '#ffffff';
      ctx.lineWidth = 2.5;
      ctx.stroke();
      // direction glyph
      var a = Math.atan2(h.dy, h.dx);
      ctx.save();
      ctx.translate(x, y);
      ctx.rotate(a);
      ctx.fillStyle = h.state === 'cooldown' ? '#9aa2bd' : '#ffffff';
      ctx.beginPath();
      ctx.moveTo(8, 0);
      ctx.lineTo(-3, -6);
      ctx.lineTo(-3, 6);
      ctx.closePath();
      ctx.fill();
      ctx.restore();
      // cooldown sweep
      if (h.state === 'cooldown') {
        var frac = 1 - h.cd / h.cdMax;
        ctx.strokeStyle = 'rgba(255,255,255,0.85)';
        ctx.lineWidth = 3;
        ctx.beginPath();
        ctx.arc(x, y, 22, -Math.PI / 2, -Math.PI / 2 + frac * 6.283);
        ctx.stroke();
      }
    });
  }

  function drawParticles() {
    S.particles.forEach(function (p) {
      var f = 1 - p.t / p.life;
      ctx.globalAlpha = f;
      ctx.fillStyle = p.color;
      ctx.beginPath();
      ctx.arc(p.x, p.y, p.size * f + 0.5, 0, 6.29);
      ctx.fill();
    });
    ctx.globalAlpha = 1;
  }

  function drawFloats() {
    ctx.textAlign = 'center';
    ctx.font = 'bold 14px "Trebuchet MS", sans-serif';
    S.floats.forEach(function (f) {
      var a = 1 - f.t / f.life;
      ctx.globalAlpha = a;
      ctx.fillStyle = f.color;
      ctx.strokeStyle = 'rgba(0,0,0,0.7)';
      ctx.lineWidth = 3;
      ctx.strokeText(f.text, f.x, f.y);
      ctx.fillText(f.text, f.x, f.y);
    });
    ctx.globalAlpha = 1;
  }

  function drawOverlays() {
    if (S.slowTimer > 0) {
      ctx.fillStyle = 'rgba(80,160,255,0.10)';
      ctx.fillRect(0, 0, W, H);
      ctx.strokeStyle = 'rgba(120,200,255,0.5)';
      ctx.lineWidth = 3;
      ctx.strokeRect(1, 1, W - 2, H - 2);
    }
    if (S.blastArmed) {
      var p = S.pointer;
      var pulse = 0.5 + 0.3 * Math.sin(S.time * 6);
      ctx.strokeStyle = 'rgba(255,150,80,' + pulse + ')';
      ctx.lineWidth = 2.5;
      ctx.setLineDash([7, 7]);
      ctx.beginPath();
      ctx.arc(p.x, p.y, 95, 0, 6.29);
      ctx.stroke();
      ctx.setLineDash([]);
      ctx.fillStyle = 'rgba(255,120,60,0.12)';
      ctx.beginPath();
      ctx.arc(p.x, p.y, 95, 0, 6.29);
      ctx.fill();
    }
    if (S.rainbowFlash > 0) {
      var f = S.rainbowFlash / 0.6;
      var cols = ['#ff5a5a', '#ffd24a', '#5fd35f', '#4aa8ff', '#b06bff'];
      cols.forEach(function (c, i) {
        ctx.strokeStyle = c;
        ctx.globalAlpha = f * 0.8;
        ctx.lineWidth = 6;
        ctx.beginPath();
        ctx.arc(W / 2, H / 2, (1 - f) * 420 + i * 14, 0, 6.29);
        ctx.stroke();
      });
      ctx.globalAlpha = 1;
    }
    if (S.reinfFlash > 0) {
      ctx.fillStyle = 'rgba(255,255,255,' + (S.reinfFlash * 0.5) + ')';
      ctx.fillRect(0, 0, W, H);
    }
    if (S.flashRed > 0) {
      ctx.fillStyle = 'rgba(255,60,60,' + (S.flashRed * 0.35) + ')';
      ctx.fillRect(0, 0, W, H);
    }
  }

  function render() {
    ctx.clearRect(0, 0, W, H);
    ctx.save();
    if (S.shake > 0) {
      var m = S.shake / 0.3;
      ctx.translate((Math.random() - 0.5) * 9 * m, (Math.random() - 0.5) * 9 * m);
    }
    drawBg();
    drawRoutes();
    drawCastle();
    drawEnemies();
    drawHeroes();
    drawParticles();
    drawFloats();
    drawOverlays();
    ctx.restore();
  }

  // ---------------------------------------------------------------- HUD / UI
  function updateHUD(force) {
    el('hudGold').textContent = save.gold;
    el('hudScore').textContent = S.score;
    el('hudStage').textContent = S.mode === 'story'
      ? t('stage') + ' ' + S.stage
      : t('floor') + ' ' + S.floor;
    el('hudWave').textContent = t('wave') + ' ' + (S.waveIdx + 1) + '/' + S.cfg.waves.length;
    var frac = clamp(S.castleHp / S.castleMax, 0, 1);
    var fill = el('castleFill');
    fill.style.width = (frac * 100) + '%';
    fill.classList.toggle('hurt', frac < 0.4);
    el('castleText').textContent = S.castleHp + ' / ' + S.castleMax;
    // reinforcement
    el('reinfFill').style.width = S.meter + '%';
    var rb = el('btnReinf');
    rb.classList.toggle('ready', S.meter >= METER_MAX);
    rb.classList.toggle('disabled', S.meter < METER_MAX);
    el('reinfLabel').textContent = S.meter >= METER_MAX ? t('ready') : t('reinforcement');
  }

  function updateToolButtons() {
    el('countSlow').textContent = S.tools.slow;
    el('countBlast').textContent = S.tools.blast;
    el('countRainbow').textContent = S.tools.rainbow;
    el('toolSlow').classList.toggle('disabled', S.tools.slow <= 0 || S.slowTimer > 0);
    el('toolBlast').classList.toggle('disabled', S.tools.blast <= 0 && !S.blastArmed);
    el('toolBlast').classList.toggle('armed', S.blastArmed);
    el('toolRainbow').classList.toggle('disabled', S.tools.rainbow <= 0);
  }

  function showBanner(main, sub) {
    var b = el('banner');
    b.innerHTML = '';
    b.appendChild(document.createTextNode(main));
    if (sub) {
      var s = document.createElement('span');
      s.className = 'sub';
      s.textContent = sub;
      b.appendChild(s);
    }
    b.classList.remove('hidden');
    if (bannerTimeout) clearTimeout(bannerTimeout);
    bannerTimeout = setTimeout(function () { b.classList.add('hidden'); }, 1700);
  }

  var SCREENS = ['menu', 'stageSelect', 'shop', 'pauseMenu', 'result'];
  function showScreen(name) {
    SCREENS.forEach(function (id) { el(id).classList.add('hidden'); });
    if (name) el(name).classList.remove('hidden');
    el('hud').classList.toggle('hidden', !S.inBattle);
  }

  function renderBest() {
    var parts = [];
    if (save.unlocked > 1) parts.push(t('story') + ': ' + (save.unlocked - 1) + '/20');
    if (save.best.floor > 0) parts.push(t('endless') + ': ' + t('floor') + ' ' + save.best.floor + ' · ' + save.best.score);
    el('bestRow').textContent = parts.join('   ·   ');
  }

  function renderStageGrid() {
    var grid = el('stageGrid');
    grid.innerHTML = '';
    for (var i = 1; i <= 20; i++) {
      (function (n) {
        var cell = document.createElement('button');
        var locked = n > save.unlocked;
        cell.className = 'stage-cell' + (locked ? ' locked' : '') + (n % 5 === 0 ? ' boss-stage' : '');
        if (locked) {
          cell.innerHTML = '&#x1F512;';
          cell.disabled = true;
        } else {
          var stars = save.stars[n] || 0;
          cell.innerHTML = '<span>' + n + '</span><span class="s-stars">' +
            (stars ? '★'.repeat(stars) : '· · ·') + '</span>';
          cell.addEventListener('click', function () {
            window.SFX.click();
            openShop('story', n);
          });
        }
        grid.appendChild(cell);
      })(i);
    }
  }

  function renderShop() {
    el('shopGold').textContent = save.gold;
    var list = el('shopList');
    list.innerHTML = '';
    Object.keys(UPGRADES).forEach(function (k) {
      var u = UPGRADES[k];
      var lvl = save.upgrades[k];
      var item = document.createElement('div');
      item.className = 'shop-item';
      var pips = '';
      for (var i = 0; i < u.max; i++) pips += i < lvl ? '●' : '○';
      item.innerHTML =
        '<div class="si-info">' +
        '<div class="si-name">' + t(k) + '<span class="si-lvl">' + t('lvl') + ' ' + lvl + '/' + u.max + '</span></div>' +
        '<div class="si-desc">' + t(k + 'Desc') + '</div>' +
        '<div class="si-pips">' + pips + '</div>' +
        '</div>';
      var btn = document.createElement('button');
      btn.className = 'buy-btn';
      if (lvl >= u.max) {
        btn.textContent = t('maxed');
        btn.disabled = true;
      } else {
        var cost = upgCost(k);
        btn.textContent = t('buy') + ' ' + cost;
        btn.disabled = save.gold < cost;
        btn.addEventListener('click', function () {
          if (save.gold < upgCost(k) || save.upgrades[k] >= UPGRADES[k].max) return;
          save.gold -= upgCost(k);
          save.upgrades[k]++;
          persist();
          window.SFX.tool();
          renderShop();
        });
      }
      item.appendChild(btn);
      list.appendChild(item);
    });
    var tools = el('shopTools');
    tools.innerHTML = '';
    [['slow', '❄'], ['blast', '💥'], ['rainbow', '🌈']].forEach(function (pair) {
      var d = document.createElement('div');
      d.className = 'shop-tool';
      d.innerHTML = '<span>' + pair[1] + '</span><span class="st-name">' + t(pair[0]) + '</span>' +
        '<span class="st-count">× ' + (1 + save.upgrades.pouch) + '</span>';
      tools.appendChild(d);
    });
  }

  function showResult(win, stars) {
    var title = el('resultTitle');
    title.textContent = win ? t('victory') : t('gameover');
    title.className = 'screen-title ' + (win ? 'win' : 'lose');
    var starEl = el('resultStars');
    starEl.textContent = win ? '★'.repeat(stars) + '☆'.repeat(3 - stars) : '';
    var stats = el('resultStats');
    var html = '';
    html += rsRow(t('score'), S.score);
    html += rsRow(t('wave'), S.kills);
    html += rsRow(t('gold'), '+' + S.goldEarned);
    if (S.mode === 'endless') html += rsRow(t('floor'), S.floor);
    stats.innerHTML = html;
    function rsRow(k, v) {
      return '<div class="rs-row"><span>' + k + '</span><span class="rs-val">' + v + '</span></div>';
    }
    var nextBtn = el('btnResultNext');
    var canNext = win && S.mode === 'story' && S.stage < 20;
    nextBtn.classList.toggle('hidden', !canNext);
    nextBtn.textContent = t('next');
    showScreen('result');
  }

  function applyLang() {
    document.querySelectorAll('[data-i18n]').forEach(function (node) {
      node.textContent = t(node.getAttribute('data-i18n'));
    });
    document.querySelectorAll('.lang').forEach(function (b) {
      b.classList.toggle('active', b.getAttribute('data-lang') === window.I18N.getLang());
    });
    el('btnMute').innerHTML = save.muted ? '&#x1F507;' : '&#x1F50A;';
    renderBest();
    if (!el('stageSelect').classList.contains('hidden')) renderStageGrid();
    if (!el('shop').classList.contains('hidden')) renderShop();
    if (S.inBattle) updateHUD(true);
  }

  function setLanguage(l) {
    window.I18N.setLang(l);
    save.lang = l;
    persist();
    window.SFX.click();
    applyLang();
  }

  function openShop(mode, n) {
    S.mode = mode;
    S.stage = n || 1;
    renderShop();
    showScreen('shop');
  }

  function pauseGame(on) {
    if (!S.inBattle || S.over) return;
    S.paused = on;
    el('pauseMenu').classList.toggle('hidden', !on);
    window.SFX.click();
  }

  function quitToMenu() {
    S.inBattle = false;
    S.paused = false;
    persist();
    renderBest();
    showScreen('menu');
  }

  // ---------------------------------------------------------------- input
  function toLogical(e) {
    var rect = canvas.getBoundingClientRect();
    return {
      x: (e.clientX - rect.left) / rect.width * W,
      y: (e.clientY - rect.top) / rect.height * H
    };
  }

  canvas.addEventListener('pointerdown', function (e) {
    window.SFX.unlock();
    if (!S.inBattle || S.paused || S.over) return;
    var p = toLogical(e);
    S.pointer = p;
    if (S.blastArmed) {
      explodeBlast(p.x, p.y);
      return;
    }
    // hero tap
    for (var i = 0; i < S.heroes.length; i++) {
      var h = S.heroes[i];
      var hx = h.state === 'charging' ? h.px : h.bx;
      var hy = h.state === 'charging' ? h.py : h.by;
      if (dist(p.x, p.y, hx, hy) < 38) {
        if (h.state === 'ready') {
          chargeHero(h);
        } else if (h.state === 'cooldown') {
          window.SFX.mismatch();
        }
        return;
      }
    }
  });

  canvas.addEventListener('pointermove', function (e) {
    S.pointer = toLogical(e);
  });

  window.addEventListener('keydown', function (e) {
    if (!S.inBattle) return;
    if (e.key === '1') useSlow();
    else if (e.key === '2') toggleBlast();
    else if (e.key === '3') useRainbow();
    else if (e.key === ' ') { e.preventDefault(); useReinforcement(); }
    else if (e.key === 'p' || e.key === 'P') pauseGame(!S.paused);
    else if (e.key === 'Escape') {
      if (S.blastArmed) toggleBlast();
      else pauseGame(!S.paused);
    }
  });

  document.addEventListener('visibilitychange', function () {
    if (document.hidden && S.inBattle && !S.over) pauseGame(true);
  });

  // ---------------------------------------------------------------- wiring
  el('btnStory').addEventListener('click', function () {
    window.SFX.unlock(); window.SFX.click();
    renderStageGrid();
    showScreen('stageSelect');
  });
  el('btnEndless').addEventListener('click', function () {
    window.SFX.unlock(); window.SFX.click();
    openShop('endless', 1);
  });
  el('btnStageBack').addEventListener('click', function () { window.SFX.click(); showScreen('menu'); });
  el('btnShopBack').addEventListener('click', function () {
    window.SFX.click();
    if (S.mode === 'story') { renderStageGrid(); showScreen('stageSelect'); }
    else showScreen('menu');
  });
  el('btnStartStage').addEventListener('click', function () {
    window.SFX.click();
    startBattle(S.mode, S.mode === 'story' ? S.stage : 1);
  });
  el('btnPause').addEventListener('click', function () { pauseGame(true); });
  el('btnResume').addEventListener('click', function () { pauseGame(false); });
  el('btnRestart').addEventListener('click', function () {
    window.SFX.click();
    startBattle(S.mode, S.mode === 'story' ? S.stage : 1);
  });
  el('btnQuit').addEventListener('click', function () { window.SFX.click(); quitToMenu(); });
  el('btnResultNext').addEventListener('click', function () {
    window.SFX.click();
    openShop('story', Math.min(20, S.stage + 1));
  });
  el('btnResultRetry').addEventListener('click', function () {
    window.SFX.click();
    startBattle(S.mode, S.mode === 'story' ? S.stage : 1);
  });
  el('btnResultMenu').addEventListener('click', function () { window.SFX.click(); quitToMenu(); });
  el('btnMute').addEventListener('click', function () {
    save.muted = !save.muted;
    window.SFX.setMuted(save.muted);
    persist();
    el('btnMute').innerHTML = save.muted ? '&#x1F507;' : '&#x1F50A;';
    window.SFX.click();
  });
  el('toolSlow').addEventListener('click', function () { window.SFX.unlock(); useSlow(); });
  el('toolBlast').addEventListener('click', function () { window.SFX.unlock(); toggleBlast(); });
  el('toolRainbow').addEventListener('click', function () { window.SFX.unlock(); useRainbow(); });
  el('btnReinf').addEventListener('click', function () { window.SFX.unlock(); useReinforcement(); });
  document.querySelectorAll('.lang').forEach(function (b) {
    b.addEventListener('click', function () { setLanguage(b.getAttribute('data-lang')); });
  });
  // unlock audio on first interaction anywhere
  document.addEventListener('pointerdown', function unlockOnce() {
    window.SFX.unlock();
    document.removeEventListener('pointerdown', unlockOnce);
  });

  // ---------------------------------------------------------------- main loop
  var last = 0;
  function loop(ts) {
    var dt = Math.min(0.05, (ts - last) / 1000 || 0);
    last = ts;
    if (S.inBattle && !S.paused && !S.over) {
      update(dt);
    } else {
      S.time += dt; // keep animations alive on menus
    }
    render();
    if (S.inBattle) {
      updateHUD();
      updateToolButtons();
    }
    requestAnimationFrame(loop);
  }

  // ---------------------------------------------------------------- init
  applyLang();
  showScreen('menu');
  renderBest();
  requestAnimationFrame(loop);

  // debug / test handle
  window.ECD = { S: S, save: save, startBattle: startBattle };
})();
