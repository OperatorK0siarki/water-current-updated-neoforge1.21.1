# Water Current (NeoForge 1.21.1)

Not yet compiled or tested in-game.

Build: ./gradlew build (Windows: gradlew.bat build), JDK 21 and internet needed.
Jar: build/libs/water-current-neoforge-1.6.0.jar
Or upload to GitHub with the .github folder and download the artifact from Actions.

Commands (cheats / operator): /current [on|off|speed <0-20>|direction <north|east|south|west|here|degrees>]

With Sable installed (Create Aeronautics), physics structures drift with the current too.

## New in 1.2.0
- Still water draws as flowing; deeper water flows faster.
- /current float on|off: physics structures float (default on).
- Stone bricks in water turn mossy or cracked. Glass breaks from 6 blocks/s.
- Wooden doors, trapdoors and fence gates facing the flow open.
- Drifting debris. /watercolor opens the colour and transparency window.

## New in 1.3.0
- Flowing water no longer breaks short plants; they stay underwater. Tall plants hold the water back.
- Torches burn out. Dry them and use flint and steel to relight.
- Plants snap at 5 blocks/s and bamboo at 6 blocks/s, then float for 35 seconds.

## New in 1.4.0
- Underwater plants, kelp, bamboo, leaves, hanging lanterns and trees standing in water move with the current
  (visual only, within about 20 blocks).
- At 9 blocks/s trees in water can be uprooted. They drift for 1 minute, then drop their logs.

## New in 1.5.0 (needs Sable)
Hinge and Ball joint items (creative tab Tools & Utilities, or /give @s watercurrent:hinge).
Right-click one block, then the other. Sneak and right-click to remove.

## New in 1.6.0
/wave <height 2-40> <speed 1-40> [width 10-200]   starts 250 blocks where you look and comes at you
/wave stop
