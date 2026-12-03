# Part I. First Steps {part}

# Welcome

VenueSound puts a working sound system in Minecraft. A singer talks into a microphone, the sound runs down a cable to a mixing console, an amplifier makes it strong, and loudspeakers play it to everyone in the room. Nothing is decoration: pull a plug and that part of the show goes silent.

It carries real voices, through Simple Voice Chat, together with music files, jukeboxes, note blocks and video screens. It suits theatres, concerts, conferences, churches and any build where people should be heard at the back.

This manual covers VenueSound **1.3.1** for Minecraft **1.20.1** and **1.21.1** on Fabric. Part I gets sound out of a speaker. Part II explains the equipment. Part III explains the mixing console in depth, Part IV is about running shows, and Part V lists every item and block.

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

The MAIN meters should move as you speak. If the red **PEAK** light on your channel keeps flashing, turn **GAIN** down. If you hear nothing, go to *When something goes wrong*, near the end of Part IV.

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

Part III explains every control, and how to set levels.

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

# Part III. The Mixing Console in Depth {part}

# What a console does

A console does four jobs at once, and good mixing is knowing which job you are doing.

1. **It makes every source the same strength.** That is gain.
2. **It shapes each one.** That is equalization.
3. **It adds them together in proportion.** That is the faders.
4. **It sends different sums to different places.** Those are the buses: MAIN for the house, AUX for the performers.

The first two happen once per channel and everything else inherits them. The last two can differ for every listener. Get them in that order, and the rest of the show is easy.

## Two desks

| | VS-12 | VS-24 |
|---|---|---|
| Size | 3 x 2 blocks | 5 x 2 blocks |
| Mono strips | 8 | 16 |
| Stereo strips | 2, the first is the USB player | 4, the first is the USB player |
| AUX mixes | 2 | 8 |
| AUX masters | Faders | Knobs |
| Scenes | None | 8, on a touch screen |
| Outputs | MAIN L, R, AUX 1, 2 | MAIN L, R, AUX 1 to 8 |

Strip for strip they sound alike. Choose the VS-24 when you need more inputs, more than two monitor mixes, or scenes.

> **A new console is live.** Channel faders and MAIN start at 0 dB, GAIN in the middle and everything else flat. Pull MAIN down before you switch the amplifier on.

# Signal flow

This is the path through one strip, in the true order. Almost every question about a console is answered by finding your control on it.

```
input socket
   |
 MUTE  ...... on: the channel stops here, for every output
   |
 GAIN + EQ (LOW, MID, HI) ........ the PEAK light looks here
   |
   +-----> AUX knobs ---> AUX masters ---> AUX OUT
   |       (before the fader)
 FADER
   |
   +-----> EFX knob ----> echo --> EFX fader --> MAIN only
   |
 PAN
   |
 MAIN L / MAIN R faders ------------------> MAIN OUT, meters
```

## What follows from it

| Fact | What it means for you |
|---|---|
| MUTE comes first | It silences the channel in the house, in every monitor and in the echo |
| AUX is **after** GAIN and EQ | Changing either changes what the performers hear |
| AUX is **before** the fader | Moving the fader never does |
| EFX is **after** the fader | Pull the fader down and its echo goes too |
| The echo returns to MAIN only | Performers never hear it in their monitors |
| PAN acts on MAIN only | Monitors are not panned |
| MAIN faders don't touch AUX | Bring the house down and the monitors carry on |

The second line is the one that catches people. **Never change GAIN in the middle of a song.** In the house you can correct with the fader, but every monitor mix has jumped as well.

# Gain structure

Gain structure means keeping the signal strong at every step and too strong at none. Set it once, at the source, and leave it.

## The GAIN knob

GAIN runs from silence through 0 dB in the middle to +6 dB. One click is a tenth of unity.

| Position | Level |
|---|---|
| Fully right | +6 dB |
| Three quarters | +3.5 dB |
| Middle | 0 dB |
| A quarter | -6 dB |
| Fully left | Off |

