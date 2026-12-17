package megamountain;

import megamountain.shape.Holds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * A hold on a wall: one of two fixed spots on the side of a block. Where the holds are follows from the block's
 * position alone, so client and server agree on them without anything being stored.
 */
public record Anchor(BlockPos pos, Direction face, int slot) {
   public static final int NONE = 0;
   /** Cracks and edges: a bare hand will do. */
   public static final int ROCK = 1;
   /** Ice takes a pick anywhere, and nothing else. */
   public static final int ICE = 2;
   /** Snow and earth: a pick holds, fingers do not. */
   public static final int SOFT = 3;

   private static long hash(BlockPos pos, Direction face, int slot) {
      long h = pos.asLong() * -7046029254386353131L + face.get3DDataValue() * -4417276706812531889L + slot * 1609587929392839161L;
      h = (h ^ h >>> 30) * -4658895280553007687L;
      h = (h ^ h >>> 27) * -7723592293110705685L;
      return h ^ h >>> 31;
   }

   /** 0..1 from the hash, a different value for each {@code n}. */
   private static double unit(long h, int n) {
      return (double)(h >>> n * 16 & 0xFFFFL) / 65535.0;
   }

   private static int surface(BlockGetter level, BlockPos pos, Direction face) {
      BlockState st = level.getBlockState(pos);
      // Chests and furnaces are for opening, not for climbing.
      if (st.isAir() || st.hasBlockEntity() || !st.isFaceSturdy(level, pos, face)) {
         return NONE;
      }

      BlockPos front = pos.relative(face);
      BlockState f = level.getBlockState(front);
      if (!f.getCollisionShape(level, front).isEmpty() || !f.getFluidState().isEmpty()) {
         return NONE;
      } else if (MountainEvents.icy(st)) {
         return ICE;
      } else if (st.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
         return SOFT;
      } else {
         return st.is(BlockTags.MINEABLE_WITH_PICKAXE) ? ROCK : NONE;
      }
   }

   /** What the face offers a climber. A lone step is not a wall and offers nothing. */
   public static int kind(BlockGetter level, BlockPos pos, Direction face) {
      if (face.getAxis().isVertical()) {
         return NONE;
      }

      int kind = surface(level, pos, face);
      return kind != NONE && (surface(level, pos.above(), face) != NONE || surface(level, pos.below(), face) != NONE) ? kind : NONE;
   }

   public static Anchor get(BlockGetter level, BlockPos pos, Direction face, int slot) {
      int kind = kind(level, pos, face);
      if (kind == NONE) {
         return null;
      }

      // Ice takes a pick anywhere and snow nearly so; rock has to be read for its cracks and blank slabs.
      boolean x = face.getAxis() == Direction.Axis.Z;
      double chance = kind == ICE
         ? 1.0
         : (kind == ROCK ? Holds.rock(x ? pos.getX() : pos.getZ(), pos.getY(), x ? pos.getZ() : pos.getX()) : 0.6);
      return unit(hash(pos, face, slot), 0) < chance ? new Anchor(pos.immutable(), face, slot) : null;
   }

   public int kind(BlockGetter level) {
      return kind(level, this.pos, this.face);
   }

   /** What a block is made of to a climber, whichever way it faces. */
   public static int surfaceKind(BlockGetter level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      if (MountainEvents.icy(st)) {
         return ICE;
      } else if (st.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
         return SOFT;
      } else {
         return st.is(BlockTags.MINEABLE_WITH_PICKAXE) ? ROCK : NONE;
      }
   }

   /** 0 for rotten rock to 1 for sound, fixed for each block. */
   public static double soundness(BlockPos pos) {
      return unit(hash(pos, Direction.UP, 2), 1);
   }

   /**
    * How many ticks of a climber's full weight a loose hold bears before it breaks off, or 0 for a sound one. Loose
    * flakes, rotten ice and above all snow let go; which holds are loose is fixed, so a wall can be read.
    */
   public int life(BlockGetter level) {
      int kind = this.kind(level);
      double share = kind == ICE ? 0.14 : (kind == ROCK ? 0.2 : 0.38);
      double q = unit(hash(this.pos, this.face, this.slot), 3);
      return kind != NONE && q < share ? 50 + (int)(q / share * 90.0) : 0;
   }

   public boolean exists(BlockGetter level) {
      return get(level, this.pos, this.face, this.slot) != null;
   }

   /** Where the pick or the fingers go, just proud of the face. */
   public Vec3 point() {
      long h = hash(this.pos, this.face, this.slot);
      double u = (this.slot == 0 ? -0.25 : 0.25) + (unit(h, 1) - 0.5) * 0.22;
      double v = (unit(h, 2) - 0.5) * 0.54;
      Direction side = this.face.getClockWise();
      return new Vec3(
         this.pos.getX() + 0.5 + this.face.getStepX() * 0.52 + side.getStepX() * u,
         this.pos.getY() + 0.5 + v,
         this.pos.getZ() + 0.5 + this.face.getStepZ() * 0.52 + side.getStepZ() * u
      );
   }

   /** The hold nearest to where the climber is looking, or null when the look does not land near one. */
   public static Anchor aimed(Level level, Vec3 eye, Vec3 look, double range) {
      BlockHitResult hit = level.clip(
         new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())
      );
      if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection().getAxis().isVertical()) {
         return null;
      }

      Direction face = hit.getDirection();
      Direction side = face.getClockWise();
      Anchor best = null;
      double bestDist = 0.45 * 0.45;

      for (int dy = -1; dy <= 1; dy++) {
         for (int ds = -1; ds <= 1; ds++) {
            BlockPos pos = hit.getBlockPos().offset(side.getStepX() * ds, dy, side.getStepZ() * ds);

            for (int slot = 0; slot < 2; slot++) {
               Anchor a = get(level, pos, face, slot);
               if (a != null) {
                  double d = a.point().distanceToSqr(hit.getLocation());
                  if (d < bestDist) {
                     bestDist = d;
                     best = a;
                  }
               }
            }
         }
      }

      return best;
   }

   public static void write(FriendlyByteBuf buf, Anchor a) {
      buf.writeBoolean(a != null);
      if (a != null) {
         buf.writeBlockPos(a.pos);
         buf.writeByte(a.face.get3DDataValue());
         buf.writeByte(a.slot);
      }
   }

   public static Anchor read(FriendlyByteBuf buf) {
      if (!buf.readBoolean()) {
         return null;
      }

      BlockPos pos = buf.readBlockPos();
      Direction face = Direction.from3DDataValue(buf.readByte());
      return new Anchor(pos, face, buf.readByte() & 1);
   }
}
