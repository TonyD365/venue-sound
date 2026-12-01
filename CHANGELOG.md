# Changelog

## 1.3.1 (2026-12-01)

- **Speaker audio API** (`dev.tonyd365.venuesound.api.SpeakerAudio`): other mods can listen to the final mixed frame
  of every PA speaker (not in-ear transmitters or intercom stations), for example to feed it to a camera microphone.
  Nothing changes for players.

## 1.3.0 (2026-11-30)

- **Quarter-length cables**: Audio Cable (6 blocks), XLR Mic Cable (8), Speaker Cable (8), Multicore Snake (12)
  and Cable Reel (16). Same plugs and colours as the long ones. One long cable on its own in a crafting grid
  makes four.
- **Wireless microphones reach 1024 blocks** (was 128), headset and lavalier mics included. The receiver and the
  rest of the system must be in loaded chunks, as before.
- **Adapters are easier to use**: both heads can be aimed at, heads in use are skipped when you plug one in, and
  an adapter turns round by itself if its other end fits. Put on a cable it stays in your hand. Right-click picks
  a placed adapter up again with the cables on it; sneak + right-click takes it off.
- **Fixed on 1.21.1**: none of the mod's recipes and block drops were loaded. Cable extensions now stack to 16
  (their recipe makes two, which 1.21 refuses for an item that doesn't stack).

## 1.2.2 (2026-11-30)

- **Much cheaper to draw**: consoles, amplifiers, receivers, players, speakers and sockets are kept in video
  memory and drawn again only when something on them changes; meters are kept apart. From 16 blocks away
  small print and scale marks are left out, from 32 only the large parts are drawn, and devices off the
  screen aren't drawn. The way of a run of cable is looked up twice a second instead of every frame.
  With a shader pack on, devices are drawn as before.

## 1.2.1 (2026-11-30)

- **Cables no longer go through walls**: every part of a cable is followed along its whole way, not
  only its points where they end up, so it can't jump a wall or slip through a thin one. Joints,
  plug leads, the end in your hand, straightening and laying a new cable keep out of blocks too,
  and a caught cable isn't let through the block any more: it holds you back and, pulled hard,
  comes unplugged. (A cable already lying in a wall: sneak-click it to straighten it.)
- **Cables no longer bounce**: being pulled gives a cable no speed of its own.

## 1.2.0 (2026-11-28)

- **Adventure mode and cables**: new game rule `venuesoundAdventureCables` (off by default).
  Off: adventure players can use device panels but can't lay, plug, unplug, move, coil or label
  cables. On: they can do everything with cables, including laying new ones.

- **VS-24: eight AUX mixes**: every strip on the big console has AUX 1–8 send knobs (pre-fader),
  the master section has an AUX master knob for each, and the rear has AUX OUT 1–8, so each
  performer can get their own wedge or in-ear mix. The VS-12 keeps AUX 1/2.
- **VS-24: scene touch screen**: a screen at the top right of the console holds eight scenes.
  Pick one, STORE saves every fader, gain, EQ, pan, mute and send; RECALL restores them at once.
  Scenes are saved with the console and shown to every player.

- **Console meters show captured sound**: sound from a Video Capture zone (WATERFrAMES, jukeboxes
  and the rest) now moves the console's input and MAIN meters. It is mixed on each client, so
  the meters are driven there too.

## 1.1.2 (2026-11-28)

- **Line Labels look like real cable tags**: a small coloured strap round the cable with a flat
  tab, the text printed on both sides. It stays fixed on the cable (no more floating name tag that
  turns to the viewer). Pick the colour when you put it on.

## 1.1.1 (2026-11-28)

- **Line Label**: a new item (paper + string). Right-click any point of a cable to clip on a
  label with your text; any number per cable. Sneak + right-click a label twice to take it off
  (it drops outside creative). Saved with the world and visible to every player.

## 1.1.0 (2026-11-28)

- **Snake bundles**: the Multicore snake now also sleeves several cables of one type into a
  single thick snake with its own physics, fanning out into separate tails at both ends. Use it
  in the air to set the tail length at each breakout; sneak-click to unbundle. Every cable inside
  keeps its own signal path.
- **Wall outlets dig a hole through the wall**: placed on a wall, an outlet removes the block
  behind it and gains four rear sockets on the same lines as S1-S4, so the link between two
  outlets can run behind the wall.
- **Wall outlets are real wall boxes**: S1-S4 are four separate lines instead of one shared
  point. One cable between two outlets carries all four, so S1 on one plate comes out at S1 on
  the other. Builds that relied on S1 in, S2 out on the same plate need re-patching.

## 1.0.3 (2026-11-28)

- **Cables lie tidy**: rope physics adds bending stiffness, so tight loops and knots can't form,
  plus stronger damping and floor friction, so a cable comes to rest quickly. New cables lie in
  gentle S-curves instead of a coil, and use fewer segments.

## 1.0.2 (2026-11-28)

- **Area sound capture**: the Video Capture zone now captures every sound in it. Jukeboxes, note
  blocks, mobs, other mods' sounds and video mods that use Minecraft's sound engine are muted at
  the source and played from the venue's speakers through the console strip the zone feeds (gain,
  EQ, processors, fader, mute, effects, amp), with the speakers' direction and distance. It all
  happens on each client, with no extra network traffic.
