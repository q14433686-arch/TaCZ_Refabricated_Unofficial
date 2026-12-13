package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.tacz.guns.client.render.scope.ScopeBodyRenderTypes;
import com.tacz.guns.client.render.scope.ScopePipelinePrewarm;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.resources.Identifier;

/** Shared 26.4 entity layouts and per-stage transparency pipelines. */
public final class OitMaterials {
    private static final Identifier ENTITY_SHADER = Identifier.parse("minecraft:core/entity");
    private static final Identifier SCOPE_BODY_SHADER = Identifier.parse("tacz:core/scope_body");

    private OitMaterials() {}

    /**
     * Entity-format OIT base snippet.
     *
     * @param clipped      use {@code tacz:core/scope_body} with {@code SCOPE_MASK} and the mask sampler layout
     *                     (the mask is sampled before the alpha-only branch, so every stage needs it)
     * @param alphaCutout  same threshold as the material's regular pipeline
     */
    public static RenderPipeline.Builder entityBase(boolean clipped, float alphaCutout) {
        Identifier shader = clipped ? SCOPE_BODY_SHADER : ENTITY_SHADER;
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withBindGroupLayout(BindGroupLayouts.LIGHTING)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                .withVertexShader(shader).withFragmentShader(shader)
                .withVertexBinding(0, DefaultVertexFormat.ENTITY)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                .withShaderDefine("ALPHA_CUTOUT", alphaCutout)
                .withCull(false);
        if (clipped) {
            builder.withShaderDefine("SCOPE_MASK").withBindGroupLayout(ScopeBodyRenderTypes.maskSamplerLayout());
        }
        return builder;
    }

    /**
     * Builds the three stage pipelines and queues them for compilation outside the OIT render pass.
     *
     * @param name     unique suffix; vanilla prefixes it with {@code pipeline/oit_<stage>_}
     * @param overlay  the shader samples the overlay texture (i.e. {@code NO_OVERLAY} is not defined)
     * @param lightmap the shader samples the lightmap (i.e. {@code EMISSIVE} is not defined)
     */
    public static Stages build(String name, RenderPipeline.Builder base, boolean overlay, boolean lightmap) {
        var snippet = base.buildSnippet();
        var pipelines = new java.util.EnumMap<OitStage, RenderPipeline>(OitStage.class);
        for (var stage : OitStage.values()) {
            var stageSnippet = switch (stage) {
                case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
            };
            var builder = RenderPipeline.builder(snippet, stageSnippet).withLocation(Identifier.parse(
                    "tacz:pipeline/oit_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_" + name));
            if (stage == OitStage.ACCUMULATE) {
                if (overlay) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER1);
                if (lightmap) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER2);
            }
            var pipeline = builder.build();
            ScopePipelinePrewarm.touch(pipeline, stage.subpass());
            pipelines.put(stage, pipeline);
        }
        return new Stages(pipelines);
    }

    public record Stages(java.util.Map<OitStage, RenderPipeline> pipelines) {}

    public static RenderSetup.RenderSetupBuilder setup(RenderPipeline regular, Stages oit) {
        // Vanilla requests the regular pipeline with a null stage.
        return oit == null ? RenderSetup.nonOitBuilder(regular)
                : RenderSetup.builder(stage -> stage == null ? regular : oit.pipelines().get(stage));
    }

    // Unlike 26.3's ENTITY_SNIPPET, MATRICES_FOG_SNIPPET provides no depth state.
    // Regular entity draws must occlude one another even when the lens mask is active.
    // OIT stages use entityBase above; final screen overlays override this state explicitly.
    public static final RenderPipeline.Snippet ENTITY = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withBindGroupLayout(BindGroupLayouts.LIGHTING).withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER2).withVertexShader(ENTITY_SHADER).withFragmentShader(ENTITY_SHADER)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY).withPrimitiveTopology(PrimitiveTopology.QUADS).buildSnippet();

    /** Convenience for additive (glow) materials. */
    public static RenderPipeline.Builder additive(RenderPipeline.Builder base) {
        return base.withShaderDefine("OIT_ADDITIVE");
    }
}
