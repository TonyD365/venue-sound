# The mixing console

![Close-up of the console](../images/console-close.jpg)

## A channel strip (top to bottom)

| Control | Does |
|---|---|
| GAIN + PEAK LED | Input level; PEAK lights when the strip is driven hard |
| HI / MID / LOW | 3-band EQ, ±12 dB (8 kHz shelf, 1 kHz peak, 120 Hz shelf) |
| AUX 1 / AUX 2 (VS-24: AUX 1–8) | Sends to the AUX outputs (monitors), before the fader |
| EFX | Send to the effects unit (echo) |
| PAN | Between MAIN L and MAIN R |
| MUTE / PFL | Mute the strip / PFL light |
| Fader | Strip level; the gold mark, three quarters up as on a real console, is 0 dB (+6 dB at the top) |

## Master section

USB player (display, prev / play / stop / next) feeding ST1 · effects return and delay time ·
phones · level meters · AUX 1/2 masters (blue) · MAIN L/R (red).

## VS-24: eight AUX mixes and scenes

![The VS-24 scene screen and AUX masters](../images/vs24-scenes.jpg)

- **AUX 1–8**: each strip has eight small colour-coded send knobs in pairs (1/2, 3/4, 5/6, 7/8),
  with EFX and PAN side by side under them. The master section has an AUX master knob for each
  mix, and the rear has **AUX OUT 1–8**, so every performer can have their own wedge or in-ear
  mix. See [monitoring](monitoring.md).
- **Scene screen** (top right): a touch screen with eight scenes. Right-click a scene to pick it,
  then **STORE** saves every fader, gain, EQ, pan, mute, EFX and AUX send (and the masters) into
  it, and **RECALL** puts them all back at once. +48V and the phones level are not part of a
  scene, as on a real console. Scenes are saved with the console and every player sees them;
  `ACTIVE n` shows the scene last stored or recalled.

## Sockets (rear side)

All sockets are on the rear side, facing the stage, so cables don't hang in front of you: IN 1–8
(VS-24: 1–16) and the stereo inputs behind each strip; MAIN L, MAIN R, AUX 1, AUX 2 behind the
master section (VS-24: MAIN L, MAIN R and AUX 1–8 in two rows of five).

![The console's rear sockets](../images/console-rear.jpg)

## Using the controls

- **Faders**: hold right-click on the cap and move the crosshair, or scroll.
- **Knobs**: click the left half to turn down, right half to turn up, or scroll.
- **Buttons**: right-click.
- **+48V**: phantom power for condenser mics (gooseneck, choir), in the master section beside the
  USB player buttons. See [phantom power](cabling.md#phantom-power-48v).
- **Readout**: point the crosshair at any knob or fader to see its name and value below the
  crosshair, for example `CH 6  FADER  +0.0 dB`, `CH 2  HI  +4 dB` or `CH 3  PAN  L 40`. It works on
  the amplifier, the processors and the speakers' coverage knob too.

## Remote control

The console can be run from a tablet app or any OSC software: see [OSC remote control](osc.md).

## Meters and PEAK LEDs

The two LED columns in the master section are the MAIN L and MAIN R output meters. They follow
the sound actually leaving the console, live: the first green LED lights at -42 dBFS, each
next one 6 dB higher, and the red top LED at -3 dBFS, close to clipping. They jump up at once and
fall back at about 20 dB per second.

Each strip's red **PEAK** LED lights for half a second when that channel's signal, after GAIN and
EQ, gets within about 1 dB of full scale. If it keeps lighting, turn that channel's GAIN down.

The meters are sent to players within 48 blocks of the console.