## PEAK and the meters

**PEAK** lights for half a second when the channel, after GAIN and EQ, comes within about 1 dB of full scale. **The MAIN meters** show what leaves the desk:

| Light | Level | Read it as |
|---|---|---|
| 1 to 5, green | -42 to -18 dBFS | Speech at rest, background music |
| 6 and 7, yellow | -12 and -6 dBFS | Where a loud show should live |
| 8, red | -3 dBFS | Stop and turn something down |

The lights are 6 dB apart, and the red one is 3 dB above the last yellow. Two sources that each look safe can overload together, so watch the meters with everybody playing.

## What the cable decides

The desk changes the level by the **plug** you use. An XLR plug in a combo socket is a microphone input. A jack in the same socket is a line input.

| Into the combo socket | Result |
|---|---|
| Microphone by XLR | Correct |
| Player by jack | Correct |
| Player by XLR | About 12 dB too hot. Use the jack, or turn GAIN well down |
| Microphone by jack adapter | About 26 dB too quiet, and no phantom power |

## Setting gain, step by step

1. MUTE every other channel. Pull MAIN down.
2. Set the EQ flat.
3. Ask for the **loudest** moment of the show, not for "one, two".
4. Turn GAIN up until PEAK flickers, then back by one or two clicks.
5. Do this for all channels, and only then raise MAIN.

# Equalization

Each strip has three bands, from -12 to +12 dB in steps of 2.

| Knob | Shape | Frequency | What lives there |
|---|---|---|---|
| **LOW** | Shelf | 120 Hz and below | Warmth, boom, footsteps, handling noise |
| **MID** | Bell | Around 1 kHz | The words, but also the nose and the honk |
| **HI** | Shelf | 8 kHz and above | Air, consonants, hiss |

A **shelf** moves everything beyond its frequency. A **bell** moves a hump round its centre and leaves both ends alone.

## How to use it

- **Cut first.** If something is unclear, find what covers it and reduce that. Boosting uses up headroom and makes PEAK light.
- **Move one knob at a time,** by at least 4 dB. Then reduce it to half of what sounded right.
- **Switch it off to compare.** Return the knob to the middle: if you can't hear the difference, leave it there.
- **Listen in the mix,** not alone. A voice that is thin alone is often perfect with the band.

## Starting points

| Source | LOW | MID | HI |
|---|---|---|---|
| Spoken voice | -6 | +2 | +2 |
| Lead singer | -4 | 0 | +4 |
| Headset or lavalier | -6 | -2 | +2 |
| Choir, hanging microphone | -8 | 0 | +2 |
| Lectern | -8 | +2 | 0 |
| Background music under speech | 0 | -6 | 0 |
| Video sound | -2 | +2 | 0 |

These are for the first minute only. The room decides.

> **Room or channel?** If every voice booms, the room booms: correct it once with a Graphic Equalizer on MAIN, not eight times on the strips. Its seven sliders work as three groups: 63 and 160 together, 400 to 2.5K together, 6.3K and 16K together. Move the sliders of a group alike.

# Faders, pan and mute

## The fader law

The scale beside a fader is in decibels, and the spacing is deliberately uneven.

| Position | Level |
|---|---|
| Top | +6 dB |
| Gold mark, three quarters up | 0 dB |
| Halfway | -10 dB |
| A quarter up | -30 dB |
| Near the bottom | -60 dB |
| Bottom | Off |

Between -10 and +6 dB a small movement makes a small change, so that is where to work. If your faders all sit at the bottom, your gain is too high. If they are all at the top, it is too low. Clicks near the gold mark snap to 0 dB.

Some numbers worth knowing by heart: **1 dB** is barely noticed, **3 dB** is a clear step, **6 dB** is double the signal, and **10 dB** sounds about twice as loud.

## Pan

