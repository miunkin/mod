package megamountain;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ice-axe climbing. Player movement is client-authoritative, so the wall is steered on the client from the real
 * movement keys; the server only has to forgive the fall and account for stamina.
 */
public final class Climbing {
   public static final int NONE = 0;
   public static final int HANG = 1;
   public static final int UP = 2;
   public static final int DOWN = 3;
   public static final int TRAVERSE = 4;
   public static final int MANTLE = 5;
   /** Ticks between two placements of the same axe. */
   public static final int STROKE = 7;
   private static final double REACH = 0.08;

   private Climbing() {
   }

   /** The side the wall is on, preferring the one the climber faces; null when only a corner touches. */
   public static Direction wall(Player p) {
      AABB box = p.getBoundingBox().deflate(0.0, 0.1, 0.0);
      float yaw = p.getYRot() * (float) (Math.PI / 180.0);
      double lx = -Mth.sin(yaw);
      double lz = Mth.cos(yaw);
      Direction best = null;
      double bestDot = -2.0;

      for (Direction d : Direction.Plane.HORIZONTAL) {
         if (!p.level().noCollision(p, box.move(d.getStepX() * REACH, 0.0, d.getStepZ() * REACH))) {
            double dot = lx * d.getStepX() + lz * d.getStepZ();
            if (dot > bestDot) {
               bestDot = dot;
               best = d;
            }
         }
      }

      return best;
   }

   /** Strength of the pull through one stroke: hard just after the pick bites, easing off while reaching again. */
   public static double pull(float stroke) {
      double s = Math.sin(Math.PI * stroke);
      return 0.45 + 1.1 * s * s;
   }

   /**
    * Steers the local player on the wall: into the wall climbs, back down-climbs, sideways traverses, sneak locks
    * off, no input hangs, jump pushes off.
    *
    * @param stuck   steep ice with a single axe: no upward progress
    * @param engaged whether the axe was already planted last tick
    * @return the climbing mode for the animation
    */
   public static int steer(Player p, float stamina, boolean stuck, boolean jump, boolean engaged) {
      Vec3 v = p.getDeltaMovement();
      Direction dir = wall(p);
      if (dir == null) {
         if (!engaged) {
            return NONE;
         }

         p.resetFallDistance();
         p.setDeltaMovement(v.x, p.isShiftKeyDown() ? 0.0 : Math.max(v.y, -0.07), v.z);
         return HANG;
      } else {
         float yaw = p.getYRot() * (float) (Math.PI / 180.0);
         double sin = Mth.sin(yaw);
         double cos = Mth.cos(yaw);
         double wx = p.xxa * cos - p.zza * sin;
         double wz = p.zza * cos + p.xxa * sin;
         double len = Math.sqrt(wx * wx + wz * wz);
         if (len > 1.0) {
            wx /= len;
            wz /= len;
         }

         double nx = dir.getStepX();
         double nz = dir.getStepZ();
         double toward = wx * nx + wz * nz;
         double along = -wx * nz + wz * nx;
         boolean sneak = p.isShiftKeyDown();
         if (!engaged && !sneak && toward <= 0.1) {
            // Merely brushing past a wall: the axe only bites when it is swung at it.
            return NONE;
         }

         p.resetFallDistance();
         if (jump && !sneak && toward <= 0.1) {
            p.setDeltaMovement(v.x - nx * 0.24, Math.max(v.y, 0.12), v.z - nz * 0.24);
            return NONE;
         } else {
            double vy;
            int mode;
            if (sneak) {
               vy = 0.0;
               mode = HANG;
               along = 0.0;
            } else if (toward > 0.1) {
               if (stuck) {
                  vy = Math.max(v.y, -0.07);
                  mode = HANG;
               } else {
                  vy = (stamina < 25.0F ? 0.085 : 0.14) * pull((p.tickCount % STROKE + 0.5F) / STROKE);
                  mode = UP;
                  // The lip is within reach: haul over it instead of inching.
                  if (p.level().noCollision(p, p.getBoundingBox().move(nx * 0.3, 1.0, nz * 0.3))) {
                     vy = Math.max(vy, 0.2);
                     mode = MANTLE;
                  }
               }
            } else if (toward < -0.1) {
               vy = -0.1;
               mode = DOWN;
            } else {
               vy = 0.0;
               mode = Math.abs(along) > 0.1 ? TRAVERSE : HANG;
            }

            // Stay on the wall whatever the keys say, and move along it at a deliberate pace.
            double in = Math.max(v.x * nx + v.z * nz, 0.03);
            double side = Math.abs(along) > 0.1 ? along * 0.07 : 0.0;
            p.setDeltaMovement(nx * in - nz * side, vy, nz * in + nx * side);
            return mode;
         }
      }
   }
}
