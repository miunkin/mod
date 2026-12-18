package megamountain.client;

import net.minecraft.client.model.HumanoidModel;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** Holder for the climbing arm pose added to {@link HumanoidModel.ArmPose} through META-INF/enumextensions.json. */
public final class ClimbPose {
   public static final EnumProxy<HumanoidModel.ArmPose> CLIMB = new EnumProxy<>(
      HumanoidModel.ArmPose.class, false, (IArmPoseTransformer)(model, entity, arm) -> ClimbAnim.poseArms(model, entity, arm)
   );

   private ClimbPose() {
   }
}
