package com.artillexstudios.axvaults.guis;

import com.artillexstudios.axapi.libs.boostedyaml.block.implementation.Section;
import com.artillexstudios.axapi.reflection.ClassUtils;
import com.artillexstudios.axapi.utils.Cooldown;
import com.artillexstudios.axapi.utils.ItemBuilder;
import com.artillexstudios.axapi.utils.StringUtils;
import com.artillexstudios.axvaults.AxVaults;
import com.artillexstudios.axvaults.utils.ThreadUtils;
import com.artillexstudios.axvaults.vaults.Vault;
import com.artillexstudios.axvaults.vaults.VaultPlayer;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.concurrent.CompletableFuture;

import static com.artillexstudios.axvaults.AxVaults.CONFIG;
import static com.artillexstudios.axvaults.AxVaults.MESSAGEUTILS;

public class VaultSelector {
    private static final Cooldown<Player> cooldown = Cooldown.createSynchronized();
    private final Player player;
    private final VaultPlayer vaultPlayer;

    public VaultSelector(Player player, VaultPlayer vaultPlayer) {
        this.player = player;
        this.vaultPlayer = vaultPlayer;
    }

    public void open() {
        open(1);
    }

    public void open(int page) {
        final int rows = GuiUtils.getRows(MenuManager.getMain());
        final int pageSize = rows * 9 - 9;

        String title = MenuManager.getMain().getString("title", "&0My Vaults");
        if (ClassUtils.INSTANCE.classExists("me.clip.placeholderapi.PlaceholderAPI")) {
            title = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, title);
        }

        final PaginatedGui gui = Gui.paginated()
                .title(StringUtils.format(title))
                .rows(rows)
                .pageSize(pageSize)
                .disableAllInteractions()
                .create();

        for (int i = 0; i < pageSize * (page + 1); i++) {
            getItemOfVault(player, i + 1, gui).thenAccept(guiItem -> {
                if (guiItem == null) return;
                gui.addItem(guiItem);
                gui.update();
            });
        }

        GuiUtils.addButton(gui, MenuManager.getMain(), "previous-page", rows, "main.yml", event -> {
            if (getOrAddCooldown((Player) event.getWhoClicked())) return;
            gui.previous();
        });

        GuiUtils.addButton(gui, MenuManager.getMain(), "next-page", rows, "main.yml", event -> {
            if (getOrAddCooldown((Player) event.getWhoClicked())) return;
            gui.next();

            for (int i = 0; i < pageSize; i++) {
                getItemOfVault(player, (gui.getCurrentPageNum() * pageSize) + i + 1, gui).thenAccept(guiItem -> {
                    if (guiItem == null) return;
                    gui.addItem(guiItem);
                    gui.update();
                });
            }
        });

        GuiUtils.addButton(gui, MenuManager.getMain(), "close", rows, "main.yml", event -> {
            if (getOrAddCooldown((Player) event.getWhoClicked())) return;
            event.getWhoClicked().closeInventory();
        });

        ThreadUtils.runSync(player, () -> {
            gui.open(player, page);
        });
    }

    private CompletableFuture<GuiItem> getItemOfVault(@NotNull Player player, int num, @NotNull PaginatedGui gui) {
        int maxVaults = CONFIG.getInt("max-vault-amount");
        if (maxVaults != -1 && num > maxVaults) {
            return CompletableFuture.completedFuture(null);
        }

        final HashMap<String, String> replacements = new HashMap<>();
        replacements.put("%num%", "" + num);

        Vault vault = vaultPlayer.getVault(num);
        CompletableFuture<GuiItem> cf = new CompletableFuture<>();
        AxVaults.getThreadedQueue().submit(() -> {
            if (vault != null) {
                replacements.put("%used%", "" + vault.getSlotsFilled());
                replacements.put("%max%", "" + vault.getStorage().getSize());

                final Material selectedIcon = vault.getRealIcon();
                final Material defaultIcon = Vault.getDefaultIcon();
                final boolean customIcon = selectedIcon != null && selectedIcon != defaultIcon;

                // if the player selected an icon, build the item from that material
                // so item-model / custom-model-data from the config can't hide it
                final ItemBuilder builder = customIcon
                        ? ItemBuilder.create(selectedIcon).glow(MenuManager.getMain().getBoolean("item-owned.glow", false))
                        : ItemBuilder.create(MenuManager.getMain().getSection("item-owned"));
                builder.setLore(MenuManager.getMain().getStringList("item-owned.lore"), replacements);
                builder.setName(MenuManager.getMain().getString("item-owned.name"), replacements);

                final ItemStack it = builder.get();
                if (it.hasItemMeta()) {
                    final ItemMeta meta = it.getItemMeta();
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                    it.setItemMeta(meta);
                }

                if (!customIcon) {
                    // make sure the configured default material is valid
                    it.setType(defaultIcon);
                }

                switch (CONFIG.getInt("selector-item-amount-mode", 1)) {
                    case 1 -> it.setAmount(num % 64 == 0 ? 64 : num % 64);
                    case 3 -> it.setAmount(Math.max(1, vault.getSlotsFilled()));
                }

                final GuiItem guiItem = new GuiItem(it);
                guiItem.setAction(event -> {
                    if (getOrAddCooldown((Player) event.getWhoClicked())) return;
                    if (event.isShiftClick()) {
                        if (!player.hasPermission("axvaults.itempicker")) {
                            MESSAGEUTILS.sendLang(event.getWhoClicked(), "no-permission");
                            return;
                        }
                        new ItemPicker(player, vaultPlayer).open(vault, gui.getCurrentPageNum(), 1);
                        return;
                    }

                    MESSAGEUTILS.sendLang(event.getWhoClicked(), "vault.opened", replacements);
                    vault.open(player);
                });
                cf.complete(guiItem);
            } else {
                if (!CONFIG.getBoolean("show-locked-vaults", true)) {
                    cf.complete(null);
                    return;
                }

                final ItemBuilder builder = ItemBuilder.create(MenuManager.getMain().getSection("item-locked"));
                builder.setLore(MenuManager.getMain().getStringList("item-locked.lore"), replacements);
                builder.setName(MenuManager.getMain().getString("item-locked.name"), replacements);

                final ItemStack it = builder.get();
                if (CONFIG.getInt("selector-item-amount-mode", 1) == 1) {
                    it.setAmount(num % 64 == 0 ? 64 : num % 64);
                }

                cf.complete(new GuiItem(it));
            }
        });
        return cf;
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
