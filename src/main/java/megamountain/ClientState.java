package megamountain;

public final class ClientState {
   public static volatile boolean on;
   public static volatile int weather;
   public static volatile int zone;
   public static volatile int peakY;
   public static volatile int risk;
   public static volatile int accOk;
   public static volatile int resting;
   public static volatile boolean sheltered;
   public static volatile boolean exhausted;
   public static volatile boolean jumpHeld;
   /** The movement keys of a climber off the ground, taken from the game so the wall alone moves them. */
   public static float climbForward;
   public static float climbStrafe;
   /** Local player's {@link Climbing} mode this tick. */
   public static volatile int climbMode;
   /** What the local player's left and right hands hold. */
   public static final Anchor[] grip = new Anchor[2];
   /** Where each hand was before it set off for its current hold, and the tick it set off. */
   public static final net.minecraft.world.phys.Vec3[] handFrom = new net.minecraft.world.phys.Vec3[2];
   public static final int[] handAt = new int[2];
   /** The arm that moved last. */
   public static int lead;
   /** Bit per arm whose hold has changed and not yet been sent. */
   public static int gripDirty;
   /** Holds of the other climbers in view, by entity id. */
   public static final java.util.Map<Integer, Anchor[]> remote = new java.util.concurrent.ConcurrentHashMap<>();
   /** The pieces each roped climber in view is clipped to, the top one first, by entity id. */
   public static final java.util.Map<Integer, java.util.List<net.minecraft.core.BlockPos>> belay = new java.util.concurrent.ConcurrentHashMap<>();
   /** The local rope: the piece it runs to, how much is out, and whether the climber hangs on it. */
   /** Roped pairs: entity id to the entity id of the partner. */
   public static final java.util.Map<Integer, Integer> team = new java.util.concurrent.ConcurrentHashMap<>();
   public static net.minecraft.core.BlockPos ropeTop;
   public static double ropeLen;
   public static boolean hung;
   /** Holds that broke off, and when (in milliseconds) they may be forgotten. */
   public static final java.util.Map<Anchor, Long> broken = new java.util.concurrent.ConcurrentHashMap<>();
   /** Entity ids of the climbers in view with a Hiking Backpack on. */
   public static final java.util.Set<Integer> packs = java.util.concurrent.ConcurrentHashMap.newKeySet();
   /** Kilograms the local player carries, and the load they carry comfortably. */
   public static volatile float load;
   public static volatile float limit = Load.LIMIT;
   public static volatile float cap = 100.0F;
   public static volatile float water = 100.0F;
   public static float waterAlpha;
   public static volatile float stamina = 100.0F;
   public static volatile int shake;
   public static volatile float shakeStrength;
   public static volatile int slide;
   public static volatile float slideX;
   public static volatile float slideZ;
   /** The local player's sliding fall: its velocity over the ground, how long it has lasted, and what it runs over. */
   public static boolean sliding;
   public static double slideVx;
   public static double slideVz;
   public static int slideAge;
   public static int slideStill;
   public static int slideAir;
   public static int slideKind;
   public static boolean slidePosed;
   /** Whether the sliding player holds the key that digs the axe in. */
   public static boolean arrest;
   /** Seconds each injury of the local player still needs, indexed as in {@link Falls}. */
   public static final int[] injury = new int[3];
   public static float staminaShown = 100.0F;
   public static float staminaAlpha;
   public static volatile float windAngle;
   public static float fog;
   public static float wind = 0.15F;
   public static float angle;
   public static boolean exposed;
   public static float altitude;

   private ClientState() {
   }

   public static void apply(Net.MountainSync p) {
      on = p.on();
      weather = p.weather();
      zone = p.zone();
      peakY = p.peakY();
      windAngle = p.windAngle();
      risk = p.risk();
      sheltered = p.sheltered();
      accOk = p.accOk();
   }

   public static void apply(Net.Vitals p) {
      stamina = p.stamina();
      exhausted = p.exhausted();
      resting = p.resting();
      cap = p.cap();
      water = p.water();
      load = p.load();
      limit = p.limit();
   }

   public static void apply(Net.Pack p) {
      if (p.on()) {
         packs.add(p.entity());
      } else {
         packs.remove(p.entity());
      }
   }

   public static void apply(Net.Team p) {
      if (p.partner() < 0) {
         team.remove(p.entity());
      } else {
         team.put(p.entity(), p.partner());
      }
   }

   public static void apply(Net.Lifted p) {
      Climbing.releaseAll();
      hung = false;
      sliding = false;
   }

