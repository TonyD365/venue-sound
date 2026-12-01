# Cabling

## Laying a cable

Cables are real lengths of rope with a plug head on each end. Every head is drawn as the real
connector: an XLR head is a silver barrel with a black boot, showing **pins** (male) or
**holes** (female); TRS heads show the jack shaft, Speakon heads a blue locking ring. The band
behind the barrel shows the state: **green** plugged in (or joined to another cable), **amber**
laid on a surface, **red** loose.

1. Right-click a **socket** with a cable item: the end that fits goes in. Or right-click **any
   block face** (floor, wall, ceiling, truss): that end lies there.
2. You now drag the other end. The rest of the cable starts as a coil at the first end and pays
   out as you walk.
3. Right-click a socket to plug the end in, a block face to lay it there, another cable's head to
   join them, or the air to let go (it falls where it is).

In creative mode one item lays any number of cables. In survival (and every other mode) **one
item makes exactly one cable**: the item is used up, and you get it back when you coil the cable
up. **Coiling a cable up in creative mode gives no item back**: only survival returns the item.

## Dragging, unplugging and coiling up

| Action | Does |
|---|---|
| Right-click a **head** (empty hand or any item) | Pulls it out (of a socket, a mic or another cable) and you drag it |
| Right-click **anywhere along the cable** | Grabs the cable at that point and you drag it |
| While dragging the middle, right-click a block face | Hangs the cable there, like a cable clip |
| **Sneak** + right-click a plugged-in cable | Untangles it: lays it out straight from the plug |
| **Sneak** + right-click again (or a loose cable) | Coils the whole cable up (the item comes back if one was used) |

## Rope physics

The server simulates every cable as a rope of fixed length (Verlet integration with segment
constraints) and every player sees the same cable, eased smoothly between updates.

- **Slack or coiled** cable lies still: pulling one end only moves the part near it, the far end
  stays put. A cable on the floor doesn't slide on its own.
- **Taut** cable passes the pull along its whole length, and drags a loose far end with it.
- "Taut" means the **straight line** between you and the plug is longer than the cable. Loops and
  knots on the floor never count: pulling straightens them out, and a rope caught round a block
  slides free.
- A cable really at full length with its far end **plugged in** (or laid on a surface) **resists**:
  you slow right down and a message says it's taut. Keep pulling for about two seconds (or yank
  hard: a teleport, a fall) and the plug pops out. It never locks you in place.
- Cables rest on blocks and on low obstacles, and go around walls rather than through them.

## Line Labels

A **Line Label** (paper + string, makes 4) marks a cable, like tape on a real XLR run.

- Hold it and right-click **any point** of a cable, type the text (up to 32 characters), pick the
  tag colour with the Colour button, press Enter. The label is a small strap round the cable with a
  flat tab, the text printed on both sides; it stays put and doesn't turn to face anyone. One item makes one label; a cable can carry as many labels as you like.
- **Sneak + right-click a label twice** to take it off. Outside creative it drops as an item.
  Coiling a cable up gives its labels back.
- Labels are saved with the world on the server and every player sees them.

<img src="../images/line-label.jpg" alt="A cable labelled VOX 1" width="480">

## Joining cables, extensions and adapters

A **male** end plugs into a **female** end of the **same connector** to make a longer cable: drag
a head and right-click the other cable's head (or right-click a head with a cable item in your
hand to put the new cable's matching end straight onto it). Signal, and phantom power, flow
through the whole chain as if it were one cable.

| Item | Ends | Length |
|---|---|---|
| XLR mic cable | XLR female → XLR male | 32 blocks |
| XLR extension | XLR female → XLR male | 8 blocks |
| Cable reel | XLR female → XLR male | 64 blocks |
| Audio cable | TRS plug → TRS plug | 24 blocks |
| TRS extension | TRS jack → TRS plug | 12 blocks |
| Speaker cable | Speakon → Speakon | 32 blocks |
| Multicore snake | Multipin female → multipin male | 48 blocks |
| Adapter XLR → TRS | XLR female → TRS plug | adapter |
| Adapter TRS → XLR | TRS jack → XLR male | adapter |
| XLR turnaround M-M / F-F | XLR male-male / female-female | adapter |
| Adapter Speakon → TRS, TRS → Speakon | Speakon ↔ TRS | adapter |
| Speakon coupler | Speakon ↔ Speakon (joins two speaker cables) | adapter |

