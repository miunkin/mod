package megamountain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Climbing from hold to hold. Each arm latches onto an {@link Anchor} within reach and the body hangs from whatever
 * the hands hold, so progress is made by moving one hand at a time. Player movement is client-authoritative: the
 * client decides what each hand holds and tells the server, which checks it, forgives the fall and counts the cost.
 */
public final class Climbing {
   public static final int NONE = 0;
   public static final int HANG = 1;
   public static final int UP = 2;
   public static final int DOWN = 3;
   public static final int TRAVERSE = 4;
   public static final int MANTLE = 5;
   public static final int LEFT = 0;
   public static final int RIGHT = 1;
   /** Holds that broke off on the server, and the game time they come back (frost and rubble settle again). */
   private static final java.util.Map<Anchor, Long> BROKEN = new java.util.concurrent.ConcurrentHashMap<>();

   static void breakHold(Level level, Anchor a) {
      BROKEN.values().removeIf(t -> t < level.getGameTime());
      BROKEN.put(a, level.getGameTime() + 6000L);
   }

   /** Whether a hold has broken off and is not there to be used. */
   public static boolean broken(Level level, Anchor a) {
      if (level.isClientSide) {
         Long until = ClientState.broken.get(a);
         return until != null && until > System.currentTimeMillis();
      } else {
         Long until = BROKEN.get(a);
         return until != null && until > level.getGameTime();
      }
   }

   /** How far a hold can be from the shoulders. */
   public static final double REACH = 1.5;
   /** How far ahead the climber can pick out a hold. */
   public static final double AIM = 3.5;
   /** Ticks a hand takes to travel to a new hold. */
   public static final int SWING = 5;
   /** The shoulders may come this far above the lower hand. */
   private static final double LOCK_OFF = 0.2;
   /** How far the climber's middle hangs from the face. */
   private static final double STAND_OFF = 0.7;

   private Climbing() {
   }

   public static Vec3 shoulder(Player p) {
      return new Vec3(p.getX(), p.getY() + 1.4, p.getZ());
   }

   public static InteractionHand hand(Player p, int arm) {
      return p.getMainArm() == HumanoidArm.LEFT == (arm == LEFT) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
   }

   public static int arm(Player p, InteractionHand hand) {
      return p.getMainArm() == HumanoidArm.LEFT == (hand == InteractionHand.MAIN_HAND) ? LEFT : RIGHT;
   }

   private static boolean axe(ItemStack stack) {
      return stack.is(ModItems.ICE_AXE.get());
   }

   /** A pick holds on anything climbable; an empty hand only on rock. */
   public static boolean usable(Player p, int arm, int kind) {
      ItemStack held = p.getItemInHand(hand(p, arm));
      return axe(held) ? kind != Anchor.NONE : kind == Anchor.ROCK && held.isEmpty();
   }

   /** Whether the climber could take a hold at all: with a pick, or with a bare hand for rock. */
   public static boolean canStart(Player p) {
      return MountainEvents.holdsAxe(p) || p.getMainHandItem().isEmpty() || p.getOffhandItem().isEmpty();
   }

   /** Whether either arm could use a hold of this kind with what it carries. */
   public static boolean usable(Player p, int kind) {
      return usable(p, LEFT, kind) || usable(p, RIGHT, kind);
   }

   /** What each arm holds, indexed by {@link #LEFT} and {@link #RIGHT}; null entries are free hands. */
   public static Anchor[] grips(Player p) {
      if (!p.level().isClientSide) {
         return MountainEvents.grips(p);
      } else {
         return p.isLocalPlayer() ? ClientState.grip : ClientState.remote.get(p.getId());
      }
   }

   public static int hands(Player p) {
      Anchor[] g = grips(p);
      return g == null ? 0 : (g[LEFT] != null ? 1 : 0) + (g[RIGHT] != null ? 1 : 0);
   }

   /** The side of the climber the wall is on, or null when no hand is on it. */
   public static Direction wall(Player p) {
      Anchor[] g = grips(p);
      if (g == null) {
         return null;
      }

      Anchor lead = p.isLocalPlayer() && g[ClientState.lead] != null ? g[ClientState.lead] : (g[LEFT] != null ? g[LEFT] : g[RIGHT]);
      return lead == null ? null : lead.face().getOpposite();
   }

   /** Where a free hand hangs. */
   public static Vec3 rest(Player p, int arm) {
      float yaw = p.yBodyRot * (float) (Math.PI / 180.0);
      double side = arm == LEFT ? 0.32 : -0.32;
      return new Vec3(p.getX() + Mth.cos(yaw) * side - Mth.sin(yaw) * 0.25, p.getY() + 0.95, p.getZ() + Mth.sin(yaw) * side + Mth.cos(yaw) * 0.25);
   }

