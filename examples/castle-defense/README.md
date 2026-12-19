# Castle Arrow Defense (ဧကရာဇ် ကွိုင် ကာကွယ်)

An original, dependency-free browser implementation of the portrait puzzle-defense
gameplay popularized by mobile titles such as *DefenseXE*: every hero has a
direction, every enemy has a color — tap the right hero at the right moment to
keep the castle standing.

All code, art (drawn with Canvas shapes), and audio (WebAudio synth) here is
original; no assets from any existing game are used.

## Run

```bash
node serve.mjs        # serves on http://0.0.0.0:5173
```

Then open the URL (or the live preview). No build step, no npm install.

## How to play

- **Tap a hero** to send them charging along their dashed arrow route.
- A hero **kills enemies of the same color** on contact; other colors only take
  1 chip damage. Choose the right hero for the lane that is under threat.
- Enemies that reach the castle damage it. Castle HP reaching zero ends the run.
- **Tools** (limited uses per battle):
  - ❄ **Slow Field** — slows every enemy for 6s.
  - 💥 **Blast Scroll** — tap the field to place a 6-damage explosion.
  - 🌈 **Rainbow Strike** — 3 damage to all enemies, regardless of color.
- **Reinforcement meter** fills as you score kills; when full, tap it to reset
  all hero cooldowns and strike every enemy.
- Keyboard: `1/2/3` tools, `Space` reinforcement, `P`/`Esc` pause.

## Modes

- **Story Mode** — 20 stages with escalating waves, hazards (Swift Foes, Iron
  Hide, Swarm, Deadly Blows) and a boss every 5th stage. Earn up to 3 stars per
  stage based on remaining castle HP.
- **Endless Dungeon** — procedurally scaled floors; a boss every 5th floor.
  Best floor and score are saved locally.

Between battles, spend gold on permanent upgrades: Castle Plating, Hero
Training, Swift Boots, and Tool Pouch. Progress, gold, upgrades, best scores,
language, and mute state persist in `localStorage`.

## Languages

English, 中文, and မြန်မာ (Burmese) — switchable from the main menu or the
pause menu. The initial language follows the browser setting.

## Files

```
index.html      markup for canvas + HUD + menus
css/style.css   UI styling (420x740 logical space, auto-scaled)
js/i18n.js      string tables (en / zh / my)
js/audio.js     tiny WebAudio sound synth
js/main.js      game engine: waves, heroes, enemies, tools, rendering
serve.mjs       zero-dependency static file server
```