The Audio, XLR and Speaker cables, the Multicore Snake and the Cable Reel also come at a **quarter of the length**
(6, 8, 8, 12 and 16 blocks): put the long one on its own in a crafting grid for four short ones.

<img src="../images/book-short-cables.jpg" alt="Long cables beside their quarter-length versions" width="480">

Sockets have genders too: XLR **outputs** (mics, receivers, stage box channels, console MAIN)
have male pins, so the cable's female end goes there; every input is female. TRS and Speakon
sockets take plugs. An adapter is a small rigid part: right-click a socket, a surface or a
cable's head with it to put it on. On a cable it stays in your hand, ready for the next socket.
Right-click a placed adapter to pick it up with its cables; sneak + right-click takes it off.

<img src="../images/book-adapter.jpg" alt="An adapter on the end of a microphone cable" width="480">

## Bundling cables into a snake (breakout)

The **Multicore snake** item also sleeves several cables of the **same type** (say, eight XLR mic
cables) into one thick snake, with a fan-out (breakout) at each end:

- Right-click a cable with the snake in your hand: the snake goes on round it.
- Right-click more cables of the same type with the same snake: each joins the bundle.
- Use the snake in the air to set how long the separate tails are at the head end (1, 2, 3, 4, 6
  or 8 blocks); sneak + use in the air sets the tails at the other end. The rest of each cable runs
  inside the snake.
- Sneak + right-click a bundled cable (or the snake) with the snake in your hand to unbundle: the
  cables lie loose again, each still plugged in as it was.

The bundle moves as one thick cable with its own rope physics (drag it by the middle); the tails
are ordinary cable that fans out to each plug. Every cable inside keeps its own signal path,
phantom power and plugs, exactly as if it were separate. Bundling doesn't use up the snake item.

<img src="../images/snake-bundle.jpg" alt="Three mic cables sleeved into one snake, fanning out at the stage" width="480">

## Wired condenser microphone

A handheld mic on a cable. Drag the **female** end of an XLR cable, hold the mic in your main hand
and right-click: the cable plugs into the mic. Plug the other end (directly, or through
extensions, stage boxes and outlets) into a console input and turn on that input's **+48V**.

While you carry the mic, everyone sees it in your hand, wherever you go, with its cable running
to where it's plugged in. Your voice goes down the cable the same way a wireless mic's does.
It's a condenser: without +48V on the console input it is silent, and phantom power only travels
over XLR, so a TRS adapter in the chain silences it. Drop the mic, or walk away from the cable
too hard, and the cable comes out.

## Older cables

Cables from worlds before 0.3.0 still work and are drawn as before; sneak + right-click their
socket with any cable item to unplug them.

## Connectors

Every socket has the connector real equipment has, and a cable only plugs into a socket that
takes its plug. Point the crosshair at a socket to see its name, connector and direction.

| Connector | What it carries | Looks like |
|---|---|---|
| **XLR** | Microphones and balanced line signal | Round, three pins |
| **TRS** (6.35 mm jack) | Line and instrument signal | Small round hole |
| **XLR/TRS combo** | Takes either plug; console and amplifier inputs | Three pins round a jack hole |
| **Speakon** | Speaker level: amplifier outputs and passive speakers only | Wide blue-grey ring |
| **Multipin** | All of a stage box's channels in one plug | Flat, a row of pins |

| Device | Sockets |
|---|---|
| Wireless receiver, stand mic, gooseneck mic, choir mic | OUT: XLR |
| Media deck, video capture | OUT: TRS |
| Stage box | CH 1-8 / 1-16: XLR; SNAKE: multipin |
| Console | IN 1-16: combo; stereo IN: TRS; MAIN L/R: XLR; AUX 1/2: TRS |
| Power amplifier | IN A/B: combo; OUT 1-4: Speakon |
| Graphic EQ, compressor, effects processor, crossover | IN: combo; OUT: XLR |
| DI box | IN: TRS (instrument); OUT: XLR |
| Every passive speaker (line array, PA cabinet, concert stack, wedge, subwoofer) | INPUT: Speakon |
| In-ear transmitter, intercom base station | INPUT / PGM IN: combo |
| Wall outlet | any plug (it is a patch plate) |

