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
   private static final float TEX = 64.0F;
   private static final float POLE_H = 1.9375F;
   private static final float CLOTH_L = 1.625F;
   private static final float CLOTH_H = 0.9375F;
   private static final float CLOTH_TOP = 1.90625F;
   private static final float HOIST = 0.07F;
   private static final int SEGMENTS = 24;
   private static final int ROWS = 6;
   private static final int CLOTH_U = 42;
   private static final int CLOTH_V = 24;
   // texture rectangles (u0, v0, u1, v1) in pixels
   private static final int[] SHAFT = {44, 0, 48, 32};
   private static final int[] RING = {49, 0, 55, 4};
   private static final int[] GOLD = {49, 6, 57, 14};
   private static final int[] STONE = {0, 26, 16, 42};
   private static final int[] PLATE = {17, 26, 25, 34};
   private static final int[] CORD = {26, 26, 30, 42};
   private static final float[][] STONES = {
      {0.19F, 0.04F, 0.075F, 0.060F}, {-0.17F, 0.09F, 0.060F, 0.050F}, {0.04F, -0.18F, 0.070F, 0.055F},
      {-0.09F, -0.13F, 0.050F, 0.045F}, {0.14F, -0.11F, 0.045F, 0.040F}, {-0.15F, -0.03F, 0.050F, 0.070F}, {0.10F, 0.16F, 0.050F, 0.042F}
   };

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
         float seed = (float)((flag.getBlockPos().getX() * 31 + flag.getBlockPos().getZ() * 17) % 64);
         pose.pushPose();
         pose.translate(0.5, 0.0, 0.5);
         this.renderPole(vc, pose, light, top);
         pose.mulPose(Axis.YP.rotation(yaw));
         this.renderCloth(vc, pose.last(), time, wind, seed, top);
         pose.popPose();
      }
   }

   private void renderPole(VertexConsumer vc, PoseStack pose, int light, int top) {
      for (float[] s : STONES) {
         box(vc, pose.last(), s[0] - s[2], 0.0F, s[1] - s[2], s[0] + s[2], s[3], s[1] + s[2], STONE, light, light);
      }

      octagon(vc, pose, 0.085F, 0.0F, 0.07F, PLATE, light, light);
      octagon(vc, pose, 0.068F, 0.07F, 0.30F, SHAFT, light, light);
      octagon(vc, pose, 0.080F, 0.30F, 0.34F, RING, light, light);
      octagon(vc, pose, 0.056F, 0.34F, 1.02F, SHAFT, light, light);
      octagon(vc, pose, 0.068F, 1.02F, 1.07F, RING, light, light);
      octagon(vc, pose, 0.047F, 1.07F, 1.52F, SHAFT, light, top);
      octagon(vc, pose, 0.058F, 1.52F, 1.57F, RING, top, top);
      octagon(vc, pose, 0.038F, 1.57F, POLE_H, SHAFT, top, top);
      // gold finial: ball with a short spike
      octagon(vc, pose, 0.070F, POLE_H, POLE_H + 0.13F, GOLD, top, top);
      box(vc, pose.last(), -0.022F, POLE_H + 0.13F, -0.022F, 0.022F, POLE_H + 0.23F, 0.022F, GOLD, top, top);
      // gold clamps at the hoist, with orange ties
      octagon(vc, pose, 0.056F, CLOTH_TOP + 0.01F, CLOTH_TOP + 0.05F, GOLD, top, top);
      octagon(vc, pose, 0.056F, CLOTH_TOP - CLOTH_H - 0.05F, CLOTH_TOP - CLOTH_H - 0.01F, GOLD, top, top);
   }

   // a square prism plus a copy rotated by 45 degrees reads as an octagonal pole section
   private static void octagon(VertexConsumer vc, PoseStack pose, float r, float y0, float y1, int[] uv, int lightLow, int lightHigh) {
      box(vc, pose.last(), -r, y0, -r, r, y1, r, uv, lightLow, lightHigh);
      pose.pushPose();
      pose.mulPose(Axis.YP.rotationDegrees(45.0F));
      box(vc, pose.last(), -r, y0 + 0.0005F, -r, r, y1 - 0.0005F, r, uv, lightLow, lightHigh);
      pose.popPose();
   }

   private void renderCloth(VertexConsumer vc, Pose pose, float time, float wind, float seed, int light) {
      float fly = 0.2F + 0.8F * wind;
      float[][][] p = new float[SEGMENTS + 1][ROWS + 1][3];

      for (int i = 0; i <= SEGMENTS; i++) {
         float s = (float)i / (float)SEGMENTS;
         float envelope = s * s * (3.0F - 2.0F * s) * 0.85F + s * 0.15F;
         float length = CLOTH_L * s * (0.42F + 0.58F * fly);
         float sag = CLOTH_L * s * s * (1.0F - fly) * 0.7F;
         float drift = (float)Math.sin((double)(time * 0.05F + seed)) * s * s * 0.25F * (1.0F - wind);

         for (int j = 0; j <= ROWS; j++) {
            float t = (float)j / (float)ROWS;
            float phase = s * 6.2F - time * (0.22F + 0.5F * wind) + seed + t * 0.9F;
            float z = (float)(
               Math.sin((double)phase) * (double)envelope * (double)(0.04F + 0.15F * wind)
                  + Math.sin((double)(phase * 2.3F + 1.7F)) * (double)envelope * 0.035 * (double)wind
                  + Math.sin((double)(phase * 4.1F + t * 2.0F)) * (double)envelope * 0.012 * (double)wind
            ) + drift;
            // the cloth shortens a little where it folds so it does not stretch
            float fold = (float)Math.cos((double)phase) * 0.02F * wind * s;
            float yTop = CLOTH_TOP - sag + (float)Math.cos((double)(phase * 0.8F)) * 0.025F * s * wind;
            float height = CLOTH_H * (1.0F - 0.1F * s * (1.0F - fly));
            p[i][j][0] = HOIST + length - Math.abs(fold);
            p[i][j][1] = yTop - height * t;
            p[i][j][2] = z;
         }
      }

      float[][][] n = new float[SEGMENTS + 1][ROWS + 1][];

      for (int i = 0; i <= SEGMENTS; i++) {
         for (int j = 0; j <= ROWS; j++) {
            int i0 = Math.max(0, i - 1);
            int i1 = Math.min(SEGMENTS, i + 1);
            int j0 = Math.max(0, j - 1);
            int j1 = Math.min(ROWS, j + 1);
            float ax = p[i1][j][0] - p[i0][j][0];
            float ay = p[i1][j][1] - p[i0][j][1];
            float az = p[i1][j][2] - p[i0][j][2];
            float bx = p[i][j1][0] - p[i][j0][0];
            float by = p[i][j1][1] - p[i][j0][1];
            float bz = p[i][j1][2] - p[i][j0][2];
            // (down the cloth) x (along the cloth) points toward +z at rest
            float nx = by * az - bz * ay;
            float ny = bz * ax - bx * az;
            float nz = bx * ay - by * ax;
            float len = (float)Math.sqrt((double)(nx * nx + ny * ny + nz * nz)) + 1.0E-6F;
            n[i][j] = new float[]{nx / len, ny / len, nz / len};
         }
      }

      float uScale = (float)CLOTH_U / TEX;
      float vScale = (float)CLOTH_V / TEX;

      for (int i = 0; i < SEGMENTS; i++) {
         float u0 = (float)i / (float)SEGMENTS * uScale;
         float u1 = (float)(i + 1) / (float)SEGMENTS * uScale;

         for (int j = 0; j < ROWS; j++) {
            float v0 = (float)j / (float)ROWS * vScale;
            float v1 = (float)(j + 1) / (float)ROWS * vScale;
            quad(vc, pose, p[i][j], p[i][j + 1], p[i + 1][j + 1], p[i + 1][j], n[i][j], n[i][j + 1], n[i + 1][j + 1], n[i + 1][j], u0, v0, u1, v1, light, 1.0F);
            quad(vc, pose, p[i + 1][j], p[i + 1][j + 1], p[i][j + 1], p[i][j], n[i + 1][j], n[i + 1][j + 1], n[i][j + 1], n[i][j], u1, v0, u0, v1, light, -1.0F);
         }
      }
   }

   private static void quad(
      VertexConsumer vc, Pose pose, float[] a, float[] b, float[] c, float[] d, float[] na, float[] nb, float[] nc, float[] nd,
      float ua, float va, float ub, float vb, int light, float side
   ) {
      vertex(vc, pose, a[0], a[1], a[2], ua, va, light, na[0] * side, na[1] * side, na[2] * side);
      vertex(vc, pose, b[0], b[1], b[2], ua, vb, light, nb[0] * side, nb[1] * side, nb[2] * side);
      vertex(vc, pose, c[0], c[1], c[2], ub, vb, light, nc[0] * side, nc[1] * side, nc[2] * side);
      vertex(vc, pose, d[0], d[1], d[2], ub, va, light, nd[0] * side, nd[1] * side, nd[2] * side);
   }

   private static void vertex(VertexConsumer vc, Pose pose, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz) {
      vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
   }

   private static void box(VertexConsumer vc, Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int[] uv, int lightLow, int lightHigh) {
      float ua = uv[0] / TEX;
      float va = uv[1] / TEX;
      float ub = uv[2] / TEX;
      float vb = uv[3] / TEX;
      float[][] sides = new float[][]{{x0, z0, x1, z0, 0.0F, -1.0F}, {x1, z0, x1, z1, 1.0F, 0.0F}, {x1, z1, x0, z1, 0.0F, 1.0F}, {x0, z1, x0, z0, -1.0F, 0.0F}};

      for (float[] s : sides) {
         vertex(vc, pose, s[0], y1, s[1], ua, va, lightHigh, s[4], 0.0F, s[5]);
         vertex(vc, pose, s[0], y0, s[1], ua, vb, lightLow, s[4], 0.0F, s[5]);
         vertex(vc, pose, s[2], y0, s[3], ub, vb, lightLow, s[4], 0.0F, s[5]);
         vertex(vc, pose, s[2], y1, s[3], ub, va, lightHigh, s[4], 0.0F, s[5]);
      }

      float vm = va + (vb - va) * 0.5F;
      vertex(vc, pose, x0, y1, z0, ua, va, lightHigh, 0.0F, 1.0F, 0.0F);
      vertex(vc, pose, x0, y1, z1, ua, vm, lightHigh, 0.0F, 1.0F, 0.0F);
      vertex(vc, pose, x1, y1, z1, ub, vm, lightHigh, 0.0F, 1.0F, 0.0F);
      vertex(vc, pose, x1, y1, z0, ub, va, lightHigh, 0.0F, 1.0F, 0.0F);
   }
}
