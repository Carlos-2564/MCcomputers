<div align="center">

# MC Computer

Put a live computer desktop on a block in your Minecraft world.

<a href="README.md"><img alt="English" src="https://img.shields.io/badge/Language-English-2f81f7?style=flat-square"></a>
<a href="README_zh.md"><img alt="简体中文" src="https://img.shields.io/badge/Language-%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-e63946?style=flat-square"></a>

</div>

> Download: https://github.com/Carlos-2564/MCcomputers/releases

**Put a real computer screen in your Minecraft world.** A Fabric mod that renders a live VNC desktop (a
VM on your own machine, a NAS, anything speaking RFB) onto block-sized monitors — and lets you drive that
desktop with your normal mouse and keyboard while standing in the game.

A real Windows desktop, on a block, controlled from inside Minecraft:

![Control screen](docs/images/control-screen.png)

---

## What it does

Place a monitor in your Minecraft world that shows a **real computer's screen**; right-click it and you can
operate that virtual machine with mouse and keyboard. The picture is pulled over VNC (the RFB protocol), so
what you see is a genuine operating system, not a texture.

```
Minecraft client (Fabric)                     your LAN / this machine
┌────────────────────────────┐   RFB over TCP   ┌──────────────────────┐
│ block monitor (BE + render)│ ◄──────────────► │ VNC server           │
│ control window (rel. mouse)│  raw, 640×360    │ (VMware / TightVNC…) │
└────────────────────────────┘                  └──────────────────────┘
```

- Monitors are **blocks in the world**, not a fullscreen overlay: you can tile them, hang them on a wall,
  look at them from the side, and build around them.
- A single monitor shows a 16:9 picture and **fills the panel exactly**; adjacent monitors automatically
  tile into one larger screen (up to 4 blocks wide × 3 high), each block rendering one slice of the frame
  with the seams aligned.
- There is also a standalone **3×3 big monitor**: one placement occupies 3×3 blocks, the nine blocks share
  one picture (each renders a 1/9 slice), and breaking any part removes the whole set and drops a single item.
- A single monitor uses a model with a **neck and stand**; once tiles are assembled it switches to a bare
  panel automatically.

## Gameplay at a glance

| Feature | Description |
|---|---|
| Assembling a computer | Put a CPU, RAM, GPU, motherboard and disk into the case; with all five fitted, the computer counts as "assembled" |
| Power | A generator (burns **any vanilla flammable item**, burn time derived from the vanilla furnace) powers the case within 8 blocks; the outlet only exists to carry power farther |
| Binding a monitor | Sneak + right-click a monitor with an empty hand to bind it to the nearest assembled computer within 16 blocks; click again to unbind |
| Opening the screen | Right-click a monitor, or look at it and press `K`. Only a monitor **actually driving a computer** will open; a black panel tells you why it did not |
| Mouse and keyboard | Once the screen is open the mouse enters **relative lock** (captured like the vanilla camera) and keystrokes go straight into the VM; `TAB` releases the mouse, `ESC` closes the screen, and every key-up is replayed on close |
| Parts and power draw | The five parts each carry a weight: all basic = 1.00, all advanced = 0.40; the only thing an advanced part does is **save power** (2.5× the runtime from the same fuel) |
| Shop | Hold the tablet and right-click to open the shop, order parts with **dollars**, and a drone delivers them; dollars come from mining drops, loot chests, and trading emeralds with a **librarian** |
| Advancements | 8 advancements (get a monitor, fit all five parts, power it, see a picture, tile a screen, place the 3×3, order, exchange dollars), in their own monitor tab |
| Decoration | Keyboard, mouse and cable blocks (purely decorative for now) |

## Requirements

- Minecraft **26.3** + Fabric Loader **0.20.1** + Fabric API **0.165.0+26.3** + **Java 25**
- A machine serving VNC (default `127.0.0.1:5910`). With VMware, add three lines to the `.vmx`:

```ini
RemoteDisplay.vnc.enabled = "TRUE"
RemoteDisplay.vnc.port    = "5910"
RemoteDisplay.vnc.key     = ""
```

