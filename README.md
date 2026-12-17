# Mega Mountains

A NeoForge mod for Minecraft 1.21.1 that adds colossal expedition mountains towering far above the vanilla
height limit: one distinct summit, knife-edge ridges, glaciers with crevasses, an icefall, rock bands, thin air
and a normal route with camps, modelled on real mountaineering lines. Bring an ice axe, a down suit, oxygen and
a flag for the summit, and watch the weather.

## Building

Requires JDK 21.

```
./gradlew build
```

The mod JAR is written to `build/libs/`. `./gradlew runClient` and `./gradlew runServer` start a development
game with the mod loaded.

## Climbing

Hold an Ice Axe and walk into a wall.

| Input | Action |
| --- | --- |
| Forward (into the wall) | Climb, and haul over the lip at the top |
| Back | Climb down |
| Left / right | Traverse |
| Sneak | Lock off and hold position |
| Nothing | Hang (slowly costs stamina) |
| Jump | Push off the wall |

Steep ice needs an axe in each hand. Rest beside a Piton, and hang a Fixed Rope from one to leave a pitch
climbable for a fraction of the effort.

## Commands

`/megamountain locate` finds the nearest mountain and `/megamountain guide` prints the field guide. Further
subcommands teleport to the camps and set the mountain weather and difficulty.

## What changed in 1.7.0

- **Expedition gear** is rebuilt as worn equipment rather than recoloured armor: a baffled down suit with a
  collar, zip, chest pocket and cuffs; a climbing harness with gear loops, carabiners and an ice screw; double
  boots with gaiters and strapped crampons with front points; wrap-around goggles; an oxygen mask with a hose,
  regulator and a bottle on the back; and helmets with vents and a headlamp. Models and textures are generated
  by `tools/gear/build.py`, which also renders previews.

## What changed in 1.6.0

- **Crevasse Ladder**: a craftable aluminium ladder that bridges gaps up to six blocks wide. Use it on the rim
  and the whole span is laid to the far side, one ladder per block; remove a section or a rim and the span
  comes down. The expedition has already rigged fixed ladders where the normal route crosses open crevasses.
- **Avalanches** are events in the world rather than effects on one player: the slab cracks at a snowy crown
  uphill, lets go after a warning, runs down the fall line as a wall of snow and stops on the runout. Everyone
  in the path is caught, anyone beside it watches it pass. Flat ground no longer avalanches.
- **Rockfall and icefall** break off a real cliff above you: dust and pebbles trickle from the lip first, then
  the mountain's own blocks come away, fall, and bounce on down the slope. With no wall above, nothing falls.

## What changed in 1.5.0

- **Mountains**: massifs are no longer radial pinwheels. Ridges meander, open faces carry buttresses and
  gullies, secondary crests have towers and notches, strata dip across the mountain, twin summits are broader,
  and glaciers end in tongues that pinch out against the ridges. The normal route and its camps are unchanged.
- **Climbing**: steered from the real movement keys (see the table above) with a swing-plant-pull rhythm,
  a mantle at the top of a wall, and no more sticking to walls you only brush past. Hanging in place no longer
  risks the server's flight check.
- **Climbing visuals**: animated axes in first person, a third-person pose with alternating arms and the body
  square to the wall, chips flying where the picks actually land.
- **Localization**: every message, HUD line, tooltip, sign, command reply and advancement is translatable.
  Shipped languages: English, Russian, Ukrainian, German, French, Spanish and Simplified Chinese.
- **Models**: detailed block models for the piton, fixed rope, radio, stove and tent pack, 3D in-hand models
  for the tools, richer armor and a properly waving summit flag.

## License

MIT
