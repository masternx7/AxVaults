package com.artillexstudios.axvaults.guis;

import com.artillexstudios.axapi.config.Config;
import com.artillexstudios.axapi.libs.boostedyaml.block.Block;
import com.artillexstudios.axapi.libs.boostedyaml.block.implementation.Section;
import com.artillexstudios.axapi.libs.boostedyaml.dvs.versioning.BasicVersioning;
import com.artillexstudios.axapi.libs.boostedyaml.settings.dumper.DumperSettings;
import com.artillexstudios.axapi.libs.boostedyaml.settings.general.GeneralSettings;
import com.artillexstudios.axapi.libs.boostedyaml.settings.loader.LoaderSettings;
import com.artillexstudios.axapi.libs.boostedyaml.settings.updater.UpdaterSettings;
import com.artillexstudios.axapi.utils.logging.LogUtils;
import com.artillexstudios.axvaults.AxVaults;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;

import static com.artillexstudios.axvaults.AxVaults.CONFIG;
import static com.artillexstudios.axvaults.AxVaults.MESSAGES;

public final class MenuManager {
    private static Config main;
    private static Config itemPicker;
    private static Config vault;

    private MenuManager() {
    }

    public static void load(@Nullable Config legacyMessages, @Nullable Config legacyConfig) {
        final File directory = new File(AxVaults.getInstance().getDataFolder(), "menus");
        if (!directory.exists() && !directory.mkdirs()) {
            LogUtils.error("Failed to create the menus directory!");
        }

        final File mainFile = new File(directory, "main.yml");
        final File itemPickerFile = new File(directory, "item_picker.yml");
        final File vaultFile = new File(directory, "vault.yml");

        final boolean mainExists = mainFile.exists();
        final boolean itemPickerExists = itemPickerFile.exists();
        final boolean vaultExists = vaultFile.exists();

        main = create(mainFile, "menus/main.yml");
        itemPicker = create(itemPickerFile, "menus/item_picker.yml");
        vault = create(vaultFile, "menus/vault.yml");

        if (legacyMessages != null) {
            if (!mainExists) migrateMain(legacyMessages, legacyConfig);
            if (!itemPickerExists) migrateItemPicker(legacyMessages, legacyConfig);
            if (!vaultExists) migrateVault(legacyMessages, legacyConfig);
            removeLegacySections(legacyMessages);
        }

        removeLegacyConfigOptions();
    }

    public static boolean reload() {
        boolean success = true;
        success &= main.reload();
        success &= itemPicker.reload();
        success &= vault.reload();
        return success;
    }

    private static Config create(@NotNull File file, @NotNull String resource) {
        return new Config(file, AxVaults.getInstance().getResource(resource), GeneralSettings.builder().setUseDefaults(false).build(), LoaderSettings.builder().setAutoUpdate(true).build(), DumperSettings.DEFAULT, UpdaterSettings.builder().setKeepAll(true).setVersioning(new BasicVersioning("version")).build());
    }

    private static void migrateMain(@NotNull Config legacyMessages, @Nullable Config legacyConfig) {
        boolean changed = false;

        final int rows = legacyConfig == null ? 0 : legacyConfig.getInt("vault-selector-rows", 0);
        if (rows > 0) {
            main.set("rows", Math.max(2, Math.min(6, rows)));
            changed = true;
        }

        changed |= copyValue(legacyMessages, "guis.selector.title", main, "title");
        changed |= copySection(legacyMessages, "guis.selector.item-owned", main, "item-owned");
        changed |= copySection(legacyMessages, "guis.selector.item-locked", main, "item-locked");

        if (legacyMessages.getSection("gui-items") != null) {
            changed |= copyButton(legacyMessages, "gui-items.previous-page", main, "buttons.previous-page");
            changed |= copyButton(legacyMessages, "gui-items.next-page", main, "buttons.next-page");
            changed |= copyButton(legacyMessages, "gui-items.close", main, "buttons.close");
        }

        if (changed) main.save();
    }

    private static void migrateItemPicker(@NotNull Config legacyMessages, @Nullable Config legacyConfig) {
        boolean changed = false;

        final int rows = legacyConfig == null ? 0 : legacyConfig.getInt("item-picker-rows", 0);
        if (rows > 0) {
            itemPicker.set("rows", Math.max(2, Math.min(6, rows)));
            changed = true;
        }

        changed |= copyValue(legacyMessages, "guis.item-picker.title", itemPicker, "title");

        if (legacyMessages.getSection("gui-items") != null) {
            changed |= copyButton(legacyMessages, "gui-items.previous-page", itemPicker, "buttons.previous-page");
            changed |= copyButton(legacyMessages, "gui-items.next-page", itemPicker, "buttons.next-page");
            changed |= copyButton(legacyMessages, "gui-items.back", itemPicker, "buttons.back");
        }

        if (changed) itemPicker.save();
    }

    private static void migrateVault(@NotNull Config legacyMessages, @Nullable Config legacyConfig) {
        boolean changed = false;

        final int rows = legacyConfig == null ? 0 : legacyConfig.getInt("vault-storage-rows", 0);
        if (rows > 0) {
            vault.set("rows", Math.max(1, Math.min(6, rows)));
            changed = true;
        }

        changed |= copyValue(legacyMessages, "guis.vault.title", vault, "title");

        if (changed) vault.save();
    }

    private static void removeLegacySections(@NotNull Config legacyMessages) {
        if (legacyMessages.getSection("guis") == null && legacyMessages.getSection("gui-items") == null) return;

        MESSAGES.remove("guis");
        MESSAGES.remove("gui-items");
        MESSAGES.save();
        LogUtils.info("Migrated menu settings from messages.yml to the menus directory!");
    }

    private static void removeLegacyConfigOptions() {
        boolean changed = false;
        for (String key : new String[]{"vault-selector-rows", "item-picker-rows", "vault-storage-rows"}) {
            if (CONFIG.get(key) == null) continue;
            CONFIG.remove(key);
            changed = true;
        }

        if (changed) CONFIG.save();
    }

    private static boolean copyButton(@NotNull Config source, @NotNull String sourcePath, @NotNull Config target, @NotNull String targetPath) {
        if (!copySection(source, sourcePath, target, targetPath)) {
            // the button did not exist in the old messages file, keep it hidden
            target.set(targetPath + ".enabled", false);
        }
        return true;
    }

    private static boolean copyValue(@NotNull Config source, @NotNull String sourcePath, @NotNull Config target, @NotNull String targetPath) {
        final Object value = source.get(sourcePath);
        if (value == null) return false;

        target.set(targetPath, value);
        return true;
    }

    private static boolean copySection(@NotNull Config source, @NotNull String sourcePath, @NotNull Config target, @NotNull String targetPath) {
        final Section section = source.getSection(sourcePath);
        if (section == null) return false;

        copySection(section, target, targetPath);
        return true;
    }

    private static void copySection(@NotNull Section source, @NotNull Config target, @NotNull String targetPath) {
        for (Object keyObject : source.getKeys()) {
            final String key = String.valueOf(keyObject);
            final Block<?> block = source.getBlock(key);
            if (block == null) continue;

            if (block instanceof Section section) {
                copySection(section, target, targetPath + "." + key);
            } else {
                target.set(targetPath + "." + key, block.getStoredValue());
            }
        }
    }

    public static Config getMain() {
        return main;
    }

    public static Config getItemPicker() {
        return itemPicker;
    }

    public static Config getVault() {
        return vault;
    }
}
