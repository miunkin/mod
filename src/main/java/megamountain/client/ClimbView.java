package megamountain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import megamountain.Anchor;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.ModItems;
import megamountain.MountainEvents;
import megamountain.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The climber's side of the wall: the two mouse buttons, the marks on the holds and the arms in first person. */
public final class ClimbView {
   private static final ResourceLocation JACKET = ClientSetup.id("textures/models/armor/down_jacket_layer_1.png");
   /** How far off holds are marked: far enough to read a line up the wall before committing to it. */
   private static final double SHOWN = 7.0;
   private static final double ROPE_WIDTH = 0.022;
   private static final float FP_WIDE = 0.42F;
   private static final float FP_LOW = 0.5F;
   private static final float FP_BACK = 0.4F;
   private static final float FP_THIN = 0.72F;
   private final List<Anchor> near = new ArrayList<>();
   private Anchor aim;
   private double range = SHOWN;
   private final boolean[] held = new boolean[2];
   private final int[] clickTick = {-1, -1};
   private final boolean[] clickResult = new boolean[2];

   private static boolean active(LocalPlayer p) {
      return !p.isSpectator() && (ClientState.grip[0] != null || ClientState.grip[1] != null || Climbing.canStart(p));
   }

   void tick(Minecraft mc, LocalPlayer p) {
      if (!p.isAlive()) {
         Climbing.releaseAll();
      }

      for (int arm = 0; arm < 2; arm++) {
         if ((ClientState.gripDirty & 1 << arm) != 0 || p.tickCount % 20 == 0 && ClientState.grip[arm] != null) {
            PacketDistributor.sendToServer(new Net.Grip(arm, ClientState.grip[arm]));
         }
      }

      ClientState.gripDirty = 0;
      this.held[Climbing.LEFT] = mc.options.keyAttack.isDown();
      this.held[Climbing.RIGHT] = mc.options.keyUse.isDown();
      if (!active(p)) {
         this.near.clear();
         this.aim = null;
      } else {
         Level level = p.level();
         this.aim = Anchor.aimed(level, p.getEyePosition(), p.getLookAngle(), Climbing.AIM);
         // Empty hands away from the mountains are mostly not climbing: show only what is at arm's length there.
         boolean keen = ClientState.grip[0] != null || ClientState.grip[1] != null || MountainEvents.holdsAxe(p);
         // In a whiteout a hold shows only when it is all but in the hand.
         double shown = (keen || ClientState.on ? SHOWN : 3.0) - Math.floor(4.0 * megamountain.Peril.whiteout());
         if (p.tickCount % (keen ? 4 : 8) == 0 || shown != this.range) {
            this.range = shown;
            this.near.clear();
            Vec3 eye = p.getEyePosition();
            BlockPos c = BlockPos.containing(eye);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int r = Mth.ceil(shown);

            for (int dx = -r; dx <= r; dx++) {
               for (int dy = -r; dy <= r; dy++) {
                  for (int dz = -r; dz <= r; dz++) {
                     pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                     if (!level.getBlockState(pos).isAir()) {
                        for (Direction face : Direction.Plane.HORIZONTAL) {
                           // Only what a hand could take with what it carries: bare fingers do not see holds in ice.
                           int kind = Anchor.kind(level, pos, face);
                           if (kind != Anchor.NONE && Climbing.usable(p, kind)) {
                              for (int slot = 0; slot < 2; slot++) {
                                 Anchor a = Anchor.get(level, pos, face, slot);
                                 if (a != null && !Climbing.broken(level, a) && a.point().distanceToSqr(eye) < shown * shown) {
                                    this.near.add(a);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onClick(InputEvent.InteractionKeyMappingTriggered event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      int arm;
      if (p == null) {
         return;
      } else if (event.isAttack()) {
         arm = Climbing.LEFT;
      } else if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND) {
         arm = Climbing.RIGHT;
      } else {
         return;
      }

      // The game asks more than once in a tick while a button is down; answer every time, act once.
      if (this.clickTick[arm] != p.tickCount) {
         this.clickTick[arm] = p.tickCount;
         // A blow aimed at a creature is a blow, not a reach for the wall behind it.
         boolean fight = Climbing.hands(p) == 0 && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY;
         this.clickResult[arm] = !fight && Climbing.click(p, arm, !this.held[arm]);
      }

      if (this.clickResult[arm]) {
         event.setCanceled(true);
         event.setSwingHand(false);
      }
   }

   /** Off the ground the keys steer the climb and nothing else, or the game would drift the climber through the air. */
   @SubscribeEvent
   public void onInput(MovementInputUpdateEvent event) {
      if (event.getEntity() instanceof LocalPlayer p && Climbing.hands(p) > 0) {
         ClientState.climbForward = event.getInput().forwardImpulse;
         ClientState.climbStrafe = event.getInput().leftImpulse;
         if (!p.onGround()) {
            event.getInput().forwardImpulse = 0.0F;
            event.getInput().leftImpulse = 0.0F;
         }
      } else {
         ClientState.climbForward = 0.0F;
         ClientState.climbStrafe = 0.0F;
      }
   }

   /** A hand on the wall is drawn there, not in front of the camera. */
   @SubscribeEvent
   public void onHand(RenderHandEvent event) {
      LocalPlayer p = Minecraft.getInstance().player;
      if (p != null && ClientState.grip[Climbing.arm(p, event.getHand())] != null) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public void onPlayer(RenderPlayerEvent.Pre event) {
      // The stretch the climbing pose puts on an arm must not outlive the climb.
      PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
      model.leftArm.yScale = 1.0F;
      model.rightArm.yScale = 1.0F;
   }

   @SubscribeEvent
   public void onLevel(RenderLevelStageEvent event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (p != null && mc.level != null) {
         Vec3 cam = event.getCamera().getPosition();
         float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
         if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            ropes(mc, cam, partial);
            if (mc.options.getCameraType().isFirstPerson() && Climbing.hands(p) > 0) {
               arms(mc, p, event.getCamera(), partial);
            }
         } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && !this.near.isEmpty() && !mc.options.hideGui) {
            this.marks(p, cam, partial);
         }
      }
   }

   /** One run of rope between two points, hanging in a curve when there is slack in it. */
   private static void strand(BufferBuilder buf, Matrix4f m, Level level, Vec3 from, Vec3 to, double sag) {
      Vec3 run = to.subtract(from);
      Vec3 side = run.cross(new Vec3(0.0, 1.0, 0.0));
      side = side.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
      Vec3 lift = side.cross(run).normalize();
      int steps = Mth.clamp((int)(run.length() * 2.0), 4, 24);
      float shade = 0.3F + 0.7F * level.getMaxLocalRawBrightness(BlockPos.containing(from.lerp(to, 0.5))) / 15.0F;
      Vec3 a = from;

      for (int i = 1; i <= steps; i++) {
         double t = (double)i / steps;
         Vec3 b = from.lerp(to, t).add(0.0, -sag * 4.0 * t * (1.0 - t), 0.0);
         // Two colours in turn, like a kernmantle sheath.
         int rgb = i % 2 == 0 ? 0xE0662A : 0x9C3D1C;
         int color = 0xFF000000 | (int)((rgb >> 16 & 0xFF) * shade) << 16 | (int)((rgb >> 8 & 0xFF) * shade) << 8 | (int)((rgb & 0xFF) * shade);

         for (Vec3 w : new Vec3[]{side.scale(ROPE_WIDTH), lift.scale(ROPE_WIDTH)}) {
            buf.addVertex(m, (float)(a.x - w.x), (float)(a.y - w.y), (float)(a.z - w.z)).setColor(color);
            buf.addVertex(m, (float)(a.x + w.x), (float)(a.y + w.y), (float)(a.z + w.z)).setColor(color);
            buf.addVertex(m, (float)(b.x + w.x), (float)(b.y + w.y), (float)(b.z + w.z)).setColor(color);
            buf.addVertex(m, (float)(b.x - w.x), (float)(b.y - w.y), (float)(b.z - w.z)).setColor(color);
         }

         a = b;
      }
   }

   private static BufferBuilder begin() {
      RenderSystem.disableBlend();
      RenderSystem.enableDepthTest();
      RenderSystem.depthMask(true);
      RenderSystem.disableCull();
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
   }

   /** The climbing rope of every roped climber in view: from the harness up to the top piece and down through the rest. */
   private static void ropes(Minecraft mc, Vec3 cam, float partial) {
      if (ClientState.belay.isEmpty() && ClientState.team.isEmpty()) {
         return;
      }

      PoseStack pose = new PoseStack();
      pose.translate(-cam.x, -cam.y, -cam.z);
      Matrix4f m = pose.last().pose();
      BufferBuilder buf = null;

      for (java.util.Map.Entry<Integer, List<BlockPos>> e : ClientState.belay.entrySet()) {
         List<BlockPos> chain = e.getValue();
         if (mc.level.getEntity(e.getKey()) instanceof Player climber && !chain.isEmpty()) {
            Vec3 from = climber.getPosition(partial).add(0.0, 0.85, 0.0);
            Vec3 top = megamountain.Belay.point(chain.get(0));
            double straight = from.distanceTo(top);
            if (straight <= megamountain.Belay.ROPE + 6.0) {
               if (buf == null) {
                  buf = begin();
               }

               boolean taut = climber == mc.player ? ClientState.hung : !climber.onGround() && ClientState.remote.get(e.getKey()) == null;
               strand(buf, m, mc.level, from, top, taut ? 0.0 : Math.min(0.6, straight * 0.12));

               for (int i = 1; i < chain.size(); i++) {
                  strand(buf, m, mc.level, megamountain.Belay.point(chain.get(i - 1)), megamountain.Belay.point(chain.get(i)), 0.06);
               }
            }
         }
      }

      // The rope between two climbers tied together: from the last piece the leader clipped, or straight from one to the other.
      for (java.util.Map.Entry<Integer, Integer> e : ClientState.team.entrySet()) {
         if (e.getKey() < e.getValue()
            && mc.level.getEntity(e.getKey()) instanceof Player one
            && mc.level.getEntity(e.getValue()) instanceof Player two) {
            List<BlockPos> lead = ClientState.belay.get(one.getId());
            Player second = two;
            if (lead == null || lead.isEmpty()) {
               lead = ClientState.belay.get(two.getId());
               second = one;
            }

            boolean clipped = lead != null && !lead.isEmpty();
            Vec3 from = clipped ? megamountain.Belay.point(lead.get(lead.size() - 1)) : one.getPosition(partial).add(0.0, 0.85, 0.0);
            Vec3 to = second.getPosition(partial).add(0.0, 0.85, 0.0);
            double straight = from.distanceTo(to);
            if (straight <= megamountain.Belay.ROPE + 6.0) {
               if (buf == null) {
                  buf = begin();
               }

               boolean taut = !clipped && ((one == mc.player || two == mc.player) && ClientState.hung || !one.onGround() || !two.onGround());
               strand(buf, m, mc.level, from, to, taut ? 0.0 : Math.min(0.6, straight * 0.12));
            }
         }
      }

      if (buf != null) {
         MeshData mesh = buf.build();
         if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
         }

         RenderSystem.enableCull();
      }
   }

   private static void quad(BufferBuilder buf, Matrix4f m, Vec3 at, Direction face, float u0, float v0, float u1, float v1, int color) {
      Direction side = face.getClockWise();
      float sx = side.getStepX();
      float sz = side.getStepZ();
      float x = (float)at.x;
      float y = (float)at.y;
      float z = (float)at.z;
      buf.addVertex(m, x + sx * u0, y + v0, z + sz * u0).setColor(color);
      buf.addVertex(m, x + sx * u1, y + v0, z + sz * u1).setColor(color);
      buf.addVertex(m, x + sx * u1, y + v1, z + sz * u1).setColor(color);
      buf.addVertex(m, x + sx * u0, y + v1, z + sz * u0).setColor(color);
   }

   /** A small bracket on every hold in view: bright within reach, lit up under the crosshair, filled where a hand is. */
   private void marks(LocalPlayer p, Vec3 cam, float partial) {
      Vec3 shoulder = Climbing.shoulder(p);
      Vec3 eye = p.getEyePosition(partial);
      PoseStack pose = new PoseStack();
      pose.translate(-cam.x, -cam.y, -cam.z);
      Matrix4f m = pose.last().pose();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.enableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      for (Anchor a : this.near) {
         Vec3 at = a.point();
         boolean reach = shoulder.distanceTo(at) <= Climbing.REACH;
         boolean aimed = a.equals(this.aim);
         boolean gripped = a.equals(ClientState.grip[0]) || a.equals(ClientState.grip[1]);
         float fade = Mth.clamp((float)((this.range - at.distanceTo(eye)) / 1.2), 0.0F, 1.0F);
         float alpha = (gripped ? 1.0F : (aimed ? 0.95F : (reach ? 0.9F : 0.4F))) * fade;
         // Loose holds show duller and browner: they bear a quick pull, not a rest.
         boolean loose = a.life(p.level()) > 0;
         int rgb = gripped ? (loose ? 0xFFB08A : 0xFFFFFF) : (aimed && reach ? (loose ? 0xE0864A : 0xFFC23A) : (aimed ? 0xFF7A66 : (loose ? 0xC9A27A : 0x8FE9FF)));
         int color = (int)(alpha * 255.0F) << 24 | rgb;
         float r = aimed && reach ? 0.085F : 0.065F;
         float t = aimed && reach ? 0.022F : 0.016F;
         if (gripped) {
            quad(buf, m, at, a.face(), -r, -r, r, r, color);
         } else {
            // Top, sides and two feet, like a staple driven into the wall.
            if (loose) {
               // A gap in the top bar: the staple is cracked.
               quad(buf, m, at, a.face(), -r, r - t, -r * 0.3F, r, color);
               quad(buf, m, at, a.face(), r * 0.3F, r - t, r, r, color);
            } else {
               quad(buf, m, at, a.face(), -r, r - t, r, r, color);
            }
            quad(buf, m, at, a.face(), -r, -r, -r + t, r - t, color);
            quad(buf, m, at, a.face(), r - t, -r, r, r - t, color);
            quad(buf, m, at, a.face(), -r + t, -r, -r * 0.35F, -r + t, color);
            quad(buf, m, at, a.face(), r * 0.35F, -r, r - t, -r + t, color);
         }
      }

      MeshData mesh = buf.build();
      if (mesh != null) {
         BufferUploader.drawWithShader(mesh);
      }

      RenderSystem.depthMask(true);
      RenderSystem.enableCull();
      RenderSystem.disableBlend();
   }

   private static void part(ModelPart part, PoseStack pose, MultiBufferSource buffers, RenderType type, int light) {
      PartPose saved = part.storePose();
      boolean visible = part.visible;
      float scale = part.yScale;
      part.setPos(0.0F, 0.0F, 0.0F);
      part.setRotation(0.0F, 0.0F, 0.0F);
      part.yScale = 1.0F;
      part.visible = true;
      part.render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
      part.loadPose(saved);
      part.yScale = scale;
      part.visible = visible;
   }

   /** First person: the player's own arms, sleeves and axes, rising from the bottom of the view to the holds. */
   private static void arms(Minecraft mc, LocalPlayer p, Camera camera, float partial) {
      if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) {
         return;
      }

      Vec3 cam = camera.getPosition();
      PlayerModel<AbstractClientPlayer> model = renderer.getModel();
      MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
      ResourceLocation skin = p.getSkin().texture();
      int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(p.getEyePosition(partial)));
      ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
      HumanoidModel<?> jacket = null;
      if (chest.is(ModItems.DOWN_JACKET.get())) {
         Model worn = IClientItemExtensions.of(chest).getGenericArmorModel(p, chest, EquipmentSlot.CHEST, model);
         if (worn instanceof HumanoidModel<?> h) {
            jacket = h;
         }
      }

      Vec3 side = new Vec3(camera.getLeftVector());
      Vec3 up = new Vec3(camera.getUpVector());
      Vec3 look = new Vec3(camera.getLookVector());
      PoseStack pose = new PoseStack();
      for (int arm = 0; arm < 2; arm++) {
         Vec3 hand = ClimbAnim.hand(p, arm, partial);
         if (hand != null) {
            boolean left = arm == Climbing.LEFT;
            // The arms come from just outside the lower corners of the view, wherever the body really is,
            // so they frame what the climber looks at and never fill it.
            Vec3 shoulder = cam.add(side.scale(left ? FP_WIDE : -FP_WIDE)).add(up.scale(-FP_LOW)).add(look.scale(FP_BACK));
            Vec3 to = hand.subtract(shoulder);
            double flat = Math.sqrt(to.x * to.x + to.z * to.z);
            float stretch = (float) (to.length() / ClimbAnim.ARM);
            pose.pushPose();
            pose.translate(shoulder.x - cam.x, shoulder.y - cam.y, shoulder.z - cam.z);
            // The arm runs along +y from its joint; turn that onto the line from shoulder to hand.
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(to.x, to.z)));
            pose.mulPose(Axis.XP.rotation((float) (Math.atan2(flat, to.y))));
            pose.mulPose(Axis.YP.rotationDegrees(left ? -90.0F : 90.0F));
            pose.scale(FP_THIN, stretch, FP_THIN);
            pose.translate(left ? -0.0625F : 0.0625F, 0.0F, 0.0F);
            part(left ? model.leftArm : model.rightArm, pose, buffers, RenderType.entitySolid(skin), light);
            part(left ? model.leftSleeve : model.rightSleeve, pose, buffers, RenderType.entityTranslucent(skin), light);
            if (jacket != null) {
               part(left ? jacket.leftArm : jacket.rightArm, pose, buffers, RenderType.armorCutoutNoCull(JACKET), light);
            }

            pose.popPose();
            ItemStack held = p.getItemInHand(Climbing.hand(p, arm));
            if (held.is(ModItems.ICE_AXE.get())) {
               // The axe stands on the wall by itself: shaft upright, pick in the hold, grip in the fist.
               Anchor grip = ClientState.grip[arm];
               Direction face = grip.face();
               Vec3 tip = hand.add(-face.getStepX() * ClimbAnim.AXE_OUT, ClimbAnim.AXE_DROP, -face.getStepZ() * ClimbAnim.AXE_OUT);
               pose.pushPose();
               pose.translate(tip.x - cam.x, tip.y - cam.y, tip.z - cam.z);
               pose.mulPose(Axis.YP.rotation((float) Math.atan2(-face.getStepZ(), face.getStepX())));
               pose.scale(ClimbAnim.AXE_SCALE, ClimbAnim.AXE_SCALE, ClimbAnim.AXE_SCALE);
               pose.translate(0.442F, -0.3F, 0.0F);
               pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
               mc.getItemRenderer().renderStatic(held, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, p.level(), p.getId() + arm);
               pose.popPose();
            }
         }
      }

      buffers.endBatch();
   }
}
