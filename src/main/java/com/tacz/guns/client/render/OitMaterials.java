package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.tacz.guns.client.render.scope.ScopeBodyRenderTypes;
import com.tacz.guns.client.render.scope.ScopePipelinePrewarm;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.resources.Identifier;

/**
 * OIT ("Improved Transparency") pipeline sets for TaCZ's own blended entity-format materials.
 *
 * <h2>Why every blended world material needs one</h2>
 * With the 26.3 transparency option on, {@code SubmitNodeCollection} routes <b>every</b> submit whose
 * {@code RenderType#hasBlending()} is true (translucent models, custom geometry, ...) into the single
 * {@code oitTranslucent} phase of the level storage. {@code LevelRenderer#executeOit} then draws that phase
 * three times (depth bounds / transmittance / accumulate) through
 * {@code PreparedRenderType#drawFromBufferOit}, which throws
 * {@code IllegalStateException: Render type X does not have OIT pipelines set up} when the render setup
 * has no {@link OitPipelineSet}. The hand/screen storage never enables OIT, so viewmodel-only materials
 * were never affected; world submits (muzzle surface light, third-person flashes, world Snowstorm
 * particles, detached local muzzle effects) were.
 *
 * <h2>Recipe</h2>
 * Mirrors vanilla 26.3 {@code RenderPipelines.OIT_ENTITY_SNIPPET} / {@code OIT_ENERGY_SWIRL}:
 * <ul>
 *   <li>The base snippet must <b>not</b> declare a colour target. {@code RenderPipeline.Builder#withSnippet}
 *       keeps the <i>first</i> colour target it sees, so a base target would override the OIT stage's
 *       float render-target formats.</li>
 *   <li>{@code ALPHA_CUTOUT} is declared exactly once (Guava's ImmutableMap rejects duplicate defines),
 *       which is why the vanilla OIT entity snippet (it already bakes 0.1) is not reused.</li>
 *   <li>Overlay/lightmap samplers are only added to the accumulate stage: the alpha-only stages compile
 *       the vertex shader without {@code Sampler1}/{@code Sampler2}.</li>
 *   <li>Additive materials define {@code OIT_ADDITIVE}: they add {@code rgb * a} during accumulation and
 *       contribute nothing to transmittance - the OIT equivalent of {@code SRC_ALPHA, ONE}.</li>
 * </ul>
 * Both {@code minecraft:core/entity} and {@code tacz:core/scope_body} implement the OIT defines.
 */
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
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.FOG)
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
    public static OitPipelineSet build(String name, RenderPipeline.Builder base, boolean overlay, boolean lightmap) {
        OitPipelineSet set = OitPipelineSet.builder("tacz_" + name, base)
                .withAccumulateModifier(accumulate -> {
                    if (overlay) accumulate.withBindGroupLayout(BindGroupLayouts.SAMPLER1);
                    if (lightmap) accumulate.withBindGroupLayout(BindGroupLayouts.SAMPLER2);
                })
                .build();
        ScopePipelinePrewarm.touch(set.depthBoundsPipeline());
        ScopePipelinePrewarm.touch(set.transmittancePipeline());
        ScopePipelinePrewarm.touch(set.accumulatePipeline());
        return set;
    }

    /** Convenience for additive (glow) materials. */
    public static RenderPipeline.Builder additive(RenderPipeline.Builder base) {
        return base.withShaderDefine("OIT_ADDITIVE");
    }
}
