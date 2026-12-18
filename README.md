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

Walls are climbed hand over hand on marked holds. Each wall block offers up to two holds, shown as small
brackets when you are close: rock holds can be gripped bare-handed, ice and snow holds only with an Ice Axe.

| Input | Action |
| --- | --- |
| Left mouse button | Swing the left hand (left axe) onto the hold you are looking at |
| Right mouse button | Swing the right hand (right axe) onto the hold you are looking at |
| Sneak + mouse button | Take that hand off |
| Forward / back | Pull up / lower, as far as the holds you are on allow |
| Left / right | Shift sideways within reach |
| Jump | Let go of everything |

A hold has to be within arm's reach, and you cannot pull far above your lower hand, so the way up is to move
one hand at a time. Hanging drains the stamina bar all the time: slowly from two axes with crampons, much faster
from one hand or bare hands, and faster still while pulling up. When it is empty your hands open and you fall.
Rest on the ground or hang two-handed beside a Piton, and hang a Fixed Rope from one to leave a pitch climbable
for a fraction of the effort. In first person your own arms and axes are drawn reaching for the holds.

Brown holds with a cracked bar are loose and break off under load, so do not rest on them. Carry a Climbing
Rope and clip it to Pitons as you go (right-click a Piton, or place one): a fall is caught when the rope comes
tight below the last piece. Sneak lowers you on the rope and Jump hauls you up.

## Climbing with a partner

- **Rope up**: use a Climbing Rope on another climber to tie in together (again to untie). With nothing clipped,
  the rope runs straight between you: whoever falls, slides or goes into a crevasse is held by the other for as
  long as that one has their feet on the ground or a hand on the rock. The one hanging hauls up with Jump (faster
  than on a piton) or is pulled up as the partner walks back. One rope is enough for the pair.
- **Brace** by sneaking. A braced partner holds a hard fall without being dragged after it, gives a leg up to
  whoever jumps beside them (a little over two blocks instead of one and a quarter), takes most of the hurt out of
  a landing they are standing under, and stops a friend who slides past within reach.
- **Lend a hand**: with an empty hand, use on a partner below you (up to 4.5 blocks) to pull them up to your
  ledge, on one who is sliding to grab them, and on an injured one to see to the injury, which then mends in
  three fifths of the time. An injured leg slows a climber far less with a partner at their shoulder.

Helping costs the helper stamina; an exhausted climber cannot help.

## Commands

`/megamountain locate` finds the nearest mountain and `/megamountain guide` prints the field guide. Further
subcommands teleport to the camps and set the mountain weather and difficulty.

## What changed in 1.14.0

- **Partners**: roping up together, bracing, a leg up, spotting, grabbing a sliding friend, pulling a partner up
  and first aid, as described under "Climbing with a partner". Two new advancements, and a page in the field
  guide.
- **A second kit tent**: Base Camp has a fifth, cyan tent across from the light blue one, with the same full set
  of equipment for a partner. Like the first, it is only in Base Camps generated from this version on.
- **Items redrawn**: every inventory icon is drawn afresh at 32x32 (`tools/icons.py`), and the held models of
  the Ice Axe, Piton, Snow Shovel, Thermos, Oxygen Canister, Altimeter, Radio, Stove and Tent have textures at
  twice the texel density with every face worked separately (`tools/detail.py`).
- Both sides need this version: the network protocol changed.

## What changed in 1.13.2

- **Kit tent**: Base Camp has a fourth, light blue tent with a chest holding one full set of equipment, ready
  to use: two Ice Axes, Down Jacket and Trousers, Crampon Boots, Climbing Helmet, Glacier Goggles, Oxygen Mask
  with two canisters, Thermos, Climbing Rope, 16 Pitons, 4 Fixed Ropes, Altimeter, Tent, Stove, Snow Shovel,
  two Crevasse Ladders, Hiking Backpack, Summit Flag, Expedition Log and food. It is one set per Base Camp, and
  it appears only at Base Camps generated from this version on.

## What changed in 1.13.1

- **Slips give warning**: nobody falls out of the blue any more. Where the footing is bad you are told so
  ("Treacherous footing"), and the first lost step is only a skid with a warning. Stop or sneak and nothing
  happens; only a second lost step within five seconds is the fall. Careless walking on bad ground still
  ends in a slide, but a small risk is now many times less likely to turn into one.
