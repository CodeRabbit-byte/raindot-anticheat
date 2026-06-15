# Rain Anticheat

A **client-side observer anticheat** for Minecraft **Forge/Feather 1.8.9**. It runs on your own
client and flags *other* players' cheats from what you can see, via chat alerts, an optional screen
flash, and red markers in the tab list.

> Credits: https://github.com/femboytatp/meowtils — https://github.com/kireikosasha/MX-Project
>
> Originally AI-assisted (Claude Fable 5). Killaura may still false-flag; the detections favor fewer
> false positives over catching everything. Improve it however you like.

Compatible with FORGE/FEATHER only. Other launchers are untested.

## Detections

| Check | What it looks for |
|-------|-------------------|
| **Killaura** | Silent/snap aim, robotic rotations, lock-on tracking, movement-fix desync, eating mid-swing |
| **AutoBlock** | A sword block held *unbroken* across multiple distinct attacks |
| **LegitScaffold** | Robotic crouch-bridge rhythm, or backward bridging on a near-fixed placement cadence |
| **NoSlow** | Sprinting while using an item (vanilla cancels sprint) |
| **Speed** | Ground speed sustained past a vanilla sprint (conservative; calibration-pending) |
| **Fly** | Hovering in air with no vertical motion longer than a jump/fall arc allows |

Each can be toggled in the GUI (**Alerts** tab) or in the config file.

## Controls

- **Right Shift** — open the ClickGUI (rebindable in vanilla Controls → "Rain")
- **Backslash `\`** — clear all anticheat marks (manual unmark for false positives)

Marks also **decay automatically**: a flagged player whose violations stop is un-marked after
`markDecayTicks` (default 600 ticks ≈ 30s) and becomes checkable again.

## Build

One-time setup downloads the compile dependencies (vanilla 1.8.9, Forge, MCP mappings, LWJGL, JUnit)
and remaps the jars to Searge names so no ForgeGradle/reobf step is needed.

**Windows (PowerShell):**
```
powershell -ExecutionPolicy Bypass -File setup.ps1
powershell -ExecutionPolicy Bypass -File build.ps1
```

**Linux/macOS (bash, needs curl/unzip/python3/JDK):**
```
bash setup.sh
bash build.sh
```

The jar lands at `build/dist/rain AC.jar` — drop it into a Forge 1.8.9 profile's `mods/` folder.

## Tests

Pure aim/scaffold math and the rotation heuristic are unit-tested with no Minecraft on the classpath:
```
powershell -ExecutionPolicy Bypass -File test.ps1     # Windows
bash test.sh                                          # Linux/macOS
```

## Calibration (record / replay)

Detection thresholds can be tuned against real captures instead of by feel:

1. Set `recordSamples=true` in `.minecraft/config/rain.properties` (Killaura must be enabled — the
   recorder rides its tick path). Play; per-tick rotation/movement/target data is written to
   `.minecraft/config/rain-recordings/rec-<timestamp>.txt`.
2. Replay it offline (rotation-heuristic + movement-residual + inside-error summary per player):
   ```
   java -cp build/classes first.rain.anticheat.util.calibration.ReplayHarness [recording.txt]
   ```
   With no argument it replays the newest recording.

## Config keys (`config/rain.properties`)

`detectAutoBlock`, `detectLegitScaffold`, `detectKillaura`, `detectNoSlow`, `detectSpeed`,
`detectFly`, `debugMessages`, `recordSamples`, `markDecayEnabled`, `markDecayTicks`, plus the
flash/nametag appearance keys. All are also editable in the GUI except `recordSamples` (config-file
toggle — it's a developer/calibration feature).

## License

MIT — see [LICENSE](LICENSE). Confirm compatibility with the credited upstream projects before
redistributing.
