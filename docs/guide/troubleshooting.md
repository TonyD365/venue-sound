# Troubleshooting and FAQ

## No sound

Check the chain in order:

1. Simple Voice Chat works (press V; others hear you nearby).
2. Mic channel = receiver channel; you are within 1024 blocks of the receiver.
3. Receiver OUT → console IN; that strip's LED is lit.
4. Strip fader up, MUTE off; MAIN L/R faders up.
5. MAIN → amplifier IN A/B; amplifier switched on, level up.
6. Amplifier OUT → speaker INPUT; speaker switched on; you are within its coverage.

## A cable is refused, or in the way

- Read the message: it names the socket, its connector and the cable that fits. Otherwise use an
  [adapter](cabling.md#joining-cables-extensions-and-adapters).
- The socket is taken: right-click the plug in it to pull it out.
- Too short: join two, or use a longer one. See [cabling](cabling.md#cable-types).
- In a knot: sneak + right-click straightens a plugged-in cable; a second time coils it up.
- Cables from worlds before 0.3.0: sneak + right-click their socket with any cable item.

## WATERFrAMES screens and other sounds

Put them in a video capture zone and cable the capture device to the console: their sound is
muted at the source and comes out of the speakers. If a WATERFrAMES screen still plays from
itself, the installed WATERMeDIA can't be hooked (the log says "WATERMeDIA audio capture
unavailable"); its volume then only follows the console. A screen moved into a zone after it
started is captured when it next plays.

## Crashes

Make sure Fabric API and Simple Voice Chat are installed for 1.20.1, then
[open an issue](https://github.com/TonyD365/venue-sound/issues/new/choose) with `logs/latest.log`.
