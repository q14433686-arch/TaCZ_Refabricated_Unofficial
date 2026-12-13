package com.tacz.guns.mixin.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.tacz.guns.GunMod;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Set;

/**
 * Safety net for TaCZ-owned render types under 26.4 Improved Transparency (OIT).
 *
 * <p>The real fix lives in {@code OitMaterials} and its callers: every blended TaCZ material that can be
 * submitted to the level storage now supplies a pipeline for each stage. This guard only covers a TaCZ type
 * that was missed: instead of vanilla's {@code IllegalStateException("Render type X does not have OIT
 * pipelines set up")} taking the whole client down (2026-12 crash report: {@code tacz_muzzle_surface}),
 * the draw is <b>skipped</b> (that geometry is simply not visible in that frame) and the type name is
 * logged once so it can be given a proper set.
 *
 * <p>Scope is deliberately limited to names starting with {@code tacz_}. Other mods' and vanilla types
 * keep vanilla's fail-fast behaviour.
 */
@Mixin(PreparedRenderType.class)
public abstract class PreparedRenderTypeOitGuardMixin {
    @Unique
    private static final Set<String> TACZ$REPORTED = new HashSet<>();

    @Inject(method = "drawFromBufferOit", at = @At("HEAD"), cancellable = true)
    private void tacz$skipTaczTypeWithoutOit(StagedVertexBuffer.ExecuteInfo info, OitStage stage,
                                             RenderPass renderPass, CallbackInfo ci) {
        PreparedRenderType self = (PreparedRenderType) (Object) this;
        if (!self.name().startsWith("tacz_") || self.pipelineProvider().apply(stage) != null) return;
        ci.cancel();
        if (TACZ$REPORTED.add(self.name())) {
            GunMod.LOGGER.warn("[TACZ OIT] Render type {} has no OIT pipelines; its geometry is skipped while "
                    + "Improved Transparency is enabled instead of crashing. Please report this.", self.name());
        }
    }
}