> An empty VNC password means anyone who can reach port 5910 can watch and control that virtual machine.
> **Only do this on loopback or a trusted network.**

## Installation

1. Install Fabric Loader 0.20.1 (for MC 26.3).
2. Drop `mccomputer-0.1.0.jar` and `fabric-api-0.165.0+26.3.jar` into `mods/`.
3. Launch the game and press `L` to confirm the mod loaded (an extra advancement tab appears), or `/give`
   yourself the blocks.

Detailed steps, recipes and troubleshooting: [docs/INSTALL_en.md](docs/INSTALL_en.md).

## Tunables

All are JVM flags (add them to the "JVM arguments" field of your launcher):

| Flag | Default | Description |
|---|---|---|
| `-Dmccomputer.host` | `127.0.0.1` | VNC host |
| `-Dmccomputer.port` | `5910` | VNC port |
| `-Dmccomputer.sensitivity` | `1.0` | Mouse sensitivity while the screen is open (relative mode, higher = faster) |
| `-Dmccomputer.letterbox` | `false` | With `true` the picture is letterboxed and centred instead of stretched to fill the panel |
| `-Dmccomputer.autoscreen` | off | With `true` the screen opens automatically when joining a world (for debugging) |

## Building from source

You need **JDK 25** (this project is developed on JetBrains Runtime 25).

```bash
git clone https://github.com/Carlos-2564/MCcomputers.git
cd MCcomputers
./gradlew build          # Windows: gradlew.bat build
# Output: build/libs/mccomputer-0.1.0.jar
```

- The Jade / JEI compatibility code is optional: only when `jade-26.3.5.jar` and `jei-31.24.0.132.jar` are
  present in `libs/` are those two classes compiled. The build works without them (you just lose the info
  line and the JEI page).
- Development client: `./gradlew runClient`. The repository ships a set of self-test switches, enabled with
  `-Pmccomputer.<name>=true`; for example `-Pmccomputer.bigtest=true -Pmccomputer.world=<save folder name>`
  sets up the 3×3 scene, takes a screenshot and quits.

## Project layout

```
src/main/java/dev/mcterm/
├── block/       blocks and block entities (monitor, 3×3 big monitor, case, generator, outlet…)
├── client/      renderers, control/fullscreen windows (RemoteScreen input layer), self-test scaffolding
├── compat/      optional Jade / JEI compatibility
├── entity/      delivery drone entity
├── item/        computer parts and the shop tablet
├── menu/        case menu (the five part slots)
├── mixin/       mouse-handler mixin that keeps the screen capture clean
├── power/       power grid
├── progress/    advancement granting
├── registry/    registry entries and the creative tab
├── rfb/         RFB (VNC) client and framebuffer
├── shop/        tablet shop, dollars and drone delivery
└── world/       ore generation
src/main/resources/
├── assets/mccomputer/    models, textures, blockstates, lang (en_us / zh_cn)
└── data/mccomputer/      recipes, loot tables, ore generation, villager trades, advancements
tools/                     Python scripts that generate textures/models/datapack content
docs/                      installation guide and screenshots
```

## Screenshots

| Single monitor (with stand) | 2×2 tiled screen |
|---|---|
| ![Stand](docs/images/monitor-stand.png) | ![Wall](docs/images/monitor-wall.png) |

The advancement tab (a self-test screenshot; the toast in the bottom-right is a grant):

![Advancements](<img width="2560" height="1511" alt="2026-12-06_20 03 08" src="https://github.com/user-attachments/assets/e901e1e2-f840-4dc2-a659-7af6fcad4071" />
)

## Known limitations

- Only RFB's **raw encoding** is implemented: fine on loopback or a LAN, painful over the public internet.
- No VNC authentication (the password must be empty) — put it behind an SSH tunnel or a VPN if you expose it.
- No audio, clipboard, or multi-monitor (on the VNC side).
- The keyboard, mouse and cable blocks are decoration for now.
- The picture is stretched to the panel ratio (`-Dmccomputer.letterbox=true` switches to letterboxing).

## License

[MIT](LICENSE). Not an official Mojang or Fabric project.