   public static void apply(Net.Belay p) {
      if (p.chain().isEmpty()) {
         belay.remove(p.entity());
      } else {
         belay.put(p.entity(), p.chain());
      }
   }

   public static void apply(Net.Slide p, net.minecraft.world.entity.player.Player local) {
      if (p.entity() == local.getId()) {
         sliding = p.on();
         arrest = false;
         if (p.on()) {
            slideVx = p.vx();
            slideVz = p.vz();
            slideAge = 0;
            slideStill = 0;
            slideAir = 0;
         }
      } else if (local.level().getEntity(p.entity()) instanceof net.minecraft.world.entity.player.Player other) {
         // The game works out the pose of other players itself and would stand a slider up.
         other.setForcedPose(p.on() ? net.minecraft.world.entity.Pose.SWIMMING : null);
      }
   }

   public static void apply(Net.Injuries p) {
      injury[Falls.LEG] = p.leg();
      injury[Falls.ARM] = p.arm();
      injury[Falls.HEAD] = p.head();
   }

   public static void apply(Net.HoldBroke p) {
      broken.put(p.anchor(), System.currentTimeMillis() + 300000L);

      for (int arm = 0; arm < 2; arm++) {
         if (p.anchor().equals(grip[arm])) {
            grip[arm] = null;
         }
      }
   }

   public static void apply(Net.GripSync p, int localId) {
      if (p.entity() == localId) {
         // The server let go for us.
         grip[0] = p.left();
         grip[1] = p.right();
         gripDirty = 0;
      } else if (p.left() == null && p.right() == null) {
         remote.remove(p.entity());
      } else {
         remote.put(p.entity(), new Anchor[]{p.left(), p.right()});
      }
   }

   public static void apply(Net.Cue p) {
      switch (p.kind()) {
         case 0:
            shake = 50;
            shakeStrength = 0.5F;
            break;
         case 1:
            shake = 115;
            shakeStrength = 1.6F;
            slide = 110;
            slideX = p.dx();
            slideZ = p.dz();
            break;
         case 2:
            shake = 45;
            shakeStrength = 0.7F;
            break;
         default:
            shake = 18;
            shakeStrength = 1.2F;
      }
   }

   public static void reset() {
      on = false;
      fog = 0.0F;
      Peril.clearWhiteout();
      wind = 0.15F;
      staminaShown = 100.0F;
      stamina = 100.0F;
      exhausted = false;
      resting = 0;
      water = 100.0F;
      cap = 100.0F;
      slide = 0;
      sliding = false;
      arrest = false;
      injury[0] = injury[1] = injury[2] = 0;
      shake = 0;
      risk = 0;
      grip[0] = grip[1] = null;
      gripDirty = 0;
      climbMode = 0;
      remote.clear();
      belay.clear();
      team.clear();
      broken.clear();
      packs.clear();
      load = 0.0F;
      ropeTop = null;
      hung = false;
   }

   public static Weather weather() {
      return Weather.values()[Math.floorMod(weather, Weather.values().length)];
   }

   public static void tick(double y, boolean sky) {
      exposed = sky;
      if (shake > 0) {
         shake--;
      }

      if (slide > 0) {
         slide--;
      }

      staminaShown = staminaShown + (stamina - staminaShown) * 0.3F;
      staminaAlpha = staminaAlpha + ((!(stamina < 99.5F) && !(cap < 92.0F) && !exhausted ? 0.0F : 1.0F) - staminaAlpha) * 0.12F;
      waterAlpha = waterAlpha + ((water < 60.0F ? 1.0F : 0.0F) - waterAlpha) * 0.12F;
      altitude = (float)Math.max(0.0, Math.min(1.0, (y - 170.0) / 120.0));
      Weather w = weather();
      float shelter = sky ? 1.0F : 0.25F;
      float fogTarget = !on ? 0.0F : altitude * shelter * (w == Weather.BLIZZARD ? 1.0F : (w == Weather.SNOW ? 0.55F : 0.0F));
      float windTarget = !on ? 0.15F : 0.15F + altitude * (w == Weather.BLIZZARD ? 0.85F : (w == Weather.WIND ? 0.6F : (w == Weather.SNOW ? 0.25F : 0.05F)));
      fog = fog + (fogTarget - fog) * 0.02F;
      Peril.easeWhiteout(on);
      wind = wind + (windTarget - wind) * 0.03F;
      float d = (float)Math.IEEEremainder((double)(windAngle - angle), Math.PI * 2);
      angle += d * 0.02F;
   }
}
