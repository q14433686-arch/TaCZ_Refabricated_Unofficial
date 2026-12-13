package com.tacz.guns.mixin.client;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;
import java.util.function.Function;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.oit.OitStage;

@Mixin(RenderSetup.class)
public interface ThermalRenderSetupAccessor {
    @Accessor("pipelineProvider") Function<OitStage, RenderPipeline> tacz$pipelineProvider();
    @Accessor("textures") Map<String, ?> tacz$thermalTextures();
}
