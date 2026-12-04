package com.anankor.mod.ability.client;

import com.anankor.mod.anankor;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Handcrafted chunky voxel model for the Fireball projectile.
 */
@OnlyIn(Dist.CLIENT)
public class FireballModel extends EntityModel<FireballRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(anankor.MODID, "fireball"), "main");

    private final ModelPart core;
    private final ModelPart shell;

    public FireballModel(ModelPart root) {
        super(root);
        this.core = root.getChild("core");
        this.shell = root.getChild("shell");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild(
                "core",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F),
                PartPose.ZERO
        );

        root.addOrReplaceChild(
                "shell",
                CubeListBuilder.create()
                        .texOffs(24, 0)
                        .addBox(-4.0F, -2.5F, -2.5F, 8.0F, 5.0F, 5.0F)
                        .texOffs(0, 12)
                        .addBox(-2.5F, -4.0F, -2.5F, 5.0F, 8.0F, 5.0F)
                        .texOffs(20, 12)
                        .addBox(-2.5F, -2.5F, -4.0F, 5.0F, 5.0F, 8.0F),
                PartPose.ZERO
        );

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(FireballRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        this.core.yRot = t * 0.16F;
        this.core.xRot = t * 0.11F;
        this.shell.yRot = -t * 0.24F;
        this.shell.xRot = t * 0.18F;
        this.shell.zRot = t * 0.13F;
    }
}
