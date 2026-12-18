package megamountain;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.WeakHashMap;
import megamountain.shape.Mountain;
import megamountain.shape.Mountains;
import megamountain.shape.Noise;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What makes one mountain more dangerous than the next: the multipliers of its {@link Mountain.Peril} applied to the
 * odds, the share of loose holds told to the client, and the dangers only a volcano has.
 */
public final class Peril {
   /** The kinds of mountain by the name /megamountain locate takes, in the order of {@code Mountain.A_*}. */
   private static final String[] KINDS = new String[]{"pyramid", "tower", "dome", "ridge", "wall", "sawtooth", "volcano", "table", "spire", "icecap"};
   private static final ChatFormatting[] GRADE = new ChatFormatting[]{
      ChatFormatting.GREEN, ChatFormatting.YELLOW, ChatFormatting.GOLD, ChatFormatting.RED, ChatFormatting.DARK_RED
   };
   private static final double ROCK = 0.2;
   private static final double ICE = 0.14;
   private static final WeakHashMap<ServerPlayer, Peril.Seen> SEEN = new WeakHashMap<>();
   /** Client: the shares of loose holds on the mountain the local player is on. */
   private static volatile float rockHere = (float)ROCK;
   private static volatile float iceHere = (float)ICE;
   /** Client: how blind the whiteout makes the local player, 0 to 1, where it is heading and where it has got to. */
   private static volatile float whiteGoal;
   private static float white;

   private Peril() {
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      event.registrar("1").playToClient(Peril.Sync.TYPE, Peril.Sync.CODEC, (payload, ctx) -> {
         rockHere = payload.rock();
         iceHere = payload.ice();
      }).playToClient(Peril.Whiteout.TYPE, Peril.Whiteout.CODEC, (payload, ctx) -> whiteGoal = payload.level());
   }

   private static boolean casual() {
      return Config.difficulty() == Config.Difficulty.CASUAL;
   }

   /** CASUAL takes the edge off the worst mountains: what a mountain adds to the usual odds counts half. */
   private static double eased(double mult) {
      return casual() && mult > 1.0 ? 1.0 + (mult - 1.0) * 0.5 : mult;
   }

   /** One chance in this many, for something that happens one time in n on an average mountain. */
   static int odds(int n, double mult) {
      return Math.max(2, (int)((double)n / ((double)Config.hazard() * Math.max(0.05, eased(mult)))));
   }

   static double storm(Mountain m) {
      return casual() ? Math.min(1.0, m.peril.storm()) : m.peril.storm();
   }

   static int chill(Mountain m) {
      return casual() ? 0 : m.peril.chill();
   }

   private static double looseRock(Mountain m) {
      return casual() ? Math.min(ROCK, m.peril.looseRock()) : m.peril.looseRock();
   }

   private static double looseIce(Mountain m) {
      return casual() ? Math.min(ICE, m.peril.looseIce()) : m.peril.looseIce();
   }

   /** The share of the holds of a kind that are loose where a block stands: every mountain has its own rock. */
   static double loose(BlockGetter level, BlockPos pos, int kind) {
      double rock = ROCK;
      double ice = ICE;
      if (level instanceof ServerLevel sl) {
         Mountain m = sl.dimension() == Level.OVERWORLD
            ? Mountains.at(sl.getSeed(), pos.getX(), pos.getZ(), sl.getMaxBuildHeight(), Config.params())
            : null;
         if (m != null) {
            rock = looseRock(m);
            ice = looseIce(m);
         }
      } else if (level instanceof Level l && l.isClientSide) {
         rock = rockHere;
         ice = iceHere;
      }

      return kind == Anchor.ICE ? ice : (kind == Anchor.ROCK ? rock : 0.38);
   }

   public static Component grade(Mountain m) {
      return Component.translatable("grade.megamountain." + m.peril.grade()).withStyle(GRADE[m.peril.grade() - 1]);
   }

