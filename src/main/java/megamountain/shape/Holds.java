package megamountain.shape;

/**
 * Where rock offers holds. A wall is not evenly featured: crack lines run up it and peter out, breaks cross it, and
 * between them lie broken patches and blank slab. Everything follows from position alone, so every wall can be read
 * from below and client and server agree on it.
 */
public final class Holds {
   private static final long SEED = 0x6d6567616d6f756eL;

   private Holds() {
   }

   /**
    * The chance that a spot on a rock face is a hold.
    *
    * @param along the block's coordinate along the wall
    * @param depth its coordinate into the wall
    */
   public static double rock(int along, int y, int depth) {
      // Shifting with depth keeps a stepped wall continuous and makes the next wall behind it different.
      double s = along + 0.61 * depth;
      double patch = Noise.perlin(SEED, s / 6.0, y / 8.0);
      double chance = Math.max(0.03, Math.min(0.7, 0.2 + 0.95 * patch));
      double crack = Math.abs(Noise.perlin(SEED + 1L, s / 5.5, y / 38.0));
      if (crack < 0.16 && Noise.perlin(SEED + 2L, s / 9.0, y / 13.0) > -0.2) {
         chance = Math.max(chance, 0.88);
      }

      double shelf = Math.abs(Noise.perlin(SEED + 3L, s / 34.0, y / 4.5));
      if (shelf < 0.1 && Noise.perlin(SEED + 4L, s / 11.0, y / 9.0) > 0.0) {
         chance = Math.max(chance, 0.8);
      }

      return chance;
   }
}