   private static void release(int arm) {
      if (ClientState.grip[arm] != null) {
         ClientState.grip[arm] = null;
         ClientState.gripDirty |= 1 << arm;
      }
   }

   public static void releaseAll() {
      release(LEFT);
      release(RIGHT);
   }

   private static void latch(Player p, int arm, Anchor a, boolean pick) {
      Anchor old = ClientState.grip[arm];
      ClientState.handFrom[arm] = old != null ? old.point() : rest(p, arm);
      ClientState.handAt[arm] = p.tickCount;
      ClientState.grip[arm] = a;
      ClientState.lead = arm;
      ClientState.gripDirty |= 1 << arm;
      strike(p.level(), a, pick);
   }

   /** Chips and the sound of a pick biting, or of fingers closing on rock. */
   public static void strike(Level level, Anchor a, boolean pick) {
      Vec3 at = a.point();
      BlockState state = level.getBlockState(a.pos());

      for (int i = 0; i < (pick ? 9 : 3); i++) {
         level.addParticle(
            new BlockParticleOption(ParticleTypes.BLOCK, state),
            at.x + (level.random.nextDouble() - 0.5) * 0.2,
            at.y + (level.random.nextDouble() - 0.5) * 0.2,
            at.z + (level.random.nextDouble() - 0.5) * 0.2,
            a.face().getStepX() * 0.08,
            0.05,
            a.face().getStepZ() * 0.08
         );
      }

      if (pick) {
         level.playLocalSound(at.x, at.y, at.z, ModSounds.AXE_STRIKE.get(), SoundSource.PLAYERS, 0.8F, 0.9F + level.random.nextFloat() * 0.2F, false);
      } else {
         level.playLocalSound(at.x, at.y, at.z, SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.5F, 0.7F + level.random.nextFloat() * 0.2F, false);
      }
   }

   /**
    * A press of the button that belongs to one arm: attack for the left, use for the right.
    *
    * @param fresh false while the button is merely still held
    * @return whether the press was the climber's, so the game must not also dig or use an item with it
    */
   public static boolean click(Player p, int arm, boolean fresh) {
      Anchor[] g = ClientState.grip;
      boolean climbing = g[LEFT] != null || g[RIGHT] != null;
      ItemStack mine = p.getItemInHand(hand(p, arm));
      ItemStack other = p.getItemInHand(hand(p, 1 - arm));
      boolean tool = !mine.isEmpty() && !axe(mine);
      // The use button works whatever either hand carries, so a piton or a flask in the free hand still gets used.
      if (arm == RIGHT && (tool || !other.isEmpty() && !axe(other))) {
         return false;
      } else if (!fresh || tool || p.isSpectator() || p.getAbilities().flying || ClientState.exhausted) {
         return climbing;
      } else if (!climbing && !canStart(p)) {
         return false;
      } else if (p.isShiftKeyDown()) {
         boolean held = g[arm] != null;
         release(arm);
         return held || climbing;
      }

      Anchor aim = Anchor.aimed(p.level(), p.getEyePosition(), p.getLookAngle(), AIM);
      if (aim == null || broken(p.level(), aim) || shoulder(p).distanceTo(aim.point()) > REACH) {
         return climbing;
      } else if (aim.equals(g[LEFT]) || aim.equals(g[RIGHT])) {
         return true;
      } else if (!usable(p, arm, aim.kind(p.level()))) {
         p.displayClientMessage(Component.translatable("message.megamountain.need_axe"), true);
         // Empty-handed and not on the wall, the click stays the game's.
         return climbing || MountainEvents.holdsAxe(p);
      } else {
         latch(p, arm, aim, axe(mine));
         return true;
      }
   }

