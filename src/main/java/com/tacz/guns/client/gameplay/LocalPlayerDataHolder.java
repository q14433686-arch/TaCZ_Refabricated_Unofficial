package com.tacz.guns.client.gameplay;

import com.tacz.guns.util.time.GunTime;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.util.TaczThreads;
import net.minecraft.client.player.LocalPlayer;

import javax.annotation.Nullable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.function.Predicate;

public class LocalPlayerDataHolder {
    /**
     * 枪械操作的定时任务池（拔枪音效延时、连发节拍）。
     *
     * <p><b>必须是 daemon 池</b>：这里面跑的是 {@code scheduleWithFixedDelay} 的连发任务，
     * 而且全仓没有任何 {@code shutdown()} 调用。原先用的是无参重载，
     * 也就是 {@code Executors.defaultThreadFactory()} —— 它<b>无条件</b>
     * {@code setDaemon(false)}，于是这两个线程会一直卡住 JVM 退出，
     * 15 秒后 {@code ClientShutdownWatchdog} 发一份崩溃报告。
     * 详见 {@link com.tacz.guns.util.TaczThreads}。
     */
    public static final ScheduledExecutorService SCHEDULED_EXECUTOR_SERVICE =
            Executors.newScheduledThreadPool(2, TaczThreads.daemonFactory("tacz-gun-scheduler"));
    public long clientBaseTimestamp = -1L;
    /**
     * 上一个 tick 的瞄准进度，用于插值，范围 0 ~ 1
     */
    public static float oldAimingProgress = 0;
    /**
     * 点击按钮的时间戳，防止客户端点击按钮后误触开火
     */
    public static long clientClickButtonTimestamp = -1L;
    /**
     * 玩家对象
     */
    private final LocalPlayer player;
    /**
     * 与射击有关的几个变量
     */
    public volatile long clientShootTimestamp = -1L;
    public volatile long clientLastShootTimestamp = -1L;
    public volatile boolean isShootRecorded = true;
    public float chargeProgress = 0f;
    public boolean isCharging = false;
    /**
     * 这个状态锁表示：任意时刻，正在进行的枪械操作只能为一个。
     * 主要用于防止客户端操作表现效果重复执行。
     */
    public volatile boolean clientStateLock = false;
    /**
     * 用于标记 bolt 是否已经执行完成，防止因为客户端、服务端异步产生的数据不同步而造成的重复 bolt
     */
    public boolean isBolting = false;
    // Bridge the interval between local reload acceptance and the server's synced state.
    public boolean clientReloadStarting;
    public boolean autoReloadSuppressed;
    private net.minecraft.world.item.ItemStack cachedAmmoGun;
    private long cachedAmmoAt = -1;
    private int cachedAmmo;

    int getCachedAmmoCount(net.minecraft.world.item.ItemStack stack, com.tacz.guns.api.item.IGun gun) {
        if (stack != cachedAmmoGun || !GunTime.isWithin(cachedAmmoAt, 50)) {
            cachedAmmo = ClientAmmoCount.get(player, stack, gun);
            cachedAmmoGun = stack;
            cachedAmmoAt = GunTime.nowMillis();
        }
        return cachedAmmo;
    }
    public final ShotEnvelope hudShotEnvelope = new ShotEnvelope();
    final ClientActionTasks shots = new ClientActionTasks();
    /** Last client-side shot effect time on the gameplay clock, for cross-group spacing. */
    long lastClientShotEffectTime = -1L;
    final ClientActionTasks draws = new ClientActionTasks();
    public boolean hasPendingShoot() { return shots.pending(); }
    public void pollPendingShot() {
        // 每组第一发后 isShootRecorded 即恢复 true，后续几发仍需每帧轮询推进。
        shots.pollSingleShot();
    }
    public void cancelPendingActions() {
        hudShotEnvelope.clear();
        cachedAmmoGun = null;
        shots.cancelAll();
        draws.cancelAll();
        drawFuture = null;
        isShootRecorded = true;
    }
    private static final Predicate<IGunOperator> TIMED_LOCK = operator -> false;

    public void lockState() { lockState(TIMED_LOCK); }
    public boolean isTimedStateLocked() { return clientStateLock && lockedCondition == TIMED_LOCK; }
    /**
     * 瞄准的进度，范围 0 ~ 1
     */
    public float clientAimingProgress = 0;
    /**
     * 瞄准时间戳，单位 ms
     */
    public long clientAimingTimestamp = -1L;
    public boolean clientIsAiming = false;
    /**
     * 切枪时间戳，在切枪开始时更新，单位 ms。
     * 在客户端仅用于计算收枪动画的时长和过渡时长。
     */
    public long clientDrawTimestamp = -1L;
    /**
     * 异步切枪
     */
    @Nullable
    public ScheduledFuture<?> drawFuture = null;
    /**
     * 用于等待上锁的服务端响应
     */
    @Nullable
    public Predicate<IGunOperator> lockedCondition = null;
    /**
     * 计算上锁响应时间，不允许超过最大响应时间，避免死锁
     */
    public long lockTimestamp = -1;

    public LocalPlayerDataHolder(LocalPlayer player) {
        this.player = player;
    }

    /**
     * 锁上状态锁
     */
    public void lockState(@Nullable Predicate<IGunOperator> lockedCondition) {
        clientStateLock = true;
        lockTimestamp = GunTime.nowMillis();
        this.lockedCondition = lockedCondition;
    }

    /**
     * 此方法每 tick 执行一次，判断是否应当释放状态锁。
     */
    public void tickStateLock() {
        IGunOperator gunOperator = IGunOperator.fromLivingEntity(player);
        ReloadState reloadState = gunOperator.getSynReloadState();
        // 如果还没完成上锁，则不能释放状态锁
        // 上锁允许的最大响应时间，毫秒
        long maxLockTime = 250;
        long lockTime = GunTime.nowMillis() - lockTimestamp;
        if (lockTime < maxLockTime && lockedCondition != null && !lockedCondition.test(gunOperator)) {
            return;
        }
        lockedCondition = null;
        clientReloadStarting = false;
        if (reloadState.getStateType().isReloading()) {
            return;
        }
        long shootCoolDown = gunOperator.getSynShootCoolDown();
        if (shootCoolDown > 0) {
            return;
        }
        if (gunOperator.getSynDrawCoolDown() > 0) {
            return;
        }
        if (gunOperator.getSynIsBolting()) {
            return;
        }
        if (gunOperator.getSynMeleeCoolDown() > 0) {
            return;
        }
        // 释放状态锁
        clientStateLock = false;
    }

    /**
     * 重生后各种参数的重置
     */
    public void reset() {
        cancelPendingActions();
        autoReloadSuppressed = false;
        lockedCondition = null;
        // 重置客户端的 shoot 时间戳
        isShootRecorded = true;
        clientShootTimestamp = -1;
        chargeProgress = 0f;
        isCharging = false;
        // 重置客户端瞄准状态
        clientIsAiming = false;
        clientAimingProgress = 0;
        oldAimingProgress = 0;
        // 重置拉栓状态
        isBolting = false;
        clientReloadStarting = false;
        // 打开状态锁
        clientStateLock = false;
    }
}