## Cable types

| Cable | Plug | Colour |
|---|---|---|
| Audio cable | TRS | Black |
| XLR mic cable | XLR | Dark blue |
| Speaker cable | Speakon | Orange |
| Multicore snake | Multipin; its fan-out goes into console inputs (or a wall outlet) | Thick black |
| Cable reel | XLR (a long XLR cable on a drum) | Yellow |

A cable that doesn't fit is refused with a message naming the socket, its connector and the
cable to use. Typical chain: mic or receiver **XLR** → console combo input; console **MAIN XLR** →
amplifier combo input; amplifier **Speakon** OUT → speaker; console **AUX TRS** → in-ear
transmitter or a wedge's amplifier.

## Signal levels, balance and phantom power

Every connection carries what the real one does, and a wrong combination behaves the way it
would on a real stage.

| Connector | Carries |
|---|---|
| XLR | Balanced mic or line level; +48V phantom power on pins 2 and 3 |
| TRS (1/4") | Balanced line level (tip hot, ring cold), or an insert |
| Speakon | Speaker level: the amplifier's power to a passive speaker, 2 wires, unbalanced |
| Multipin | Every stage box channel, balanced, phantom passes |

| Source | Level |
|---|---|
| Mics, wireless receiver, DI box OUT, stage box channels | Mic |
| Media deck, video capture, console outputs, processors | Line |
| Amplifier OUT | Speaker |

| Input | Expects |
|---|---|
| Console combo input with an **XLR** plug | Mic (preamp) |
| Console combo input with a **jack**, console stereo inputs | Line |
| Amplifier, processor, DI, in-ear and intercom inputs | Line |
| Passive speakers | Speaker |
| Wall outlet, stage box snake | Passes on what it gets |

| Connection | What happens |
|---|---|
| Matched level | Full level |
| Mic level into a line input | About -26 dB: very quiet (use a mic input, or a DI) |
| Line level into a mic preamp | About +12 dB: hot, clips unless you turn the channel gain down |
| Mic or line level into a passive speaker | Almost nothing: it needs an amplifier |
| Speaker level into a mic or line input | Refused: it would burn the input |
| Unbalanced run (a Speakon ↔ TRS adapter in the chain) | Loses about 2 dB |
| Condenser mic | Needs +48V, which only travels over XLR (and the snake): an XLR ↔ TRS adapter keeps the signal balanced but cuts phantom |

A message on connecting tells you if the level is too low or too hot.

## Phantom power (+48V)

Condenser microphones (the gooseneck podium mic, the hanging choir mic and the wired condenser
mic) need +48V phantom
power from the console. Press **+48V** in the console's master section (next to the USB player
buttons); without it they are silent. The stand mic is dynamic and works either way, and
wireless receivers don't need it. Phantom power doesn't pass through processors such as a
compressor: plug condenser mics into the console directly, or through stage boxes and outlets.

## Patching tools

- **Stage box (8/16 ch)**: plug mics into it on stage, run one snake to the console.
- **Wall outlet**: four separate lines S1-S4; a cable between two outlets carries all four, S1 to S1.
- **DI box**: converts a line source for a mic input.
- **Cable reel**: a long XLR cable.
- **Adapters and extensions**: see [joining cables](#joining-cables-extensions-and-adapters).

## Adventure mode

Whether players in **adventure mode** may touch cables is up to the server, through a game rule:

```
/gamerule venuesoundAdventureCables true
```

| `venuesoundAdventureCables` | Adventure players can |
|---|---|
| `false` (default) | use the device panels (consoles, amplifiers, receivers...), but not lay, plug, unplug, drag, coil or label cables |
| `true` | do everything with cables a survival player can, including laying new ones |

Survival and creative players are not affected, and panels always work in adventure mode. Use the
default to let visitors run a show without rewiring the venue.
