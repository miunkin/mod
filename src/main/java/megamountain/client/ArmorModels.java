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
      root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(1.0F))
            .texOffs(0, 16).addBox(-4.0F, 1.0F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(1.25F))
            .texOffs(0, 16).addBox(-4.0F, 4.0F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(1.25F))
            .texOffs(0, 16).addBox(-4.0F, 7.0F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(1.25F))
            .texOffs(0, 16).addBox(-4.0F, 10.0F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(1.25F))
            .texOffs(0, 22).addBox(-4.5F, -1.5F, -2.5F, 9.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(0, 29).addBox(-3.5F, -2.0F, 2.8F, 7.0F, 4.0F, 2.0F, new CubeDeformation(0.4F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create()
            .texOffs(40, 0).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.9F))
            .texOffs(40, 16).addBox(-3.0F, -1.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.15F))
            .texOffs(40, 16).addBox(-3.0F, 2.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.15F))
            .texOffs(40, 16).addBox(-3.0F, 5.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.15F))
            .texOffs(40, 22).addBox(-3.0F, 8.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.0F)),
         PartPose.offset(-5.0F, 2.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create()
            .texOffs(40, 0).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.9F)).mirror(false)
            .texOffs(40, 16).mirror().addBox(-1.0F, -1.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.15F)).mirror(false)
            .texOffs(40, 16).mirror().addBox(-1.0F, 2.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.15F)).mirror(false)
            .texOffs(40, 16).mirror().addBox(-1.0F, 5.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.15F)).mirror(false)
            .texOffs(40, 22).mirror().addBox(-1.0F, 8.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(1.0F)).mirror(false),
         PartPose.offset(5.0F, 2.0F, 0.0F)
      );
      root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition down_trousers() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, 7.0F, -2.0F, 8.0F, 5.0F, 4.0F, new CubeDeformation(0.65F))
            .texOffs(0, 9).addBox(-4.0F, 7.0F, -2.0F, 8.0F, 1.0F, 4.0F, new CubeDeformation(0.8F))
            .texOffs(0, 14).addBox(-1.0F, 7.0F, -3.4F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(40, 0).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.6F))
            .texOffs(40, 16).addBox(-2.0F, 1.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.85F))
            .texOffs(40, 16).addBox(-2.0F, 7.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.85F))
            .texOffs(40, 22).addBox(-2.0F, 4.0F, -3.3F, 4.0F, 3.0F, 1.0F, new CubeDeformation(0.1F))
            .texOffs(40, 26).addBox(-2.0F, 10.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.8F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(40, 0).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.6F)).mirror(false)
            .texOffs(40, 16).mirror().addBox(-2.0F, 1.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.85F)).mirror(false)
            .texOffs(40, 16).mirror().addBox(-2.0F, 7.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.85F)).mirror(false)
            .texOffs(40, 22).mirror().addBox(-2.0F, 4.0F, -3.3F, 4.0F, 3.0F, 1.0F, new CubeDeformation(0.1F)).mirror(false)
            .texOffs(40, 26).mirror().addBox(-2.0F, 10.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.8F)).mirror(false),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition crampon_boots() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-2.0F, 5.0F, -2.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.9F))
            .texOffs(0, 11).addBox(-2.0F, 11.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.7F))
            .texOffs(0, 16).addBox(-2.0F, 9.0F, -5.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.3F))
            .texOffs(0, 22).addBox(-2.0F, 5.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(1.15F))
            .texOffs(0, 27).addBox(-1.0F, 7.0F, -3.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(20, 0).addBox(-2.0F, 12.6F, -3.0F, 4.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(20, 7).addBox(-1.5F, 13.6F, -2.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(20, 7).addBox(0.5F, 13.6F, -2.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(20, 7).addBox(-1.5F, 13.6F, 1.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(20, 7).addBox(0.5F, 13.6F, 1.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(20, 9).addBox(-3.3F, 12.2F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(40, 0).addBox(-2.0F, 10.0F, -5.0F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.45F))
            .texOffs(40, 4).addBox(-2.0F, 10.0F, 0.0F, 4.0F, 1.0F, 2.0F, new CubeDeformation(0.95F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(0, 0).mirror().addBox(-2.0F, 5.0F, -2.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.9F)).mirror(false)
            .texOffs(0, 11).mirror().addBox(-2.0F, 11.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.7F)).mirror(false)
            .texOffs(0, 16).mirror().addBox(-2.0F, 9.0F, -5.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.3F)).mirror(false)
            .texOffs(0, 22).mirror().addBox(-2.0F, 5.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(1.15F)).mirror(false)
            .texOffs(0, 27).mirror().addBox(-1.0F, 7.0F, -3.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(20, 0).mirror().addBox(-2.0F, 12.6F, -3.0F, 4.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(20, 7).mirror().addBox(-1.5F, 13.6F, -2.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(20, 7).mirror().addBox(0.5F, 13.6F, -2.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(20, 7).mirror().addBox(-1.5F, 13.6F, 1.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(20, 7).mirror().addBox(0.5F, 13.6F, 1.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(20, 9).mirror().addBox(1.2999999999999998F, 12.2F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false)
            .texOffs(40, 0).mirror().addBox(-2.0F, 10.0F, -5.0F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.45F)).mirror(false)
            .texOffs(40, 4).mirror().addBox(-2.0F, 10.0F, 0.0F, 4.0F, 1.0F, 2.0F, new CubeDeformation(0.95F)).mirror(false),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition glacier_goggles() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -5.5F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.55F))
            .texOffs(0, 10).addBox(-4.0F, -5.5F, -5.0F, 4.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 10).addBox(0.0F, -5.5F, -5.0F, 4.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(12, 10).addBox(-3.5F, -5.0F, -5.4F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(12, 10).addBox(0.5F, -5.0F, -5.4F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 14).addBox(-0.5F, -5.2F, -5.1F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition oxygen_mask() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -6.0F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.55F))
            .texOffs(0, 0).addBox(-4.0F, -2.0F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.55F))
            .texOffs(0, 9).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 3.0F, 1.0F, new CubeDeformation(0.35F))
            .texOffs(0, 13).addBox(-1.0F, -2.0F, -6.2F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.1F))
            .texOffs(0, 16).addBox(-4.1F, -2.0F, -5.2F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.1F))
            .texOffs(0, 16).addBox(3.1F, -2.0F, -5.2F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.1F))
            .texOffs(0, 18).addBox(-4.7F, -3.0F, -4.5F, 1.0F, 1.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 28).addBox(-2.0F, 2.0F, 3.4F, 4.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(0, 39).addBox(-2.0F, 3.5F, 3.4F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(0, 39).addBox(-2.0F, 7.5F, 3.4F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(0, 43).addBox(-1.0F, 1.0F, 3.9F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 46).addBox(-4.7F, -3.0F, 3.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 52).addBox(-4.7F, 1.0F, 4.4F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition climbing_helmet() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 4.0F, 8.0F, new CubeDeformation(0.6F))
            .texOffs(0, 12).addBox(-4.0F, -4.0F, 1.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.55F))
            .texOffs(0, 18).addBox(-4.0F, -5.0F, -5.0F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.45F))
            .texOffs(0, 20).addBox(-2.5F, -9.5F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(0, 20).addBox(-0.5F, -9.5F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(0, 20).addBox(1.5F, -9.5F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(0, 27).addBox(-1.5F, -7.5F, -5.5F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.1F))
            .texOffs(0, 30).addBox(-4.0F, -6.5F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.65F))
            .texOffs(0, 39).addBox(-4.9F, -3.5F, -1.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 39).addBox(3.9F, -3.5F, -1.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition expedition_helmet() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.8F))
            .texOffs(0, 16).addBox(-4.0F, -5.0F, -5.6F, 8.0F, 3.0F, 1.0F, new CubeDeformation(0.3F))
            .texOffs(0, 20).addBox(-3.0F, -3.0F, -6.4F, 6.0F, 3.0F, 2.0F, new CubeDeformation(0.2F))
            .texOffs(0, 25).addBox(-1.5F, -1.5F, -7.3F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 28).addBox(-2.0F, -8.0F, -5.9F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 32).addBox(-1.0F, -10.0F, -4.0F, 2.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(0, 41).addBox(-5.6F, -5.5F, -1.5F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(0, 41).mirror().addBox(4.6F, -5.5F, -1.5F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 47).addBox(-3.5F, 1.0F, 3.2F, 7.0F, 9.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 57).addBox(-3.5F, 1.5F, 4.2F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(0, 57).addBox(0.5F, 1.5F, 4.2F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(0, 68).addBox(-2.0F, 0.5F, 4.8F, 4.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 71).addBox(-0.5F, -3.0F, 5.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 128);
   }
}
