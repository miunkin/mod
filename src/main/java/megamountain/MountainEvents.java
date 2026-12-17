package megamountain;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.WeakHashMap;
import megamountain.shape.Mountain;
import megamountain.shape.Mountains;
import megamountain.shape.Noise;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent.Action;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

public class MountainEvents {
   private static final int SNOWLINE = 250;
   public static final int STRIKE_TICKS = 7;
   private static final String[] COMPASS = new String[]{"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
   private static final WeakHashMap<ServerPlayer, MountainEvents.State> states = new WeakHashMap<>();
   public static final String[] RISK = new String[]{"Low", "Considerable", "High"};
   private static final String[] GUIDE = new String[]{
      "Avalanches kill more climbers than anything else. Slopes load during snowfall and blizzards and stay loaded after, worst when wind follows snow. Check the danger on your Altimeter, keep to rock and ridges, and if one comes: get under a roof, or sneak with your Ice Axe to self-arrest.",
      "Falls come second. Your arms tire on a wall (the bar above your hotbar) and tire faster in thin air and storms. Hammer in Pitons, hang beside one to rest, and carry a Climbing Rope: it clips itself to each Piton you place and catches a fall.",
      "Ice and stone come down when the sun warms the face. Cross the icefall and walk under cliffs at night or early in the morning. When you hear a crack, move.",
      "Glaciers hide crevasses under snow bridges that break without warning. Stay on the trail, stay roped.",
      "Blizzards arrive with a minute's warning. Shelter caves are cut into the hillside along the route, each marked by a cairn with a lantern and holding a fire. A tent, an overhang or a hole dug in the snow also counts.",
      "Your body adjusts to altitude slowly. Climb high, then rest or sleep lower down: a camp, a cave, or your own Tent, which has a sleeping bag in it. The Altimeter shows how high you are good for. Nobody adjusts to the death zone above the Col: breathe from an Oxygen Mask and do not linger.",
      "Work tires you through the day and only rest or sleep gives it back. Drink: thin air dries you out. A Stove melts snow into a Thermos or a bottle, and cold food sits badly up high.",
      "Hang a Fixed Rope from a Piton to leave a pitch climbable for a fraction of the effort, and to abseil it on the way down. Water ice needs an Ice Axe in each hand. A Climbing Helmet turns most of what falls from above.",
      "The radio at Base Camp gives the forecast. Pick your summit day by it. The climb is not over until you are back at Base Camp."
   };

   private static MountainEvents.Site site(Mountain m, int x, int z, int y) {
      MountainEvents.Site t = new MountainEvents.Site();
      Mountain.Col c = new Mountain.Col();
      m.column(x + 5, z, c);
      double e = (double)c.top;
      m.column(x - 5, z, c);
      double w = (double)c.top;
      m.column(x, z + 5, c);
      double s = (double)c.top;
      m.column(x, z - 5, c);
      double n = (double)c.top;
      double gx = e - w;
      double gz = s - n;
      double g = Math.hypot(gx, gz);
      t.steep = g / 10.0;
      if (g > 0.01) {
         t.dx = -gx / g;
         t.dz = -gz / g;
      }

      for (int[] d : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}, {6, 6}, {-6, 6}, {6, -6}, {-6, -6}, {9, 0}, {-9, 0}, {0, 9}, {0, -9}}) {
         m.column(x + d[0], z + d[1], c);
         t.cliff = Math.max(t.cliff, c.top - y);
      }

