package megamountain.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public final class ArmorModels {
   private ArmorModels() {
   }

   public static LayerDefinition down_jacket() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(1.0F))
            .texOffs(24, 0)
            .addBox(-4.0F, -3.0F, 3.0F, 8.0F, 4.0F, 2.0F, new CubeDeformation(0.6F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition right_arm = root.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create().texOffs(44, 0).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.9F)),
         PartPose.offset(-5.0F, 2.0F, 0.0F)
      );
      PartDefinition left_arm = root.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create().texOffs(44, 0).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.9F)).mirror(false),
         PartPose.offset(5.0F, 2.0F, 0.0F)
      );
      PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition down_trousers() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 7.0F, -2.0F, 8.0F, 5.0F, 4.0F, new CubeDeformation(0.65F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition right_leg = root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create().texOffs(24, 0).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.6F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      PartDefinition left_leg = root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create().texOffs(24, 0).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.6F)).mirror(false),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition crampon_boots() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition right_leg = root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.75F))
            .texOffs(16, 0)
            .addBox(-2.0F, 10.0F, -4.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.45F))
            .texOffs(28, 0)
            .addBox(-1.7F, 11.1F, -5.5F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.22F))
            .texOffs(28, 0)
            .addBox(0.7F, 11.1F, -5.5F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.22F))
            .texOffs(34, 0)
            .addBox(-3.3F, 11.3F, -1.6F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F))
            .texOffs(34, 0)
            .addBox(2.3F, 11.3F, -1.6F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F))
            .texOffs(34, 0)
            .addBox(-3.3F, 11.3F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F))
            .texOffs(34, 0)
            .addBox(2.3F, 11.3F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      PartDefinition left_leg = root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.75F))
            .mirror(false)
            .texOffs(16, 0)
            .mirror()
            .addBox(-2.0F, 10.0F, -4.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.45F))
            .mirror(false)
            .texOffs(28, 0)
            .addBox(-1.7F, 11.1F, -5.5F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.22F))
            .texOffs(28, 0)
            .addBox(0.7F, 11.1F, -5.5F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.22F))
            .texOffs(34, 0)
            .addBox(-3.3F, 11.3F, -1.6F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F))
            .texOffs(34, 0)
            .addBox(2.3F, 11.3F, -1.6F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F))
            .texOffs(34, 0)
            .addBox(-3.3F, 11.3F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F))
            .texOffs(34, 0)
            .addBox(2.3F, 11.3F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.15F)),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition glacier_goggles() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -5.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F))
            .texOffs(32, 0)
            .addBox(-4.0F, -5.5F, -5.25F, 8.0F, 3.0F, 1.0F, new CubeDeformation(0.12F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition oxygen_mask() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -5.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F))
            .texOffs(32, 0)
            .addBox(-4.0F, -5.5F, -5.25F, 8.0F, 3.0F, 1.0F, new CubeDeformation(0.12F))
            .texOffs(0, 10)
            .addBox(-4.0F, -2.6F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.3F))
            .texOffs(32, 10)
            .addBox(-2.0F, -2.9F, -5.7F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(44, 10)
            .addBox(-1.0F, -2.4F, -6.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(50, 10)
            .addBox(-3.1F, -2.0F, -5.3F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(50, 10)
            .mirror()
            .addBox(2.1F, -2.0F, -5.3F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(54, 10)
            .addBox(-0.5F, 0.0F, -5.3F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(58, 10)
            .addBox(-0.5F, 1.6F, -3.95F, 1.0F, 5.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(0, 19)
            .addBox(-5.3F, 5.7F, -3.95F, 5.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(12, 19)
            .addBox(-5.3F, 5.7F, -3.2F, 1.0F, 1.0F, 7.0F, new CubeDeformation(-0.1F))
            .texOffs(28, 19)
            .addBox(-5.0F, 5.7F, 3.4F, 3.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(36, 19)
            .addBox(-2.0F, 0.0F, 3.15F, 4.0F, 9.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(50, 19)
            .addBox(-1.5F, -1.0F, 3.65F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(60, 19)
            .addBox(-0.5F, -2.0F, 4.15F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 31)
            .addBox(-1.5F, 9.0F, 3.65F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(10, 31)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(1.12F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition climbing_helmet() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -5.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F))
            .texOffs(32, 0)
            .addBox(-4.0F, -5.5F, -5.25F, 8.0F, 3.0F, 1.0F, new CubeDeformation(0.12F))
            .texOffs(0, 10)
            .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 3.0F, 8.0F, new CubeDeformation(0.8F))
            .texOffs(32, 10)
            .addBox(-1.5F, -7.6F, -5.6F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition expedition_helmet() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -5.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F))
            .texOffs(32, 0)
            .addBox(-4.0F, -5.5F, -5.25F, 8.0F, 3.0F, 1.0F, new CubeDeformation(0.12F))
            .texOffs(0, 10)
            .addBox(-4.0F, -2.6F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.3F))
            .texOffs(32, 10)
            .addBox(-2.0F, -2.9F, -5.7F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(44, 10)
            .addBox(-1.0F, -2.4F, -6.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(50, 10)
            .addBox(-3.1F, -2.0F, -5.3F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(50, 10)
            .mirror()
            .addBox(2.1F, -2.0F, -5.3F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(54, 10)
            .addBox(-0.5F, 0.0F, -5.3F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(0, 47)
            .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 3.0F, 8.0F, new CubeDeformation(0.8F))
            .texOffs(32, 47)
            .addBox(-1.5F, -7.6F, -5.6F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(58, 10)
            .addBox(-0.5F, 1.6F, -3.95F, 1.0F, 5.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(0, 19)
            .addBox(-5.3F, 5.7F, -3.95F, 5.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(12, 19)
            .addBox(-5.3F, 5.7F, -3.2F, 1.0F, 1.0F, 7.0F, new CubeDeformation(-0.1F))
            .texOffs(28, 19)
            .addBox(-5.0F, 5.7F, 3.4F, 3.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
            .texOffs(36, 19)
            .addBox(-2.0F, 0.0F, 3.15F, 4.0F, 9.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(50, 19)
            .addBox(-1.5F, -1.0F, 3.65F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(60, 19)
            .addBox(-0.5F, -2.0F, 4.15F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 31)
            .addBox(-1.5F, 9.0F, 3.65F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(10, 31)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(1.12F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 128);
   }
}
