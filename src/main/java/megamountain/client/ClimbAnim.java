package megamountain.client;

import megamountain.Anchor;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.ModItems;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The look of climbing from hold to hold: arms that go to what the hands hold, in first and third person. */
public final class ClimbAnim {
   /** Shoulder joint to palm, in model units. */
   static final float ARM = 0.625F;
   /** From the hand on the shaft up to the pick, and from the face out to the shaft. */
   static final double AXE_DROP = 0.36;
   static final double AXE_OUT = 0.32;
   static final float AXE_SCALE = 0.72F;
   private static final float DEG = (float) (Math.PI / 180.0);

   private ClimbAnim() {
   }

   static float partial() {
      return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
   }

   public static boolean climbing(Player p) {
      return Climbing.hands(p) > 0;
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   /** Where a hand is right now, or null when it is not on the wall. The local player's hand travels to a new hold. */
   static Vec3 hand(Player p, int arm, float partial) {
      Anchor[] g = Climbing.grips(p);
      if (g == null || g[arm] == null) {
         return null;
      }

      Direction face = g[arm].face();
      // With an axe the pick sits on the hold and the hand grips the shaft below it.
      boolean axe = p.getItemInHand(Climbing.hand(p, arm)).is(ModItems.ICE_AXE.get());
      double off = axe ? AXE_OUT : 0.08;
      Vec3 at = g[arm].point().add(face.getStepX() * off, axe ? -AXE_DROP : 0.0, face.getStepZ() * off);
      if (p instanceof LocalPlayer) {
         float t = p.tickCount + partial;
         float k = (t - ClientState.handAt[arm]) / Climbing.SWING;
         Vec3 from = ClientState.handFrom[arm];
         if (k < 1.0F && k >= 0.0F && from != null) {
            // Off the old hold, out from the wall and onto the new one.
            float out = Mth.sin(k * (float) Math.PI) * 0.28F;
            at = from.lerp(at, smooth(k)).add(face.getStepX() * out, 0.0, face.getStepZ() * out);
         }

         if (ClientState.stamina < 25.0F) {
            // Tired arms shake.
            double a = 0.014 * (1.0 - ClientState.stamina / 25.0F);
            at = at.add(Math.sin(t * 2.3 + arm) * a, Math.sin(t * 3.1 + arm * 2.0) * a, Math.cos(t * 2.7 + arm) * a);
         }
      }

      return at;
   }

   /** From the shoulder joint to a point in the world, in the space the player model is drawn in. */
   static Vector3f fromShoulder(Player p, int arm, Vec3 point, float partial) {
      float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
      Matrix4f model = new Matrix4f().rotateY((180.0F - yaw) * DEG).scale(-0.9375F, -0.9375F, 0.9375F).translate(0.0F, -1.501F, 0.0F);
      Vector3f v = new Vector3f(
         (float)(point.x - Mth.lerp(partial, p.xo, p.getX())),
         (float)(point.y - Mth.lerp(partial, p.yo, p.getY())),
         (float)(point.z - Mth.lerp(partial, p.zo, p.getZ()))
      );
      model.invert().transformPosition(v);
      return v.sub(arm == Climbing.RIGHT ? -0.3125F : 0.3125F, 0.125F, 0.0F);
   }

   /** Pitch then yaw that swing an arm hanging straight down onto {@code v}. */
   static float pitch(Vector3f v) {
      return -(float)Math.acos(Mth.clamp(v.y / Math.max(1.0E-4F, v.length()), -1.0F, 1.0F));
   }

   static float yaw(Vector3f v) {
      return v.x * v.x + v.z * v.z < 1.0E-6F ? 0.0F : (float)Math.atan2(-v.x, -v.z);
   }

   private static void arm(ModelPart part, Player p, int arm) {
      Vec3 hand = hand(p, arm, partial());
      if (hand != null) {
         Vector3f v = fromShoulder(p, arm, hand, partial());
         part.xRot = pitch(v);
         part.yRot = yaw(v);
         part.zRot = 0.0F;
         // A little give in the arm so the hand meets holds at full stretch.
         part.yScale = Mth.clamp(v.length() / ARM, 1.0F, 1.35F);
      }
   }

   /** Third person: each arm on the wall goes to its hold. */
   public static void poseArms(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
      if (entity instanceof Player p) {
         boolean right = arm == HumanoidArm.RIGHT;
         arm(right ? model.rightArm : model.leftArm, p, right ? Climbing.RIGHT : Climbing.LEFT);
         // A bare hand has no pose of its own to bring it here.
         HumanoidModel.ArmPose other = right ? model.leftArmPose : model.rightArmPose;
         if (other == HumanoidModel.ArmPose.EMPTY) {
            arm(right ? model.leftArm : model.rightArm, p, right ? Climbing.LEFT : Climbing.RIGHT);
         }
      }
   }

   /** Turns a climber's body square to the wall and keeps the legs working while it moves. */
   public static void body(AbstractClientPlayer p) {
      Direction dir = Climbing.wall(p);
      if (dir != null && !p.onGround()) {
         p.yBodyRot = Mth.rotLerp(0.35F, p.yBodyRot, dir.toYRot());
         boolean moving = p instanceof LocalPlayer
            ? ClientState.climbMode != Climbing.HANG && ClientState.climbMode != Climbing.NONE
            : Math.abs(p.getY() - p.yo) > 0.01;
         if (moving) {
            p.walkAnimation.update(1.0F, 0.5F);
         }
      }
   }

   /** Camera roll while hauling up, in degrees. */
   public static float sway(LocalPlayer player, float partialTick) {
      int mode = ClientState.climbMode;
      return mode != Climbing.UP && mode != Climbing.MANTLE ? 0.0F : Mth.sin((player.tickCount + partialTick) * 0.45F) * 0.5F;
   }
}