   public static Component dangers(Mountain m) {
      if (m.peril.dangers().isEmpty()) {
         return Component.translatable("danger.megamountain.none");
      } else {
         MutableComponent out = Component.empty();

         for (String d : m.peril.dangers()) {
            if (!out.getSiblings().isEmpty()) {
               out.append(", ");
            }

            out.append(Component.translatable(d));
         }

         return out;
      }
   }

   /** One line on how dangerous a mountain is and what to beware of. */
   static Component brief(Mountain m) {
      return Component.translatable("command.megamountain.locate_danger", grade(m), dangers(m));
   }

   static Component report(Mountain m) {
      return Component.translatable("message.megamountain.report.danger", Names.character(m), grade(m), dangers(m));
   }

   /**
    * How blind a climber on an ice cap is. There is nothing on the ice to see by: falling snow takes everything, blown
    * snow most of it, and now and then flat light under high cloud wipes out the horizon in fair weather too.
    */
   private static float whiteout(ServerPlayer p, Mountain m) {
      if (m == null || m.archetype != Mountain.A_ICECAP || p.getY() <= (double)(250 + m.snowOffset)) {
         return 0.0F;
      } else {
         ServerLevel level = p.serverLevel();
         long time = level.getGameTime();
         Weather w = Weather.at(m, time);
         boolean flat = Noise.unit(Noise.hash(m.seed + 779L, (int)(time / 2400L), 9)) < 0.3;
         float v = w == Weather.BLIZZARD ? 1.0F : (w == Weather.SNOW ? 0.85F : (w == Weather.WIND ? (flat ? 0.6F : 0.3F) : (flat ? 0.5F : 0.0F)));
         return v * (casual() ? 0.5F : 1.0F) * (level.canSeeSky(p.blockPosition().above()) ? 1.0F : 0.2F);
      }
   }

   /** Client: how far the whiteout has closed in round the local player, 0 to 1. */
   public static float whiteout() {
      return white;
   }

   /** Client, every tick: the murk closes in and lifts over a few seconds. */
   public static void easeWhiteout(boolean on) {
      white += ((on ? whiteGoal : 0.0F) - white) * 0.03F;
   }

   public static void clearWhiteout() {
      whiteGoal = 0.0F;
      white = 0.0F;
   }

   static Mountain nearest(CommandSourceStack src, int kind) {
      ServerLevel level = src.getServer().overworld();
      return Mountains.nearestOf(
         level.getSeed(), (int)src.getPosition().x, (int)src.getPosition().z, level.getMaxBuildHeight(), Config.params(), 6, kind
      );
   }

   static Component kind(int kind) {
      return Component.literal(KINDS[kind]);
   }

   /** /megamountain locate, and locate followed by a kind to find the nearest mountain of that kind. */
   static LiteralArgumentBuilder<CommandSourceStack> locate() {
      LiteralArgumentBuilder<CommandSourceStack> locate = Commands.literal("locate").executes(ctx -> MountainEvents.locate(ctx.getSource(), -1));

      for (int k = 0; k < KINDS.length; k++) {
         int kind = k;
         locate.then(Commands.literal(KINDS[k]).executes(ctx -> MountainEvents.locate(ctx.getSource(), kind)));
      }

      return locate;
   }

   static void guide(CommandSourceStack src) {
      for (String line : new String[]{"guide.megamountain.kinds", "guide.megamountain.icecap", "guide.megamountain.grades"}) {
         src.sendSuccess(() -> Component.literal("- ").append(Component.translatable(line)).withStyle(ChatFormatting.GRAY), false);
      }
   }

