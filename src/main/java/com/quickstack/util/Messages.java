package com.quickstack.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class Messages {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String PREFIX = "<gray>[<aqua>QuickStack</aqua>]</gray> ";

    private Messages() {
    }

    public static Component parse(String miniMessage) {
        return MM.deserialize(miniMessage);
    }

    public static void send(CommandSender sender, String miniMessage) {
        sender.sendMessage(MM.deserialize(PREFIX + miniMessage));
    }

    public static void sendActionBar(Player player, String miniMessage) {
        player.sendActionBar(MM.deserialize(miniMessage));
    }
}