- **WATERFrAMES screens play from the speakers (experimental)**: their WATERMeDIA (VLC) audio is taken through
  libvlc audio callbacks and routed the same way. If the installed WATERMeDIA can't be hooked, the
  screen keeps the old volume-only behaviour. This is still a test feature: please report problems.

## 1.0.1 (2026-11-28)

- **Cables no longer trap you**: "taut" is now the straight-line distance to the plug against the
  cable's length, so loops and knots from walking round a plugged cable don't hold you back. At
  full length the cable resists instead of stopping you, and about two seconds of pulling pops the
  plug out. A rope snagged on a block slides free.
- **Sneak + right-click a plugged-in cable straightens it** out from the plug; do it again to coil
  it up.

## 1.0.0 (2026-11-28)

The first public version.

- **Signal chain**: sources → cables plugged socket to socket → mixing console → rack processors →
  power amplifier → speakers, heard by every player from where they stand.
- **Sources**: wireless microphone (16 channels), headset and lavalier mics you wear, wireless
  receiver, stand, gooseneck and hanging choir mics, media deck (mp3/wav), video capture zone for
  WATERFrAMES screens.
- **Consoles**: VS-12 (8 mono + 2 stereo, 3×2 blocks) and VS-24 (16 mono + 4 stereo, 5×2 blocks)
  with gain, peak LED, 3-band EQ, AUX 1/2, effects send, pan, mute, PFL, faders, built-in USB
  player, effects unit and meters. Every control is used on the model, with right-click or the
  mouse wheel. All sockets are on the rear side, facing the stage. Point at a knob or fader to
  read its value; the MAIN meters and PEAK LEDs follow the real signal.
- **Rack**: power amplifier (stereo IN A/B), graphic EQ, compressor/limiter, effects processor,
  crossover, power sequencer, rack cabinet.
- **Speakers**: line array module, flown line array with truss point, PA cabinet, 4×6 concert
  stack, floor wedge, subwoofer, in-ear monitor transmitter and earpiece (16 channels: each
  earpiece hears only the transmitter on its channel, for one monitor mix per performer).
- **Intercom**: base station and crew beltpacks on channel A or B. With TALK on, your voice goes
  straight to the crew on your channel near a powered station; the audience never hears it. The
  station's program input lets the crew follow the show.
- **Cabling**: audio, XLR and speaker cables, multicore snake with 8/16-channel stage boxes, wall
  outlet, DI box, cable clips, cable reel. Cables are drawn in the world, rest on low obstacles and
  can't go through walls; a held cable runs to your hand.
- **Cable types** each do one job and have their own colour and reach per run: audio cable
  (anything, 64 blocks), XLR (mic and line signal, 96), speaker cable (amplifier to speakers, 96,
  orange), multicore snake (stage box to console, 128, thick), cable reel (anything, 128, yellow).
- **Real connectors**: every socket has its real connector (XLR, TRS, XLR/TRS combo, Speakon,
  multipin) and each cable its plug; a cable only goes into a socket that takes it. Condenser
  mics (gooseneck, choir) need the console's **+48V** phantom power. Point at a socket to read
  its connector.
- **Fader law like a real console**: 0 dB sits three quarters up the travel (gold mark), +6 dB
  at the top, with -10, -30 and -60 dB marks below; OSC uses the same law (0.75 = 0 dB, as on
  an X32).
- **Physical cables**: every cable is a rope of fixed length simulated on the server (Verlet,
  segment constraints) and drawn smoothly for everyone. Slack cable lies still and only the part
  near a pull moves; taut cable drags along, loose far end included; a taut cable plugged in at
  the far end holds you back (only a hard yank pulls the plug). Each end is a real connector head
  (XLR barrel and boot with pins or sockets, TRS jack, Speakon, multipin) with a status band:
  green plugged in, amber laid down, red loose. Lay a cable on any socket or block face, drag it
  by a head or from anywhere along it with any item or an empty hand, hang it on faces like a
  clip, sneak + right-click to coil it up. Survival: one item makes one cable and comes back when
  you coil it up; creative: unlimited.
- **Joining, extensions and adapters**: a male end plugs into a female end of the same connector.
  New TRS and XLR extension cables, XLR↔TRS adapters, XLR male-male and female-female
  turnarounds, Speakon↔TRS adapters and a Speakon coupler; signal and phantom power follow the
  whole chain (phantom over XLR only).
- **Real signal levels**: sources send mic, line or speaker level and inputs expect one (a
  console combo input is a mic preamp with an XLR plug, a line input with a jack). Mic into line
  is very quiet, line into a mic preamp is hot, speaker level into a mic or line input is refused,
  an unbalanced Speakon-TRS run loses a little, and +48V only travels over XLR.
- **Wired condenser microphone**: plug an XLR cable's female end into it; carried mics are seen in
  the player's hand by everyone, cable and all, and capture their voice into the console input the
  cable reaches, with +48V phantom power.
- **OSC remote control**: run the console from TouchOSC, Open Stage Control or any OSC software
  (UDP 9000 on your own computer, X32-style addresses too), with feedback to the app.
- **VenueSound Remote** (`venuesound-remote.jar`): run it next to the game and an iPad or any
  browser on the network becomes the console's control surface (every strip, masters, +48V,
  meters), over OSC. Protected by an access code.
- **Minecraft 1.20.1 and 1.21.1**: one jar for each, built from the same source (Stonecutter).
- **Workbench**: a desktop app with the same devices and signal engine, with sound.