      m.column(x, z, t.col);
      return t;
   }

   private static DamageSource source(ServerLevel level, String name) {
      return new DamageSource(
         level.registryAccess()
            .registryOrThrow(Registries.DAMAGE_TYPE)
            .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("megamountain", name)))
      );
   }

   private static CompoundTag saved(ServerPlayer p) {
      CompoundTag root = p.getPersistentData();
      if (!root.contains("PlayerPersisted")) {
         root.put("PlayerPersisted", new CompoundTag());
      }

      CompoundTag keep = root.getCompound("PlayerPersisted");
      if (!keep.contains("megamountain")) {
         keep.put("megamountain", new CompoundTag());
      }

      return keep.getCompound("megamountain");
   }

   private static MountainEvents.State state(ServerPlayer p) {
      MountainEvents.State s = states.computeIfAbsent(p, k -> new MountainEvents.State());
      if (!s.loaded) {
         CompoundTag t = saved(p);
         s.acc = t.getFloat("acc");
         s.high = t.getFloat("high");
         s.fatigue = t.getFloat("fatigue");
         s.water = t.contains("water") ? t.getFloat("water") : 100.0F;
         s.loaded = true;
      }

      return s;
   }

   private static void save(ServerPlayer p, MountainEvents.State s) {
      CompoundTag t = saved(p);
      t.putFloat("acc", s.acc);
      t.putFloat("high", s.high);
      t.putFloat("fatigue", s.fatigue);
      t.putFloat("water", s.water);
   }

   private static int thinY(Mountain m) {
      return (m.camps.get(3).y() + m.camps.get(4).y()) / 2;
   }

   private static int snowline(Mountain m) {
      return 250 + m.snowOffset;
   }

   private static int odds(int n) {
      return Math.max(2, (int)((float)n / Config.hazard()));
   }

   public static void drink(LivingEntity entity, float amount) {
      if (entity instanceof ServerPlayer p) {
         MountainEvents.State s = state(p);
         s.water = Math.min(100.0F, s.water + amount);
      }
   }

   public static void spend(ServerPlayer p, float stamina) {
      MountainEvents.State s = state(p);
      if (!p.isCreative()) {
         s.stamina = Math.max(1.0F, s.stamina - stamina);
      }
   }

   public static void bivouac(ServerPlayer p) {
      MountainEvents.State s = state(p);
      if (s.mountain != null && p.getY() > (double)snowline(s.mountain)) {
         award(p, "bivouac");
      }
   }

   public static void summited(ServerPlayer p, Mountain m) {
      saved(p).putLong("summit", m.seed);
      p.displayClientMessage(Component.literal("The summit is only halfway. Get back to Base Camp alive.").withStyle(ChatFormatting.GOLD), false);
   }

   private static boolean holdsAxe(Player p) {
      return p.getMainHandItem().is(ModItems.ICE_AXE.get()) || p.getOffhandItem().is(ModItems.ICE_AXE.get());
   }

   public static boolean onWall(Player p) {
      if (!p.isInWater() && !p.getAbilities().flying && !p.isFallFlying() && !p.isSpectator() && holdsAxe(p)) {
         AABB box = p.getBoundingBox();
         return !p.level().noCollision(p, new AABB(box.minX - 0.08, box.minY + 0.1, box.minZ - 0.08, box.maxX + 0.08, box.maxY - 0.1, box.maxZ + 0.08));
      } else {
         return false;
      }
   }

   private static boolean ropeAt(Level level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      return st.is(ModBlocks.FIXED_ROPE.get()) || st.is(ModBlocks.PITON.get()) && level.getBlockState(pos.below()).is(ModBlocks.FIXED_ROPE.get());
   }

   public static boolean onRope(Player p) {
      if (!p.getAbilities().flying && !p.isSpectator() && !p.isInWater()) {
         BlockPos feet = BlockPos.containing(p.getX(), p.getY() + 0.05, p.getZ());
         return ropeAt(p.level(), feet) || ropeAt(p.level(), feet.above()) || ropeAt(p.level(), feet.below());
      } else {
         return false;
      }
   }

   public static boolean twoAxes(Player p) {
      return p.getMainHandItem().is(ModItems.ICE_AXE.get()) && p.getOffhandItem().is(ModItems.ICE_AXE.get());
   }

   public static boolean onIce(Player p) {
      boolean ice = false;

      for (Direction d : Plane.HORIZONTAL) {
         BlockPos pos = BlockPos.containing(p.getX() + (double)d.getStepX() * 0.55, p.getY() + 1.0, p.getZ() + (double)d.getStepZ() * 0.55);
         BlockState st = p.level().getBlockState(pos);
         if (!st.getCollisionShape(p.level(), pos).isEmpty()) {
            if (!icy(st)) {
               return false;
            }

            ice = true;
         }
      }

      return ice;
   }

   private static boolean rope(Player p, boolean exhausted) {
      if (!onRope(p)) {
         return false;
      } else {
         p.resetFallDistance();
         boolean up = !exhausted && (p.horizontalCollision || p.level().isClientSide && ClientState.jumpHeld);
         if (p.onGround() && !up) {
            return false;
         } else {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, p.isShiftKeyDown() ? 0.0 : (up ? 0.16 : -0.42), v.z);
            return true;
         }
      }
   }

   private static void climb(Player p, boolean exhausted, float stamina) {
      if (!rope(p, exhausted)) {
         if (!exhausted && onWall(p)) {
            if (!p.onGround() || p.horizontalCollision && !p.isShiftKeyDown()) {
               Vec3 v = p.getDeltaMovement();
               boolean stuck = onIce(p) && !twoAxes(p);
               double y = p.isShiftKeyDown() ? 0.0 : (p.horizontalCollision && !stuck ? (stamina < 25.0F ? 0.085 : 0.14) : Math.max(v.y, -0.07));
               p.setDeltaMovement(v.x, y, v.z);
               p.resetFallDistance();
            }
         }
      }
   }

   private static void strikes(ServerPlayer p, MountainEvents.State s) {
      if (p.tickCount % 7 == 0) {
         boolean rising = p.getY() - s.lastY > 0.25 && !p.onGround() && onWall(p);
         s.lastY = p.getY();
         if (rising) {
            p.level()
               .playSound((Player)p, p.blockPosition().above(), ModSounds.AXE_STRIKE.get(), SoundSource.PLAYERS, 0.7F, 0.9F + p.getRandom().nextFloat() * 0.2F);
            if (++s.strikes % 8 == 0) {
               boolean main = p.getMainHandItem().is(ModItems.ICE_AXE.get());
               (main ? p.getMainHandItem() : p.getOffhandItem()).hurtAndBreak(1, p, main ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
         }
      }
   }

   @SubscribeEvent
   public void onPlayerTick(Post event) {
      Player p = event.getEntity();
      if (p instanceof ServerPlayer player) {
         MountainEvents.State s = state(player);
         climb(p, s.exhausted, s.stamina);
         strikes(player, s);
         this.stamina(player, s);
         if (player.tickCount % 20 == 0) {
            this.refresh(player, s);
         }

         if (s.mountain != null) {
            ServerLevel level = player.serverLevel();
            this.avalanche(player, s, level);
            this.rockfall(player, s, level);
            if (s.cold > 0) {
               int step = 2 + (player.tickCount % Math.max(1, 12 >> s.cold) == 0 ? 1 : 0);
               player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 2, player.getTicksFrozen() + step));
            }
         }
      } else {
         if (p.isLocalPlayer()) {
            climb(p, ClientState.exhausted, ClientState.stamina);
         }
      }
   }

   private static boolean nearPiton(ServerPlayer p) {
      MutableBlockPos pos = new MutableBlockPos();
      BlockPos c = p.blockPosition();

      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 2; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               if (p.level().getBlockState(pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz)).is(ModBlocks.PITON.get())) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void stamina(ServerPlayer p, MountainEvents.State s) {
      double dy = p.getY() - s.tickY;
      s.tickY = p.getY();
      float cap = 100.0F;
      if (Config.STAMINA.get() && !p.isCreative() && !p.isSpectator()) {
         boolean roped = !p.onGround() && onRope(p);
         boolean wall = !roped && !p.onGround() && !s.exhausted && onWall(p);
         boolean storm = s.mountain != null && s.weather == Weather.BLIZZARD && s.exposed;
         float strain = 1.0F
            + (s.onOxygen ? 0.0F : 0.5F * (float)s.thin)
            + (storm ? 0.4F : 0.0F)
            + (s.cold >= 2 ? 0.3F : 0.0F)
            + (p.hasEffect(ModItems.ALTITUDE_SICKNESS) ? 0.25F : 0.0F);
         cap = Math.min(100.0F - s.fatigue * 0.6F, s.water < 25.0F ? 60.0F : 100.0F);
         float recover = (1.0F - s.fatigue / 200.0F) * (s.water < 25.0F ? 0.5F : 1.0F);
         s.resting = 0;
         float change;
         if (roped) {
            if (dy > 0.02) {
               change = -0.07F * strain * Config.drain();
               s.worked = true;
            } else if (dy > -0.02) {
               change = 0.2F / strain * recover;
               s.resting = 2;
            } else {
               change = 0.05F;
            }
         } else if (wall) {
            if (dy > 0.02) {
               boolean crampons = wearing(p, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get());
               change = -0.3F * strain * (crampons ? 0.7F : 1.0F) * (twoAxes(p) ? 0.8F : 1.0F) * Config.drain();
               p.causeFoodExhaustion(0.012F);
               s.worked = true;
            } else if (nearPiton(p)) {
               s.resting = 1;
               change = 0.32F / strain * recover;
            } else {
               change = (dy < -0.02 ? -0.08F : -0.05F) * strain * Config.drain();
            }

            if (p.tickCount % 50 == 0 && onIce(p) && !twoAxes(p)) {
               p.displayClientMessage(Component.literal("Steep ice - you need an Ice Axe in each hand").withStyle(ChatFormatting.YELLOW), true);
            }
         } else if (!p.onGround() && !p.isInWater() && !p.isPassenger() && !p.isSleeping()) {
            change = 0.08F;
         } else if (p.isSprinting() && s.thin > 0 && !s.onOxygen) {
            change = -0.12F * (float)s.thin;
         } else {
            change = (p.isSprinting() ? 0.2F : 0.45F) / strain * recover * (p.getFoodData().getFoodLevel() <= 6 ? 0.5F : 1.0F);
         }

         s.stamina = Math.max(0.0F, Math.min(Math.max(cap, 20.0F), s.stamina + change));
         if (s.stamina <= 0.0F && !s.exhausted) {
            s.exhausted = true;
            p.level().playSound(null, p.blockPosition(), ModSounds.PANT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            p.displayClientMessage(Component.literal(wall ? "Your arms give out!" : "You are spent - rest").withStyle(ChatFormatting.RED), true);
         }

         if (s.exhausted && s.stamina >= Math.min(30.0F, cap * 0.6F)) {
            s.exhausted = false;
         }

         if (s.exhausted && p.tickCount % 20 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, false));
         }
      } else {
         s.stamina = 100.0F;
         s.exhausted = false;
         s.resting = 0;
      }

      cap = Math.max(cap, 20.0F);
      if (p.tickCount % 4 == 0
         && (
            Math.abs(s.stamina - s.sentStamina) > 0.4F
               || s.exhausted != s.sentExhausted
               || s.resting != s.sentResting
               || Math.abs(cap - s.sentCap) > 0.5F
               || Math.abs(s.water - s.sentWater) > 0.5F
         )) {
         s.sentStamina = s.stamina;
         s.sentExhausted = s.exhausted;
         s.sentResting = s.resting;
         s.sentCap = cap;
         s.sentWater = s.water;
         PacketDistributor.sendToPlayer(p, new Net.Vitals(s.stamina, s.exhausted, s.resting, cap, s.water));
      }
   }

   private static boolean snowy(BlockState st) {
      return st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.POWDER_SNOW) || st.is(Blocks.SNOW);
   }

   private static boolean icy(BlockState st) {
      return st.is(Blocks.ICE) || st.is(Blocks.PACKED_ICE) || st.is(Blocks.BLUE_ICE);
   }

   private void startAvalanche(ServerPlayer p, MountainEvents.State s, MountainEvents.Site t) {
      s.avX = t.dx;
      s.avZ = t.dz;
      if (t.steep < 0.05) {
         double a = p.getRandom().nextDouble() * Math.PI * 2.0;
         s.avX = Math.cos(a);
         s.avZ = Math.sin(a);
      }

      s.avalancheIn = 55;
      s.avCaught = false;
      s.cooldown = 90;
      p.playNotifySound(ModSounds.AVALANCHE.get(), SoundSource.AMBIENT, 1.0F, 1.0F);
      PacketDistributor.sendToPlayer(p, new Net.Cue(0, 0.0F, 0.0F));
      p.displayClientMessage(Component.literal("AVALANCHE! Take cover, or sneak with your Ice Axe").withStyle(ChatFormatting.RED), true);
   }

   private void avalanche(ServerPlayer p, MountainEvents.State s, ServerLevel level) {
      if (s.avalancheIn > 0) {
         if (--s.avalancheIn == 0) {
            s.avalancheTicks = 110;
            PacketDistributor.sendToPlayer(p, new Net.Cue(1, (float)s.avX, (float)s.avZ));
         }
      } else if (s.avalancheTicks > 0) {
         s.avalancheTicks--;
         RandomSource r = p.getRandom();
         if (s.avalancheTicks % 2 == 0) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX() - s.avX * 3.0, p.getY() + 1.2, p.getZ() - s.avZ * 3.0, 40, 4.0, 1.6, 4.0, 0.3);
            level.sendParticles(ParticleTypes.CLOUD, p.getX() - s.avX * 2.0, p.getY() + 0.8, p.getZ() - s.avZ * 2.0, 10, 3.5, 1.0, 3.5, 0.2);
         }

         if (s.avalancheTicks % 4 == 0) {
            BlockPos pos = BlockPos.containing(
               p.getX() - s.avX * (4.0 + r.nextDouble() * 6.0) + (r.nextDouble() - 0.5) * 9.0,
               p.getY() + 3.0 + r.nextDouble() * 4.0,
               p.getZ() - s.avZ * (4.0 + r.nextDouble() * 6.0) + (r.nextDouble() - 0.5) * 9.0
            );
            if (level.isEmptyBlock(pos)) {
               FallingBlockEntity slab = FallingBlockEntity.fall(level, pos, Blocks.SNOW_BLOCK.defaultBlockState());
               slab.setDeltaMovement(s.avX * 0.9, -0.15, s.avZ * 0.9);
               slab.dropItem = false;
               if (r.nextInt(5) != 0) {
                  slab.disableDrop();
               }

               slab.hurtMarked = true;
            }
         }

         boolean out = p.isCreative() || p.isSpectator() || !level.canSeeSky(p.blockPosition().above());
         if (!out) {
            s.avCaught = true;
            p.connection.aboveGroundTickCount = 0;
            boolean arrest = p.isShiftKeyDown() && holdsAxe(p);
            if (s.avalancheTicks % 2 == 0) {
               double f = arrest ? 0.07 : 0.36;
               p.setDeltaMovement(s.avX * f, -0.2, s.avZ * f);
               p.hurtMarked = true;
            }

            if (s.avalancheTicks % 20 == 10) {
               p.hurt(source(level, "avalanche"), (arrest ? 1.0F : 3.0F) * Config.harm());
            }

            if (arrest && s.avalancheTicks % 20 == 0) {
               p.displayClientMessage(Component.literal("Self-arrest - hold on!").withStyle(ChatFormatting.YELLOW), true);
            }
         }

         if (s.avalancheTicks <= 0 && p.isAlive()) {
            if (!s.avCaught) {
               p.displayClientMessage(Component.literal("The avalanche thunders past outside").withStyle(ChatFormatting.GREEN), true);
            } else if (!p.isShiftKeyDown() || !holdsAxe(p)) {
               for (int dy = 0; dy <= 1; dy++) {
                  BlockPos pos = p.blockPosition().above(dy);
                  if (level.getBlockState(pos).canBeReplaced()) {
                     level.setBlock(pos, Blocks.POWDER_SNOW.defaultBlockState(), 3);
                  }
               }

               p.setTicksFrozen(p.getTicksRequiredToFreeze());
               p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false, false));
               p.displayClientMessage(Component.literal("You are buried - dig yourself out!").withStyle(ChatFormatting.RED), true);
            }

            if (s.avCaught) {
               award(p, "avalanche");
            }
         }
      }
   }

   private void startRockfall(ServerPlayer p, MountainEvents.State s, boolean ice) {
      s.rockIn = 22;
      s.rockIce = ice;
      s.rockAt = p.blockPosition();
      s.cooldown = 40;
      p.playNotifySound(ModSounds.CRACK.get(), SoundSource.AMBIENT, 1.0F, ice ? 1.15F : 0.8F);
      PacketDistributor.sendToPlayer(p, new Net.Cue(2, 0.0F, 0.0F));
      p.displayClientMessage(
         Component.literal(ice ? "ICE! It is breaking off above you - move!" : "ROCK! Stones are coming down - move!").withStyle(ChatFormatting.RED), true
      );
   }

   private void rockfall(ServerPlayer p, MountainEvents.State s, ServerLevel level) {
      if (s.impactIn > 0 && --s.impactIn == 0 && s.rockAt != null) {
         level.playSound(null, s.rockAt, ModSounds.ROCKFALL.get(), SoundSource.AMBIENT, 1.4F, s.rockIce ? 1.2F : 0.9F);
      }

      if (s.rockIn > 0 && --s.rockIn <= 0 && s.rockAt != null) {
         RandomSource r = p.getRandom();
         BlockState[] kinds = s.rockIce
            ? new BlockState[]{Blocks.PACKED_ICE.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState()}
            : new BlockState[]{Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()};
         int count = 7 + r.nextInt(5);

         for (int i = 0; i < count; i++) {
            BlockPos pos = s.rockAt.offset(r.nextInt(7) - 3, 13 + r.nextInt(9), r.nextInt(7) - 3);
            if (level.isEmptyBlock(pos) && level.canSeeSky(pos)) {
               FallingBlockEntity rock = FallingBlockEntity.fall(level, pos, kinds[r.nextInt(kinds.length)]);
               rock.setHurtsEntities(2.0F, 9);
               rock.dropItem = false;
               if (r.nextInt(4) != 0) {
                  rock.disableDrop();
               }

               rock.setDeltaMovement((r.nextDouble() - 0.5) * 0.1, -0.3, (r.nextDouble() - 0.5) * 0.1);
               rock.hurtMarked = true;
            }
         }

         s.impactIn = 24;
      }
   }

   private void hazards(ServerPlayer player, MountainEvents.State s, ServerLevel level, Mountain m, Weather w, long time) {
      MountainEvents.Site t = site(m, player.getBlockX(), player.getBlockZ(), player.getBlockY());
      Weather before = Weather.at(m, time - 6000L);
      int fresh = before == Weather.BLIZZARD ? 2 : (before == Weather.SNOW ? 1 : 0);
      int now = w == Weather.BLIZZARD ? 2 : (w == Weather.SNOW ? 1 : 0);
      s.risk = Math.min(2, Math.max(now, fresh) + (w == Weather.WIND && fresh > 0 ? 1 : 0));
      if (s.cooldown > 0) {
         s.cooldown--;
      }

      if (Config.HAZARDS.get() && !player.isCreative() && !player.isSpectator() && (player.onGround() || onWall(player))) {
         double y = player.getY();
         RandomSource r = player.getRandom();
         BlockPos feet = player.blockPosition();
         BlockState under = level.getBlockState(BlockPos.containing(player.getX(), y - 0.2, player.getZ()));
         boolean crampons = wearing(player, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get());
         double moved = s.moved;
         double mvx = s.mvx;
         double mvz = s.mvz;
         if (t.col.crev > 0 && t.col.lid && Math.abs(feet.getY() - t.col.lidY) <= 1 && moved > 0.3 && r.nextInt(crampons ? 3 : 2) == 0) {
            boolean broke = false;

            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  for (int dy = -1; dy <= 0; dy++) {
                     BlockPos pos = feet.offset(dx, dy, dz);
                     if (level.getBlockState(pos).is(Blocks.POWDER_SNOW)) {
                        level.destroyBlock(pos, false);
                        broke = true;
                     }
                  }
               }
            }

            if (broke) {
               level.playSound(null, feet, ModSounds.WHUMPF.get(), SoundSource.AMBIENT, 1.0F, 1.0F);
               PacketDistributor.sendToPlayer(player, new Net.Cue(3, 0.0F, 0.0F));
               player.displayClientMessage(Component.literal("The snow bridge gives way!").withStyle(ChatFormatting.RED), true);
               return;
            }
         }

         if (!crampons
            && player.onGround()
            && moved > 1.2
            && moved < 8.0
            && s.cooldown < 80
            && y > (double)(snowline(m) - 40)
            && (icy(under) && r.nextInt(4) == 0 || snowy(under) && t.steep > 0.75 && !holdsAxe(player) && r.nextInt(9) == 0)) {
            double dx = t.steep > 0.15 ? t.dx : mvx;
            double dz = t.steep > 0.15 ? t.dz : mvz;
            player.setDeltaMovement(dx * 0.55, 0.12, dz * 0.55);
            player.hurtMarked = true;
            player.playNotifySound(SoundEvents.GLASS_STEP, SoundSource.PLAYERS, 1.0F, 0.6F);
            player.displayClientMessage(
               Component.literal(icy(under) ? "You slip on bare ice - crampons would bite" : "Your feet go on the steep snow - crampons or an axe would hold")
                  .withStyle(ChatFormatting.YELLOW),
               true
            );
         }

         if (s.cooldown <= 0 && s.avalancheIn <= 0 && s.avalancheTicks <= 0 && s.rockIn <= 0 && s.exposed) {
            if (y > (double)(snowline(m) + 10)
               && t.steep >= 0.45
               && t.steep <= 1.45
               && (snowy(under) || snowy(level.getBlockState(feet)))
               && r.nextInt(odds(s.risk == 2 ? 140 : (s.risk == 1 ? 480 : 2600))) == 0) {
               this.startAvalanche(player, s, t);
            } else {
               long clock = level.getDayTime() % 24000L;
               boolean sunOnFace = clock > 3500L && clock < 11500L;
               if ((t.col.serac || t.col.glacier && t.cliff >= 6) && y > (double)(snowline(m) - 20)) {
                  if (r.nextInt(odds(sunOnFace ? 220 : 900)) == 0) {
                     this.startRockfall(player, s, true);
                  }
               } else if (t.cliff >= 9 && y > 150.0 && r.nextInt(odds((sunOnFace ? 420 : 1500) / (w != Weather.BLIZZARD && w != Weather.WIND ? 1 : 2))) == 0) {
                  this.startRockfall(player, s, false);
               }
            }
         }
      }
   }

   private static boolean wearing(ServerPlayer p, EquipmentSlot slot, Item item) {
      return p.getItemBySlot(slot).is(item);
   }

   private static boolean nearFire(ServerLevel level, BlockPos c) {
      MutableBlockPos pos = new MutableBlockPos();

      for (int dx = -4; dx <= 4; dx++) {
         for (int dy = -2; dy <= 2; dy++) {
            for (int dz = -4; dz <= 4; dz++) {
               BlockState st = level.getBlockState(pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
               if (st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT) || st.is(ModBlocks.STOVE.get())) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void refresh(ServerPlayer player, MountainEvents.State s) {
      ServerLevel level = player.serverLevel();
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), player.getBlockX(), player.getBlockZ(), level.getMaxBuildHeight(), Config.params())
         : null;
      if (m == null) {
         if (s.synced) {
            PacketDistributor.sendToPlayer(player, Net.MountainSync.OFF);
         }

         s.synced = false;
         s.mountain = null;
         s.cold = 0;
         s.glare = 0;
         s.thin = 0;
         s.onOxygen = false;
         s.hypoxia = 0;
         s.risk = 0;
         s.water = Math.min(100.0F, s.water + 1.0F);
         s.fatigue = Math.max(0.0F, s.fatigue - 0.25F);
         s.acc = Math.max(0.0F, s.acc - 0.02F);
         s.high = s.acc;
         s.worked = false;
         if (player.tickCount % 100 == 0) {
            save(player, s);
         }
      } else {
         long time = level.getGameTime();
         Weather w = Weather.at(m, time);
         double y = player.getY();
         int zone = y >= (double)m.deathZoneY ? 3 : (y >= (double)thinY(m) ? 2 : (y > (double)snowline(m) ? 1 : 0));
         if (y > 200.0 && player.getRandom().nextInt(420) == 0) {
            player.playNotifySound(ModSounds.RUMBLE.get(), SoundSource.AMBIENT, 0.9F, 0.85F + player.getRandom().nextFloat() * 0.3F);
         }

         if (s.mountain == m && s.weather != w && y > 110.0) {
            player.displayClientMessage(
               Component.literal("The weather on the mountain is changing: " + w.label)
                  .withStyle(w == Weather.BLIZZARD ? ChatFormatting.RED : (w == Weather.CLEAR ? ChatFormatting.GREEN : ChatFormatting.YELLOW)),
               false
            );
         }

         s.mountain = m;
         s.weather = w;
         s.exposed = level.canSeeSky(player.blockPosition().above());
         boolean vulnerable = !player.isCreative() && !player.isSpectator();
         s.moved = Math.hypot(player.getX() - s.secX, player.getZ() - s.secZ);
         s.mvx = s.moved > 0.01 ? (player.getX() - s.secX) / s.moved : 0.0;
         s.mvz = s.moved > 0.01 ? (player.getZ() - s.secZ) / s.moved : 0.0;
         s.secX = player.getX();
         s.secZ = player.getZ();
         this.hazards(player, s, level, m, w, time);
         PacketDistributor.sendToPlayer(
            player, new Net.MountainSync(true, w.ordinal(), (float)Weather.windAngle(m, time), zone, m.peakY, s.risk, !s.exposed, s.accOk)
         );
         s.synced = true;
         long slot = time / 6000L;
         long left = 6000L - time % 6000L;
         if (y > 150.0 && left <= 1200L && s.warnedSlot != slot && w != Weather.BLIZZARD && Weather.at(m, time + left) == Weather.BLIZZARD) {
            s.warnedSlot = slot;
            player.playNotifySound(ModSounds.STORM_FRONT.get(), SoundSource.WEATHER, 1.0F, 1.0F);
            player.displayClientMessage(
               Component.literal("A storm front is closing in. One minute to reach shelter: a cave, a tent, or dig into the snow.")
                  .withStyle(ChatFormatting.RED),
               false
            );
         }

         if (w == Weather.BLIZZARD && y > (double)snowline(m)) {
            if (s.wasExposed && !s.exposed) {
               player.displayClientMessage(Component.literal("Out of the storm").withStyle(ChatFormatting.GREEN), true);
               award(player, "shelter");
            } else if (s.exposed && vulnerable && player.tickCount / 20 % 30 == 0) {
               player.displayClientMessage(Component.literal("Whiteout - get under cover before the cold takes you").withStyle(ChatFormatting.RED), true);
            }
         }

         s.wasExposed = s.exposed;
         boolean inCamp = false;

         for (int i = 0; i < m.camps.size() - 1; i++) {
            Mountain.Camp camp = m.camps.get(i);
            if (Math.abs(y - (double)camp.y()) < 12.0
               && Math.hypot(player.getX() - (double)camp.x(), player.getZ() - (double)camp.z()) < (double)(camp.radius() + 8)) {
               inCamp = true;
               if (i == 0) {
                  award(player, "base_camp");
                  CompoundTag kept = saved(player);
                  if (kept.contains("summit") && kept.getLong("summit") == m.seed) {
                     kept.remove("summit");
                     player.giveExperienceLevels(15);
                     level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
                     if (award(player, "descent")) {
                        level.getServer()
                           .getPlayerList()
                           .broadcastSystemMessage(
                              Component.empty()
                                 .append(player.getDisplayName())
                                 .append(Component.literal(" came back from the summit alive.").withStyle(ChatFormatting.GOLD)),
                              false
                           );
                     }
                  }
               }
            }
         }

         double campI = (double)m.camps.get(1).y();
         double tol = Math.max(60.0, (double)m.deathZoneY - campI) * 0.15;
         if ((double)s.acc < campI) {
            s.acc = (float)campI;
         }

         s.high = Math.max(Math.max(s.high, s.acc), (float)Math.min(y, (double)m.deathZoneY));
         boolean resting = inCamp || player.isSleeping() || !s.exposed && s.moved < 0.6 && player.onGround();
         s.gaining = false;
         if (resting) {
            boolean sleptLow = (double)s.high > y + 15.0;
            double target = Math.min((double)m.deathZoneY, sleptLow ? (double)s.high : y);
            if (target > (double)s.acc + 0.5) {
               s.acc = (float)Math.min(target, (double)s.acc + (sleptLow ? 2.0 : 0.8) * (double)(player.isSleeping() ? 6 : 1) / (double)Config.drain());
               s.gaining = true;
            }
         } else if (y > (double)s.acc) {
            s.acc = (float)Math.min(Math.min(y, (double)m.deathZoneY), (double)s.acc + 0.12);
         }

         if (s.gaining) {
            player.addEffect(new MobEffectInstance(ModItems.ACCLIMATIZED, 60, 0, false, false, true));
         }

         s.accOk = (int)((double)s.acc + tol);
         int thin = y >= (double)m.deathZoneY ? 2 : (y >= (double)thinY(m) ? 1 : 0);
         double deficit = y - (double)s.acc;
         int sick = y < campI + tol ? 0 : (deficit > tol * 2.5 ? 2 : (deficit > tol ? 1 : 0));
         if (thin == 2) {
            sick = Math.max(sick, 1);
            award(player, "base_camp");
            award(player, "death_zone");
         }

         ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
         int level2 = 0;
         if ((sick > 0 || thin > 0) && vulnerable && Config.THIN_AIR.get()) {
            if (ModItems.maskHasOxygen(head)) {
               head.setDamageValue(head.getDamageValue() + 1);
               if (!ModItems.maskHasOxygen(head)) {
                  player.playNotifySound(ModSounds.OXYGEN_ALARM.get(), SoundSource.PLAYERS, 1.0F, 0.8F);
                  player.displayClientMessage(Component.literal("Your oxygen has run out!").withStyle(ChatFormatting.RED), false);
               } else if (head.getMaxDamage() - head.getDamageValue() == 120) {
                  player.playNotifySound(ModSounds.OXYGEN_ALARM.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
                  player.displayClientMessage(Component.literal("Two minutes of oxygen left").withStyle(ChatFormatting.YELLOW), true);
               }
            } else if (sick > 0) {
               level2 = sick;
               player.addEffect(new MobEffectInstance(ModItems.ALTITUDE_SICKNESS, 120, sick - 1, false, false, true));
               player.causeFoodExhaustion(0.15F * (float)sick);
               if (sick >= 2) {
                  if (player.tickCount % 120 == 0) {
                     player.hurt(player.damageSources().generic(), 1.0F);
                  }

                  if (player.tickCount % 600 == 0) {
                     player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false, false));
                  }
               }

               if (player.tickCount % 200 == 0) {
                  player.displayClientMessage(
                     Component.literal(
                           thin == 2
                              ? "You cannot breathe up here - descend or use oxygen"
                              : (sick >= 2 ? "You have climbed far too fast - go down and rest" : "The air is thin - rest or sleep lower down to acclimatize")
                        )
                        .withStyle(ChatFormatting.AQUA),
                     true
                  );
               }
            }
         }

         s.thin = level2;
         s.onOxygen = ModItems.maskHasOxygen(head);
         boolean starving = level2 > 0 && (thin == 2 || level2 == 2);
         if (starving) {
            s.hypoxia = Math.min(420, s.hypoxia + (thin == 2 && level2 == 2 ? 3 : 1));
         } else {
            s.hypoxia = Math.max(0, s.hypoxia - (thin == 0 ? 6 : 3));
         }

         if (level2 > 0 && s.hypoxia > 150) {
            boolean edema = s.hypoxia > 260;
            long sec = (long)(player.tickCount / 20);
            player.addEffect(new MobEffectInstance(ModItems.ALTITUDE_SICKNESS, 120, edema ? 2 : 1, false, false, true));
            if (sec % (long)(edema ? 2 : 5) == 0L) {
               player.hurt(source(level, "hypoxia"), (edema ? 2.0F : 1.0F) * Config.harm());
            }

            if (edema && sec % 12L == 0L) {
               player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, false, false));
               player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0, false, false, false));
            }

            if (sec % 8L == 0L) {
               player.displayClientMessage(
                  Component.literal(
                        edema ? "Your lungs are filling and your mind is going - descend NOW" : "Too long without enough air - breathe from a mask or go down"
                     )
                     .withStyle(ChatFormatting.RED),
                  true
               );
            }
         }

         int cold = 0;
         if (y > (double)snowline(m) && vulnerable && Config.COLD.get()) {
            int need = (level.isDay() ? 0 : 1) + (w == Weather.SNOW ? 1 : (w == Weather.BLIZZARD ? 3 : 0)) + (thin == 2 ? 1 : 0);
            if (!s.exposed) {
               need -= 2;
            }

            if (need > 0 && nearFire(level, player.blockPosition())) {
               need = 0;
            }

            int insulation = (wearing(player, EquipmentSlot.CHEST, ModItems.DOWN_JACKET.get()) ? 1 : 0)
               + (wearing(player, EquipmentSlot.LEGS, ModItems.DOWN_TROUSERS.get()) ? 1 : 0)
               + (wearing(player, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get()) ? 1 : 0)
               + (player.hasEffect(ModItems.WARMTH) ? 1 : 0);
            cold = Math.max(0, Math.min(3, need - insulation));
            if (cold > 0) {
               player.addEffect(new MobEffectInstance(ModItems.FROSTBITE, 60, cold - 1, false, false, true));
            }
         }

         s.cold = cold;
         if (cold > 0 && player.isFullyFrozen()) {
            s.frozen++;
            if (s.frozen % 2 == 0) {
               player.hurt(source(level, "hypothermia"), Math.min(4.0F, 1.0F + (float)(s.frozen / 20)) * Config.harm());
            }

            if (s.frozen == 6) {
               player.displayClientMessage(Component.literal("Hypothermia - find a fire, shelter or a hot drink").withStyle(ChatFormatting.RED), true);
            }
         } else {
            s.frozen = Math.max(0, s.frozen - 2);
         }

         if (vulnerable && y > 150.0) {
            float work = (s.worked ? 0.1F : (s.moved > 1.0 ? 0.03F : 0.0F)) * (1.0F + 0.5F * (float)s.thin) * Config.drain();
            s.fatigue = Math.max(0.0F, Math.min(100.0F, s.fatigue + (resting ? -0.25F : work)));
            s.water = Math.max(0.0F, s.water - (0.035F + (s.worked ? 0.05F : 0.0F) + 0.03F * (float)thin) * Config.drain());
            long secx = (long)(player.tickCount / 20);
            if (s.water < 25.0F && secx % 45L == 0L) {
               player.displayClientMessage(Component.literal("You are dehydrated - drink, or melt snow on a Stove").withStyle(ChatFormatting.AQUA), true);
            } else if (s.fatigue > 75.0F && secx % 60L == 0L) {
               player.displayClientMessage(Component.literal("You are worn out - make camp and sleep").withStyle(ChatFormatting.YELLOW), true);
            }
         }

         s.worked = false;
         save(player, s);
         boolean eyes = ModItems.shadesEyes(head);
         if (y > (double)snowline(m) && s.exposed && level.isDay() && vulnerable && !eyes && (w == Weather.CLEAR || w == Weather.WIND) && Config.WEATHER.get()) {
            s.glare = Math.min(90, s.glare + 1);
            if (s.glare >= 45) {
               player.addEffect(new MobEffectInstance(ModItems.SNOW_BLINDNESS, 100, 0, false, false, true));
               if (s.glare % 15 == 0) {
                  player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0, false, false, false));
               }
            }
         } else {
            s.glare = Math.max(0, s.glare - 3);
         }

         if (Config.WEATHER.get() && s.exposed && !(y < 200.0) && vulnerable) {
            if ((w == Weather.WIND || w == Weather.BLIZZARD) && --s.gustIn <= 0) {
               s.gustIn = 3 + player.getRandom().nextInt(6);
               double a = Weather.windAngle(m, time) + (player.getRandom().nextDouble() - 0.5) * 0.6;
               double force = (w == Weather.BLIZZARD ? 0.65 : 0.3) * Math.min(1.0, 0.4 + (y - 200.0) / 500.0);
               if (wearing(player, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get())) {
                  force *= 0.5;
               }

               if (player.isShiftKeyDown()) {
                  force *= 0.4;
               }

               player.playNotifySound(
                  ModSounds.GUST.get(), SoundSource.WEATHER, w == Weather.BLIZZARD ? 1.0F : 0.7F, 0.85F + player.getRandom().nextFloat() * 0.3F
               );
               player.push(Math.cos(a) * force, 0.03, Math.sin(a) * force);
               player.hurtMarked = true;
            }

            if (w == Weather.BLIZZARD && thin == 2 && player.getRandom().nextInt(45) == 0) {
               int lx = player.getBlockX() + player.getRandom().nextInt(41) - 20;
               int lz = player.getBlockZ() + player.getRandom().nextInt(41) - 20;
               LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
               if (bolt != null && Math.hypot((double)lx - player.getX(), (double)lz - player.getZ()) > 8.0) {
                  bolt.moveTo((double)lx + 0.5, (double)level.getHeight(Types.MOTION_BLOCKING, lx, lz), (double)lz + 0.5);
                  level.addFreshEntity(bolt);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onFall(LivingFallEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && !(event.getDistance() < 4.0F)) {
         CompoundTag data = player.getPersistentData();
         if (data.contains("megamountain_anchor") && player.level().dimension().location().toString().equals(data.getString("megamountain_anchor_dim"))) {
            BlockPos anchor = BlockPos.of(data.getLong("megamountain_anchor"));
            if (anchor.distSqr(player.blockPosition()) > 2304.0) {
               data.remove("megamountain_anchor");
               return;
            }

            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
               ItemStack stack = player.getInventory().getItem(i);
               if (stack.is(ModItems.CLIMBING_ROPE.get())) {
                  stack.setDamageValue(stack.getDamageValue() + 1);
                  if (stack.getDamageValue() >= stack.getMaxDamage()) {
                     stack.shrink(1);
                  }

                  event.setCanceled(true);
                  player.level().playSound(null, player.blockPosition(), ModSounds.ROPE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                  player.displayClientMessage(Component.literal("The rope caught your fall").withStyle(ChatFormatting.GREEN), true);
                  return;
               }
            }

            return;
         }

         return;
      }
   }

   public static boolean award(ServerPlayer player, String name) {
      AdvancementHolder adv = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("megamountain", name));
      if (adv == null) {
         return false;
      } else {
         AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
         if (progress.isDone()) {
            return false;
         } else {
            for (String criterion : progress.getRemainingCriteria()) {
               player.getAdvancements().award(adv, criterion);
            }

            return true;
         }
      }
   }

   public static void report(ServerPlayer player) {
      ServerLevel level = player.serverLevel();
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), player.getBlockX(), player.getBlockZ(), level.getMaxBuildHeight(), Config.params())
         : null;
      int y = player.getBlockY();
      if (m == null) {
         player.displayClientMessage(Component.literal("Altitude " + y + ". No mountain here - try /megamountain locate"), false);
      } else {
         long time = level.getGameTime();
         Weather now = Weather.at(m, time);
         Weather next = Weather.at(m, time + 6000L);
         long left = (6000L - time % 6000L) / 20L;
         String zone = y >= m.deathZoneY ? "death zone" : (y >= thinY(m) ? "thin air" : (y > snowline(m) ? "snow and ice" : "lower slopes"));
         player.displayClientMessage(Component.literal("Altitude " + y + " of " + m.peakY + " (" + zone + ")").withStyle(ChatFormatting.GOLD), false);
         player.displayClientMessage(Component.literal("Weather: " + now.label + ". In " + left / 60L + "m " + left % 60L + "s: " + next.label), false);
         MountainEvents.State st = state(player);
         player.displayClientMessage(
            Component.literal("Your body has adjusted up to " + st.accOk + ". Water " + (int)st.water + "%, tiredness " + (int)st.fatigue + "%")
               .withStyle(y > st.accOk ? ChatFormatting.YELLOW : ChatFormatting.GREEN),
            false
         );
         Weather before = Weather.at(m, time - 6000L);
         int fresh = before == Weather.BLIZZARD ? 2 : (before == Weather.SNOW ? 1 : 0);
         int snowing = now == Weather.BLIZZARD ? 2 : (now == Weather.SNOW ? 1 : 0);
         int risk = Math.min(2, Math.max(snowing, fresh) + (now == Weather.WIND && fresh > 0 ? 1 : 0));
         player.displayClientMessage(
            Component.literal("Avalanche danger: " + RISK[risk])
               .withStyle(risk == 2 ? ChatFormatting.RED : (risk == 1 ? ChatFormatting.YELLOW : ChatFormatting.GREEN)),
            false
         );
         Mountain.Cave shelter = nearestCave(m, player.getX(), player.getY(), player.getZ());
         if (shelter != null) {
            double sx = (double)shelter.x() - player.getX();
            double sz = (double)shelter.z() - player.getZ();
            int sdir = Math.floorMod((int)Math.round(Math.atan2(sx, -sz) / (Math.PI / 4)), 8);
            player.displayClientMessage(
               Component.literal(
                     "Nearest shelter cave: "
                        + (int)Math.hypot(sx, sz)
                        + " blocks "
                        + COMPASS[sdir]
                        + ", "
                        + Math.abs(shelter.y() - y)
                        + (shelter.y() >= y ? " up" : " down")
                  )
                  .withStyle(ChatFormatting.GRAY),
               false
            );
         }

         for (Mountain.Camp camp : m.camps) {
            if (camp.y() > y + 3) {
               double dx = (double)camp.x() - player.getX();
               double dz = (double)camp.z() - player.getZ();
               int dir = Math.floorMod((int)Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
               player.displayClientMessage(
                  Component.literal("Next: " + camp.name() + ", " + (int)Math.hypot(dx, dz) + " blocks " + COMPASS[dir] + ", " + (camp.y() - y) + " up")
                     .withStyle(ChatFormatting.GRAY),
                  false
               );
               break;
            }
         }
      }
   }

   public static void forecast(ServerPlayer player, BlockPos pos) {
      ServerLevel level = player.serverLevel();
      level.playSound(null, pos, ModSounds.RADIO.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), pos.getX(), pos.getZ(), level.getMaxBuildHeight(), Config.params())
         : null;
      if (m == null) {
         player.displayClientMessage(Component.literal("Only static. No mountain weather office in range."), false);
      } else {
         long time = level.getGameTime();
         long slot = time / 6000L;
         long left = (6000L - time % 6000L) / 20L;
         player.displayClientMessage(Component.literal("Weather office forecast").withStyle(ChatFormatting.GOLD), false);
         String best = null;

         for (int k = 0; k < 6; k++) {
            Weather w = Weather.at(m, time + (long)k * 6000L);
            boolean unsure = k >= 3;
            if (unsure) {
               long h = Noise.hash(m.seed + 4242L, (int)(slot + (long)k), (int)slot);
               if ((h >>> 8) % 100L < 30L) {
                  w = Weather.values()[(w.ordinal() + ((h >>> 20 & 1L) == 0L ? 1 : 3)) % 4];
               }
            }

            long mins = (left + (long)(k - 1) * 300L + 30L) / 60L;
            String when = k == 0 ? "Now, for " + left / 60L + "m " + left % 60L + "s" : "In " + mins + " min";
            if (best == null && k > 0 && w == Weather.CLEAR) {
               best = "in " + mins + " min" + (unsure ? " (uncertain)" : "");
            }

            player.displayClientMessage(
               Component.literal("  " + when + ": " + (unsure ? "probably " : "") + w.label)
                  .withStyle(w == Weather.BLIZZARD ? ChatFormatting.RED : (w == Weather.CLEAR ? ChatFormatting.GREEN : ChatFormatting.YELLOW)),
               false
            );
         }

         player.displayClientMessage(
            Component.literal(
                  best == null
                     ? "No clear window in the next half hour. Sit tight."
                     : "Next clear window " + best + ". Slopes stay loaded for five minutes after snow."
               )
               .withStyle(ChatFormatting.GRAY),
            false
         );
      }
   }

   @SubscribeEvent
   public void onDamage(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof Player p
         && event.getSource().is(DamageTypeTags.DAMAGES_HELMET)
         && ModItems.isHelmet(p.getItemBySlot(EquipmentSlot.HEAD))) {
         event.setAmount(event.getAmount() * 0.3F);
      }
   }

   @SubscribeEvent
   public void onFinishUse(Finish event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         ItemStack var6 = event.getItem();
         MountainEvents.State s = state(player);
         if (var6.getItem() instanceof PotionItem) {
            s.water = Math.min(100.0F, s.water + 35.0F);
         } else if (var6.is(Items.MILK_BUCKET)
            || var6.is(Items.MUSHROOM_STEW)
            || var6.is(Items.RABBIT_STEW)
            || var6.is(Items.BEETROOT_SOUP)
            || var6.is(Items.HONEY_BOTTLE)) {
            s.water = Math.min(100.0F, s.water + 20.0F);
         }

         FoodProperties food = var6.getFoodProperties(player);
         if (food != null && s.mountain != null && !(player.getY() < (double)snowline(s.mountain))) {
            if (nearFire(player.serverLevel(), player.blockPosition())) {
               player.addEffect(new MobEffectInstance(ModItems.WARMTH, 1200, 0));
            } else if (player.getY() >= (double)thinY(s.mountain)) {
               player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - Math.max(1, food.nutrition() / 3)));
               player.displayClientMessage(
                  Component.literal("Cold food is hard to keep down up here - eat beside a Stove or a fire").withStyle(ChatFormatting.GRAY), true
               );
            }
         }
      }
   }

   @SubscribeEvent
   public void onWake(PlayerWakeUpEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && player.isSleepingLongEnough()) {
         MountainEvents.State s = state(player);
         s.fatigue = 0.0F;
         if (s.mountain != null) {
            double target = Math.min((double)s.mountain.deathZoneY, Math.max((double)s.high, player.getY()));
            if (target > (double)s.acc) {
               s.acc = s.acc + (float)((target - (double)s.acc) * 0.6);
            }

            double tol = (double)Math.max(60, s.mountain.deathZoneY - s.mountain.camps.get(1).y()) * 0.15;
            player.displayClientMessage(
               Component.literal("You wake rested. Your body has adjusted up to " + (int)((double)s.acc + tol) + ".").withStyle(ChatFormatting.GREEN), false
            );
         }

         save(player, s);
         return;
      }
   }

   @SubscribeEvent
   public void onRespawn(PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) {
         CompoundTag t = saved(player);
         t.putFloat("fatigue", 0.0F);
         t.putFloat("water", 100.0F);
         t.remove("summit");
         states.remove(player);
         return;
      }
   }

   private static Mountain.Cave nearestCave(Mountain m, double x, double y, double z) {
      Mountain.Cave best = null;
      double bestD = Double.MAX_VALUE;

      for (Mountain.Cave cave : m.caves()) {
         double d = Math.hypot((double)cave.x() - x, (double)cave.z() - z) + Math.abs((double)cave.y() - y) * 2.0;
         if (d < bestD) {
            bestD = d;
            best = cave;
         }
      }

      return best;
   }

   private int trigger(CommandSourceStack src, String what) throws CommandSyntaxException {
      ServerPlayer player = src.getPlayerOrException();
      MountainEvents.State s = state(player);
      if (s.mountain == null) {
         src.sendFailure(Component.literal("Stand on a mega mountain first."));
         return 0;
      } else {
         switch (what) {
            case "avalanche":
               this.startAvalanche(player, s, site(s.mountain, player.getBlockX(), player.getBlockZ(), player.getBlockY()));
               break;
            case "rockfall":
               this.startRockfall(player, s, false);
               break;
            default:
               this.startRockfall(player, s, true);
         }

         return 1;
      }
   }

   @SubscribeEvent
   public void onCommands(RegisterCommandsEvent event) {
      LiteralArgumentBuilder<CommandSourceStack> difficulty = (LiteralArgumentBuilder<CommandSourceStack>)Commands.literal("difficulty").executes(ctx -> {
         ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Mountain difficulty: " + Config.difficulty().name().toLowerCase()), false);
         return 1;
      });

      for (Config.Difficulty d : Config.Difficulty.values()) {
         difficulty.then(((LiteralArgumentBuilder)Commands.literal(d.name().toLowerCase()).requires(s -> s.hasPermission(2))).executes(ctx -> {
            Config.DIFFICULTY.set(d);
            Config.SPEC.save();
            ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Mountain difficulty set to " + d.name().toLowerCase()), true);
            return 1;
         }));
      }

      LiteralArgumentBuilder<CommandSourceStack> trigger = (LiteralArgumentBuilder<CommandSourceStack>)Commands.literal("trigger")
         .requires(s -> s.hasPermission(2));

      for (String what : new String[]{"avalanche", "rockfall", "icefall"}) {
         trigger.then(Commands.literal(what).executes(ctx -> this.trigger((CommandSourceStack)ctx.getSource(), what)));
      }

      LiteralArgumentBuilder<CommandSourceStack> weather = (LiteralArgumentBuilder<CommandSourceStack>)Commands.literal("weather")
         .requires(s -> s.hasPermission(2));

      for (Weather w : Weather.values()) {
         weather.then(Commands.literal(w.name().toLowerCase()).executes(ctx -> {
            Weather.force(w, ((CommandSourceStack)ctx.getSource()).getLevel().getGameTime() + 6000L);
            ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Mountain weather set to " + w.label + " for five minutes"), true);
            return 1;
         }));
      }

      event.getDispatcher()
         .register(
            (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                 "megamountain"
                              )
                              .then(Commands.literal("locate").executes(ctx -> locate((CommandSourceStack)ctx.getSource()))))
                           .then(weather))
                        .then(trigger))
                     .then(difficulty))
                  .then(Commands.literal("guide").executes(ctx -> {
                     for (String line : GUIDE) {
                        ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("- " + line).withStyle(ChatFormatting.GRAY), false);
                     }

                     return 1;
                  })))
               .then(
                  ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                                   "tp"
                                                )
                                                .requires(s -> s.hasPermission(2)))
                                             .then(Commands.literal("base").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), 0))))
                                          .then(Commands.literal("camp1").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), 1))))
                                       .then(Commands.literal("camp2").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), 2))))
                                    .then(Commands.literal("camp3").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), 3))))
                                 .then(Commands.literal("camp4").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), 4))))
                              .then(Commands.literal("balcony").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), 5))))
                           .then(Commands.literal("summit").executes(ctx -> teleport((CommandSourceStack)ctx.getSource(), -1))))
                        .then(
                           Commands.literal("direct")
                              .executes(
                                 ctx -> {
                                    ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                    Mountain m = nearest((CommandSourceStack)ctx.getSource());
                                    if (m != null && !m.faceCamps.isEmpty()) {
                                       Mountain.Camp stop = m.faceCamps.get(0);

                                       for (Mountain.Camp k : m.faceCamps) {
                                          if ((double)k.y() > player.getY() + 3.0) {
                                             stop = k;
                                             break;
                                          }
                                       }

                                       Mountain.Camp to = stop;
                                       player.teleportTo(
                                          ((CommandSourceStack)ctx.getSource()).getServer().overworld(),
                                          (double)to.x() + 0.5,
                                          (double)(to.y() + 1),
                                          (double)to.z() + 0.5,
                                          player.getYRot(),
                                          player.getXRot()
                                       );
                                       ((CommandSourceStack)ctx.getSource())
                                          .sendSuccess(() -> Component.literal("Teleported to " + to.name() + " (Y=" + to.y() + ")"), true);
                                       return 1;
                                    } else {
                                       ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("No second route found."));
                                       return 0;
                                    }
                                 }
                              )
                        ))
                     .then(
                        Commands.literal("shelter")
                           .executes(
                              ctx -> {
                                 ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                 Mountain m = nearest((CommandSourceStack)ctx.getSource());
                                 Mountain.Cave cave = m == null ? null : nearestCave(m, player.getX(), player.getY(), player.getZ());
                                 if (cave == null) {
                                    ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("No shelter cave found."));
                                    return 0;
                                 } else {
                                    player.teleportTo(
                                       ((CommandSourceStack)ctx.getSource()).getServer().overworld(),
                                       (double)cave.chamberX() + 1.5,
                                       (double)(cave.chamberY() + 1),
                                       (double)cave.chamberZ() + 0.5,
                                       player.getYRot(),
                                       player.getXRot()
                                    );
                                    ((CommandSourceStack)ctx.getSource())
                                       .sendSuccess(
                                          () -> Component.literal("Teleported to the shelter cave at " + cave.x() + ", " + cave.y() + ", " + cave.z()), true
                                       );
                                    return 1;
                                 }
                              }
                           )
                     )
               )
         );
   }

   private static Mountain nearest(CommandSourceStack src) {
      ServerLevel level = src.getServer().overworld();
      return Mountains.nearest(level.getSeed(), (int)src.getPosition().x, (int)src.getPosition().z, level.getMaxBuildHeight(), Config.params(), 3);
   }

   private static int locate(CommandSourceStack src) {
      Mountain m = nearest(src);
      if (m == null) {
         src.sendFailure(Component.literal("No mega mountain within about 12000 blocks."));
         return 0;
      } else {
         Mountain.Camp base = m.camps.get(0);
         int dist = (int)Math.hypot((double)m.cx - src.getPosition().x, (double)m.cz - src.getPosition().z);
         String tp = "/tp @s " + base.x() + " " + (base.y() + 1) + " " + base.z();
         src.sendSuccess(
            () -> Component.literal(
                     "Nearest mega mountain ("
                        + m.character()
                        + ", "
                        + m.paletteName()
                        + "): summit at "
                        + m.cx
                        + ", "
                        + m.peakY
                        + ", "
                        + m.cz
                        + " ("
                        + dist
                        + " blocks away). "
                  )
                  .append(
                     Component.literal("Base Camp at " + base.x() + ", " + (base.y() + 1) + ", " + base.z())
                        .withStyle(s -> s.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(Action.SUGGEST_COMMAND, tp)))
                  ),
            false
         );
         return 1;
      }
   }

   private static int teleport(CommandSourceStack src, int campIndex) throws CommandSyntaxException {
      ServerPlayer player = src.getPlayerOrException();
      Mountain m = nearest(src);
      if (m == null) {
         src.sendFailure(Component.literal("No mega mountain within about 12000 blocks."));
         return 0;
      } else {
         Mountain.Camp camp = m.camps.get(campIndex < 0 ? m.camps.size() - 1 : campIndex);
         boolean summit = campIndex < 0;
         player.teleportTo(
            src.getServer().overworld(),
            (double)camp.x() + (summit ? 1.5 : 0.5),
            (double)(camp.y() + 1),
            (double)camp.z() + (summit ? 2.5 : 0.5),
            player.getYRot(),
            player.getXRot()
         );
         src.sendSuccess(() -> Component.literal("Teleported to " + camp.name() + " (Y=" + camp.y() + ")"), true);
         return 1;
      }
   }

   private static final class Site {
      final Mountain.Col col = new Mountain.Col();
      double dx;
      double dz;
      double steep;
      int cliff;
   }

   private static final class State {
      Mountain mountain;
      Weather weather;
      boolean exposed;
      int cold;
      int glare;
      int gustIn = 4;
      int strikes;
      int thin;
      double lastY;
      double tickY;
      double secX;
      double secZ;
      boolean synced;
      boolean onOxygen;
      boolean wasExposed = true;
      float stamina = 100.0F;
      float sentStamina = -1.0F;
      boolean exhausted;
      boolean sentExhausted;
      int resting;
      int sentResting;
      float acc;
      float high;
      float fatigue;
      float water = 100.0F;
      float sentCap = -1.0F;
      float sentWater = -1.0F;
      double moved;
      double mvx;
      double mvz;
      boolean loaded;
      boolean worked;
      boolean gaining;
      int accOk;
      int hypoxia;
      int frozen;
      int risk;
      int cooldown = 30;
      long warnedSlot = -1L;
      int avalancheIn;
      int avalancheTicks;
      double avX;
      double avZ;
      boolean avCaught;
      int rockIn;
      int impactIn;
      boolean rockIce;
      BlockPos rockAt;
   }
}