- Sliding over rock and scree and hitting something at speed hurt about a third less.

## What changed in 1.13.0

- **Ice cap**: a new kind of mountain, a sheet of ice some 4000 blocks across and only 350 to 500 high, with a
  nearly flat summit plateau, a few rock nunataks and outlet glaciers that break into icefalls at the edge. It
  is a walk, and the danger is not steepness. About one ice column in nine is a crevasse and most are hidden
  under snow lids; the route crosses 55 to 115 of them with ladders fixed only below Camp I, and is marked by
  a single wand every 150 blocks. In snowfall sight drops to about 9 blocks, in a blizzard to about 5, and
  flat light comes without any storm. It is the coldest and stormiest kind, usually graded Severe.
  `/megamountain locate icecap` finds one. The older "Ice dome" kind is now called "Glacier dome".
- **Rock spire approach**: the tower now stands in a glacier cirque behind a rock rim. The way in is an icefall
  of 75 to 120 blocks with ice walls, seracs and falling ice, above a glacier tongue between moraines, and a
  bergschrund rings the foot of the wall. Base Camp and Camp I are below the icefall, Camp II on the ice.
- **Expedition Log**: a new item (book, feather and string; one lies in every Base Camp chest) that keeps your
  record. Each entry has the mountain's kind, height and danger grade, the day, the time from Base Camp to the
  summit and back, whether you breathed oxygen or used fixed ropes, the company, difficulty, summit weather,
  falls and injuries, and whether it was a first ascent. An ascent is complete only when you are back at Base
  Camp; retreats from above Camp I and deaths on the mountain are entered too. A summit is announced to the
  server with its grade, time and style.
- `/megamountain log` and `/megamountain log <player>` print a record, and `/megamountain records` the server's
  first ascents and fastest times. Two advancements: a complete ascent without oxygen, and one of an Extreme
  mountain.
- Existing worlds: about one mountain in eleven becomes an ice cap and every spire changes outside its tower.
  Chunks generated before this version keep their old shape.

## What changed in 1.12.0

- **Falls**: a slip on steep ground is no longer a shove. You go down and slide along the fall line, faster on
  ice than on snow, until the slope eases, something stops you, or you go over an edge and keep falling. Hold
  Sneak with an Ice Axe in hand to **self-arrest**: it works on snow, on steep ice only in the first second or
  so, and costs stamina. Without an axe you can only dig your heels into soft snow. Sliding over rock and scree
  tears you up, and hitting something at speed hurts.
- **More ways to slip**: ice and steep hard snow without crampons, running or jumping down steep snow, scree or
  wet rock, and much sooner when exhausted, overloaded, injured, in wind, or descending facing out. Sneaking,
  crampons and an axe in hand make moderate ground safe. A hard blow on steep ground can knock you into a slide.
- **Landings**: on a mountain the ground decides how hard a fall is. Deep snow takes about two thirds off, firm
  snow less, rock adds a fifth, and a helmet helps on long falls. Landing on a steep slope is a glancing blow
  that turns into a slide. Coming off a wall and scraping down the rock hurts on the way.
- **Injuries**: hard landings, collisions and hard rope catches can injure a leg (slow, no sprint, slips
  likelier), an arm (grip tires half again as fast, less stamina) or the head (concussion: swaying, dimmed
  view; a helmet makes it much rarer). They last minutes, are shown at the bottom right, and heal faster at
  rest under cover, in a tent and in bed. The `falls` config option turns slides, landings and injuries off.
- **Three new kinds of mountain** that are climbed differently:
  - **Volcano**: a lone ash and basalt cone with a deep summit crater holding a lava lake or fumaroles. A walk,
    but the scree goes out from under you, gas pools in the crater (an Oxygen Mask protects) and lava bombs
    fall on the upper cone.
  - **Table mountain**: a plateau ringed by three tiers of sheer wall. There is no way round: the walls must be
    climbed, with the high camps on ledges between the tiers.
  - **Rock spire**: a slender tower in a crevassed glacier, ledge camps, a rime-ice cap that needs axes, the
    worst weather and falling ice. Almost always graded Extreme.
