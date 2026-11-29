package com.artillexstudios.axvaults.guis;

import com.artillexstudios.axapi.config.Config;
import com.artillexstudios.axapi.items.WrappedItemStack;
import com.artillexstudios.axapi.items.components.DataComponents;
import com.artillexstudios.axapi.libs.boostedyaml.block.implementation.Section;
import com.artillexstudios.axapi.utils.ItemBuilder;
import com.artillexstudios.axapi.utils.logging.LogUtils;
import dev.triumphteam.gui.components.GuiAction;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public final class GuiUtils {
    private GuiUtils() {
    }

    public static int getRows(@NotNull Config config) {
        return Math.max(2, Math.min(6, config.getInt("rows", 6)));
    }

    public static void addButton(@NotNull PaginatedGui gui, @NotNull Config config, @NotNull String button, int rows, @NotNull String fileName, @NotNull GuiAction<InventoryClickEvent> action) {
        final Section section = config.getSection("buttons." + button);
        if (section == null || !section.getBoolean("enabled", true)) return;

        final int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= rows * 9) {
            LogUtils.warn("Invalid slot {} for button '{}' in menus/{}! It must be between 0 and {}.", slot, button, fileName, rows * 9 - 1);
            return;
        }

        final GuiItem guiItem = new GuiItem(ItemBuilder.create(section).get());
        guiItem.setAction(action);
        gui.setItem(slot, guiItem);
    }

    public static void clearItemModel(@NotNull ItemStack item) {
        try {
            final WrappedItemStack wrapped = WrappedItemStack.wrap(item);
            if (wrapped == null) return;

            try {
                wrapped.set(DataComponents.ITEM_MODEL, null);
            } catch (Exception ignored) {
                // item-model is not supported on this server version
            }

            try {
                wrapped.set(DataComponents.CUSTOM_MODEL_DATA, null);
            } catch (Exception ignored) {
                // custom-model-data is not supported on this server version
            }

            wrapped.finishEdit();
        } catch (Exception ignored) {
            // the server version does not support wrapped item stacks
        }
    }
}
