# Part I. First Steps {part}

# Welcome

VenueSound puts a working sound system in Minecraft. A singer talks into a microphone, the sound runs down a cable to a mixing console, an amplifier makes it strong, and loudspeakers play it to everyone in the room. Nothing is decoration: pull a plug and that part of the show goes silent.

It carries real voices, through Simple Voice Chat, together with music files, jukeboxes, note blocks and video screens. It suits theatres, concerts, conferences, churches and any build where people should be heard at the back.

This manual covers VenueSound **1.3.1** for Minecraft **1.20.1** and **1.21.1** on Fabric. Part I gets sound out of a speaker. Part II explains the equipment. Part III is about running shows. Part IV lists every item and block.

> **If you read only one page,** read the signal chain in the next chapter. Almost every problem on stage is a break somewhere in that chain.

![The VS-12 console, seen from the operator's side](console.jpg)

# How sound travels

A sound system is a chain. Each link does one job and hands the sound on.

| Link | What it does | In VenueSound |
|---|---|---|
| Source | Picks up or plays a sound | Microphones, media deck, video capture |
| Console | Balances all the sources | VS-12, VS-24 |
| Processor (optional) | Shapes the mix | Equalizer, compressor, effects, crossover |
| Amplifier | Gives it the power to move a speaker | Power Amplifier |
| Speaker | Plays it to the room | Line array, cabinets, wedges, subwoofer |

Four rules explain most of what follows.

1. **Sound only moves along cables,** from an OUT socket to an IN socket. The wireless microphone is the exception: it reaches its receiver by radio, and the receiver has the OUT socket.
2. **A passive speaker needs an amplifier.** A console plugged straight into one is close to silent.
3. **The console has several outputs.** MAIN L and R are for the audience. Each AUX output carries a separate mix, usually for the performers.
4. **Everyone hears from where they stand.** With one speaker on each side of the stage, the mix is in stereo.

The amplifier is really two in one box: **IN A** feeds **OUT 1 and 2**, and **IN B** feeds **OUT 3 and 4**. Give it MAIN L on A and MAIN R on B, and the left and right sides stay separate.

# Installing VenueSound

1. Install **Fabric Loader** for Minecraft 1.20.1 or 1.21.1.
2. Put three files in the `mods` folder: **Fabric API**, **Simple Voice Chat**, and the VenueSound file that names your Minecraft version.
3. Start the game and press **V** to set up your microphone in Simple Voice Chat.

On a server, all three go on the server **and** on every player's computer, and everyone needs the same VenueSound version. Simple Voice Chat also needs its own network port open on the server, by default UDP 24454. Test ordinary voice chat first: if players can't hear each other without VenueSound, they won't hear the speakers either.

> **Before any update,** back up your world.

# Your first concert

This takes about twenty minutes in a creative world. Open the **VenueSound** tab and make a flat stage.

## Place the devices

You need a **Mixing Console VS-12** (leave three by two blocks free), a **Power Amplifier**, two **PA Speaker Cabinets** facing the audience, one **Wireless Receiver** and one **Wireless Microphone**. The console and speaker sockets are at the back, so leave room to walk behind them.

![The back of an amplifier. The power switch is on the front](amplifier-back.jpg)

## Connect them

Right-click a socket with a cable, walk to the other device, and right-click the socket there.

| From | To | Cable |
|---|---|---|
| Receiver **OUT** | Console **IN 1** | XLR Mic Cable |
| Console **MAIN L** | Amplifier **IN A** | XLR Mic Cable |
| Console **MAIN R** | Amplifier **IN B** | XLR Mic Cable |
| Amplifier **OUT 1** | Left speaker **INPUT** | Speaker Cable |
| Amplifier **OUT 3** | Right speaker **INPUT** | Speaker Cable |

![Four kinds of cable, each with its own plug: XLR, jack, Speakon and multicore](cables.jpg)

## Switch on and check

1. Switch on the **amplifier** and both **speakers**.
2. Right-click with the microphone until its channel matches the number on the receiver.
3. Raise fader **1** to the gold mark, then both red **MAIN** faders.
4. Hold the microphone and talk.

The MAIN meters should move as you speak. If the red **PEAK** light on your channel keeps flashing, turn **GAIN** down. If you hear nothing, go to *When something goes wrong*, near the end of Part III.

![Point at a control and its value appears under the crosshair](console-hud.jpg)

# Part II. The Equipment {part}

# Microphones and other sources

![Radio microphones need a receiver on the same channel](receiver.jpg)

## Choosing a microphone

| Situation | Use | Remember |
|---|---|---|
| A singer who moves about | Wireless Microphone | Only works in the hand |
| A dancer or presenter | Headset Mic or Lavalier Mic | Worn, so the hands are free |
| An instrument, or a fixed place on stage | Stand Microphone | Dynamic: works without +48V |
| A lectern | Gooseneck Podium Mic | Needs +48V |
| A choir | Hanging Choir Mic | Needs +48V |
| A singer on a cable | Wired Condenser Microphone | Needs +48V and XLR all the way |

## Radio microphones

There are sixteen channels. A microphone and a receiver on the same channel belong together, up to **1024 blocks** apart in the same dimension. The receiver and everything it is cabled to must be in loaded chunks, so somebody has to be near the venue.

Give each performer their own channel and their own receiver. Two microphones on one channel arrive on one fader, and you can no longer balance them. To mute a handheld microphone, sneak and right-click.

## Music and video

The **Media Deck** plays music files, and so does the **USB player** built into the console. A track may be up to four minutes long. The **Video Capture** device takes the sound of everything in a zone you mark with the **Zone Selector**: jukeboxes, note blocks and WATERFrAMES screens. Captured sound no longer plays from its source. It comes out of the speakers, under your control.

# Cables and connectors

Cables are ropes with real plugs. They have a length, they lie on the floor, and they pull tight.

## Handling a cable

| To do this | Do this |
|---|---|
| Plug in, or lay an end down | Right-click a socket or a block |
| Let go of the end in your hand | Right-click the air |
| Unplug | Right-click the plug |
| Move the middle of a cable | Right-click along it, then drag |
| Hang it up | Drag the middle, then right-click a wall or a truss |
| Straighten a plugged-in cable | Sneak and right-click it |
| Coil it up | Sneak and right-click it again |

The band behind a plug shows its state: **green** for plugged in or joined, **amber** for lying on a surface, **red** for loose. When a plugged-in cable is stretched to its full length you slow down and a message warns you. Keep pulling and the plug comes out.

> **Survival and creative differ.** In survival, one item makes one cable and comes back when you coil it up. In creative, one item makes as many as you like, and coiling gives nothing back.

## Which cable

| Cable | Carries | Length | Short version |
|---|---|---|---|
| Audio Cable (black) | Line level, jack to jack | 24 blocks | 6 blocks |
| XLR Mic Cable (dark blue) | Microphone or line level | 32 blocks | 8 blocks |
| Speaker Cable (orange) | Amplifier to speaker | 32 blocks | 8 blocks |
| Multicore Snake (thick black) | A whole stage box | 48 blocks | 12 blocks |
| Cable Reel (yellow) | XLR, for long runs | 64 blocks | 16 blocks |

Put a long cable alone in a crafting grid to make **four** of its short version. Choose the shortest one that reaches: there is less on the floor to trip over.

![Long cables beside their quarter-length versions](book-short-cables.jpg)

## Adapters and extensions

A male end goes into a female end of the same connector. Where the connectors differ, use an adapter. Put one on a cable and it stays in your hand, ready for the next socket. Right-click an adapter to pick it up together with its cables, and sneak and right-click to take it off.

![An adapter on the end of a microphone cable](book-adapter.jpg)

An adapter between XLR and jack keeps the sound but **stops phantom power**.

## Bundles, stage boxes and labels

A **stage box** takes eight or sixteen microphones on stage and sends them to the console down one snake.

The snake can also be wrapped round cables that are already laid. Right-click one cable with the snake, then more of the same type. Use the snake in the air to set how long the loose tails are, and sneak and right-click the bundle with it to undo the bundle.

![Three microphone cables in one snake, fanning out at the stage](snake-bundle.jpg)

Mark your cables with **Line Labels**. Right-click a cable with one, then type up to 32 characters and choose a colour. Ten minutes of labelling saves the evening when something stops working.

![A labelled cable](line-label.jpg)

## Levels and phantom power

Equipment works at three levels. A **microphone** signal is weak, a **line** signal is stronger, and a **speaker** signal is powerful.

| You connect | Result |
|---|---|
| Matching levels | Normal sound |
| Microphone into a line input | Very quiet. Use an XLR plug on the console, or a DI box |
| Line into a microphone input | Too loud. Turn GAIN down |
| Microphone or line into a passive speaker | Almost nothing. Use an amplifier |
| Speaker level into an input | Refused: it would burn the input |

Condenser microphones need **+48V**, or they are silent. Switch it on in the console's master section. It travels over XLR and the snake, through stage boxes and outlets, but not through jack adapters or processors.

# The mixing console

![A console close up](console-close.jpg)

## One channel, from top to bottom

| Control | What it is for |
|---|---|
| **GAIN** and **PEAK** | How strong the sound comes in. PEAK means it is close to too strong |
| **HI, MID, LOW** | The tone: bright, middle and bass, up to 12 dB up or down |
| **AUX** | How much goes to each monitor mix, before the fader |
| **EFX** | How much echo |
| **PAN** | Left or right |
| **MUTE, PFL** | Silence the channel, and its PFL light |
| **Fader** | Its level in the audience mix. The gold mark is 0 dB |

Drag faders by holding right-click, click the left or right half of a knob, or use the mouse wheel on either. Point at a control to read its value.

## The master section

Here are the USB player, the echo's return and delay time, the +48V button, the headphone level, the AUX masters and the red **MAIN L and R** faders. The meters show what leaves the console. Their first light comes on at -42 dBFS and the red one at the top at -3 dBFS. Keep the loudest moments below red.

![The sockets are on the rear side, facing the stage](console-rear.jpg)

## A method for setting levels

1. Pull everything down. Set the EQ flat and PAN to the middle.
2. Ask one performer to play or sing as loudly as they will in the show. Raise **GAIN** until PEAK flickers, then go back a little.
3. Bring both MAIN faders to 0 dB, and raise the channel until it sits right in the room.
4. Do the same for the others, one at a time.
5. Correct tone last, and cut before you boost: a little less LOW clears up most voices.

## The VS-24

The larger desk has sixteen microphone inputs, eight AUX mixes and a touch screen with eight **scenes**. A scene remembers faders, gain, EQ, pan, mutes, sends and masters. Pick one, then press **STORE** to save or **RECALL** to bring it back. Phantom power and the headphone level are left alone.

![Scenes and AUX masters on the VS-24](vs24-scenes.jpg)

# Processors and amplifiers

Processors sit in a cable run, usually between the console's MAIN outputs and the amplifier. None is required.

| Processor | Use it when |
|---|---|
| **Graphic Equalizer** | The room booms or sounds harsh |
| **Compressor and Limiter** | Loud moments are too loud next to quiet ones |
| **Effects Processor** | You want more than the console's own echo |
| **Crossover** | Subwoofers should get the bass, and the other speakers the rest |

A good order is console, equalizer, compressor, crossover, amplifier. A **Rack Cabinet** keeps them tidy, and a **Power Sequencer** switches a rack on in order.

![Equalizer, compressor and amplifier: each output feeds the next input](book-rack-run.jpg)

# Loudspeakers

Put main speakers **in front of** the microphones, level with the edge of the stage, and point them at the audience.

| Speaker | Good for |
|---|---|
| PA Speaker Cabinet | Small and medium rooms |
| Concert Speaker Stack | Outdoor shows and large floors |
| Line Array Module, Flown Line Array | Long rooms. Hang the flown one from a Truss Hanging Point |
| Subwoofer | The bass, together with the others |
| Floor Wedge Monitor | A performer on stage |

Each has a power switch and a **coverage** knob on its back, from 16 to 128 blocks. Set the main speakers to reach the last row and no further, and keep wedges small so that the audience doesn't hear them.

![Array module, PA cabinet, subwoofer, wedge, in-ear transmitter and intercom station, with a concert stack behind](pro-gear-2.jpg)

# Part III. Running a Show {part}

# Monitors

Performers need to hear themselves, and what they want to hear is not what the audience hears. That is what the AUX outputs are for. They are taken **before** the fader, so your audience mix never changes theirs. MUTE does cut the channel everywhere.

## A wedge on the floor

1. Place a **Floor Wedge Monitor** facing the performer.
2. Cable **AUX 1** to an amplifier input, and that amplifier's output to the wedge.
3. Turn up the **AUX 1** knob on the channels they want, starting with their own voice.
4. Raise the AUX 1 master until they are happy.

![Wedges face the performers, not the audience](book-stage.jpg)

## In the ear

An **In-Ear Monitor Transmitter** sends a mix to whoever carries an **Earpiece** on the same channel. Nobody else hears it. Cable an AUX output to the transmitter, switch it on, and set both to the same number. On a VS-24, eight performers can each have their own mix.

# The crew intercom

Directors, stage managers and operators can talk during the show without the audience hearing it through the speakers. Place an **Intercom Base Station**, switch it on, and give everyone a **Beltpack**. Right-click the beltpack for channel A or B, and sneak and right-click to turn **TALK** on and off.

Cable an AUX or MAIN output to the station's **PGM IN**, and the crew can follow the show too.

> **TALK does not whisper.** Players standing close to you still hear you through ordinary voice chat.

# Remote control

## With a tablet or a browser

1. Download `venuesound-remote.jar` from the release page and run it on the computer with the game: `java -jar venuesound-remote.jar`
2. It shows an address with a key. Open that address on a tablet on the same network.
3. In the game, right-click any control of the console you want to run.

Every fader on the page now moves the one in the game, and the other way round. Double-tap a control to reset it. The key changes at every start, so only people you give the address to can mix. Run it on your private network, not on public Wi-Fi.

## With OSC software

VenueSound listens for OSC on UDP port **9000** of your own computer. The settings are in `config/venuesound-osc.properties`. To use a tablet app, set `bind=0.0.0.0`, restart the game, and send to your computer's network address.

| Address | Control |
|---|---|
| `/venuesound/ch/N/fader` | Channel fader (0.75 is 0 dB) |
| `/venuesound/ch/N/gain`, `hi`, `mid`, `lo`, `pan` | Channel knobs |
| `/venuesound/ch/N/aux1` to `aux8`, `efx` | Sends |
| `/venuesound/ch/N/mute`, `pfl` | Buttons |
| `/venuesound/main`, `/main/l`, `/main/r` | MAIN faders |
| `/venuesound/aux/N/master` | AUX masters |
| `/venuesound/phantom` | +48V |

Values run from 0 to 1. Some X32-style addresses work as well, such as `/ch/01/mix/fader`, but programs that need the complete X32 protocol will not connect.

## The Workbench

`venuesound-workbench.jar` is a desktop program with the same devices and the same sound engine. Use it to try out a system without Minecraft. Wear headphones, or your computer's microphone will feed back.

![The Workbench](workbench.png)

# Planning a venue

![A small theatre: the desk in the house, speakers at the edge of the stage](book-theatre.jpg)

## Small stage

One VS-12, one amplifier, two cabinets, two wireless microphones. Receivers go beside the console, so the only long cables are to the speakers.

## Theatre

Put the console at the back of the audience, where the engineer hears what they hear. Run a stage box and snake to the stage. Use **Wall Outlets** behind the scenery: one cable between two outlets carries four separate lines. Give the actors headsets, and one receiver each.

![Outlets carry four lines between rooms](outlets-linked.jpg)

## Concert

A VS-24, flown arrays left and right, subwoofers through a crossover, a wedge or an in-ear channel for each musician. Store a scene for each song.

## A show-day checklist

1. Amplifiers and speakers on, coverage set.
2. Every microphone tested on its own channel, spare ready.
3. +48V on if there are condenser microphones.
4. Monitors checked with the performers in place.
5. Media files loaded, and the first one tried.
6. Intercom heard by everyone.
7. Faders down until the show starts.

## On a server

Players in **adventure mode** can use panels but not touch cables. To let them, run:

```
/gamerule venuesoundAdventureCables true
```

The default is best for visitors: they can run a show without rewiring the venue.

# When something goes wrong

## No sound at all

Follow the chain, and stop at the first link that fails.

1. Does ordinary voice chat work?
2. Is the microphone on the receiver's channel, and not muted?
3. Is the receiver cabled to the console? Does the channel light up?
4. Is the fader up, MUTE off, and MAIN up? Do the MAIN meters move?
5. Is MAIN cabled to an amplifier that is on and turned up?
6. Is the amplifier cabled to a speaker that is on, and are you within its coverage?

If the MAIN meters move, the trouble is **after** the console. If they don't, it is before.

## Other problems

| What happens | Likely cause |
|---|---|
| One microphone is silent | Muted, wrong channel, or a condenser without +48V |
| Condenser silent although +48V is on | A jack adapter or a processor in the run |
| Very quiet | Microphone in a line input, or no amplifier |
| PEAK stays on | GAIN too high, or line level in a microphone input |
| A cable won't go in | Wrong connector, wrong gender, or the socket is taken. Read the message |
| A cable is hard to walk with | It is at full length. Use a longer one, or join two |
| A cable is in a knot | Sneak and right-click it to straighten it. Badly knotted ones may need coiling up |
| Only one side plays | MAIN L or R not cabled, or amplifier IN A or B unused |
| Wireless dies far from the venue | Nobody near the receiver, so its chunks are unloaded |
| A video screen plays by itself | It is outside the capture zone, or WATERMeDIA can't be hooked: see the log |
| Nobody but you hears it | Simple Voice Chat's port on the server |

## Reporting a bug

Open an issue at `github.com/TonyD365/venue-sound/issues` with the Minecraft and VenueSound versions, what you did, what you expected, and `logs/latest.log`. If the game crashed, add the newest file in `crash-reports`.

# Words used in this manual

| Word | Meaning |
|---|---|
| **AUX** | An extra output of the console with its own mix |
| **Balanced** | A connection with two opposite signal wires, resistant to noise |
| **Condenser** | A sensitive microphone that needs +48V |
| **dB** | Decibel, a step of level. 0 dB on a fader means unchanged |
| **dBFS** | Level below the loudest the system can carry |
| **DI box** | Turns a line or instrument signal into a microphone signal |
| **Dynamic** | A microphone that needs no power |
| **EQ** | Equalizer: tone control |
| **FOH** | Front of house, where the engineer mixes for the audience |
| **Line level** | The level used between consoles, players and processors |
| **MAIN** | The audience mix |
| **Multicore, snake** | Many cables in one |
| **OSC** | A way for programs to control a console over the network |
| **PFL** | Pre-fader listen |
| **Phantom power** | +48V sent up a microphone cable |
| **Scene** | A stored state of the console |
| **Speakon** | The plug used for loudspeakers |
| **TRS** | The 6.35 mm jack |
| **XLR** | The round three-pin plug used for microphones |

# Part IV. Item Reference {part}
