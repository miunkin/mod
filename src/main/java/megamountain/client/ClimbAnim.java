package megamountain.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.MountainEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Swing, plant and pull: the look of climbing with ice axes, in first and third person. */
public final class ClimbAnim {
   private ClimbAnim() {
   }

   private static float partial() {
      return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
   }

   /** Whether this player is hanging from the axes rather than standing, roped or falling past. */
   public static boolean climbing(Player p) {
      if (p instanceof LocalPlayer) {
         return ClientState.climbMode != Climbing.NONE;
      } else {
         return !p.onGround() && p.getY() - p.yo > -0.3 && MountainEvents.onWall(p) && !MountainEvents.onRope(p);
      }
   }

   /** How hard the climber is working: 0 hanging still, 1 moving at full pace. */
   private static float effort(LivingEntity e) {
      if (e instanceof LocalPlayer) {
         int mode = ClientState.climbMode;
         return mode == Climbing.HANG ? 0.0F : (mode == Climbing.TRAVERSE ? 0.6F : 1.0F);
      } else {
         return Mth.clamp((float)Math.abs(e.getY() - e.yo) / 0.1F, 0.0F, 1.0F);
      }
   }

   /** Position 0..1 in the stroke of one hand; the pick bites at 0. The off hand works half a stroke behind. */
   private static float stroke(LivingEntity e, boolean mainHand) {
      float t = ((float)e.tickCount + partial()) / (float)Climbing.STROKE + (mainHand ? 0.0F : 0.45F);
      return t - (float)Math.floor(t);
   }

   /** Height of the hand through a stroke: planted high at 0, pulled down to the shoulder, then reaching again. */
   private static float reach(float t) {
      return t < 0.6F ? 1.0F - smooth(t / 0.6F) : smooth((t - 0.6F) / 0.4F);
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   private static void arm(ModelPart part, boolean right, float reach, float effort) {
      float r = Mth.lerp(effort, 0.75F, reach);
      part.xRot = -(1.45F + 1.25F * r);
      part.yRot = (right ? -1.0F : 1.0F) * 0.12F;
      part.zRot = (right ? -1.0F : 1.0F) * (0.1F + 0.22F * (1.0F - r));
   }

   /** Third person: arms reach and pull in turn, the head looks up the wall. */
   public static void poseArms(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
      boolean right = arm == HumanoidArm.RIGHT;
      boolean main = entity.getMainArm() == arm;
      float effort = effort(entity);
      arm(right ? model.rightArm : model.leftArm, right, reach(stroke(entity, main)), effort);
      // An empty other hand works the holds too; an arm with its own pose is posed by its own turn.
      HumanoidModel.ArmPose other = right ? model.leftArmPose : model.rightArmPose;
      if (other == HumanoidModel.ArmPose.EMPTY) {
         arm(right ? model.leftArm : model.rightArm, !right, reach(stroke(entity, !main)), effort);
      }
   }

   /** First person: the axe is cocked back, swung into the wall and pulled down past the face. */
   public static boolean poseHand(PoseStack pose, LocalPlayer player, HumanoidArm arm, boolean mainHand, float equip) {
      if (ClientState.climbMode == Climbing.NONE || equip > 0.01F) {
         return false;
      } else {
         float effort = effort(player);
         float t = stroke(player, mainHand);
         float lift;
         float tilt;
         if (t < 0.6F) {
            lift = 1.0F - smooth(t / 0.6F);
            tilt = -48.0F + 26.0F * (t / 0.6F);
         } else if (t < 0.86F) {
            float w = smooth((t - 0.6F) / 0.26F);
            lift = w;
            tilt = -22.0F + 52.0F * w;
         } else {
            float w = (t - 0.86F) / 0.14F;
            lift = 1.0F;
            tilt = 30.0F - 78.0F * w * w;
         }

         lift = Mth.lerp(effort, 0.7F, lift);
         tilt = Mth.lerp(effort, -40.0F + Mth.sin(((float)player.tickCount + partial()) * 0.08F) * 2.0F, tilt);
         int side = arm == HumanoidArm.RIGHT ? 1 : -1;
         pose.translate((float)side * 0.5F, -0.62F + 0.34F * lift, -0.72F);
         pose.mulPose(Axis.XP.rotationDegrees(tilt));
         pose.mulPose(Axis.ZP.rotationDegrees((float)side * -6.0F));
         return true;
      }
   }

   /** Turns a climber's body square to the wall and keeps the legs stepping. */
   public static void body(AbstractClientPlayer p) {
      if (climbing(p)) {
         Direction dir = Climbing.wall(p);
         if (dir != null) {
            p.yBodyRot = Mth.rotLerp(0.35F, p.yBodyRot, dir.toYRot());
         }

         if (Math.abs(p.getY() - p.yo) > 0.01 || p instanceof LocalPlayer && ClientState.climbMode == Climbing.TRAVERSE) {
            p.walkAnimation.update(1.0F, 0.5F);
         }
      }
   }

   /** Camera sway in time with the strokes, in degrees of roll. */
   public static float sway(LocalPlayer player, float partialTick) {
      int mode = ClientState.climbMode;
      if (mode != Climbing.UP && mode != Climbing.DOWN && mode != Climbing.MANTLE) {
         return 0.0F;
      } else {
         float t = ((float)player.tickCount + partialTick) / (float)Climbing.STROKE;
         return Mth.sin(t * (float)Math.PI) * 0.7F;
      }
   }
}
