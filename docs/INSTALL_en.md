**English** · [简体中文](INSTALL.md)

# MC Computer 0.1.0 — Installation Guide

Turn the block-sized monitors in Minecraft 26.3 into a real desktop for your VMware virtual machine: the
keyboard and mouse can drive that VM directly.

## Files

- `mccomputer-0.1.0.jar` — this mod
- `fabric-api-0.165.0+26.3.jar` — Fabric API (required)

## Installation

1. Install **Fabric Loader 0.20.1** for Minecraft **26.3** (the official Fabric installer, or the Fabric
   option in your launcher).
2. Copy both jars above into `.minecraft/mods/` (usually `%APPDATA%\.minecraft\mods` in the launcher).
3. Start the game.

## Prerequisites (important)

The mod does not create a virtual machine; it is only a "monitor + keyboard/mouse" channel to a VNC server
that is already running:

1. Open VMware Workstation and start your VM (the folder holding your `.vmx`, e.g. `D:\VM\Win10\Win10.vmx`).
2. With the VM **powered off**, edit the `.vmx` file and add three lines:
   ```
   RemoteDisplay.vnc.enabled = "TRUE"
   RemoteDisplay.vnc.port = "5910"
   RemoteDisplay.vnc.key = ""
   ```
   (Back it up first; if the path contains Chinese characters the file must be saved as GBK / code page 936,
   otherwise VMware will not read it.)
3. After booting, confirm `netstat -ano | findstr 5910` shows a listener.

## Usage

1. Find an open area, place a **monitor** (right-click to rotate it) and a **computer case**, then fit the case
   with the five parts (motherboard, CPU, RAM, GPU, disk).
2. Power the case once the parts are in: **a generator within 8 blocks can feed the case directly** (no outlet
   needed); at longer range use an **outlet** (within 3 blocks of the case) that draws from the generator
   (within 8 blocks) — the outlet is just a relay that carries power farther. The generator only burns while
   it has fuel.
3. Sneak + right-click a monitor with an empty hand: it binds to the nearest assembled computer within 16
   blocks and the chat reports the result; click it again to unbind. Binding only works through this path
   (the case UI has just the five part slots).
4. Right-click a monitor (or press `K` while looking at it) to open the screen: only a monitor that is
   **powered and actually driving a computer** hands you a picture; otherwise a line above the chat hotbar
   explains whether it is unpowered, has no signal, or has no computer. Once the picture appears the mouse is
   **captured** (relative movement, the cursor no longer leaves the window).
   - `TAB`: toggle between "mouse locked" and "mouse released" (once released you can click the game UI).
   - `ESC`: close the screen.
5. Tiling: place monitors next to each other (same facing), up to 4 wide × 3 high; the picture automatically
   spans the blocks into one big screen.

## Parts and power draw

The case has five slots (CPU / RAM / GPU / motherboard / disk), one part each; the computer counts as
assembled once all five are fitted. Every slot has a basic and an **advanced** version, and advanced parts
**have no recipe — they can only be bought with dollars on the order tablet** (48 / 40 / 56 / 44 / 32 dollars).

The only thing advanced parts do is **save power, i.e. save coal**: the draw of a computer per tick = 0.10
fixed overhead + the weight of each of the five parts; all basic sums to 1.00, all advanced to 0.40.

| Part | Basic draw | Advanced draw | Saved by advanced |
|---|---|---|---|
| CPU | 0.25 | 0.08 | 17% |
| RAM | 0.15 | 0.05 | 10% |
| GPU | 0.30 | 0.10 | 20% |
| Motherboard | 0.10 | 0.05 | 5% |
| Disk | 0.10 | 0.02 | 8% |

- The percentages are per-part savings relative to "all basic = 100%"; swapping in an advanced part changes
  nothing on screen (frame rate, resolution and connection lifetime are identical for every computer).
- With power connected, Jade adds a `Power draw: x.xx (basic 1.00)` line to the case — this computer's current
  total draw; `Load` in the generator's info panel is the sum over all computers around it.
- One coal burns for 900 s × the current load, so a fully advanced computer gets 2250 s out of a single coal.

### Generator fuel

