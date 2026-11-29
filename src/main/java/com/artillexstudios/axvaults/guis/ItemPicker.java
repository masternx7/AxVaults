package com.artillexstudios.axvaults.guis;

import com.artillexstudios.axapi.reflection.ClassUtils;
import com.artillexstudios.axapi.utils.Cooldown;
import com.artillexstudios.axapi.utils.ItemBuilder;
import com.artillexstudios.axapi.utils.StringUtils;
import com.artillexstudios.axvaults.utils.SoundUtils;
import com.artillexstudios.axvaults.utils.ThreadUtils;
import com.artillexstudios.axvaults.vaults.Vault;
import com.artillexstudios.axvaults.vaults.VaultPlayer;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

import static com.artillexstudios.axvaults.AxVaults.CONFIG;
import static com.artillexstudios.axvaults.AxVaults.MESSAGES;

public class ItemPicker {
    private static final Cooldown<Player> cooldown = Cooldown.createSynchronized();
    private final Player player;
    private final VaultPlayer vaultPlayer;

    public ItemPicker(Player player, VaultPlayer vaultPlayer) {
        this.player = player;
        this.vaultPlayer = vaultPlayer;
    }

    public void open(@NotNull Vault vault) {
        open(vault, 1, 1);
    }

    public void open(@NotNull Vault vault, int oldPage, int cPage) {
        final int rows = GuiUtils.getRows(MenuManager.getItemPicker());
        final int pageSize = rows * 9 - 9;

        String title = MenuManager.getItemPicker().getString("title", "&0Item Picker");
        if (ClassUtils.INSTANCE.classExists("me.clip.placeholderapi.PlaceholderAPI")) {
            title = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, title);
        }

        final PaginatedGui gui = Gui.paginated()
                .title(StringUtils.format(title))
                .rows(rows)
                .pageSize(pageSize)
                .disableAllInteractions()
                .create();

        for (Material material : Material.values()) {
            if (!Vault.isValidIcon(material)) continue;

            ItemStack it = null;
            try {
                it = ItemBuilder.create(material).glow(Objects.equals(vault.getIcon(), material)).get();
            } catch (Exception ignored) {}
            if (it == null) continue;
            final ItemMeta meta = it.hasItemMeta() ? it.getItemMeta() : Bukkit.getItemFactory().getItemMeta(it.getType());
            if (meta == null) continue;

            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            it.setItemMeta(meta);

            final GuiItem guiItem = new GuiItem(it);
            guiItem.setAction(event -> {
                if (getOrAddCooldown((Player) event.getWhoClicked())) return;
                if (vault.getIcon().equals(material)) vault.setIcon(null);
                else vault.setIcon(material);
                SoundUtils.playSound(player, MESSAGES.getString("sounds.select-icon"));
                if (CONFIG.getBoolean("selector-stay-open", true)) {
                    open(vault, oldPage, gui.getCurrentPageNum());
                } else {
                    new VaultSelector(player, vaultPlayer).open(oldPage);
                }
            });
            gui.addItem(guiItem);
        }

        GuiUtils.addButton(gui, MenuManager.getItemPicker(), "previous-page", rows, "item_picker.yml", event -> {
            if (getOrAddCooldown((Player) event.getWhoClicked())) return;
            gui.previous();
        });

        GuiUtils.addButton(gui, MenuManager.getItemPicker(), "next-page", rows, "item_picker.yml", event -> {
            if (getOrAddCooldown((Player) event.getWhoClicked())) return;
            gui.next();
        });

        GuiUtils.addButton(gui, MenuManager.getItemPicker(), "back", rows, "item_picker.yml", event -> {
            if (getOrAddCooldown((Player) event.getWhoClicked())) return;
            new VaultSelector(player, vaultPlayer).open(oldPage);
        });

        ThreadUtils.runSync(player, () -> {
            gui.open(player, cPage);
        });
    }

    private static boolean getOrAddCooldown(Player player) {
        long cooldownMillis = CONFIG.getLong("gui-refresh-cooldown-milliseconds", 100);
        if (cooldownMillis > 0L) {
            if (cooldown.hasCooldown(player)) return true;
            cooldown.addCooldown(player, cooldownMillis);
        }
        return false;
    }
}
