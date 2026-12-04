package dev.mcterm.compat;

import dev.mcterm.McComputer;
import dev.mcterm.registry.McRegistry;
import dev.mcterm.shop.ShopCatalog;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * JEI integration.
 *
 * <p>Everything that lives in a JSON recipe file is already visible in JEI for free - the crafting,
 * smelting and blasting recipes need no plugin. What JEI cannot know about is the ordering tablet's
 * catalogue, which is a static Java list rather than a recipe, so it gets a small custom category:
 * dollars go in, the part comes out.
 */
public final class JeiCompat implements IModPlugin {
    public static final IRecipeType<ShopCatalog.Offer> SHOP =
            RecipeType.create("mccomputer", "tablet_shop", ShopCatalog.Offer.class);

    @Override
    public Identifier getPluginUid() {
        return McComputer.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ShopCategory(registration.getJeiHelpers()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(SHOP, ShopCatalog.OFFERS);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(SHOP, McRegistry.TABLET);
    }

    /** One row per offer: the price in dollar bills on the left, the part on the right. */
    private static final class ShopCategory implements IRecipeCategory<ShopCatalog.Offer> {
        private static final int WIDTH = 104;
        private static final int HEIGHT = 26;

        private final Component title;
        private final IDrawable icon;

        private ShopCategory(IJeiHelpers helpers) {
            this.title = Component.translatable("jei.mccomputer.tablet_shop");
            this.icon = helpers.getGuiHelper().createDrawableItemLike(McRegistry.DOLLAR);
        }

        @Override
        public IRecipeType<ShopCatalog.Offer> getRecipeType() {
            return JeiCompat.SHOP;
        }

        @Override
        public Component getTitle() {
            return this.title;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ShopCatalog.Offer offer, IFocusGroup focuses) {
            builder.addInputSlot(4, 4).add(new ItemStack(McRegistry.DOLLAR, Math.max(1, offer.price())));
            builder.addOutputSlot(WIDTH - 24, 4).add(offer.createStack());
        }
    }
}

