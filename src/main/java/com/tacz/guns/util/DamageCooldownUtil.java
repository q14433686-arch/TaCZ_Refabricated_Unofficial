package com.tacz.guns.util;

import net.minecraft.world.entity.Entity;

/**
 * 清除「受击无敌间隔」，让同一 tick 内的多段伤害都能落实。
 * 26.2 的生物伤害闸门仍是 {@code Entity#invulnerableTime}，直接清零即可（与 26.2 既有代码一致）。
 */
public final class DamageCooldownUtil {
    private DamageCooldownUtil() {
    }

    public static void clear(Entity entity) {
        if (entity != null) {
            entity.invulnerableTime = 0;
        }
    }
}