In the middle both sides play at full level. Turning towards one side only lowers the other. Use it lightly: somebody sitting at the left hears mostly the left speaker, so a singer panned hard right is gone for half of the audience. Keep voices in the middle and spread music, choirs and effects.

The two MAIN faders are separate. Move them together, unless the room is lopsided.

## Mute

Muting is how you keep a stage quiet: an open microphone nobody is using adds noise and spill. **Mute everybody who is not on stage,** and open a channel just before its first word. The PFL button lights, and you can use it as a marker for the next cue, but it doesn't send the channel anywhere. The PHONES knob is likewise not connected to anything you can hear.

# Monitor mixes

An AUX bus is a second console hidden inside the first. Each AUX knob is a small fader of its own.

## Building a mix

1. Set gain first. All monitors depend on it.
2. Start from zero, with the AUX master at its normal position.
3. Bring up the performer's **own** voice until they nod.
4. Add only what they need for pitch and time.
5. When they ask for "more", first ask what to take **down**.

## Who usually wants what

| Performer | Own | Others |
|---|---|---|
| Lead singer | Loud | Music, a little choir |
| Choir | Little | Piano or music, lead singer |
| Actor | None or little | Music and cues |
| Presenter | None | Video sound |
| Musician | Medium | Rhythm, lead singer |

## Assigning the buses

| Desk | A working plan |
|---|---|
| VS-12 | AUX 1 for the front wedges, AUX 2 for in-ears or the crew's programme |
| VS-24 | 1 and 2 front wedges, 3 and 4 sides, 5 to 7 in-ears, 8 for the crew |

Write it down: the number on the AUX knob is all you will see in the dark.

A performer's monitor has no echo, because the echo returns to MAIN. If a singer needs some, put an **Effects Processor** in the cable run to their monitor.

# The echo

The effects unit is one echo shared by the whole console. Three controls matter.

| Control | What it does |
|---|---|
| **EFX** on the strip | How much of this channel goes in |
| **DELAY** | Time between repeats: 80 to 580 ms |
| **EFX** fader | How much comes back, into MAIN |

Each repeat is a little over a third as loud as the last, so it dies away by itself. The EFX fader starts at half, and all EFX knobs at zero: nothing is heard until you turn one.

| Want | DELAY | EFX |
|---|---|---|
| A little size on a voice | Left, 80 to 150 ms | 2 to 3 clicks |
| A ballad | Middle, about 330 ms | 3 to 4 clicks |
| A special effect | Right, 580 ms | 6 clicks or more |

Set the time to the music: at 120 beats per minute an eighth note is 250 ms. Take echo **off** for speech. During applause or dialogue, pull the EFX fader down.

# Inputs, USB and stage boxes

## Which strip is which

On the VS-12, strips 1 to 8 are mono, 9/10 is the USB player and 11/12 is a stereo input. On the VS-24, 1 to 16 are mono, 17/18 is USB, and 19/20 to 23/24 are stereo inputs. Sound files are mixed to mono when they are loaded, so a "stereo" strip carries one signal: place it with PAN.

## The USB player

It reads the same files as the Media Deck. **Prev** and **next** choose a track, and while one is playing they start the new one at once. Treat its strip like any other, MUTE included. Files are limited to four minutes.

## Stage boxes

A box's channel 1 lands on the strip you plug the snake into, channel 2 on the next one, and so on. The USB strip is skipped. Plug an 8-channel box into **IN 1** of a VS-12 and all eight fit. A 16-channel box belongs on a VS-24.

## Phantom power

One +48V button feeds the whole desk. Switch it on **before** raising faders. It isn't stored in scenes, so check it by hand at every show.

# Scenes on the VS-24

A scene is a photograph of the mix: gain, EQ, pan, mutes, all sends, faders and masters. It leaves out +48V and PHONES.

| To do | Press |
|---|---|
| Choose a scene | Its line on the screen |
| Save the desk into it | STORE, which overwrites without asking |
| Bring it back | RECALL, which is immediate |