   /** Once a second for every player, on a mountain or off it. */
   static void tick(ServerPlayer p, Mountain m) {
      Peril.Seen s = SEEN.computeIfAbsent(p, k -> new Peril.Seen());
      float rock = (float)(m == null ? ROCK : looseRock(m));
      float ice = (float)(m == null ? ICE : looseIce(m));
      if (rock != s.rock || ice != s.ice) {
         s.rock = rock;
         s.ice = ice;
         PacketDistributor.sendToPlayer(p, new Peril.Sync(rock, ice));
      }

      float white = whiteout(p, m);
      if (white != s.white) {
         if (white >= 0.5F && s.white < 0.5F) {
            p.displayClientMessage(Component.translatable("message.megamountain.flat_light").withStyle(ChatFormatting.RED), true);
         }

         s.white = white;
         PacketDistributor.sendToPlayer(p, new Peril.Whiteout(white));
      }

      if (m != null) {
         if (s.seed != m.seed || !s.met) {
            // Coming onto a mountain, a climber is told what it is.
            s.seed = m.seed;
            s.met = true;
            p.displayClientMessage(Component.translatable("message.megamountain.arrive", Names.character(m), grade(m), dangers(m)), false);
         }

         if (m.archetype == Mountain.A_VOLCANO) {
            volcano(p, m, s);
         }
      }
   }

