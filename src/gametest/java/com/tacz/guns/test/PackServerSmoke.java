package com.tacz.guns.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

public class PackServerSmoke {
    @GameTest
    public void loadDefaultPack(GameTestHelper helper) {
        DefaultCatalogSmoke.server(helper.getLevel().getServer());
        helper.succeed();
    }

    @GameTest
    public void ordinaryTableCraftsWorkbench(GameTestHelper helper) {
        var level = helper.getLevel();
        var log = new ItemStack(Items.OAK_LOG);
        var iron = new ItemStack(Items.IRON_INGOT);
        var block = new ItemStack(Items.IRON_BLOCK);
        var input = CraftingInput.of(3, 3, java.util.List.of(log, log, log, iron, block, iron, iron, ItemStack.EMPTY, iron));
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        helper.assertTrue(recipe.id().identifier().equals(Identifier.parse("tacz:gun_smith_table"))
                && recipe.value().assemble(input).is(com.tacz.guns.init.ModItems.GUN_SMITH_TABLE), "Server 3x3 crafting did not yield the workbench");
        helper.succeed();
    }
}