Like a furnace, the generator **burns anything that burns** (burn times come straight from the vanilla
`cooking_fuel` data, modded fuels included), converted to this mod's fuel ticks as "vanilla burn time × 11.25",
so one coal is exactly 900 s:

| Fuel | Vanilla furnace | This mod (1.00 load) |
|---|---|---|
| Coal / charcoal | 1600 tick | 900 s |
| Coal block | 16000 tick | 9000 s |
| Wooden planks / logs / crafting table | 300 tick | 168 s |
| Stick | 100 tick | 56 s |
| Bamboo | 50 tick | 28 s |
| Blaze rod | 2400 tick | 1350 s |
| Dried kelp block | 4001 tick | 2250 s |
| Lava bucket | 20000 tick | 11250 s (leaves an empty bucket) |

- Leftover fuel is not wasted: the remainder stays in the generator and Jade's `Fuel` line shows the seconds left.
- A single generator holds at most 360000 fuel ticks (about 20 coal, or one lava bucket); adding more when full is wasted.
- With advanced parts bringing the load down to 0.40, the same lava bucket runs for 4.7 hours.

## Where dollars come from

Dollars (`mccomputer:dollar`) are the currency for buying parts, and there are two sources:

**1. Trading with librarians** (lectern + villager = librarian). Every level has a chance to unlock
"emerald → dollars":

| Librarian level | Cost | Get | Trade limit | XP |
|---|---|---|---|---|
| 1 | 1 emerald | 3 dollars | 16 | 2 |
| 2 | 2 emeralds | 7 dollars | 12 | 5 |
| 3 | 3 emeralds | 11 dollars | 12 | 10 |
| 4 | 4 emeralds | 15 dollars | 8 | 15 |
| 5 | 8 emeralds | 32 dollars | 6 | 20 |

- These trades are **probabilistic**: vanilla picks 2 offers per level from that level's pool, and the mod's 5
  offers sit in the same pool, so not every librarian has them; roll a few, or level one up, and you will
  usually hit them.
- Restock by letting the librarian work at its lectern (it restocks twice a day).
- Trades are data driven (`data/mccomputer/villager_trade/librarian/level_N/*.json`), so adding other
  professions or other price lists is just another file in a datapack — no code changes.

**2. Loot chests**: village chests 1–3 dollars, other structure chests 3–8 dollars.

## 3×3 big monitor