   private static void volcano(ServerPlayer p, Mountain m, Peril.Seen s) {
      ServerLevel level = p.serverLevel();
      RandomSource r = p.getRandom();

      for (int[] v : m.vents(p.getBlockX(), p.getBlockZ(), 24)) {
         level.sendParticles(p, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, v[0] + 0.5, v[2] + 1.1, v[1] + 0.5, 0, 0.0, 0.07, 0.0, 1.0);
         level.sendParticles(p, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, v[0] + 0.3 + r.nextDouble() * 0.4, v[2] + 1.1, v[1] + 0.3 + r.nextDouble() * 0.4, 0, 0.0, 0.05, 0.0, 1.0);
      }

      double moved = Math.hypot(p.getX() - s.x, p.getZ() - s.z);
      s.x = p.getX();
      s.z = p.getZ();
      s.cooldown = Math.max(0, s.cooldown - 1);
      if (!Config.HAZARDS.get() || p.isCreative() || p.isSpectator()) {
         s.gas = 0;
         return;
      }

      double gas = m.gas(p.getX(), p.getY(), p.getZ());
      if (gas > 0.0 && !ModItems.maskHasOxygen(p.getItemBySlot(EquipmentSlot.HEAD))) {
         s.gas = Math.min(30, s.gas + (gas >= 0.5 ? 2 : 1));
         if (s.gas >= 6) {
            // A few breaths of grace, then it burns the lungs: worst at the bottom of the crater.
            p.hurt(MountainEvents.source(level, "gas"), (float)(1.0 + 2.0 * gas) * Config.harm());
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false, false));
            if (gas > 0.6) {
               p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false, false));
            }

            p.displayClientMessage(Component.translatable("message.megamountain.gas").withStyle(ChatFormatting.RED), true);
         } else {
            p.displayClientMessage(Component.translatable("message.megamountain.gas_near").withStyle(ChatFormatting.YELLOW), true);
         }
      } else {
         s.gas = Math.max(0, s.gas - 2);
      }

      BlockPos feet = p.blockPosition();
      if (s.cooldown == 0 && m.underCrater(p.getX(), p.getZ()) && level.canSeeSky(feet.above()) && r.nextInt(odds(700, m.peril.bombs())) == 0) {
         bombs(level, p, m);
         s.cooldown = 60;
      }

      // Ash and scoria lie at the angle of rest and go out from under a boot.
      if (p.onGround() && !p.isShiftKeyDown() && moved > 1.5 && level.getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ())).is(Blocks.GRAVEL)) {
         Mountain.Col c = new Mountain.Col();
         m.column(feet.getX() + 3, feet.getZ(), c);
         double gx = c.top;
         m.column(feet.getX() - 3, feet.getZ(), c);
         gx -= c.top;
         m.column(feet.getX(), feet.getZ() + 3, c);
         double gz = c.top;
         m.column(feet.getX(), feet.getZ() - 3, c);
         gz -= c.top;
         double g = Math.hypot(gx, gz);
         if (g / 6.0 >= 0.5 && !Falls.tripped(p) && r.nextInt((MountainEvents.holdsAxe(p) ? 14 : 6) * (casual() ? 2 : 1)) == 0 && !Falls.warn(p)) {
            p.playNotifySound(SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
            // Where the cone is steep enough the climber goes down with the scree.
            if (!Falls.trip(p, "message.megamountain.slip_ash")) {
               p.setDeltaMovement(-gx / g * 0.6, 0.1, -gz / g * 0.6);
               p.hurtMarked = true;
               p.displayClientMessage(Component.translatable("message.megamountain.slip_ash").withStyle(ChatFormatting.YELLOW), true);
            }
         }
      }
   }

   /** The crater throws out a handful of glowing blocks that come down round the climber a few seconds later. */
   private static void bombs(ServerLevel level, ServerPlayer p, Mountain m) {
      RandomSource r = p.getRandom();
      double away = Math.hypot(p.getX() - m.cx, p.getZ() - m.cz);
      double dx = away < 1.0 ? 0.0 : (p.getX() - m.cx) / away;
      double dz = away < 1.0 ? 0.0 : (p.getZ() - m.cz) / away;
      level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 4.0F, 0.5F);
      level.playSound(null, p.blockPosition(), ModSounds.RUMBLE.get(), SoundSource.AMBIENT, 2.0F, 0.7F);
      p.displayClientMessage(Component.translatable("message.megamountain.bombs").withStyle(ChatFormatting.RED), true);
      int count = 4 + r.nextInt(4);

      for (int i = 0; i < count; i++) {
         double reach = i == 0 ? 3.0 : 11.0;
         double a = r.nextDouble() * Math.PI * 2.0;
         double d = Math.sqrt(r.nextDouble()) * reach;
         int up = 45 + r.nextInt(30);
         // They fly outward from the crater, so they start short of where they land.
         BlockPos from = BlockPos.containing(p.getX() + Math.cos(a) * d - dx * up * 0.12, Math.min(p.getY() + up, level.getMaxBuildHeight() - 2), p.getZ() + Math.sin(a) * d - dz * up * 0.12);
         if (level.isLoaded(from) && level.isEmptyBlock(from)) {
            FallingBlockEntity bomb = FallingBlockEntity.fall(level, from, Blocks.MAGMA_BLOCK.defaultBlockState());
            bomb.setHurtsEntities(2.0F, 12);
            bomb.dropItem = false;
            bomb.setDeltaMovement(dx * 0.12, -0.3, dz * 0.12);
            bomb.hurtMarked = true;
            level.sendParticles(ParticleTypes.LAVA, from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
         }
      }
   }

   private static final class Seen {
      long seed;
      boolean met;
      float rock = (float)ROCK;
      float ice = (float)ICE;
      /** Below nothing, so that a player who has just come in is always told. */
      float white = -1.0F;
      int gas;
      int cooldown;
      double x;
      double z;
   }

   /** Server to client: how much of the rock and the ice on the mountain the player is on is loose. */
   public static record Sync(float rock, float ice) implements CustomPacketPayload {
      public static final Type<Peril.Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("megamountain", "peril"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Peril.Sync> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeFloat(p.rock());
         buf.writeFloat(p.ice());
      }, buf -> new Peril.Sync(buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Peril.Sync> type() {
         return TYPE;
      }
   }

   /** Server to client: how thick the whiteout is where the player stands on an ice cap, and nothing anywhere else. */
   public static record Whiteout(float level) implements CustomPacketPayload {
      public static final Type<Peril.Whiteout> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("megamountain", "whiteout"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Peril.Whiteout> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeFloat(p.level()), buf -> new Peril.Whiteout(buf.readFloat())
      );

      @Override
      public Type<Peril.Whiteout> type() {
         return TYPE;
      }
   }
}