   /**
    * Moves the local player as the hands allow: forward pulls up, back lowers, sideways traverses, jump lets go. The
    * shoulders stay within reach of every hold that is held and cannot rise far above the lower one, so the only way
    * on is to move a hand.
    *
    * @return the climbing mode for the animation
    */
   public static int steer(Player p, float stamina, boolean jump) {
      Anchor[] g = ClientState.grip;

      for (int arm = 0; arm < 2; arm++) {
         Anchor a = g[arm];
         if (a != null && (ClientState.exhausted || !a.exists(p.level()) || !usable(p, arm, a.kind(p.level())))) {
            release(arm);
         }
      }

      if (g[LEFT] == null && g[RIGHT] == null) {
         return NONE;
      } else if (p.isInWater() || p.getAbilities().flying || p.isPassenger() || p.isSpectator()) {
         releaseAll();
         return NONE;
      }

      Direction dir = wall(p);
      double nx = dir.getStepX();
      double nz = dir.getStepZ();
      Vec3 v = p.getDeltaMovement();
      Vec3 c = shoulder(p);
      float yaw = p.getYRot() * (float) (Math.PI / 180.0);
      double sin = Mth.sin(yaw);
      double cos = Mth.cos(yaw);
      // Forward and back are up and down whichever hold the climber looks at; only the strafe keys traverse.
      double facing = -sin * nx + cos * nz >= 0.0 ? 1.0 : -1.0;
      double wx = ClientState.climbStrafe * cos;
      double wz = ClientState.climbStrafe * sin;
      double toward = Mth.clamp(ClientState.climbForward * facing, -1.0, 1.0);
      double along = Mth.clamp(-wx * nz + wz * nx, -1.0, 1.0);
      if (p.onGround() && toward <= 0.1) {
         // Standing with a hand on the wall: free to walk off, and the hand comes away when it can no longer reach.
         for (int arm = 0; arm < 2; arm++) {
            if (g[arm] != null && c.distanceTo(g[arm].point()) > REACH + 0.15) {
               release(arm);
            }
         }

         return g[LEFT] == null && g[RIGHT] == null ? NONE : HANG;
      }

      p.resetFallDistance();
      if (jump) {
         releaseAll();
         if (toward <= 0.1) {
            p.setDeltaMovement(v.x - nx * 0.24, Math.max(v.y, 0.12), v.z - nz * 0.24);
         }

         return NONE;
      }

      Anchor top = g[LEFT] == null || g[RIGHT] != null && g[RIGHT].point().y > g[LEFT].point().y ? g[RIGHT] : g[LEFT];
      int lip = top.pos().getY() + 1;
      BlockPos over = top.pos().above();
      if (toward > 0.1
         && lip - p.getY() < 2.7
         && c.y > top.point().y - 0.75
         && p.level().getBlockState(over).getCollisionShape(p.level(), over).isEmpty()
         && p.level().noCollision(p, p.getBoundingBox().move(nx * 0.8, lip - p.getY() + 0.02, nz * 0.8))) {
         // The top hold sits under a ledge with room to stand: haul over it.
         if (p.getY() + 0.2 >= lip) {
            releaseAll();
            p.setDeltaMovement(nx * 0.3, 0.14, nz * 0.3);
         } else {
            p.setDeltaMovement(nx * 0.03, 0.2, nz * 0.03);
         }

         return MANTLE;
      }

      boolean both = g[LEFT] != null && g[RIGHT] != null;
      double dy = 0.0;
      if (toward > 0.1) {
         dy = (stamina < 25.0F ? 0.05 : 0.09) * (both ? 1.0 : 0.6);
      } else if (toward < -0.1) {
         dy = -0.1;
      }

      double side = Math.abs(along) > 0.1 ? along * 0.07 : 0.0;
      int mode = dy > 0.0 ? UP : (dy < 0.0 ? DOWN : (side != 0.0 ? TRAVERSE : HANG));
      double tx = c.x - nz * side;
      double ty = c.y + dy;
      double tz = c.z + nx * side;
      double ceiling = Double.MAX_VALUE;

      for (int pass = 0; pass < 3; pass++) {
         for (Anchor a : g) {
            if (a != null) {
               Vec3 at = a.point();
               ceiling = Math.min(ceiling, at.y + LOCK_OFF);
               double dx = tx - at.x;
               double dyy = ty - at.y;
               double dz = tz - at.z;
               double d = Math.sqrt(dx * dx + dyy * dyy + dz * dz);
               if (d > REACH) {
                  double k = REACH / d;
                  tx = at.x + dx * k;
                  ty = at.y + dyy * k;
                  tz = at.z + dz * k;
               }
            }
         }

         ty = Math.min(ty, ceiling);
      }

      double mx = tx - c.x;
      double my = ty - c.y;
      double mz = tz - c.z;
      // Slide along the wall only; the pull into it is added below.
      double into = mx * nx + mz * nz;
      mx -= nx * into;
      mz -= nz * into;
      double len = Math.sqrt(mx * mx + my * my + mz * mz);
      if (len > 0.3) {
         mx *= 0.3 / len;
         my *= 0.3 / len;
         mz *= 0.3 / len;
      }

      if (Math.abs(my) < 0.005 && mode != TRAVERSE) {
         mode = HANG;
      }

      // Hang at arm's length off the face, where the holds above can be seen.
      Vec3 hold = g[ClientState.lead] != null ? g[ClientState.lead].point() : top.point();
      double gap = (hold.x - p.getX()) * nx + (hold.z - p.getZ()) * nz;
      double in = Mth.clamp((gap - STAND_OFF) * 0.5, -0.08, 0.12);
      p.setDeltaMovement(mx + nx * in, my, mz + nz * in);
      return mode;
   }
}