An empty scene does nothing when recalled. The screen marks the one stored or recalled last, not whether you have moved anything since.

## Using them in a show

1. Do the soundcheck, then **STORE** it as scene 1. This is your safety net.
2. Build every other scene by recalling 1 and changing it, so that gains stay the same.
3. Give each scene a purpose: walk-in, opening, dialogue, song, interval, finale.
4. Recall in a pause. Everything jumps at once, including MAIN and the monitors.
5. After improving a scene, STORE it again **in the same slot**. Look twice at which line is selected.

Because GAIN is stored too, a scene made before a microphone was changed brings the old gain back. After any change of gain, store it again in all scenes.

# A complete soundcheck

Allow half an hour with performers, less when you know the show.

1. **Line check, without performers.** Tap or speak into each microphone and see its own strip respond. Label the cables.
2. **House first.** Play music you know well through MAIN. Walk the room. Correct it with the Graphic Equalizer and the coverage knobs.
3. **Gain** for each performer, at show level.
4. **Monitors** before the house mix: what comes off the stage is part of what the audience hears.
5. **EQ**, starting with LOW.
6. **Faders**, with the lead voice at 0 dB and everything else built round it.
7. **Echo**, last and least.
8. **The loudest and quietest moments** of the show, in full.
9. **STORE** (VS-24), or write the settings down.
10. Faders down, channels muted.

# Operating a show

## The habits of a good operator

- Keep a hand on the next fader, not on the last one.
- Open a microphone a breath before the line and close it after the last word.
- Mix from the audience's seat. The sound beside the stage is not theirs.
- If nothing is wrong, touch nothing.
- One change, then listen.

## Four situations

| Situation | How to mix it |
|---|---|
| **Musical theatre** | Every actor has a channel. Only the ones speaking are open. Follow the script, line by line |
| **Conference** | Lectern and headsets with LOW cut, music at -20 dB under speech, video on its own strip |
| **Concert** | Lead voice on top, rhythm steady, solos up 3 dB and back again |
| **Ceremony** | Two microphones for everything important. Nothing on AUX that can feed the audience by mistake |

## When it goes wrong in front of an audience

| You hear | Do this, in this order |
|---|---|
| Distortion | Look for PEAK. Its GAIN down. None lit: MAIN down |
| A voice has gone | MUTE? Fader? Then change the microphone, and find out why later |
| Everything has gone | Meters moving? Then amplifiers. Not moving? MAIN, then +48V, then whether somebody recalled a scene |
| Too loud | Both MAIN faders, by 3 dB |
| Only the monitors are wrong | AUX knobs and masters. Never GAIN |
| Echo left on | The EFX fader, to the bottom |

## Limits worth knowing

- A console can't be plugged into another one. Use stage boxes to bring inputs together.
- MAIN and AUX are the only buses: there are no groups.
- There is no compressor on a strip. Put one in the run to the desk, or on MAIN. A processor in front of the desk blocks phantom power.
- The desk must be in a loaded chunk, like everything else in the chain.

# Quick reference

| Control | Range | Starts at | Step |
|---|---|---|---|
| GAIN | Off to +6 dB | 0 dB | 0.1 of unity |
| HI, MID, LOW | -12 to +12 dB | 0 | 2 dB |
| AUX, EFX | Off to full | Off | a tenth |
| PAN | Left to right | Middle | a fifth of one side |
| Channel fader | Off to +6 dB | 0 dB | |
| MAIN L, R | Off to +6 dB | 0 dB | |
| AUX master, VS-12 | Off to +6 dB | 0 dB | |
| AUX master, VS-24 | Off to full | Full | a tenth |
| EFX fader | Off to +6 dB | -6 dB | |
| DELAY | 80 to 580 ms | 280 ms | 50 ms |
| MUTE, PFL, +48V | On, off | Off | |

# Part IV. Running a Show {part}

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

# Part V. Item Reference {part}
