package com.quickstack.command;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.BlockKey;
import com.quickstack.model.StationData;
import com.quickstack.util.Messages;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class QuickStackCommand implements CommandExecutor, TabCompleter {

    private final QuickStackPlugin plugin;

    public QuickStackCommand(QuickStackPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            sendHelp(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "station" -> {
                if (!checkAdminAndPlayer(sender)) return true;
                Player player = (Player) sender;
                giveOrDrop(player, plugin.getItemFactory().createStationItem());
                Messages.send(player, "<green>Gave you a <gold>Quick Stack Station</gold>.</green>");
            }
            case "terminal" -> {
                if (!checkAdminAndPlayer(sender)) return true;
                Player player = (Player) sender;
                giveOrDrop(player, plugin.getItemFactory().createTerminalItem());
                Messages.send(player, "<green>Gave you a <light_purple>Storage Terminal</light_purple>.</green>");
            }
            case "wand", "linker" -> {
                if (!checkAdminAndPlayer(sender)) return true;
                Player player = (Player) sender;
                giveOrDrop(player, plugin.getItemFactory().createWandItem());
                Messages.send(player, "<green>Gave you a <aqua>Quick Stack Linker</aqua>.</green>");
            }
            case "range" -> {
                if (!checkAdminAndPlayer(sender)) return true;
                if (args.length < 2) {
                    Messages.send(sender, "<yellow>Usage: /" + label + " range <blocks|reset></yellow>");
                    return true;
                }
                Player player = (Player) sender;
                Block target = player.getTargetBlockExact(8);
                if (target == null) {
                    Messages.send(player, "<red>Look directly at a Quick Stack Station (within 8 blocks).</red>");
                    return true;
                }
                StationData station = plugin.getStationManager().getStationAt(BlockKey.fromBlock(target));
                if (station == null) {
                    Messages.send(player, "<red>That block is not a Quick Stack Station.</red>");
                    return true;
                }
                if ("reset".equalsIgnoreCase(args[1])) {
                    station.setCustomRange(null);
                    plugin.getStationManager().save();
                    Messages.send(player, "<green>Station range reset to server default (" + plugin.getDefaultRange() + " blocks).</green>");
                    return true;
                }
                int value;
                try {
                    value = Integer.parseInt(args[1]);
                } catch (NumberFormatException ex) {
                    Messages.send(player, "<red>Please enter a whole number between 1 and " + plugin.getMaxRange() + ".</red>");
                    return true;
                }
                if (value < 1 || value > plugin.getMaxRange()) {
                    Messages.send(player, "<red>Range must be between 1 and " + plugin.getMaxRange() + " blocks.</red>");
                    return true;
                }
                station.setCustomRange(value);
                plugin.getStationManager().save();
                Messages.send(player, "<green>Set this station's range to <white>" + value + " blocks</white>.</green>");
            }
            case "reload" -> {
                if (!sender.hasPermission("quickstack.admin")) {
                    Messages.send(sender, "<red>You don't have permission to run this command.</red>");
                    return true;
                }
                plugin.reloadSettings();
                Messages.send(sender, "<green>Reloaded config.yml! Default range: <white>" + plugin.getDefaultRange()
                        + "</white> (" + plugin.getDistanceMode() + "), default sort: <white>"
                        + plugin.getDefaultTerminalSort().name() + "</white>.</green>");
            }
            default -> sendHelp(sender, label);
        }
        return true;
    }

    private boolean checkAdminAndPlayer(CommandSender sender) {
        if (!sender.hasPermission("quickstack.admin")) {
            Messages.send(sender, "<red>You don't have permission to run this command.</red>");
            return false;
        }
        if (!(sender instanceof Player)) {
            Messages.send(sender, "<red>This command can only be run by a player.</red>");
            return false;
        }
        return true;
    }

    private void giveOrDrop(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }

    private void sendHelp(CommandSender sender, String label) {
        Messages.send(sender, "<gold>QuickStack Usage</gold>");
        Messages.send(sender, "<gray>• Right-click a Station with a Linker to select it, then right-click chests/barrels or Storage Terminals to link/unlink.</gray>");
        Messages.send(sender, "<gray>• Right-click a Station to quick-stack matching items; right-click a Storage Terminal to browse, search, withdraw & deposit.</gray>");
        Messages.send(sender, "<gray>• Sneak + Right-click either block to inspect links and show particle beams.</gray>");
        if (sender.hasPermission("quickstack.admin")) {
            Messages.send(sender, "<white>/" + label + " station</white> <gray>- Get a Quick Stack Station</gray>");
            Messages.send(sender, "<white>/" + label + " terminal</white> <gray>- Get a Storage Terminal</gray>");
            Messages.send(sender, "<white>/" + label + " wand</white> <gray>- Get a Quick Stack Linker</gray>");
            Messages.send(sender, "<white>/" + label + " range <blocks|reset></white> <gray>- Override looked-at station range</gray>");
            Messages.send(sender, "<white>/" + label + " reload</white> <gray>- Reload config.yml</gray>");
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            options.add("help");
            if (sender.hasPermission("quickstack.admin")) {
                options.add("station");
                options.add("terminal");
                options.add("wand");
                options.add("range");
                options.add("reload");
            }
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (String opt : options) {
                if (opt.startsWith(prefix)) {
                    out.add(opt);
                }
            }
        } else if (args.length == 2 && "range".equalsIgnoreCase(args[0]) && sender.hasPermission("quickstack.admin")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (String opt : List.of("reset", "8", "16", "24", "32")) {
                if (opt.startsWith(prefix)) {
                    out.add(opt);
                }
            }
        }
        return out;
    }
}
