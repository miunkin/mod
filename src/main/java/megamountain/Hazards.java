package megamountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import megamountain.shape.Mountain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Avalanches, rockfall and icefall as events in the world rather than effects around one player: each has a
 * place it starts from and a path it follows, and it hits whoever is in that path.
 */
public final class Hazards {
   private static final List<Avalanche> AVALANCHES = new ArrayList<>();
   private static final List<Rockfall> ROCKFALLS = new ArrayList<>();

   private Hazards() {
   }

   public static void tick(ServerLevel level) {
      AVALANCHES.removeIf(a -> a.level == level && a.tick());
      ROCKFALLS.removeIf(f -> f.level == level && f.tick());
   }

   public static void clear() {
      AVALANCHES.clear();
      ROCKFALLS.clear();
   }

   /** Whether an avalanche is already running close enough to matter to this player. */
   public static boolean avalancheNear(ServerPlayer p) {
      for (Avalanche a : AVALANCHES) {
         if (a.level == p.level() && Math.hypot(p.getX() - a.ox, p.getZ() - a.oz) < 160.0) {
            return true;
         }
      }

      return false;
   }

   /** Y of the first free block above the ground, or Integer.MIN_VALUE where the world is not loaded. */
   private static int surface(ServerLevel level, double x, double z) {
      int bx = Mth.floor(x);
      int bz = Mth.floor(z);
      return level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) : Integer.MIN_VALUE;
   }

   private static void puff(ServerLevel level, ParticleOptions type, double x, double y, double z, int count, double sx, double sy, double sz, double speed) {
      for (ServerPlayer p : level.players()) {
         if (p.distanceToSqr(x, y, z) < 160.0 * 160.0) {
            level.sendParticles(p, type, true, x, y, z, count, sx, sy, sz, speed);
         }
      }
   }

   private static void cue(ServerLevel level, double x, double z, double range, int kind, Component message) {
      for (ServerPlayer p : level.players()) {
         if (Math.hypot(p.getX() - x, p.getZ() - z) < range) {
            PacketDistributor.sendToPlayer(p, new Net.Cue(kind, 0.0F, 0.0F));
            if (message != null) {
               p.displayClientMessage(message, true);
            }
         }
      }
   }

   /**
    * Releases a slab avalanche on the slope the player stands on: it breaks at a crown uphill, runs down the
    * fall line past the player and stops where the ground flattens.
    */
   public static boolean avalanche(ServerLevel level, ServerPlayer p, double dx, double dz) {
      if (avalancheNear(p)) {
         return false;
      } else {
         double x = p.getX();
         double z = p.getZ();
         int here = surface(level, x, z);
         double up = 8.0;
         int prev = here;

         for (double d = 2.0; d <= 40.0; d += 2.0) {
            int h = surface(level, x - dx * d, z - dz * d);
            // Small dips and steps in the slope do not stop the slab; a real drop behind the ridge does.
            if (h == Integer.MIN_VALUE || h < prev - 3) {
               break;
            }

            if (h < prev) {
               continue;
            }

            BlockPos top = BlockPos.containing(x - dx * d, h - 1, z - dz * d);
            if (d > 8.0 && !MountainEvents.snowy(level.getBlockState(top)) && !MountainEvents.snowy(level.getBlockState(top.above()))) {
               break;
            }

            up = d;
            prev = h;
         }

         double down = 14.0;
         int[] heights = new int[46];
         heights[0] = here;
         int low = here;

         for (int i = 1; i <= 45; i++) {
            int h = surface(level, x + dx * i * 2.0, z + dz * i * 2.0);
            if (h == Integer.MIN_VALUE || h > low + 3) {
               break;
            }

            low = Math.min(low, h);
            heights[i] = low;
            down = i * 2.0;
            // Ten blocks of nearly level ground stop the debris.
            if (i >= 7 && heights[i - 5] - low < 2) {
               break;
            }
         }

         Avalanche a = new Avalanche(level, x - dx * up, z - dz * up, dx, dz, up + down);
         int crownY = surface(level, a.ox, a.oz);
         // No slope to slide on, no avalanche.
         if (crownY == Integer.MIN_VALUE || crownY - low < 6) {
            return false;
         }

         AVALANCHES.add(a);
         level.playSound(null, BlockPos.containing(a.ox, crownY, a.oz), ModSounds.AVALANCHE.get(), SoundSource.AMBIENT, 6.0F, 1.0F);
         cue(level, x, z, 80.0, Net.Cue.AVALANCHE_WARNING, Component.translatable("message.megamountain.avalanche_warning").withStyle(ChatFormatting.RED));

         for (ServerPlayer q : level.players()) {
            if (Math.hypot(q.getX() - x, q.getZ() - z) < 80.0) {
               a.warned.add(q.getUUID());
            }
         }

         return true;
      }
   }

   /**
    * Breaks rock (or ice) off the nearest high ground above the player and sends it down at where they stand.
    *
    * @return false when there is nothing above to fall
    */
   public static boolean rockfall(ServerLevel level, ServerPlayer p, Mountain m, boolean ice) {
      RandomSource r = p.getRandom();
      int px = p.getBlockX();
      int pz = p.getBlockZ();
      int feet = p.getBlockY();
      double best = 0.0;
      int sx = 0;
      int sz = 0;
      int sTop = 0;

      for (int ax = -14; ax <= 14; ax += 2) {
         for (int az = -14; az <= 14; az += 2) {
            int d2 = ax * ax + az * az;
            if (d2 >= 9 && d2 <= 196) {
               int h = surface(level, px + ax, pz + az);
               int rise = h - 1 - feet;
               if (h != Integer.MIN_VALUE && rise >= 6) {
                  boolean icy = MountainEvents.icy(level.getBlockState(new BlockPos(px + ax, h - 1, pz + az)));
                  double score = rise - 0.4 * Math.sqrt(d2) + r.nextDouble() * 3.0 + (icy == ice ? 4.0 : 0.0);
                  if (score > best) {
                     best = score;
                     sx = px + ax;
                     sz = pz + az;
                     sTop = h - 1;
                  }
               }
            }
         }
      }

      if (best <= 0.0) {
         return false;
      } else {
         // Walk from the high point toward the player to the lip of the cliff.
         double dist = Math.hypot(px - sx, pz - sz);
         double dx = (px - sx) / dist;
         double dz = (pz - sz) / dist;
         int lx = sx;
         int lz = sz;
         int lTop = sTop;

         for (int i = 1; i < dist - 1.0; i++) {
            int nx = sx + (int)Math.round(dx * i);
            int nz = sz + (int)Math.round(dz * i);
            int top = surface(level, nx, nz) - 1;
            if (top < lTop - 2) {
               break;
            }

            lx = nx;
            lz = nz;
            lTop = top;
         }

         Rockfall f = new Rockfall(level, m, lx, lTop, lz, dx, dz, new Vec3(p.getX(), p.getY(), p.getZ()), ice);
         ROCKFALLS.add(f);
         level.playSound(null, new BlockPos(lx, lTop, lz), ModSounds.CRACK.get(), SoundSource.AMBIENT, 4.0F, ice ? 1.15F : 0.8F);
         cue(
            level,
            p.getX(),
            p.getZ(),
            40.0,
            Net.Cue.ROCKFALL,
            Component.translatable(ice ? "message.megamountain.icefall" : "message.megamountain.rockfall").withStyle(ChatFormatting.RED)
         );
         return true;
      }
   }

   private static final class Avalanche {
      /** Ticks between the crack and the slab letting go. */
      static final int RELEASE = 30;
      static final double SPEED = 0.75;
      /** Length of the moving mass behind its front. */
      static final double BODY = 38.0;
      final ServerLevel level;
      final double ox;
      final double oz;
      final double dx;
      final double dz;
      final double length;
      final Set<UUID> warned = new HashSet<>();
      final Set<UUID> cued = new HashSet<>();
      final Set<UUID> settled = new HashSet<>();
      final Map<UUID, Integer> caught = new HashMap<>();
      int age;

      Avalanche(ServerLevel level, double ox, double oz, double dx, double dz, double length) {
         this.level = level;
         this.ox = ox;
         this.oz = oz;
         this.dx = dx;
         this.dz = dz;
         this.length = length;
      }

      double halfWidth(double along) {
         return 7.0 + 5.0 * Mth.clamp(along / 40.0, 0.0, 1.0);
      }

      double x(double along, double lat) {
         return this.ox + this.dx * along - this.dz * lat;
      }

      double z(double along, double lat) {
         return this.oz + this.dz * along + this.dx * lat;
      }

      void slab(double along, double lat, double speed, boolean deposit) {
         double x = this.x(along, lat);
         double z = this.z(along, lat);
         int y = surface(this.level, x, z);
         if (y != Integer.MIN_VALUE) {
            BlockPos pos = BlockPos.containing(x, y + this.level.random.nextInt(2), z);
            if (this.level.isEmptyBlock(pos)) {
               FallingBlockEntity slab = FallingBlockEntity.fall(this.level, pos, Blocks.SNOW_BLOCK.defaultBlockState());
               slab.setDeltaMovement(this.dx * speed, 0.12, this.dz * speed);
               slab.dropItem = false;
               if (!deposit) {
                  slab.disableDrop();
               }

               slab.hurtMarked = true;
            }
         }
      }

      boolean tick() {
         this.age++;
         RandomSource r = this.level.random;
         if (this.age <= RELEASE) {
            // The crack runs along the crown before anything moves.
            double reach = this.halfWidth(0.0) * Math.min(1.0, this.age / 18.0);
            if (this.age % 2 == 0) {
               for (int i = 0; i < 4; i++) {
                  double lat = (r.nextDouble() * 2.0 - 1.0) * reach;
                  int y = surface(this.level, this.x(0.0, lat), this.z(0.0, lat));
                  if (y != Integer.MIN_VALUE) {
                     puff(
                        this.level,
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()),
                        this.x(0.0, lat),
                        y + 0.2,
                        this.z(0.0, lat),
                        8,
                        0.5,
                        0.1,
                        0.5,
                        0.05
                     );
                  }
               }
            }

            if (this.age == RELEASE) {
               int y = surface(this.level, this.ox, this.oz);
               this.level.playSound(null, BlockPos.containing(this.ox, y, this.oz), ModSounds.WHUMPF.get(), SoundSource.AMBIENT, 5.0F, 0.8F);

               for (double lat = -reach; lat <= reach; lat += 2.0) {
                  this.slab(1.0, lat, 0.45, false);
               }
            }

            return false;
         } else {
            double run = SPEED * (this.age - RELEASE);
            double front = Math.min(run, this.length);
            double tail = run - BODY;
            boolean moving = run <= this.length;
            if (tail >= this.length) {
               this.finish();
               return true;
            } else {
               double w = this.halfWidth(front);
               if (moving) {
                  for (int i = 0; i < 10; i++) {
                     double lat = (r.nextDouble() * 2.0 - 1.0) * w;
                     double along = front - r.nextDouble() * 7.0;
                     double x = this.x(along, lat);
                     double z = this.z(along, lat);
                     int y = surface(this.level, x, z);
                     if (y != Integer.MIN_VALUE) {
                        puff(this.level, ParticleTypes.SNOWFLAKE, x, y + 1.0, z, 10, 1.5, 1.0, 1.5, 0.18);
                        puff(this.level, ModBlocks.SPINDRIFT.get(), x, y + 2.6, z, 3, 1.6, 1.4, 1.6, 0.1);
                        if (i % 2 == 0) {
                           puff(this.level, ParticleTypes.CLOUD, x, y + 1.8, z, 5, 1.5, 1.4, 1.5, 0.1);
                        }
                     }
                  }

                  // Debris piles up over the last stretch of the runout.
                  boolean deposit = front > this.length - 14.0 && r.nextInt(9) == 0;
                  this.slab(front, (r.nextDouble() * 2.0 - 1.0) * w, 0.8, deposit);
                  this.slab(front - 3.0, (r.nextDouble() * 2.0 - 1.0) * w, 0.7, false);
               }

               if (moving || this.age % 3 == 0) {
                  for (int i = 0; i < 3; i++) {
                     double along = Math.max(tail, 0.0) + r.nextDouble() * (front - Math.max(tail, 0.0));
                     double lat = (r.nextDouble() * 2.0 - 1.0) * this.halfWidth(along);
                     int y = surface(this.level, this.x(along, lat), this.z(along, lat));
                     if (y != Integer.MIN_VALUE) {
                        puff(this.level, ParticleTypes.SNOWFLAKE, this.x(along, lat), y + 0.6, this.z(along, lat), 6, 1.5, 0.5, 1.5, 0.06);
                     }
                  }
               }

               for (ServerPlayer p : this.level.players()) {
                  this.carry(p, front, tail, moving);
               }

               return false;
            }
         }
      }

      void carry(ServerPlayer p, double front, double tail, boolean moving) {
         double rx = p.getX() - this.ox;
         double rz = p.getZ() - this.oz;
         double along = rx * this.dx + rz * this.dz;
         double lat = -rx * this.dz + rz * this.dx;
         double w = this.halfWidth(along);
         UUID id = p.getUUID();
         if (moving && along > front - 4.0 && along < front + 9.0 && Math.abs(lat) < w + 2.0 && this.cued.add(id)) {
            PacketDistributor.sendToPlayer(p, new Net.Cue(Net.Cue.AVALANCHE, (float)this.dx, (float)this.dz));
         }

         int ground = surface(this.level, p.getX(), p.getZ());
         boolean in = along <= front && along >= Math.max(tail, -3.0) && Math.abs(lat) <= w && Math.abs(p.getY() - ground) < 5.0;
         boolean out = p.isCreative() || p.isSpectator() || !p.isAlive() || !this.level.canSeeSky(p.blockPosition().above());
         if (in && !out) {
            int ticks = this.caught.merge(id, 1, Integer::sum);
            p.connection.aboveGroundTickCount = 0;
            boolean arrest = p.isShiftKeyDown() && MountainEvents.holdsAxe(p);
            if (ticks % 2 == 0) {
               double f = (arrest ? 0.07 : 0.36) * (moving ? 1.0 : 0.3);
               p.setDeltaMovement(this.dx * f, -0.2, this.dz * f);
               p.hurtMarked = true;
            }

            if (moving && ticks % 20 == 10) {
               p.hurt(MountainEvents.source(this.level, "avalanche"), (arrest ? 1.0F : 3.0F) * Config.harm());
            }

            if (arrest && ticks % 20 == 0) {
               p.displayClientMessage(Component.translatable("message.megamountain.self_arrest").withStyle(ChatFormatting.YELLOW), true);
            }
         } else if (this.caught.containsKey(id) && this.settled.add(id)) {
            this.settle(p);
         }
      }

      /** The snow has stopped moving around this climber: whoever did not hold on is under it. */
      void settle(ServerPlayer p) {
         if (p.isAlive()) {
            if (this.caught.get(p.getUUID()) >= 15 && !(p.isShiftKeyDown() && MountainEvents.holdsAxe(p))) {
               for (int dy = 0; dy <= 1; dy++) {
                  BlockPos pos = p.blockPosition().above(dy);
                  if (this.level.getBlockState(pos).canBeReplaced()) {
                     this.level.setBlock(pos, Blocks.POWDER_SNOW.defaultBlockState(), 3);
                  }
               }

               p.setTicksFrozen(p.getTicksRequiredToFreeze());
               p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false, false));
               p.displayClientMessage(Component.translatable("message.megamountain.buried").withStyle(ChatFormatting.RED), true);
            }

            MountainEvents.award(p, "avalanche");
         }
      }

      void finish() {
         for (ServerPlayer p : this.level.players()) {
            UUID id = p.getUUID();
            if (this.caught.containsKey(id)) {
               if (this.settled.add(id)) {
                  this.settle(p);
               }
            } else if (this.warned.contains(id) && p.isAlive()) {
               p.displayClientMessage(Component.translatable("message.megamountain.avalanche_passed").withStyle(ChatFormatting.GREEN), true);
            }
         }
      }
   }

   private static final class Rockfall {
      static final int DELAY = 22;
      final ServerLevel level;
      final Mountain mountain;
      final int lx;
      final int ly;
      final int lz;
      final double dx;
      final double dz;
      final Vec3 target;
      final boolean ice;
      final List<Piece> pieces = new ArrayList<>();
      BlockState material;
      int age;
      int impacts;

      /** One falling block, with how many more times it may bounce on down the slope. */
      private static final class Piece {
         final FallingBlockEntity entity;
         final int bounces;

         Piece(FallingBlockEntity entity, int bounces) {
            this.entity = entity;
            this.bounces = bounces;
         }
      }

      Rockfall(ServerLevel level, Mountain mountain, int lx, int ly, int lz, double dx, double dz, Vec3 target, boolean ice) {
         this.level = level;
         this.mountain = mountain;
         this.lx = lx;
         this.ly = ly;
         this.lz = lz;
         this.dx = dx;
         this.dz = dz;
         this.target = target;
         this.ice = ice;
         this.material = ice ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.STONE.defaultBlockState();

         // What the cliff is made of, looking under any snow cap.
         for (int dy = 0; dy <= 3; dy++) {
            BlockState st = level.getBlockState(new BlockPos(lx, ly - dy, lz));
            if (this.loose(st, new BlockPos(lx, ly - dy, lz))) {
               this.material = st;
               break;
            }
         }
      }

      /** Natural rock or ice of the mountain itself, never something a player built on it. */
      boolean loose(BlockState st, BlockPos pos) {
         if (!st.isCollisionShapeFullBlock(this.level, pos) || st.hasBlockEntity() || MountainEvents.snowy(st)) {
            return false;
         } else {
            float hard = st.getDestroySpeed(this.level, pos);
            if (hard < 0.0F || hard > 3.0F) {
               return false;
            } else if (this.mountain == null) {
               return false;
            } else {
               Mountain.Col c = new Mountain.Col();
               this.mountain.column(pos.getX(), pos.getZ(), c);
               return c.inside && pos.getY() <= c.top;
            }
         }
      }

      /** Horizontal speed that carries a block falling from this height the given distance. */
      static double throwSpeed(double height, double distance) {
         double y = 0.0;
         double vy = 0.05;
         double reach = 0.0;
         double drag = 1.0;

         for (int t = 0; t < 200 && y > -height; t++) {
            vy -= 0.04;
            y += vy;
            vy *= 0.98;
            reach += drag;
            drag *= 0.98;
         }

         return Math.min(0.9, distance / Math.max(1.0, reach));
      }

      void launch(BlockPos from, BlockState state, boolean lands) {
         if (this.level.isEmptyBlock(from)) {
            RandomSource r = this.level.random;
            double tx = this.target.x + (r.nextDouble() - 0.5) * 6.0;
            double tz = this.target.z + (r.nextDouble() - 0.5) * 6.0;
            double ddx = tx - (from.getX() + 0.5);
            double ddz = tz - (from.getZ() + 0.5);
            double dist = Math.hypot(ddx, ddz);
            double v = throwSpeed(Math.max(1.0, from.getY() - this.target.y), dist);
            FallingBlockEntity rock = FallingBlockEntity.fall(this.level, from, state);
            rock.setHurtsEntities(2.0F, 9);
            rock.dropItem = false;
            if (!lands) {
               rock.disableDrop();
            }

            rock.setDeltaMovement(dist < 0.01 ? 0.0 : ddx / dist * v, 0.05, dist < 0.01 ? 0.0 : ddz / dist * v);
            rock.hurtMarked = true;
            this.pieces.add(new Piece(rock, lands ? 0 : 2));
         }
      }

      void release() {
         RandomSource r = this.level.random;
         // Just off the lip, on the player's side of it.
         int fx = this.lx + (int)Math.round(this.dx * 1.5);
         int fz = this.lz + (int)Math.round(this.dz * 1.5);
         int px = (int)Math.round(-this.dz);
         int pz = (int)Math.round(this.dx);
         int count = 7 + r.nextInt(5);

         // Up to three real blocks come away from the lip.
         for (int lat = -1; lat <= 1; lat++) {
            int cx = this.lx + px * lat;
            int cz = this.lz + pz * lat;
            int top = surface(this.level, cx, cz) - 1;

            for (int dy = 0; dy <= 1; dy++) {
               BlockPos pos = new BlockPos(cx, top - dy, cz);
               BlockState st = this.level.getBlockState(pos);
               if (Math.abs(top - this.ly) <= 2 && this.loose(st, pos)) {
                  BlockPos from = new BlockPos(fx + px * lat, top - dy, fz + pz * lat);
                  if (this.level.isEmptyBlock(from)) {
                     this.level.removeBlock(pos, false);
                     this.launch(from, st, r.nextBoolean());
                     count--;
                  }

                  break;
               }
            }
         }

         for (int i = 0; i < count; i++) {
            int lat = r.nextInt(3) - 1;
            this.launch(new BlockPos(fx + px * lat, this.ly - r.nextInt(4), fz + pz * lat), this.material, false);
         }
      }

      boolean tick() {
         this.age++;
         BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, this.material);
         if (this.age < DELAY) {
            // Grit and small stones trickle off the lip before it goes.
            if (this.age % 3 == 0) {
               puff(this.level, dust, this.lx + 0.5 + this.dx, this.ly + 0.6, this.lz + 0.5 + this.dz, 10, 0.8, 0.3, 0.8, 0.05);
               puff(this.level, ParticleTypes.POOF, this.lx + 0.5 + this.dx, this.ly + 0.8, this.lz + 0.5 + this.dz, 2, 0.6, 0.2, 0.6, 0.01);
            }

            return false;
         } else {
            if (this.age == DELAY) {
               this.release();
            }

            List<Piece> next = new ArrayList<>();

            for (Piece piece : this.pieces) {
               FallingBlockEntity e = piece.entity;
               if (e.isAlive()) {
                  if (this.age % 2 == 0) {
                     puff(this.level, dust, e.getX(), e.getY() + 0.5, e.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
                  }

                  next.add(piece);
               } else {
                  this.impact(piece, next);
               }
            }

            this.pieces.clear();
            this.pieces.addAll(next);
            return this.pieces.isEmpty() || this.age > 400;
         }
      }

      void impact(Piece piece, List<Piece> next) {
         FallingBlockEntity e = piece.entity;
         BlockState state = e.getBlockState();
         puff(this.level, new BlockParticleOption(ParticleTypes.BLOCK, state), e.getX(), e.getY() + 0.3, e.getZ(), 16, 0.4, 0.3, 0.4, 0.15);
         puff(this.level, ParticleTypes.POOF, e.getX(), e.getY() + 0.3, e.getZ(), 3, 0.3, 0.1, 0.3, 0.02);
         if (this.impacts++ % 3 == 0) {
            this.level.playSound(null, e.blockPosition(), ModSounds.ROCKFALL.get(), SoundSource.AMBIENT, 1.4F, this.ice ? 1.2F : 0.9F);
            cue(this.level, e.getX(), e.getZ(), 7.0, Net.Cue.COLLAPSE, null);
         }

         // On a slope the block keeps going instead of stopping dead where it first hit.
         Vec3 v = e.getDeltaMovement();
         double speed = Math.hypot(v.x, v.z);
         double bx = speed > 0.02 ? v.x / speed : this.dx;
         double bz = speed > 0.02 ? v.z / speed : this.dz;
         if (piece.bounces > 0) {
            int ahead = surface(this.level, e.getX() + bx * 2.5, e.getZ() + bz * 2.5);
            BlockPos from = BlockPos.containing(e.getX() + bx * 1.2, e.getY() + 0.8, e.getZ() + bz * 1.2);
            if (ahead != Integer.MIN_VALUE && e.getY() - ahead >= 1.5 && this.level.isEmptyBlock(from)) {
               FallingBlockEntity rock = FallingBlockEntity.fall(this.level, from, state);
               rock.setHurtsEntities(2.0F, 9);
               rock.dropItem = false;
               rock.disableDrop();
               double keep = Math.max(0.3, speed * 0.6);
               rock.setDeltaMovement(bx * keep, 0.28, bz * keep);
               rock.hurtMarked = true;
               next.add(new Piece(rock, piece.bounces - 1));
            }
         }
      }
   }
}
