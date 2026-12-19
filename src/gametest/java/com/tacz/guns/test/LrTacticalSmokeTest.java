package com.tacz.guns.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** 独立 client gametest 入口：26.4 侧由 PackClientSmoke 统一调度，1.21.11 基础设施按单个入口运行。 */
public final class LrTacticalSmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            LrTacticalSmoke.run(context, world);
        }
    }
}
