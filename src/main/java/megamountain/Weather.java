package megamountain;

import megamountain.shape.Mountain;
import megamountain.shape.Noise;
import net.minecraft.network.chat.Component;

public enum Weather {
   CLEAR("weather.megamountain.clear"),
   WIND("weather.megamountain.wind"),
   SNOW("weather.megamountain.snow"),
   BLIZZARD("weather.megamountain.blizzard");

   public static final int SLOT = 6000;
   public final String label;

   public Component text() {
      return Component.translatable(this.label);
   }

   private static volatile Weather forced;
   private static volatile long forcedUntil;

   private Weather(String label) {
      this.label = label;
   }

   public static void force(Weather w, long until) {
      forced = w;
      forcedUntil = until;
   }

   public static Weather at(Mountain m, long gameTime) {
      Weather f = forced;
      if (f != null && gameTime < forcedUntil) {
         return f;
      } else {
         double r = Noise.unit(Noise.hash(m.seed + 777L, (int)(gameTime / 6000L), 3));
         // A stormy mountain has fewer clear spells and more of its bad weather is snow and blizzard.
         double s = Peril.storm(m);
         double blizzard = Math.min(0.4, 0.13 * s);
         double snow = 0.2 * (0.5 + 0.5 * s);
         double clear = Math.max(0.15, 0.42 - 0.2 * (s - 1.0));
         return r < clear ? CLEAR : (r >= 1.0 - blizzard ? BLIZZARD : (r >= 1.0 - blizzard - snow ? SNOW : WIND));
      }
   }

   public static double windAngle(Mountain m, long gameTime) {
      return Noise.unit(Noise.hash(m.seed + 778L, (int)(gameTime / 6000L), 5)) * Math.PI * 2.0;
   }
}
