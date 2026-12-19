package com.tacz.guns.client.gui;

import com.tacz.guns.util.time.GunTime;
import cn.sh1rocu.tacz.mixin.accessor.ScreenAccessor;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.tacz.guns.GunMod;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gui.components.FlatColorButton;
import com.tacz.guns.client.gui.components.GunPackList;
import com.tacz.guns.client.gui.components.TaczImageButton;
import com.tacz.guns.client.gui.components.smith.ResultButton;
import com.tacz.guns.client.gui.components.smith.TypeButton;
import com.tacz.guns.client.gui.preview.GunPreviewRenderState;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.resource.network.CommonNetworkCache;
import com.tacz.guns.resource.pojo.data.recipe.TableRecipe;
import com.tacz.guns.client.resource.pojo.PackInfo;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.config.sync.SyncConfig;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.init.ModRecipe;
import com.tacz.guns.inventory.GunSmithTableMenu;
import com.tacz.guns.network.message.ClientMessageCraft;
import com.tacz.guns.resource.filter.RecipeFilter;
import com.tacz.guns.resource.pojo.data.block.TabConfig;
import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.ints.Int2IntArrayMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3x2fStack;

import javax.annotation.Nullable;
import java.util.*;

public class GunSmithTableScreen extends AbstractContainerScreen<GunSmithTableMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "textures/gui/gun_smith_table.png");
    private static final Identifier SIDE = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "textures/gui/gun_smith_table_side.png");

    private final LinkedHashMap<Identifier, TabConfig> recipeKeys = Maps.newLinkedHashMap();
    private final Map<Identifier, List<Identifier>> recipes = Maps.newLinkedHashMap();

    private int typePage;
    private Identifier selectedType = null;
    private List<Identifier> selectedRecipeList = new ArrayList<>();

    private int indexPage;
    private @Nullable GunSmithTableRecipe selectedRecipe;
    private @Nullable Int2IntArrayMap playerIngredientCount;

    private int scale = 70;
    private boolean filterEnabled = false;
    private GunPackList filterList;
    private List<FormattedCharSequence> emptyByHandFilterMessage = List.of();
    private int emptyByHandFilterMessageY;
    private boolean autoByHandFilterApplied = false;

    public GunSmithTableScreen(GunSmithTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        // 1.21.11 的 AbstractContainerScreen 构造器不接受尺寸（26.1 才加的两个参数），
        // imageWidth/imageHeight 是父类的可写字段，改为构造后赋值，数值与上游一致。
        this.imageWidth = 344;
        this.imageHeight = 186;
        this.classifyRecipes();
        this.typePage = 0;
        this.indexPage = 0;
        this.selectedRecipe = this.getSelectedRecipe(selectedRecipeList != null && !this.selectedRecipeList.isEmpty() ? this.selectedRecipeList.get(0) : null);
        this.getPlayerIngredientCount(this.selectedRecipe);
    }

    public static void drawModCenteredString(GuiGraphics gui, Font font, Component component, int pX, int pY, int color) {
        FormattedCharSequence text = component.getVisualOrderText();
        gui.drawString(font, text, pX - font.width(text) / 2, pY, color, false);
    }

    private void classifyRecipes() {
        this.recipes.clear();
        this.recipeKeys.clear();
        Identifier blockId = menu.getBlockId();
        if (blockId == null) {
            return;
        }
        Map<Identifier, List<Identifier>> recipes = Maps.newLinkedHashMap();
        Map<Identifier, TabConfig> recipeKeys = Maps.newLinkedHashMap();

        var table = CommonNetworkCache.INSTANCE.getBlockIndex(blockId);
        if (table == null) {
            selectedType = null;
            selectedRecipeList = null;
            indexPage = 0;
            return;
        }
        for (TabConfig tab : table.recipeTabs(blockId)) {
            recipes.put(tab.id(), Lists.newArrayList());
            recipeKeys.put(tab.id(), tab);
        }

        // Use the same DataType.RECIPES snapshot as the viewer, even when this JVM hosts a world.
        // Vanilla's client recipe access doesn't contain the authoritative workbench recipes.
        Set<String> namespaces = filterList != null ? filterList.namespaceList() : null;
        for (Map.Entry<Identifier, TableRecipe> entry : CommonNetworkCache.INSTANCE.getAllTableRecipes()) {
            Identifier id = entry.getKey();
            TableRecipe pojo = entry.getValue();
            if (pojo == null || pojo.getResult() == null) {
                continue;
            }
            if (!table.allowsRecipe(blockId, id) || (namespaces != null && !namespaces.contains(id.getNamespace()))) {
                continue;
            }
            GunSmithTableRecipe recipe = new GunSmithTableRecipe(id, pojo);
            // 必须调用 init()：Gson 反序列化出来的 result 里只有 raw 数据，
            // 真正的 ItemStack 与 group 要靠 RawGunTableResult.init 解析出来。
            // 少了这一步，getResult() 恒为 EMPTY、getGroup() 为 null，
            // 所有配方都会在下面的 recipeKeys.containsKey(groupName) 处被过滤掉
            // —— 这就是第 12 轮"所有配方都看不见"的原因。
            recipe.init();
            if (!isSuitableForMainHand(recipe)) {
                continue;
            }
            if (!isNameMatch(recipe)) {
                continue;
            }
            Identifier groupName = recipe.getResult().getGroup();
            if (recipeKeys.containsKey(groupName)) {
                recipes.get(groupName).add(id);
            }
        }

        for (var entry : recipes.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                this.recipes.put(entry.getKey(), entry.getValue());
                this.recipeKeys.put(entry.getKey(), recipeKeys.get(entry.getKey()));
            }
        }

        if (!this.recipeKeys.containsKey(selectedType)) {
            selectedType = null;
            selectedRecipeList = null;
            indexPage = 0;
        }

        if (!this.recipeKeys.keySet().isEmpty()) {
            if (selectedType == null) {
                selectedType = this.recipeKeys.keySet().iterator().next();
            }
        }

        if (selectedType != null) {
            selectedRecipeList = this.recipes.get(selectedType);
        }
    }

    private boolean isNameMatch(GunSmithTableRecipe recipe) {
        if (filterList != null && StringUtils.isNotBlank(filterList.getSearchText())) {
            String searchText = filterList.getSearchText().toLowerCase();
            Component name = recipe.getResult().getResult().getHoverName();
            return name.getString().toLowerCase().contains(searchText);
        }
        return true;
    }

    private boolean isSuitableForMainHand(GunSmithTableRecipe recipe) {
        if (filterList != null && filterList.isByHandSelected()) {
            ItemStack result = recipe.getResult().getResult();

            Minecraft minecraft = Minecraft.getInstance();
            ItemStack stack = minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
            if (stack.getItem() instanceof IGun igun) {
                if (result.getItem() instanceof IAmmo iAmmo) {
                    return iAmmo.isAmmoOfGun(stack, result);
                }
                if (result.getItem() instanceof IAttachment) {
                    return igun.allowAttachment(stack, result);
                }
                return false;
            }
            if (stack.getItem() instanceof IAttachment) {
                if (result.getItem() instanceof IGun iGun) {
                    return iGun.allowAttachment(result, stack);
                }
                return false;
            }
            if (stack.getItem() instanceof IAmmo iAmmo) {
                if (result.getItem() instanceof IGun) {
                    return iAmmo.isAmmoOfGun(result, stack);
                }
                return false;
            }
        }
        return true;
    }

    private boolean shouldFilterByMainHand() {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack stack = minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
        Item item = stack.getItem();
        return item instanceof IGun || item instanceof IAttachment || item instanceof IAmmo;
    }

    private void updateSelectedRecipeAfterFiltering() {
        if (selectedRecipeList == null || selectedRecipeList.isEmpty()) {
            this.selectedRecipe = null;
            this.playerIngredientCount = null;
            return;
        }
        boolean selectedRecipeExists = this.selectedRecipe != null && selectedRecipeList.contains(this.selectedRecipe.getId());
        if (!selectedRecipeExists) {
            this.selectedRecipe = this.getSelectedRecipe(selectedRecipeList.get(0));
        }
        this.getPlayerIngredientCount(this.selectedRecipe);
    }

    private void applyRequestedRecipeSelection() {
        var id = menu.consumeRecipeSelection();
        if (id == null || !menu.selectFromViewer(id, false)) return;
        var recipe = getSelectedRecipe(id);
        if (recipe == null) return;
        var type = recipe.getTab();
        var list = recipes.getOrDefault(type, List.of());
        if (!list.contains(id)) {
            // Hand, search and namespace are presentation filters. Table restrictions remain active.
            filterList.clearFilters();
            classifyRecipes();
            list = recipes.getOrDefault(type, List.of());
        }
        int index = list.indexOf(id);
        if (index < 0) return;
        selectedType = type;
        selectedRecipe = recipe;
        selectedRecipeList = list;
        typePage = new ArrayList<>(recipeKeys.keySet()).indexOf(type) / 7;
        indexPage = index / 6;
        filterEnabled = false;
    }

    public void setIndexPage(int indexPage) {
        this.indexPage = indexPage;
    }

    @Nullable
    private GunSmithTableRecipe getSelectedRecipe(Identifier recipeId) {
        // 第 12 轮：同上，改走客户端可用的同步数据。
        if (recipeId != null) {
            TableRecipe pojo = CommonNetworkCache.INSTANCE.getTableRecipe(recipeId);
            if (pojo != null && pojo.getResult() != null) {
                GunSmithTableRecipe recipe = new GunSmithTableRecipe(recipeId, pojo);
                recipe.init();   // 同上，必须解析 raw result
                return recipe;
            }
        }
        return null;
    }

    private void getPlayerIngredientCount(GunSmithTableRecipe recipe) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || recipe == null) {
            return;
        }
        List<GunSmithTableIngredient> ingredients = recipe.getInputs();
        int size = ingredients.size();
        this.playerIngredientCount = new Int2IntArrayMap(size);
        for (int i = 0; i < size; i++) {
            GunSmithTableIngredient ingredient = ingredients.get(i);
            Inventory inventory = player.getInventory();
            int count = 0;
            // 第 14 轮：延迟解析后可能为 null，此时按「一个都没有」处理。
            Ingredient resolved = ingredient.getIngredient();
            if (resolved != null) {
                for (ItemStack stack : inventory.getNonEquipmentItems()) {
                    if (!stack.isEmpty() && resolved.test(stack)) {
                        count = count + stack.getCount();
                    }
                }
            }
            playerIngredientCount.put(i, count);
        }
    }

    public void updateIngredientCount() {
        if (this.selectedRecipe != null) {
            this.getPlayerIngredientCount(selectedRecipe);
        }
        this.init();
    }

    @Override
    public void init() {
        super.init();
        if (this.filterList == null) {
            this.filterList = new GunPackList(this.minecraft, 134, this.imageHeight, topPos, topPos + imageHeight + 1, 15, recipes, this);
        }
        if (!this.autoByHandFilterApplied && RenderConfig.AUTO_SELECT_GUN_SMITH_TABLE_FILTER.get()) {
            this.filterList.setByHandSelected(this.shouldFilterByMainHand());
            this.autoByHandFilterApplied = true;
        }
        this.filterList.updateSizeAndPosition(134, this.imageHeight, topPos, topPos + imageHeight + 1);
        this.filterList.setPosition(leftPos, topPos);

        this.classifyRecipes();
        this.applyRequestedRecipeSelection();
        this.updateSelectedRecipeAfterFiltering();
        this.clearWidgets();

        this.addTypePageButtons();
        this.addTypeButtons();
        this.addIndexPageButtons();
        this.addIndexButtons();
        this.addRenderableWidget(new FlatColorButton(leftPos - 10, topPos, 9, 9, Component.literal("F"), b -> {
            this.filterEnabled = !this.filterEnabled;
            this.init();
        }).setTooltips("gui.tacz.gun_smith_table.filter"));
        if (this.filterEnabled) {
            this.addRenderableWidget(this.filterList);
        } else {
            this.addScaleButtons();
            this.addUrlButton();
        }
        this.addEmptyByHandFilterHint();
        if (this.emptyByHandFilterMessage.isEmpty()) this.addCraftButton();
    }

    /**
     * 「制造」按钮。
     *
     * <p>【本轮还原】改回上游的贴图按钮（UV 138,164，48×18）。</p>
     *
     * <p>顺带说明第 15 轮那条注释所描述的「Cmilaft 叠字」是怎么回事：
     * 上游的按钮<b>贴图里就画着「制造」字样</b>，所以它在 {@code render} 里
     * <b>额外</b>用 {@code drawModCenteredString} 画一遍本地化文本是为了盖在贴图上。
     * 移植时把贴图按钮换成了带标签的原版 Button，于是「Button 自己的标签」
     * 和「手动画的那一遍」重叠 —— 才有了叠字。
     * 第 15 轮的处置是删掉手动画的那一遍，属于对症不对因：
     * 叠字没了，但按钮外观依然不是上游的样子。
     * 现在恢复贴图按钮（{@code CommonComponents.EMPTY} 标签，自身不画字），
     * 手动绘制那一行也一并按上游补回，两者不再冲突。</p>
     */
    private void addEmptyByHandFilterHint() {
        this.emptyByHandFilterMessage = List.of();
        if (!this.recipes.isEmpty() || !this.filterList.isByHandSelected() || !this.shouldFilterByMainHand()) {
            return;
        }
        this.emptyByHandFilterMessage = this.font.split(
                Component.translatable("gui.tacz.gun_smith_table.filter.hand.empty"), 184);
        int messageHeight = this.emptyByHandFilterMessage.size() * (this.font.lineHeight + 2);
        this.emptyByHandFilterMessageY = topPos + (this.imageHeight + 1 - messageHeight - 10 - 18) / 2;
        this.addRenderableWidget(new FlatColorButton(leftPos + 190, this.emptyByHandFilterMessageY + messageHeight + 10, 100, 18,
                Component.translatable("gui.tacz.gun_smith_table.filter.hand.clear"), b -> {
            this.filterList.setByHandSelected(false);
            this.typePage = 0;
            this.indexPage = 0;
            this.init();
        }));
    }

    private void addCraftButton() {
        // Upstream 1.2.0: without a selected recipe the button keeps its normal texture but is inactive.
        boolean hasRecipe = this.selectedRecipe != null;
        TaczImageButton craftButton = this.addRenderableWidget(new TaczImageButton(leftPos + 289, topPos + 162, 48, 18, 138, 164, hasRecipe ? 18 : 0, TEXTURE, b -> {
            if (this.selectedRecipe != null && playerIngredientCount != null) {
                List<GunSmithTableIngredient> inputs = selectedRecipe.getInputs();
                int size = inputs.size();
                for (int i = 0; i < size; i++) {
                    if (i >= playerIngredientCount.size()) {
                        return;
                    }
                    int hasCount = playerIngredientCount.get(i);
                    int needCount = inputs.get(i).getCount();
                    boolean isCreative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
                    if (hasCount < needCount && !isCreative) {
                        return;
                    }
                }
                ClientPlayNetworking.send(new ClientMessageCraft(this.selectedRecipe.getId(), this.menu.containerId));
            }
        }));
        craftButton.active = hasRecipe;
    }

    /** 枪包主页链接。【本轮还原】改回上游贴图按钮（UV 149,211，18×18）。 */
    private void addUrlButton() {
        this.addRenderableWidget(new TaczImageButton(leftPos + 112, topPos + 164, 18, 18, 149, 211, 18, TEXTURE, b -> {
            if (this.selectedRecipe != null) {
                ItemStack output = selectedRecipe.getOutput();
                Item item = output.getItem();
                Identifier id;
                if (item instanceof IGun iGun) {
                    id = iGun.getGunId(output);
                } else if (item instanceof IAttachment iAttachment) {
                    id = iAttachment.getAttachmentId(output);
                } else if (item instanceof IAmmo iAmmo) {
                    id = iAmmo.getAmmoId(output);
                } else if (item instanceof me.xjqsh.lrtactical.api.item.ICustomItem customItem) {
                    id = customItem.getId(output);
                } else {
                    return;
                }

                PackInfo packInfo = ClientAssetsManager.INSTANCE.getPackInfo(id);
                if (packInfo == null) {
                    return;
                }
                String url = packInfo.getUrl();
                if (StringUtils.isNotBlank(url) && minecraft != null) {
                    minecraft.setScreenAndShow(new ConfirmLinkScreen(yes -> {
                        if (yes) {
                            Util.getPlatform().openUri(url);
                        }
                        minecraft.setScreenAndShow(this);
                    }, url, false));
                }
            }
        }));
    }

    private void addIndexButtons() {
        if (selectedRecipeList == null || selectedRecipeList.isEmpty()) {
            return;
        }
        for (int i = 0; i < 6; i++) {
            int finalIndex = i + indexPage * 6;
            if (finalIndex >= selectedRecipeList.size()) {
                break;
            }
            int yOffset = topPos + 66 + 17 * i;
            Identifier recipeId = selectedRecipeList.get(finalIndex);
            GunSmithTableRecipe recipe = getSelectedRecipe(recipeId);
            if (recipe == null) {
                continue;
            }
            ResultButton button = addRenderableWidget(new ResultButton(leftPos + 144, yOffset, recipe.getOutput(), b -> {
                this.selectedRecipe = recipe;
                this.getPlayerIngredientCount(this.selectedRecipe);
                this.init();
            }));
            if (this.selectedRecipe != null && recipe.getId().equals(this.selectedRecipe.getId())) {
                button.setSelected(true);
            }
        }
    }

    private void addTypeButtons() {
        var list = Arrays.asList(recipeKeys.values().toArray(new TabConfig[0]));
        for (int i = 0; i < 7; i++) {
            int typeIndex = typePage * 7 + i;
            if (typeIndex >= recipes.size()) {
                return;
            }
            TabConfig tabConfig = list.get(typeIndex);
            Identifier type = tabConfig.id();
            int xOffset = leftPos + 157 + 24 * i;

            ItemStack icon = tabConfig.icon().get();

            TypeButton typeButton = new TypeButton(xOffset, topPos + 2, icon, b -> {
                this.selectedType = type;
                this.selectedRecipeList = recipes.get(type);
                this.indexPage = 0;
                this.selectedRecipe = getSelectedRecipe(this.selectedRecipeList.isEmpty() ? null : this.selectedRecipeList.get(0));
                this.getPlayerIngredientCount(this.selectedRecipe);
                this.init();
            });
            typeButton.setTooltip(Tooltip.create(tabConfig.getName(), tabConfig.getName()));
            if (this.selectedType.equals(type)) {
                typeButton.setSelected(true);
            }
            this.addRenderableWidget(typeButton);
        }
    }

    /**
     * 配方列表的上下翻页条。
     *
     * <p>【本轮还原】改回上游的贴图按钮。原先是原版灰底 Button + "^" / "v" 字符，
     * 与面板整体风格完全不搭 —— 贴图里本来就画好了这两条翻页条（UV 40,166 / 40,186）。</p>
     */
    private void addIndexPageButtons() {
        this.addRenderableWidget(new TaczImageButton(leftPos + 143, topPos + 56, 96, 6, 40, 166, 6, TEXTURE, b -> {
            if (this.indexPage > 0) {
                this.indexPage--;
                this.init();
            }
        }));
        this.addRenderableWidget(new TaczImageButton(leftPos + 143, topPos + 171, 96, 6, 40, 186, 6, TEXTURE, b -> {
            if (selectedRecipeList != null && !selectedRecipeList.isEmpty()) {
                int maxIndexPage = (selectedRecipeList.size() - 1) / 6;
                if (this.indexPage < maxIndexPage) {
                    this.indexPage++;
                    this.init();
                }
            }
        }));
    }

    /** 分类页签的左右翻页箭头。【本轮还原】改回上游贴图按钮（UV 0,162 / 20,162）。 */
    private void addTypePageButtons() {
        this.addRenderableWidget(new TaczImageButton(leftPos + 136, topPos + 4, 18, 20, 0, 162, 20, TEXTURE, b -> {
            if (this.typePage > 0) {
                this.typePage--;
                this.init();
            }
        }));
        this.addRenderableWidget(new TaczImageButton(leftPos + 327, topPos + 4, 18, 20, 20, 162, 20, TEXTURE, b -> {
            int maxIndexPage = (recipes.size() - 1) / 7;
            if (this.typePage < maxIndexPage) {
                this.typePage++;
                this.init();
            }
        }));
    }

    /** 预览模型的放大 / 缩小 / 复位。【本轮还原】改回上游贴图按钮（UV 188/200/212,173）。 */
    private void addScaleButtons() {
        this.addRenderableWidget(new TaczImageButton(leftPos + 5, topPos + 5, 10, 10, 188, 173, 10, TEXTURE,
                b -> this.scale = Math.min(this.scale + 20, 200)));
        this.addRenderableWidget(new TaczImageButton(leftPos + 17, topPos + 5, 10, 10, 200, 173, 10, TEXTURE,
                b -> this.scale = Math.max(this.scale - 20, 10)));
        this.addRenderableWidget(new TaczImageButton(leftPos + 29, topPos + 5, 10, 10, 212, 173, 10, TEXTURE,
                b -> this.scale = 70));
    }

    @Override
    public boolean mouseScrolled(double pMouseX, double pMouseY, double pScrollDeltaX, double pScrollDeltaY) {
        if (pMouseX > leftPos + 143 && pMouseX < leftPos + 143 + 94 && pMouseY > topPos + 66 && pMouseY < topPos + 66 + 85) {
            if (pScrollDeltaY > 0) {
                this.indexPage = Math.max(0, this.indexPage - 1);
            } else {
                int maxIndexPage = (selectedRecipeList.size() - 1) / 6;
                this.indexPage = Math.min(maxIndexPage, this.indexPage + 1);
            }
            this.init();
            return true;
        }
        return super.mouseScrolled(pMouseX, pMouseY, pScrollDeltaX, pScrollDeltaY);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!emptyByHandFilterMessage.isEmpty()) {
            int y = emptyByHandFilterMessageY;
            for (var line : emptyByHandFilterMessage) {
                graphics.drawString(font, line, leftPos + 240 - font.width(line) / 2, y, 0xff444444, false);
                y += font.lineHeight + 2;
            }
            return;
        }

        drawModCenteredString(graphics, font, Component.translatable("gui.tacz.gun_smith_table.preview"), leftPos + 108, topPos + 5, 0xFF555555);
        if (selectedType != null) {
            var config = recipeKeys.get(selectedType);
            if (config != null) {
                graphics.drawString(font, config.getName(), leftPos + 150, topPos + 32, 0xFF555555, false);
            }
        }
        graphics.drawString(font, Component.translatable("gui.tacz.gun_smith_table.ingredient"), leftPos + 254, topPos + 50, 0xFF555555, false);
        // 「制造」——【本轮还原】按上游补回这一行。
        //
        // 第 15 轮曾把它删掉，理由是与按钮自带标签叠印成乱码（"Cmilaft"）。
        // 但那个叠印的真因是：移植时把上游的<b>贴图</b>按钮换成了带标签的原版 Button。
        // 上游的贴图按钮标签是 CommonComponents.EMPTY，自身根本不画字，
        // 面板上的「制造」二字一直都由这一行负责。
        // 现在 addCraftButton() 已恢复为贴图按钮（TaczImageButton），
        // 不再有第二处绘制，把这一行补回来才是上游的样子。
        drawModCenteredString(graphics, font, Component.translatable("gui.tacz.gun_smith_table.craft"), leftPos + 312, topPos + 167,
                this.selectedRecipe != null ? 0xFFFFFFFF : 0xFF888888);
        if (!this.filterEnabled && this.selectedRecipe != null) {
            this.renderLeftModel(graphics, this.selectedRecipe);
            this.renderPackInfo(graphics, this.selectedRecipe);
            graphics.drawString(font, Component.translatable("gui.tacz.gun_smith_table.count", this.selectedRecipe.getResult().getResult().getCount()), leftPos + 254, topPos + 140, 0xFF555555, false);
        }
        if (selectedRecipeList != null && !selectedRecipeList.isEmpty()) {
            renderIngredient(graphics);
        }

        ((ScreenAccessor) this).tacz$getRenderables().stream().filter(w -> w instanceof ResultButton)
                .forEach(w -> ((ResultButton) w).renderTooltips(stack -> graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY)));
        if (selectedRecipeList != null && !selectedRecipeList.isEmpty()) {
            this.renderIngredientTooltip(graphics, mouseX, mouseY);
        }
    }

    /**
     * Upstream 1.2.0: hovering an ingredient shows its item tooltip, with the creative tab it belongs to.
     * Uses the same slot grid and the same one-second candidate rotation as {@link #renderIngredient}.
     */
    private void renderIngredientTooltip(GuiGraphics gui, int mouseX, int mouseY) {
        if (this.selectedRecipe == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        List<GunSmithTableIngredient> inputs = this.selectedRecipe.getInputs();
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 2; j++) {
                int index = i * 2 + j;
                if (index >= inputs.size()) {
                    return;
                }
                int offsetX = leftPos + 254 + 45 * j;
                int offsetY = topPos + 62 + 17 * i;
                if (mouseX < offsetX || mouseX >= offsetX + 16 || mouseY < offsetY || mouseY >= offsetY + 16) {
                    continue;
                }
                Ingredient ingredient = inputs.get(index).getIngredient();
                ItemStack[] items = ingredient == null
                        ? new ItemStack[0]
                        : ingredient.display().resolveForStacks(SlotDisplayContext.fromLevel(this.minecraft.level)).toArray(ItemStack[]::new);
                if (items.length == 0) {
                    return;
                }
                ItemStack item = items[((int) (GunTime.nowMillis() / 1_000)) % items.length];
                if (!item.isEmpty()) {
                    gui.setTooltipForNextFrame(font, getIngredientTooltip(item), java.util.Optional.empty(), mouseX, mouseY);
                }
                return;
            }
        }
    }

    private List<Component> getIngredientTooltip(ItemStack item) {
        List<Component> tooltip = new ArrayList<>(getTooltipFromContainerItem(item));
        for (net.minecraft.world.item.CreativeModeTab tab : net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB) {
            if (tab.contains(item)) {
                tooltip.add(Math.min(1, tooltip.size()), tab.getDisplayName().copy().withStyle(net.minecraft.ChatFormatting.BLUE));
                break;
            }
        }
        return tooltip;
    }

    private void renderPackInfo(GuiGraphics gui, GunSmithTableRecipe recipe) {
        ItemStack output = recipe.getOutput();
        Item item = output.getItem();
        Identifier id;
        if (item instanceof IGun iGun) {
            id = iGun.getGunId(output);
        } else if (item instanceof IAttachment iAttachment) {
            id = iAttachment.getAttachmentId(output);
        } else if (item instanceof IAmmo iAmmo) {
            id = iAmmo.getAmmoId(output);
        } else if (item instanceof me.xjqsh.lrtactical.api.item.ICustomItem customItem) {
            // 上游 LR GunSmithTableScreenMixin：LR 物品同样显示所属枪包的名称、版本和说明
            id = customItem.getId(output);
            if (id == null) {
                return;
            }
        } else {
            return;
        }

        PackInfo packInfo = ClientAssetsManager.INSTANCE.getPackInfo(id);
        Matrix3x2fStack poseStack = gui.pose();
        if (packInfo != null) {
            poseStack.pushMatrix();
            poseStack.scale(0.75f, 0.75f);
            Component nameText = Component.translatable(packInfo.getName());
            gui.drawString(font, nameText, (int) ((leftPos + 6) / 0.75f), (int) ((topPos + 122) / 0.75f), 0xFF555555, false);
            poseStack.popMatrix();

            poseStack.pushMatrix();
            poseStack.scale(0.5f, 0.5f);

            int offsetX = (leftPos + 6) * 2;
            int offsetY = (topPos + 123) * 2;
            int nameWidth = font.width(nameText);
            Component ver = Component.literal("v" + packInfo.getVersion()).withStyle(style -> style.withUnderlined(true));
            gui.drawString(font, ver, (int) (offsetX + nameWidth * 0.75f / 0.5f + 5), offsetY, 0xFF555555, false);
            offsetY += 14;

            String descKey = packInfo.getDescription();
            if (StringUtils.isNoneBlank(descKey)) {
                Component desc = Component.translatable(descKey);
                List<FormattedCharSequence> split = font.split(desc, 245);
                for (FormattedCharSequence charSequence : split) {
                    gui.drawString(font, charSequence, offsetX, offsetY, 0xFF555555, false);
                    offsetY += font.lineHeight;
                }
                offsetY += 3;
            }

            gui.drawString(font, Component.translatable("gui.tacz.gun_smith_table.license")
                            .append(Component.literal(packInfo.getLicense()).withStyle(style -> style.withColor(0xFF555555))),
                    offsetX, offsetY, 0xFF555555, false);
            offsetY += 12;

            List<String> authors = packInfo.getAuthors();
            if (!authors.isEmpty()) {
                gui.drawString(font, Component.translatable("gui.tacz.gun_smith_table.authors")
                                .append(Component.literal(StringUtils.join(authors, ", ")).withStyle(style -> style.withColor(0xFF555555))),
                        offsetX, offsetY, 0xFF555555, false);
                offsetY += 12;
            }

            gui.drawString(font, Component.translatable("gui.tacz.gun_smith_table.date")
                            .append(Component.literal(packInfo.getDate()).withStyle(style -> style.withColor(0xFF555555))),
                    offsetX, offsetY, 0xFF555555, false);

            poseStack.popMatrix();
        } else {
            Identifier recipeId = recipe.getId();
            gui.drawString(font, Component.translatable("gui.tacz.gun_smith_table.error").withStyle(style -> style.withColor(0xFFAA0000)), leftPos + 6, topPos + 122, 0xFFAF0000, false);
            gui.drawString(font, Component.translatable("gui.tacz.gun_smith_table.error.id", recipeId.toString()).withStyle(style -> style.withColor(0xFFAA0000)), leftPos + 6, topPos + 134, 0xFFFFFFFF, false);
            PackInfo errorPackInfo = ClientAssetsManager.INSTANCE.getPackInfo(id);
            if (errorPackInfo != null) {
                gui.drawString(font, Component.translatable(errorPackInfo.getName()).withStyle(style -> style.withColor(0xFFAA0000)), leftPos + 6, topPos + 146, 0xFFAF0000, false);
            }
        }
    }

    private void renderIngredient(GuiGraphics gui) {
        if (this.selectedRecipe == null) {
            return;
        }
        List<GunSmithTableIngredient> inputs = this.selectedRecipe.getInputs();
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 2; j++) {
                int index = i * 2 + j;
                if (index >= inputs.size()) {
                    return;
                }
                int offsetX = leftPos + 254 + 45 * j;
                int offsetY = topPos + 62 + 17 * i;

                GunSmithTableIngredient smithTableIngredient = inputs.get(index);
                // 第 14 轮：材料改为延迟解析，可能尚未（或无法）解析出来，必须判空。
                Ingredient ingredient = smithTableIngredient.getIngredient();

                ItemStack[] items = ingredient == null
                        ? new ItemStack[0]
                        : ingredient.display().resolveForStacks(SlotDisplayContext.fromLevel(Minecraft.getInstance().level)).toArray(ItemStack[]::new);
                int itemIndex = ((int) (GunTime.nowMillis() / 1_000)) % Math.max(1, items.length);
                ItemStack item = items.length > 0 ? items[itemIndex] : ItemStack.EMPTY;

                gui.renderFakeItem(item, offsetX, offsetY);

                Matrix3x2fStack poseStack = gui.pose();
                poseStack.pushMatrix();

                poseStack.translate(0, 0);
                poseStack.scale(0.5f, 0.5f);
                int count = smithTableIngredient.getCount();
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative()) {
                    gui.drawString(font, String.format("%d/∞", count), (offsetX + 17) * 2, (offsetY + 10) * 2, 0xFFFFFFFF, false);
                } else {
                    int hasCount = 0;
                    if (playerIngredientCount != null && index < playerIngredientCount.size()) {
                        hasCount = playerIngredientCount.get(index);
                    }
                    // 第 14 轮修复：这两个色值原本是 6 位（0xFFFFFF / 0xFF0000），alpha 分量为 0。
                    // 26.2 的 GuiGraphics#text 开头就是 if (ARGB.alpha(color) != 0)，
                    // alpha=0 的文字会被<b>静默丢弃</b>（1.21.x 的 drawString 会自动补不透明，26.2 不会）。
                    // 结果：材料数量 "x/y" 在两种情况下都画不出来 —— 这正是用户看到的
                    // 「仅在持有所需物品时才显示个数」（那时走的是上面创造模式 0xFFFFFFFF 分支）。
                    int color = count <= hasCount ? 0xFFFFFFFF : 0xFFFF0000;
                    gui.drawString(font, String.format("%d/%d", count, hasCount), (offsetX + 17) * 2, (offsetY + 10) * 2, color, false);
                }

                poseStack.popMatrix();
            }
        }
    }

    /**
     * 左侧「旋转预览模型」。
     *
     * <h2>本轮修复：缩放/旋转按钮此前完全无效</h2>
     *
     * <p>旧实现只有一句 {@code graphics.renderItem(result, x, y)} —— 画的是 16×16 的<b>物品栏图标</b>，
     * 既不旋转也不缩放；{@code scale} 字段与 {@code +/-/R} 三个按钮从头到尾没有被读过。
     * 这正是玩家反馈的「工作台里的模型没法缩放」。</p>
     *
     * <p>26.2 的 GUI 是「extract → 统一绘制」两段式，1.21.1 那套
     * {@code RenderSystem.getModelViewStack()} + {@code renderStatic} + {@code endBatch}
     * 已全部不存在。唯一能在 GUI 内做带自定义变换的 3D 绘制的官方通道是
     * {@code PictureInPictureRenderer}（vanilla 的实体预览、超框物品都走它），
     * 因此这里改为提交一个 {@link GunPreviewRenderState}，
     * 由 {@link com.tacz.guns.client.gui.preview.GunPreviewRenderer} 渲染到离屏纹理再合回。</p>
     *
     * <p>几何参数逐项照抄上游（{@code renderLeftModel}）：预览框
     * {@code (leftPos+3, topPos+16) 128×99}、自转周期 8 秒、俯角 15°、
     * 缩放基准 70（{@code +/-} 步进 20，范围 10..200）。
     * 上游用 {@code RenderSystem.enableScissor} 限定的可视框，
     * 在 26.2 里由 PIP 的 {@code scissorArea} 承担。</p>
     *
     * <p>用 {@code updateForTopItem} 而非 {@code updateForLiving}：后者会把
     * {@code displayContext.ordinal()} 混进 seed，而这里要的是与上游一致的
     * {@code FIXED} 上下文 + 固定 seed 0。</p>
     */
    private void renderLeftModel(GuiGraphics graphics, GunSmithTableRecipe recipe) {
        // 高模由 GunPreviewRenderer 的 RenderDistance.beginScreenItemDraw() 作用域保证（上游 1.2.0 改为精确的
        // 屏幕绘制语境；1.21.11 的预览是 PIP，在 Screen#render 之后才真正绘制，所以作用域开在那里）。
        if (recipe == null) {
            return;
        }
        ItemStack result = recipe.getOutput();
        if (result.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ItemModelResolver resolver = mc.getItemModelResolver();
        if (resolver == null) {
            return;
        }

        final float rotationPeriodMs = 8000f;
        final float rotPitch = 15f;
        int startX = leftPos + 3;
        int startY = topPos + 16;
        int width = 128;
        int height = 99;

        float yaw = (GunTime.nowMillis() % (long) rotationPeriodMs) * (360f / rotationPeriodMs);

        ItemStackRenderState renderState = new ItemStackRenderState();
        resolver.updateForTopItem(renderState, result, ItemDisplayContext.FIXED, mc.level, mc.player, 0);

        // 上游用 RenderSystem.enableScissor 把预览限制在面板可视框内；26.2 交给 PIP 的 scissorArea。
        // 若外层已有 scissor（例如被别的容器裁剪），取交集，语义与 vanilla 一致。
        ScreenRectangle preview = new ScreenRectangle(startX, startY, width, height);
        ScreenRectangle outer = graphics.scissorStack.peek();
        ScreenRectangle scissor = outer == null ? preview : preview.intersection(outer);

        graphics.guiRenderState.submitPicturesInPictureState(new GunPreviewRenderState(
                renderState,
                startX, startY, startX + width, startY + height,
                this.scale, rotPitch, yaw,
                // 上游模型原点 (leftPos+60+8, topPos+50+8) 相对预览框中心 (leftPos+67, topPos+65.5) 的偏移
                1.0f, -7.5f,
                scissor
        ));
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics gui, int mouseX, int mouseY) {
    }

    /**
     * 26.2 对齐说明（与反编译的 net.minecraft.client.gui.screens.inventory.AbstractContainerScreen 对齐）：
     * <p>
     * 1.21.1 的 {@code renderBg} 在未平移的坐标系里执行，所以旧代码直接用 {@code leftPos/topPos} 画背景是正确的。
     * 26.2 把它拆成了两个阶段：
     * <ul>
     *   <li>{@code Screen#extractRenderStateWithTooltipAndSubtitles} 先调用 {@code extractBackground}（<b>未平移</b>）；</li>
     *   <li>{@code AbstractContainerScreen#extractContents} 内部执行
     *       {@code graphics.pose().pushMatrix(); graphics.pose().translate(leftPos, topPos); ...}，
     *       即该方法体内所有绘制都<b>已经</b>带了 (leftPos, topPos) 偏移。</li>
     * </ul>
     * 因此在 {@code extractContents} 里再加一次 {@code leftPos/topPos} 会让背景整体偏移一倍，
     * 正是“工作方块 UI 与槽位错位”的直接原因。所有原版容器界面（ContainerScreen、CraftingScreen、
     * AbstractFurnaceScreen、ItemCombinerScreen…）无一例外都把背景放在 {@code extractBackground} 中绘制，
     * 这里与之对齐。
     */
    /**
     * 1.21.11 的 {@code AbstractContainerScreen#renderBg} 是<b>抽象</b>方法，必须实现。
     * 本界面的背景整体在下面的 {@link #renderBackground} 里绘制（与原版容器界面同一阶段，
     * 未平移坐标系），因此这里留空即可，不要再画一遍，否则会出现双重偏移。
     */
    @Override
    protected void renderBg(@NotNull GuiGraphics gui, float partialTick, int mouseX, int mouseY) {
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);
        // 【贴图尺寸必须是 256×256】
        //
        // 26.2 的 blit 多了末尾两个「贴图总尺寸」参数，而 1.21.1 的
        //     gui.blit(TEXTURE, x, y, u, v, w, h)
        // 走的是 256×256 的默认重载。移植时 TEXTURE 这一行被填成了 512 ——
        // 但 gun_smith_table.png 实际就是 256×256（已核实两张图都是）。
        //
        // blit 内部按 u / texWidth 计算 UV，宽度填 512 等于把水平 UV【整体减半】：
        // 主面板只采样到贴图左半边、再横向拉伸到 208px 宽，
        // 于是边框、分隔线、槽位底纹全部错位变形 —— 正是原版(45)与我们版(11)
        // 那些「说不上来但就是不对」的细节差异。
        //
        // 三个工作台共用本 Screen，所以这一处修好，三个界面一起恢复。
        gui.blit(RenderPipelines.GUI_TEXTURED, SIDE, leftPos, topPos, 0, 0, 134, 187, 256, 256);
        if (!emptyByHandFilterMessage.isEmpty()) {
            int x = leftPos + 136;
            gui.fill(x, topPos, x + 208, topPos + imageHeight + 1, 0xff484848);
            gui.fill(x + 2, topPos + 2, x + 206, topPos + imageHeight - 1, 0xffc6c6c6);
            return;
        }
        gui.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + 136, topPos + 27, 0, 0, 208, 160, 256, 256);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
