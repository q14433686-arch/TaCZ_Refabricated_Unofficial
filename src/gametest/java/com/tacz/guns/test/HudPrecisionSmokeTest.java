package com.tacz.guns.test;

import com.tacz.guns.client.input.ViewTuningKey;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class HudPrecisionSmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            HudPrecisionSmoke.run(context, world, ViewTuningKey.KEY, 2);
        }
    }
}
