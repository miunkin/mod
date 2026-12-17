package megamountain.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import megamountain.ClientState;
import megamountain.ModBlocks;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public class FlagRenderer implements BlockEntityRenderer<ModBlocks.SummitFlagBlockEntity> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("megamountain", "textures/entity/summit_flag.png");
   private static final float PX = 0.0625F;
   private static final float T = 0.015625F;
   private static final float POLE_H = 1.9375F;
   private static final float POLE_R = 0.05625F;
   private static final float CLOTH_L = 1.625F;
   private static final float CLOTH_H = 0.9375F;
   private static final int SEGMENTS = 16;

   public FlagRenderer(Context ctx) {
   }

   public AABB getRenderBoundingBox(ModBlocks.SummitFlagBlockEntity flag) {
      return new AABB(flag.getBlockPos()).inflate(2.2, 0.0, 2.2).expandTowards(0.0, 1.5, 0.0);
   }

   public void render(ModBlocks.SummitFlagBlockEntity flag, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      if (flag.getLevel() != null) {
         VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
         int top = LevelRenderer.getLightColor(flag.getLevel(), flag.getBlockPos().above());
         float time = (float)(flag.getLevel().getGameTime() % 24000L) + partialTick;
         float wind = Math.max(0.12F, Math.min(1.0F, ClientState.wind));
         float yaw = ClientState.on
            ? -ClientState.angle
            : (float)Math.toRadians((double)((float)(-flag.getBlockState().getValue(ModBlocks.SummitFlagBlock.ROTATION)) * 22.5F));
         pose.pushPose();
         pose.translate(0.5, 0.0, 0.5);
         box(vc, pose.last(), -0.05625F, 0.0F, -0.05625F, 0.05625F, 1.9375F, 0.05625F, 0, 20, 4, 52, light, top);
         box(vc, pose.last(), -0.1F, 1.9375F, -0.1F, 0.1F, 2.125F, 0.1F, 8, 20, 14, 26, top, top);
         pose.mulPose(Axis.YP.rotation(yaw));
         Pose last = pose.last();
         float fly = 0.2F + 0.8F * wind;
         float seed = (float)((flag.getBlockPos().getX() * 31 + flag.getBlockPos().getZ() * 17) % 64);
         float px = 0.0F;
         float pyTop = 0.0F;
         float pz = 0.0F;
         float pyBot = 0.0F;

         for (int i = 0; i <= 16; i++) {
            float s = (float)i / 16.0F;
            float phase = s * 6.2F - time * (0.22F + 0.5F * wind) + seed;
            float x = 0.05625F + 1.625F * s * (0.42F + 0.58F * fly);
            float sag = 1.625F * s * s * (1.0F - fly) * 0.7F;
            float z = (float)(
               Math.sin((double)phase) * (double)s * (double)(0.04F + 0.15F * wind)
                  + Math.sin((double)(phase * 2.3F + 1.7F)) * (double)s * 0.035F * (double)wind
                  + Math.sin((double)(time * 0.05F + seed)) * (double)s * (double)s * 0.25 * (double)(1.0F - wind)
            );
            float yTop = 1.90625F - sag + (float)Math.cos((double)(phase * 0.8F)) * 0.025F * s * wind;
            float yBot = yTop - 0.9375F * (1.0F - 0.1F * s * (1.0F - fly));
            if (i > 0) {
               float dx = x - px;
               float dz = z - pz;
               float len = (float)Math.sqrt((double)(dx * dx + dz * dz)) + 1.0E-5F;
               float nx = -dz / len;
               float nz = dx / len;
               float u0 = (float)(i - 1) / 16.0F * 28.0F * 0.015625F;
               float u1 = s * 28.0F * 0.015625F;
               vertex(vc, last, px, pyTop, pz, u0, 0.0F, top, nx, nz);
               vertex(vc, last, px, pyBot, pz, u0, 0.25F, top, nx, nz);
               vertex(vc, last, x, yBot, z, u1, 0.25F, top, nx, nz);
               vertex(vc, last, x, yTop, z, u1, 0.0F, top, nx, nz);
            }

            px = x;
            pyTop = yTop;
            pyBot = yBot;
            pz = z;
         }

         pose.popPose();
      }
   }

   private static void vertex(VertexConsumer vc, Pose pose, float x, float y, float z, float u, float v, int light, float nx, float nz) {
      vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, 0.25F, nz);
   }

   private static void box(
      VertexConsumer vc, Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int u0, int v0, int u1, int v1, int lightLow, int lightHigh
   ) {
      float ua = (float)u0 * 0.015625F;
      float ub = (float)u1 * 0.015625F;
      float va = (float)v0 * 0.015625F;
      float vb = (float)v1 * 0.015625F;
      float[][] sides = new float[][]{{x0, z0, x1, z0, 0.0F, -1.0F}, {x1, z0, x1, z1, 1.0F, 0.0F}, {x1, z1, x0, z1, 0.0F, 1.0F}, {x0, z1, x0, z0, -1.0F, 0.0F}};

      for (float[] s : sides) {
         vertex(vc, pose, s[0], y1, s[1], ua, va, lightHigh, s[4], s[5]);
         vertex(vc, pose, s[0], y0, s[1], ua, vb, lightLow, s[4], s[5]);
         vertex(vc, pose, s[2], y0, s[3], ub, vb, lightLow, s[4], s[5]);
         vertex(vc, pose, s[2], y1, s[3], ub, va, lightHigh, s[4], s[5]);
      }

      vc.addVertex(pose, x0, y1, z0)
         .setColor(255, 255, 255, 255)
         .setUv(ua, va)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(lightHigh)
         .setNormal(pose, 0.0F, 1.0F, 0.0F);
      vc.addVertex(pose, x0, y1, z1)
         .setColor(255, 255, 255, 255)
         .setUv(ua, va + 0.03125F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(lightHigh)
         .setNormal(pose, 0.0F, 1.0F, 0.0F);
      vc.addVertex(pose, x1, y1, z1)
         .setColor(255, 255, 255, 255)
         .setUv(ub, va + 0.03125F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(lightHigh)
         .setNormal(pose, 0.0F, 1.0F, 0.0F);
      vc.addVertex(pose, x1, y1, z0)
         .setColor(255, 255, 255, 255)
         .setUv(ub, va)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(lightHigh)
         .setNormal(pose, 0.0F, 1.0F, 0.0F);
   }
}