- **Mountains differ in danger**: each has its own avalanche, rockfall, icefall, storm, loose-rock, crevasse and
  cold character, from benign trekking peaks to rotten killers where over a third of the holds are loose. A
  **danger grade** (Moderate, Demanding, Serious, Severe, Extreme) and the main dangers are shown by
  `/megamountain locate`, the Altimeter, a sign at Base Camp and on arrival. On average mountains are somewhat
  more dangerous than before at STANDARD; CASUAL keeps the old limits.
- `/megamountain locate <pyramid|tower|dome|ridge|wall|sawtooth|volcano|table|spire>` finds the nearest
  mountain of a kind.
- Existing worlds: about a third of mountains change kind. Chunks generated before this version keep their old
  shape, with a seam where new terrain meets them. Client and server must both be on 1.12.0.

## What changed in 1.11.0

- **Encumbrance**: everything carried has a weight in kilograms. Expedition gear has its real weight (a Tent 4,
  a Climbing Rope 3, a Crevasse Ladder 3, an Oxygen Canister 2.5 and so on, shown in the tooltip); of anything
  else a full stack weighs 1 kg, of blocks 2 kg. What is worn counts half. Up to 18 kg nothing changes. Beyond
  that, arms tire faster on a wall (up to 80% faster at twice the comfortable load) and, on a mountain, walking
  slows (up to 35%). The load is shown left of the stamina bar, and stays on screen while you are over. The
  `encumbrance` config option turns it off.
- **Hiking Backpack**: a new item that doubles the comfortable load to 36 kg. It is worn while it is anywhere in
  the inventory and is drawn on the climber's back. Crafted from leather, wool, string and a chest, and one lies in
  every Base Camp chest. It adds no storage of its own.

## What changed in 1.10.0

- **Bare-handed climbing**: holds now show, and can be taken, with an empty hand; an Ice Axe is no longer needed
  to start a climb on rock. A bare hand sees and holds rock only, so ice and snow still need a pick. Away from the
  mountains, empty hands show holds only at arm's length.
- **Walls must be read**: rock is no longer evenly covered in holds. Crack lines run up a wall and peter out,
  breaks cross it, and blank slab lies between, so going straight up usually dead-ends and the line has to be
  found by linking features. Holds are marked from further away (7 blocks) so a line can be read from below.
- **Cliff bands**: the open faces are cut into benches with tall, near-vertical rock walls between them. How
  strong, how high and how sheer they are differs from mountain to mountain.
- **More kinds of mountain**: two new characters, the Big-wall massif and the Sawtooth crest, and every mountain
  now has a steeper and a gentler side and its own strength of buttresses. Mountains in chunks generated before
  this version keep their old shape; the unexplored parts take the new one, with a seam where they meet.
- Fixed: chests, furnaces and other blocks that open are no longer treated as climbable wall.

## What changed in 1.9.0

- **Hold quality**: some holds are loose (about one in five on rock, one in seven on ice, more on snow). They are
  drawn browner with a cracked top bar. A loose hold bears a quick pull while the other hand is on, then grinds,
  sheds grit and breaks off; with all your weight on it, or in snowfall and storms, it goes much sooner. A broken
  hold is gone for a few minutes.
- **Roped falls**: the Climbing Rope is now a real rope, drawn from your harness through the pitons you clipped.
  When you come off above the top piton you fall until the rope comes tight, as far below it as you were above
  it, then swing in and hang. Sneak lowers you, Jump hauls you up, and you can grab holds again. A catch wears the
  rope, costs stamina and hurts after a long fall; with too much rope out you hit the ground first.
- **Pitons can rip**: a piton driven into poor rock, or into ice or snow, goes in with a dull sound and a warning,
  and may pull out under a hard fall. The rope then runs on to the piece below it, if there is one.
- Fixed: a rope that had already held a fall no longer counted as a rope.

## What changed in 1.8.0

- **Climbing on holds**: walls are no longer climbable anywhere. Every wall face has fixed hold points, marked
  when you are near, and each hand latches onto one: left mouse button for the left axe, right mouse button for
  the right. Reach and lock-off limits mean you climb by moving one hand at a time.
- **Exhaustion**: hanging costs stamina continuously (more from one hand, bare hands or without crampons); arms
  shake when nearly spent, and at zero you let go and fall.
- **First-person hands**: your arms, sleeves and axes are drawn reaching from the edges of the view to the holds
  they are on, and other players see each climber's hands on the right holds.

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