- Recipe: eight normal monitors in a ring + one iron ingot in the middle (8 monitors + 1 iron ingot).
- One placement in hand occupies 3 blocks wide × 3 high (laid out upward from the clicked block as the bottom
  row's centre). If it does not fit, the terrain is not damaged; the item is returned.
- The nine blocks share one 3×3 picture, each rendering a 1/9 slice, with no seams.
- Breaking **any one block** removes the whole group and drops one "big monitor" item.
- Opening works like a normal monitor: right-click any block, or press `K` while looking at it; all nine
  blocks resolve to the master block, so whichever block you open it from you get the same screen and the same
  computer. The mouse is **relatively locked** here too; TAB releases it and ESC closes the screen.

## Advancements

Press `L` in game to open advancements: besides the vanilla tabs there is an extra tab with a **monitor** icon,
holding 8 advancements:

| Advancement | How to get | Type |
|---|---|---|
| Screen lights up | Obtain your first monitor | Normal (tab root) |
| Five-piece set | Put CPU, RAM, GPU, motherboard and disk into the same case | Normal |
| Power connected | Get a computer running on a burning generator | Goal |
| Picture! | Make a monitor show the VM picture for the first time | Goal |
| Stitch it up | Tile at least a 2×2 monitor group into one picture | Normal |
| Big screen | Place a 3×3 big monitor | Goal |
| Order in | Order a part from the shop with the tablet | Normal |
| Foreign currency | Trade emeralds with a librarian for dollars | Normal |

- Apart from "Foreign currency" (vanilla villager_trade trigger) and "Screen lights up" (vanilla inventory
  check), the other six are granted directly by the mod when their event happens (assembly complete, first
  power, first light-up, tiling formed, 3×3 placed, tablet order) — no polling.
- Chinese and English are both present: `assets/mccomputer/lang/zh_cn.json` was added this build and currently
  holds only these 16 advancement keys; other item names still fall back to en_us until a full localization.

## Tunables (JVM flags)

| Flag | Default | Description |
|---|---|---|
| `-Dmccomputer.host` | `127.0.0.1` | VNC host |
| `-Dmccomputer.port` | `5910` | VNC port |
| `-Dmccomputer.sensitivity` | `1.0` | Mouse sensitivity inside the screen (relative mode, higher = faster) |
| `-Dmccomputer.letterbox` | `false` | With `true` the picture keeps its aspect ratio, centred with black bars; by default it stretches to fill the panel |
| `-Dmccomputer.autoscreen` | off | With `true` the screen opens automatically on joining (debug) |

## Current limitations

- Raw encoding only; fine on loopback, not suitable for remote use.
- Monitors only respect positions "on blocks": they still render while occluded or flooded, but there is no
  occlusion culling.
- The VMware VNC password is empty (`RemoteDisplay.vnc.key = ""`), so only use this on loopback; do not expose
  port 5910 to a LAN.
- With several monitors open in one client, each opens its own VNC connection (usually fine for the VM, but
  heavy on bandwidth).

## 0.1.0 (2026-12-04) this build (advancements)

- File: mccomputer-0.1.0.jar, 253,651 bytes.
- New **advancements**: a dedicated monitor tab with 8 advancements (see the "Advancements" table above),
  fully bilingual. Apart from "Foreign currency" (vanilla `villager_trade`) and "Screen lights up" (vanilla
  `inventory_changed`), the other six are granted by the mod directly at the event.
- New Chinese language file `assets/mccomputer/lang/zh_cn.json` (currently covers only advancement titles and
  descriptions; other keys fall back to English).
- New self-test `-Pmccomputer.advtest=true`: loads and grants every advancement, screenshots
  `run/screenshots/advtest-tree.png`, then quits.
- SHA256: B55584B3AA476E6A7B87639CA495D7859C5740534CE480AFF4F1BB93D704D6A5

## 0.1.0 (2026-12-04) previous build (input layer rewrite + 3x3 by K)

- File: mccomputer-0.1.0.jar, 241,183 bytes.
- New RemoteScreen: the fullscreen and in-world control windows now share **one input implementation** —
  InputConstants.grabMouse enables SDL relative pointer mode, SDL_GetRelativeMouseState gives dx/dy each frame
  (scaled by -Dmccomputer.sensitivity, accumulated into the virtual cursor and clamped to the picture), keys are
  polled through SDL_GetMouseState into an RFB mask, TAB toggles capture/release, and ESC closes the screen and
  replays every key-up.
- Fixed "3x3 big screen does nothing on K": the control window's block check only accepted a normal monitor, so
  BigMonitorBlock was treated as not-a-monitor and the screen closed immediately; both block types are accepted
  now, and opening from any slave block resolves to the master block — binding and signal are computed on the
  master only.
- Fixed "normal monitor opens on K but the mouse is not locked": the in-world control window for normal monitors
  used to be absolute-positioned; it now uses the same relative lock and also shows mouse captured / mouse
  absolute plus the virtual cursor coordinates so you can confirm the mode.
- 3x3 placement is more robust: the block that does not fit is named in the log; the test scaffolding clears the
  nine blocks to air first and then goes through the real item placement path.
- SHA256: 847C569BE55F1765808B70946AC3EC771A490F2B889604EE48C0D029C66BFA65

## 0.1.0 (2026-12-04) previous build (villager trades)

- File: `mccomputer-0.1.0.jar`, 239,692 bytes.
- New: **dollars can be exchanged with librarians.** One data-driven `emerald → dollars` trade per level
  (1→3, 2→7, 3→11, 4→15, 8→32), mixed into the vanilla offer pool; the self-test log confirms all 5 trades are
  registered and queryable in every level's pool (`contains mccomputer=true`).
- Note: a pure data addition — no new block/item IDs, no recipe changes, save compatible.
- SHA256: `435B919B4A10DA6E8745F4E9866FFA20FB5A3E81861815ACF28B7A14F9F7CA18`

## 0.1.0 (2026-12-04) previous build (power + 3x3 fixes)

- File: `mccomputer-0.1.0.jar`, 231,163 bytes.
- Fixed: **the 3×3 big monitor vanished as soon as it was placed.** The placement check counted the block just
  placed, so it always decided there was not enough room and returned the item; the check now skips its own
  block and works on any terrain (self-test log: `placed big monitor via item ... (present 9/9)`).
- Fixed: **the generator went out on the next tick after lighting, and `Load` stayed 0.00.** The old power chain
  was generator → outlet → case → load → generator, a loop in which nobody would start; the load now only asks
  "is there an assembled case within 8 blocks of the generator", and **a generator within 8 blocks can power
  the case directly**, so the outlet degrades to an optional relay that carries power farther and the chain no
  longer deadlocks.
- Fixed: **an unpowered monitor could still open the VM with `K`.** `K` and right-click now both only accept a
  monitor in `SIGNAL_LIVE` (a powered computer driving it); a black screen now says "unpowered / no signal / no
  computer", which makes the wiring actually matter.
- Note: no blocks or items added or removed, no recipe changes, save compatible.
- SHA256: `2CBB89F57164BEBF77955D7F0DAEB9DE456DB8A2BB717BA44D10361B829245DA`

## 0.1.0 (2026-12-04) previous build (fuel)

- File: `mccomputer-0.1.0.jar`, 230,893 bytes.
- Changed: **the generator accepts every vanilla fuel.** It used to take only coal / charcoal / coal blocks /
  lava buckets / blaze rods; now it reads the vanilla burn data directly, so planks, logs, sticks, bamboo,
  dried kelp blocks and any modded `cooking_fuel` burn too, all converted as "vanilla burn time × 11.25"; one
  coal is still 900 s.
- Also fixed: inserting fuel used to show `Fuel added: Air` in chat (the name was taken after the item was
  consumed); it now shows the right fuel name plus how many seconds were added.
- Note: no blocks or items added or removed this build, save compatible — saves from the previous build open
  in either direction.
- SHA256: `7BE83D00B12FC593336A8DD56BB6152D5BA06227D46EEEF18B56576F662D7324`

## 0.1.0 (2026-12-04) previous build (advanced parts = power saving)

- File: `mccomputer-0.1.0.jar`, 229,205 bytes.
- Changed: advanced parts (CPU / RAM / GPU / motherboard / disk) now uniformly mean **power saving only** —
  they are high-efficiency versions of the same part, cheaper to run and changing nothing on screen. The item
  tooltips' old promises ("60fps / native resolution / keeps the session alive for 2 minutes") **have been
  removed** (the `applyProfile` behind them was never called — dead code, now gone), and the advanced GPU no
  longer claims to push tiling to 6×4; tiling is 4×3 for every computer.
- New: Jade's case panel gains a `Power draw: x.xx (basic 1.00)` line, showing how power-hungry this computer
  really is.
- SHA256: `12CA29B76E393570833EE59BDE360F88DDCD66B00BF229AAEB6559499F9342AD`

## 0.1.0 (2026-12-03) previous build

- File: `mccomputer-0.1.0.jar`, 229,238 bytes.
- Fixed: the monitor picture now **fills the panel exactly** (the texture covers 0..1, with no inset border or
  1px floating white edge).
- New: monitor model **neck + base**. A single monitor uses the model with a stand; when tiled it switches to a
  bare panel automatically.
- New: **3×3 big monitor**. One placement occupies 3×3 blocks, master/slave blocks link the computer, each block
  renders a 1/9 slice; breaking any block removes the whole group and drops one item.
- Rewritten: the screen input layer uses **relative mouse mode** — `InputConstants.grabMouse` locks the pointer,
  SDL_GetRelativeMouseState reads deltas every frame and SDL_GetMouseState polls keys, `TAB` toggles the lock,
  `ESC` closes the screen, and closing replays every "up" event so no key sticks.
- Dependencies: MC 26.3, Fabric Loader 0.20.1, Fabric API 0.165.0+26.3, Java 25.
- SHA256: `EE957F5AD9B5F1418C3B382923A68E98027A38E7ABAB4F37EFE1D0778615D16F`
