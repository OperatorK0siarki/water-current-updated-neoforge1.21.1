# Water Current (NeoForge 1.21.1)

Not yet compiled or tested in-game.

Build: ./gradlew build (Windows: gradlew.bat build), JDK 21 and internet needed.
Jar: build/libs/water-current-neoforge-1.2.0.jar
Or upload to GitHub with the .github folder and download the artifact from Actions.

Commands (cheats / operator): /current [on|off|speed <0-20>|direction <north|east|south|west|here|degrees>]

With Sable installed (Create Aeronautics), physics structures drift with the current too.

## New in 1.2.0
- Still water draws as flowing; deeper water flows faster.
- /current float on|off: physics structures float (default on).
- Stone bricks in water turn mossy or cracked. Glass breaks from 6 blocks/s.
- Wooden doors, trapdoors and fence gates facing the flow open.
- Drifting debris. /watercolor opens the colour and transparency window.
