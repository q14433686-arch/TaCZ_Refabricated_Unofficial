package me.xjqsh.lrtactical.init;

import me.xjqsh.lrtactical.EquipmentMod;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.index.ICustomItemIndex;
import me.xjqsh.lrtactical.resource.CommonAssetsManager;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * 创造模式标签页 —— 与上游 0.4.4 一致的三页：投掷物 / 消耗品 / 近战武器。
 *
 * <h2>为什么需要它</h2>
 * 26.x 的物品<b>不会自动出现在任何标签页里</b>，不显式加入就只能 {@code /give}。
 *
 * <h2>填充策略（照上游 {@code ModItems#fillItems}）</h2>
 * 遍历数据包中的 index（{@code index/<kind>/*.json}），按 {@link #CREATIVE_ITEM_ORDER} 排序：
 * 先 {@code lrtactical} 命名空间，再按命名空间、{@code sort}、路径。
 *
 * <h2>内置内容的兜底栈</h2>
 * index 走服务端数据包通道，而创造栏内容可能在索引同步到客户端之前就被构建并缓存
 * （此前用测试物品时实测过「第一次打开是空页」）。因此对<b>本 jar 自带</b>的 LRTactical 条目
 * 先按已知 id 直接生成栈；索引到位后该 id 由下方的数据驱动列表接手，不会重复。
 *
 * <p>兜底只在对应的 index 文件<b>确实打包在 jar 里</b>时生效（{@link #bundled}）：
 * 美术资源按 {@code LICENSES/LRTactical-Assets.NOTICE.md} 的流程移除后，
 * 这些 index 也随隔离目录一起消失，标签页里不会留下指向不存在内容的空壳。
 */
public final class ModCreativeTabs {
    /** 上游 {@code ModItems#CREATIVE_ITEM_ORDER} 的原样移植。 */
    private static final Comparator<ICustomItemIndex> CREATIVE_ITEM_ORDER = Comparator
            .comparingInt((ICustomItemIndex index) -> EquipmentMod.MOD_ID.equals(index.getId().getNamespace()) ? 0 : 1)
            .thenComparing(index -> index.getId().getNamespace())
            .thenComparingInt(ICustomItemIndex::getSort)
            .thenComparing(index -> index.getId().getPath());

    /** 按各自 index 的 {@code sort} 排好的内置条目（上游 cd7a39c）。 */
    private static final List<String> BUILTIN_THROWABLES =
            List.of("m67", "c4", "flash_grenade", "molotov", "rgn", "smoke_grenade");
    private static final List<String> BUILTIN_CONSUMABLES =
            List.of("blood_pack", "ai2", "amoxycillin", "carfak", "cms", "condensed_milk",
                    "goldenstar", "ibuprofen", "surv12", "vaseline");
    private static final List<String> BUILTIN_MELEE =
            List.of("karambit", "baseball_bat", "dagger");

    public static final CreativeModeTab THROWABLE_TAB = register("throwable",
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("item_group.lrtactical.throwable"))
                    .icon(() -> icon(ModItems.THROWABLE, "m67",
                            (stack, id) -> ModItems.THROWABLE.setId(stack, id)))
                    .displayItems((parameters, output) -> {
                        addBuiltin(output, "throwable", BUILTIN_THROWABLES, ModItems.THROWABLE,
                                (stack, id) -> ModItems.THROWABLE.setId(stack, id),
                                id -> CommonAssetsManager.get().getThrowableIndex(id) != null);
                        fill(LrTacticalAPI.getThrowableIndexes(), output);
                        output.accept(ModItems.DETONATOR);
                    })
                    .build());

    public static final CreativeModeTab CONSUMABLE_TAB = register("consumable",
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("item_group.lrtactical.consumable"))
                    .icon(() -> icon(ModItems.CONSUMABLE, "blood_pack",
                            (stack, id) -> ModItems.CONSUMABLE.setId(stack, id)))
                    .displayItems((parameters, output) -> {
                        addBuiltin(output, "consumable", BUILTIN_CONSUMABLES, ModItems.CONSUMABLE,
                                (stack, id) -> ModItems.CONSUMABLE.setId(stack, id),
                                id -> CommonAssetsManager.get().getConsumableIndex(id) != null);
                        fill(LrTacticalAPI.getConsumableIndexes(), output);
                    })
                    .build());

    public static final CreativeModeTab MELEE_TAB = register("melee",
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("item_group.lrtactical.melee"))
                    .icon(() -> icon(ModItems.MELEE, "karambit",
                            (stack, id) -> ModItems.MELEE.setId(stack, id)))
                    .displayItems((parameters, output) -> {
                        addBuiltin(output, "melee", BUILTIN_MELEE, ModItems.MELEE,
                                (stack, id) -> ModItems.MELEE.setId(stack, id),
                                id -> CommonAssetsManager.get().getMeleeIndex(id) != null);
                        fill(LrTacticalAPI.getMeleeIndexes(), output);
                        output.accept(ModItems.FLASH_SHIELD);
                    })
                    .build());

    private ModCreativeTabs() {
    }

    public static void init() {
        // 触发静态初始化，完成注册
    }

    private static void fill(Collection<? extends ICustomItemIndex> indexes, CreativeModeTab.Output output) {
        indexes.stream().sorted(CREATIVE_ITEM_ORDER).map(ICustomItemIndex::createItemStack).forEach(output::accept);
    }

    private static ItemStack icon(Item item, String path, BiConsumer<ItemStack, Identifier> setId) {
        ItemStack stack = new ItemStack(item);
        setId.accept(stack, id(path));
        return stack;
    }

    private static void addBuiltin(CreativeModeTab.Output output, String kind, List<String> paths, Item item,
                                   BiConsumer<ItemStack, Identifier> setId, Predicate<Identifier> loaded) {
        for (String path : paths) {
            Identifier id = id(path);
            if (loaded.test(id) || !bundled(kind, path)) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            setId.accept(stack, id);
            stack.set(DataComponents.ITEM_NAME, Component.translatable("item." + id.getNamespace() + "." + id.getPath()));
            output.accept(stack);
        }
    }

    /** 该条目的 index 是否随本 jar 打包（见类注释「内置内容的兜底栈」）。 */
    private static boolean bundled(String kind, String path) {
        return ModCreativeTabs.class.getResource("/data/" + EquipmentMod.MOD_ID + "/index/" + kind + "/" + path + ".json") != null;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, path);
    }

    private static CreativeModeTab register(String name, CreativeModeTab tab) {
        return Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
                Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, name), tab);
    }
}
