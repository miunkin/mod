package megamountain;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The climbing rope as a real rope: it runs from the climber through the pieces they clipped, and a fall is stopped
 * when it comes tight, as far below the top piece as the climber was above it. The fall itself is the client's, like
 * all player movement; the server charges for the catch and decides whether the piton holds.
 */
public final class Belay {
   /** Pieces behind the top one, oldest last. */
   private static final String RUNNERS = "megamountain_runners";
   private static final int PIECES = 6;
   /** Rope between the climber and the top piece beyond the straight line. */
   public static final double SLACK = 1.0;
   /** The rope is this long; past it the climber is off belay. */
   public static final double ROPE = 40.0;

   private Belay() {
   }

   public static Vec3 point(BlockPos pos) {
      return Vec3.atCenterOf(pos);
   }

   public static Vec3 waist(Player p) {
      return p.position().add(0.0, 0.9, 0.0);
   }

   private static boolean here(Player p, CompoundTag data) {
      return data.contains(ModItems.ANCHOR) && p.level().dimension().location().toString().equals(data.getString(ModItems.ANCHOR_DIM));
   }

   /** The pieces the rope runs through, the top one first. */
   public static List<BlockPos> chain(Player p) {
      List<BlockPos> out = new ArrayList<>();
      CompoundTag data = p.getPersistentData();
      if (here(p, data)) {
         out.add(BlockPos.of(data.getLong(ModItems.ANCHOR)));

         for (long l : data.getLongArray(RUNNERS)) {
            out.add(BlockPos.of(l));
         }
      }

      return out;
   }

   private static void store(Player p, List<BlockPos> chain) {
      CompoundTag data = p.getPersistentData();
      if (chain.isEmpty()) {
         data.remove(ModItems.ANCHOR);
         data.remove(RUNNERS);
      } else {
         data.putLong(ModItems.ANCHOR, chain.get(0).asLong());
         data.putString(ModItems.ANCHOR_DIM, p.level().dimension().location().toString());
         data.putLongArray(RUNNERS, chain.subList(1, Math.min(chain.size(), PIECES)).stream().mapToLong(BlockPos::asLong).toArray());
      }
   }

   /** Clips the rope into a new top piece; the ones below stay on the rope. */
   public static void clip(Player p, BlockPos pos) {
      List<BlockPos> chain = chain(p);
      chain.remove(pos);
      chain.add(0, pos.immutable());
      store(p, chain);
      if (p instanceof ServerPlayer sp) {
         sync(sp);
      }
   }

