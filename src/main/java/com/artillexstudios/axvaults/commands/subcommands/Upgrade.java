package com.artillexstudios.axvaults.commands.subcommands;

import com.artillexstudios.axapi.utils.logging.LogUtils;
import com.artillexstudios.axvaults.utils.PermissionUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

import static com.artillexstudios.axvaults.AxVaults.CONFIG;
import static com.artillexstudios.axvaults.AxVaults.MESSAGEUTILS;

public enum Upgrade {
    INSTANCE;

    public void execute(CommandSender sender, Player target, int amount) {
        if (CONFIG.getInt("permission-mode", 0) != 1) {
            MESSAGEUTILS.sendLang(sender, "upgrade.permission-mode");
            return;
        }

        if (amount < 1 || amount > 10000) {
            MESSAGEUTILS.sendLang(sender, "commands.out-of-range", Map.of("%number%", String.valueOf(amount), "%min%", "1", "%max%", "10000"));
            return;
        }

        final int oldVault = PermissionUtils.getHighestVault(target);
        if (oldVault < 0) {
            MESSAGEUTILS.sendLang(sender, "upgrade.already-max");
            return;
        }

        final String addCommand = CONFIG.getString("vault-upgrade.add-command", "");
        if (addCommand.isBlank()) {
            MESSAGEUTILS.sendLang(sender, "upgrade.not-configured");
            return;
        }

        final int newVault = oldVault + amount;

        // add the new permission first, so the player can't lose access if the remove command fails
        if (!runCommand("vault-upgrade.add-command", target, oldVault, newVault)) {
            MESSAGEUTILS.sendLang(sender, "upgrade.failed");
            return;
        }

        if (oldVault > 0 && !runCommand("vault-upgrade.remove-command", target, oldVault, newVault)) {
            LogUtils.warn("Failed to remove the old axvaults.vault.{} permission from {}!", oldVault, target.getName());
        }

        target.recalculatePermissions();

        final Map<String, String> replacements = Map.of(
                "%player%", target.getName(),
                "%old%", String.valueOf(oldVault),
                "%new%", String.valueOf(newVault)
        );

        if (sender.equals(target)) {
            MESSAGEUTILS.sendLang(sender, "upgrade.success-self", replacements);
        } else {
            MESSAGEUTILS.sendLang(sender, "upgrade.success", replacements);
        }
    }

    private boolean runCommand(String path, Player target, int oldVault, int newVault) {
        final String command = CONFIG.getString(path, "");
        if (command.isBlank()) return true;

        return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command
                .replace("%player%", target.getName())
                .replace("%old%", String.valueOf(oldVault))
                .replace("%new%", String.valueOf(newVault)));
    }
}
