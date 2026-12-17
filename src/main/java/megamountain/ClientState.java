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
   /** Local player's {@link Climbing} mode this tick. */
   public static volatile int climbMode;
   public static volatile float cap = 100.0F;
   public static volatile float water = 100.0F;
   public static float waterAlpha;
   public static volatile float stamina = 100.0F;
   public static volatile int shake;
   public static volatile float shakeStrength;
   public static volatile int slide;
   public static volatile float slideX;
   public static volatile float slideZ;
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
      wind = 0.15F;
      staminaShown = 100.0F;
      stamina = 100.0F;
      exhausted = false;
      resting = 0;
      water = 100.0F;
      cap = 100.0F;
      slide = 0;
      shake = 0;
      risk = 0;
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
      wind = wind + (windTarget - wind) * 0.03F;
      float d = (float)Math.IEEEremainder((double)(windAngle - angle), Math.PI * 2);
      angle += d * 0.02F;
   }
}