   public static void sync(ServerPlayer p) {
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Belay(p.getId(), hasRope(p) ? chain(p) : List.of()));
   }

   public static boolean ownsRope(Player p) {
      // Not Inventory.contains: a rope that has held a fall is damaged and would not match a new one.
      return p.getInventory().hasAnyMatching(stack -> stack.is(ModItems.CLIMBING_ROPE.get()));
   }

   /** Whether the climber is on a rope: their own, or the one their partner tied them into. */
   public static boolean hasRope(Player p) {
      if (ownsRope(p)) {
         return true;
      }

      return p instanceof ServerPlayer sp && Team.mate(sp) != null && ownsRope(Team.mate(sp));
   }

   /** A fall held takes some life out of the rope. */
   private static boolean wear(ServerPlayer p, int amount) {
      for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
         ItemStack stack = p.getInventory().getItem(i);
         if (stack.is(ModItems.CLIMBING_ROPE.get())) {
            stack.setDamageValue(stack.getDamageValue() + amount);
            if (stack.getDamageValue() >= stack.getMaxDamage()) {
               stack.shrink(1);
            }

            return true;
         }
      }

      return false;
   }

   private static boolean holds(Level level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      return !level.isLoaded(pos) || st.is(ModBlocks.PITON.get()) || st.is(BlockTags.FENCES) || st.is(BlockTags.WALLS) || !st.isAir() && !st.is(BlockTags.REPLACEABLE);
   }

   /**
    * How likely a piton is to pull under a hard fall, from the rock it is driven into: most placements are sound, some
    * are in rotten rock, and ice or snow never holds a piton well.
    */
   public static double weakness(Level level, BlockPos piton) {
      BlockState st = level.getBlockState(piton);
      if (!st.is(ModBlocks.PITON.get())) {
         return 0.0;
      }

      Direction out = st.getValue(ModBlocks.PitonBlock.FACING);
      BlockPos rock = piton.relative(out.getOpposite());
      int kind = Anchor.surfaceKind(level, rock);
      double weak = Mth.clamp((0.35 - Anchor.soundness(rock)) * 2.5, 0.0, 0.85);
      return kind == Anchor.ROCK ? weak : Math.min(0.9, weak + 0.35);
   }

   /** Server, every tick: drop pieces that are gone, run out of rope, keep a hanging climber from being hurt or kicked. */
   static void tick(ServerPlayer p, MountainEvents.State s) {
      if (s.hung > 0) {
         s.hung--;
         p.resetFallDistance();
         p.connection.aboveGroundTickCount = 0;
         if (p.onGround()) {
            s.hung = 0;
         }
      }

      if (p.tickCount % 10 == 0) {
         List<BlockPos> chain = chain(p);
         if (!chain.isEmpty()) {
            boolean changed = chain.removeIf(pos -> !holds(p.level(), pos));
            if (!chain.isEmpty() && waist(p).distanceTo(point(chain.get(0))) > ROPE + 4.0) {
               chain.clear();
               changed = true;
               p.displayClientMessage(Component.translatable("message.megamountain.rope_out").withStyle(ChatFormatting.YELLOW), true);
            }

            if (changed) {
               store(p, chain);
            }
         }

         int sig = hasRope(p) ? chain.hashCode() : 0;
         if (sig != s.sentBelay || p.tickCount % 40 == 0 && sig != 0) {
            s.sentBelay = sig;
            sync(p);
         }
      }
   }

   /** The client's rope came tight at {@code speed} blocks a tick, or is still tight (speed 0). */
   static void caught(Player player, Net.Catch msg) {
      if (!(player instanceof ServerPlayer p) || p.onGround() && !Falls.sliding(p) || !hasRope(p)) {
         return;
      }

      List<BlockPos> chain = chain(p);
      MountainEvents.State s = MountainEvents.stateOf(p);
      // With nothing clipped the rope runs straight to the partner, who holds the fall if they are braced for it.
      ServerPlayer belayer = chain.isEmpty() ? Team.belayer(p) : null;
      if (chain.isEmpty() ? belayer == null : waist(p).distanceTo(point(chain.get(0))) > ROPE + 6.0) {
         return;
      }

      boolean fresh = s.hung == 0;
      s.hung = 30;
      p.resetFallDistance();
      float speed = Mth.clamp(msg.speed(), 0.0F, 4.0F);
      if (!fresh || speed < 0.3F) {
         return;
      }

      ServerLevel level = p.serverLevel();
      if (!wear(p, speed > 1.3F ? 2 : 1) && Team.mate(p) != null) {
         wear(Team.mate(p), speed > 1.3F ? 2 : 1);
      }

      MountainEvents.spend(p, 8.0F + 12.0F * speed);
      if (speed > 1.0F && !p.isCreative()) {
         // A long fall onto the rope is a hard stop.
         p.hurt(p.damageSources().fall(), (speed - 1.0F) * 5.0F * Config.harm());
         // Being hurt would send the server's idea of the velocity, a free fall, and throw the climber off the rope.
         p.hurtMarked = false;
         Falls.hardCatch(p, speed);
      }

      if (belayer != null) {
         level.playSound(null, p.blockPosition(), ModSounds.ROPE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
         Team.held(belayer, p, speed);
         return;
      }

      BlockPos top = chain.get(0);
      double pull = weakness(level, top) * Mth.clamp(speed, 0.5, 1.6);
      if (pull > 0.0 && p.getRandom().nextDouble() < pull) {
         BlockState st = level.getBlockState(top);
         Vec3 at = point(top);
         level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 14, 0.15, 0.15, 0.15, 0.05);
         level.destroyBlock(top, true);
         level.playSound(null, top, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
         chain.remove(0);
         store(p, chain);
         s.hung = 0;
         s.sentBelay = chain.hashCode();
         sync(p);
         p.displayClientMessage(Component.translatable("message.megamountain.piton_ripped").withStyle(ChatFormatting.RED), true);
      } else {
         level.playSound(null, p.blockPosition(), ModSounds.ROPE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
         p.displayClientMessage(Component.translatable("message.megamountain.rope_caught").withStyle(ChatFormatting.GREEN), true);
      }
   }

   /**
    * Client, every tick: while the climber stands or holds on, the rope pays out to them; once they are off, it is that
    * long and no longer, and stops them where it comes tight. Sneak lowers a hanging climber, jump hauls them up.
    *
    * @return whether the climber is hanging on the rope
    */
   public static boolean local(Player p, boolean jump) {
      List<BlockPos> chain = ClientState.belay.get(p.getId());
      if (chain == null || chain.isEmpty()) {
         ClientState.ropeTop = null;
         return partner(p, jump);
      }

      BlockPos top = chain.get(0);
      Vec3 a = point(top);
      Vec3 w = waist(p);
      boolean changed = !top.equals(ClientState.ropeTop);
      boolean ripped = changed && ClientState.ropeTop != null && ClientState.hung;
      if (ripped) {
         // The top piece pulled: the rope now runs on from the one below it.
         ClientState.ropeLen += point(ClientState.ropeTop).distanceTo(a);
         ClientState.hung = false;
      }

      ClientState.ropeTop = top;
      // A roped climber sliding down a slope is stopped by the rope like one falling off a wall.
      boolean secure = secure(p);
      if (secure || changed && !ripped) {
         ClientState.ropeLen = w.distanceTo(a) + SLACK;
         ClientState.hung = false;
         if (secure) {
            return false;
         }
      }

      if (ClientState.ropeLen > ROPE) {
         return false;
      }

      return taut(p, a, w, jump, 0.05);
   }

   private static boolean secure(Player p) {
      return p.onGround() && !ClientState.sliding
         || Climbing.hands(p) > 0
         || p.isInWater()
         || p.getAbilities().flying
         || p.isFallFlying()
         || p.isPassenger()
         || p.isSpectator()
         || MountainEvents.onRope(p);
   }

   /**
    * Client: nothing clipped, but tied to a partner. The rope runs straight to them and they are the anchor for as long
    * as they have their feet on the ground or their hands on the rock; hauling up is quicker with them taking in.
    */
   private static boolean partner(Player p, boolean jump) {
      Integer id = ClientState.team.get(p.getId());
      if (id == null || !(p.level().getEntity(id) instanceof Player mate) || !mate.isAlive()) {
         ClientState.hung = false;
         return false;
      }

      Vec3 a = waist(mate);
      Vec3 w = waist(p);
      boolean braced = mate.onGround() || Climbing.hands(mate) > 0;
      if (secure(p) || !braced) {
         ClientState.ropeLen = w.distanceTo(a) + SLACK;
         ClientState.hung = false;
         return false;
      }

      return ClientState.ropeLen <= ROPE && taut(p, a, w, jump, 0.09);
   }

   /** Stops the climber where the rope from {@code a} comes tight; sneak pays it out, jump takes it in. */
   private static boolean taut(Player p, Vec3 a, Vec3 w, boolean jump, double haul) {
      Vec3 v = p.getDeltaMovement();
      Vec3 next = w.add(v);
      if (next.distanceTo(a) <= ClientState.ropeLen) {
         if (ClientState.hung && w.distanceTo(a) < ClientState.ropeLen - 0.6) {
            ClientState.hung = false;
         }

         return ClientState.hung;
      }

      Vec3 dir = next.subtract(a).normalize();
      double radial = v.dot(dir);
      if (!ClientState.hung || p.tickCount % 15 == 0) {
         PacketDistributor.sendToServer(new Net.Catch(ClientState.hung ? 0.0F : (float) Math.max(0.0, radial)));
      }

      ClientState.hung = true;
      if (p.isShiftKeyDown()) {
         ClientState.ropeLen = Math.min(ROPE, ClientState.ropeLen + 0.14);
      } else if (jump) {
         ClientState.ropeLen = Math.max(1.2, ClientState.ropeLen - haul);
      }

      Vec3 to = a.add(dir.scale(ClientState.ropeLen)).subtract(w);
      // The swing dies down rather than going on for ever.
      p.setDeltaMovement(to.x * 0.97, to.y, to.z * 0.97);
      p.resetFallDistance();
      return true;
   }
}
