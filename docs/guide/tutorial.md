# Tutorial: your first concert

A step-by-step walk through a whole show with VenueSound 1.0.x: from installing the mod to a singer
on a wireless mic with her own monitor, and the mix on your iPad. It takes about 20 minutes. Every
step names the page with the details. 中文版：[教程：你的第一场演出](tutorial.zh-CN.md)。

![The VS-12 console in game](../images/console.jpg)

## 1. Install

1. Install **Fabric Loader** for Minecraft **1.20.1** or **1.21.1**.
2. Put **Fabric API**, **Simple Voice Chat** and the **VenueSound** jar for your Minecraft version
   in `mods/` (on a server: on the server and every player).
3. Start the game, press **V** once and set your microphone in Simple Voice Chat.
4. Make a **creative** world with a flat stage area and open the **VenueSound** creative tab.

## 2. Place the devices

Put these on the stage, speakers facing the audience:

- a **Mixing Console VS-12** (3×2 free blocks in front of and to your right)
- a **Power Amplifier** (its sockets are on the back)
- two **PA Speaker Cabinets**, one each side of the stage
- a **Wireless Receiver**

![An amplifier's back panel](../images/amplifier-back.jpg)

Details: [Devices](devices.md), [Every item and block](items.md).

## 3. Cable them

Take an **Audio Cable**. Right-click a socket to plug in one end, walk, right-click a socket on the
other device. Hold a plugged-in cable to see it run to your hand.

| From | To |
|---|---|
| Console **MAIN L** | Amplifier **IN A** |
| Console **MAIN R** | Amplifier **IN B** |
| Amplifier **OUT 1** | Left speaker **INPUT** (its back) |
| Amplifier **OUT 3** | Right speaker **INPUT** |
| Receiver **OUT** (back) | Console **IN 1** (rear side, facing the stage) |

![Cables and connectors](../images/cables.jpg)

Switch the amplifier on (its power rocker). If a cable is refused, the connectors don't match: use
an adapter. More in [Cabling](cabling.md); a mistake is easy to undo, see "Dragging, unplugging
and coiling up" there. In **creative mode a coiled-up cable gives no item back** (one item lays
any number of cables); only in survival does coiling return the item.

## 4. Sound check

1. Take a **Wireless Microphone**. Right-click it to set its channel to the receiver's channel
   (shown on the receiver's display; click the display or **−/+** to change).
2. On the console, push fader **1** and the two red **L/R** master faders up.
3. Hold the mic and talk. The MAIN meters move and your voice comes out of the speakers.
4. If the channel's red **PEAK** light keeps flashing, turn its **GAIN** down. Use the **HI / MID /
   LO** knobs to shape the sound.

![The console HUD while talking](../images/console-hud.jpg)

Nothing? Check the amplifier is on, the channel numbers match and fader 1 and MAIN are up. See
[Troubleshooting](troubleshooting.md) and [The mixing console](console.md).

## 5. A wireless mic for the singer

Give the singer the mic and walk away: the receiver picks it up within 1024 blocks. To mute it
between songs, **sneak + right-click** the mic. A second singer needs a second **receiver** on
another channel, cabled to **IN 2**, and a mic set to that channel. Headset and lavalier mics are
worn (right-click) so the singer's hands stay free.

![Wireless gear](../images/receiver.jpg)

## 6. Monitors

The singer wants to hear herself. A monitor plays an **AUX** mix, separate from the audience's.

1. Place a **Floor Wedge Monitor** facing the singer.
2. Cable console **AUX 1** to an amplifier input, and an amplifier output to the wedge's **INPUT**
   with a speaker cable.
3. Turn channel 1's **AUX 1** knob up and raise the **AUX 1** master fader.

For a private mix use an **In-Ear Monitor Transmitter** instead: cable AUX 1 into it, choose its
channel with **−/+**, and give the singer an **In-Ear Monitor Earpiece** on the same channel.
Details: [Monitoring and intercom](monitoring.md).

## 7. Remote control with OSC and the iPad

Mix from the audience, like a real front-of-house engineer.

1. Download `venuesound-remote.jar` from the [releases page](https://github.com/TonyD365/venue-sound/releases/latest)
   and run `java -jar venuesound-remote.jar` on the computer that runs the game.
2. Open the address it shows (like `http://192.168.1.20:9001/?key=…`) in Safari on the iPad, on the
   same Wi-Fi.
3. In the game, **right-click any control on the console** you want to run.
4. Drag the faders on the iPad: the console in the game follows, and the other way round.

Settings, TouchOSC and the address list are in [OSC remote control](osc.md).

## Where next

[Signal chain](signal-chain.md) explains how sound travels, [Cabling](cabling.md) covers snakes,
stage boxes and clips, and the [Workbench](workbench.md) lets you build a system without Minecraft.
