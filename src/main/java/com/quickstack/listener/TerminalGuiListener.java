package com.quickstack.listener;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.StationData;
import com.quickstack.model.TerminalSession;
import com.quickstack.terminal.TerminalHolder;
import com.quickstack.terminal.TerminalService;
import com.quickstack.util.EffectUtil;
import com.quickstack.util.Messages;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class TerminalGuiListener implements Listener {

    private final QuickStackPlugin plugin;
    private final TerminalService terminalService;

    public TerminalGuiListener(QuickStackPlugin plugin, TerminalService terminalService) {
        this.plugin = plugin;
        this.terminalService = terminalService;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof TerminalHolder holder)) {
            return;
        }
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0) {
            return;
        }

        TerminalSession session = holder.getSession();
        StationData station = plugin.getStationManager().getStationById(session.getStationId());
        if (station == null) {
            player.closeInventory();
            Messages.sendActionBar(player, "<red>The linked Quick Stack Station no longer exists.</red>");
            return;
        }

        ClickType click = event.getClick();
        if (click == ClickType.DOUBLE_CLICK) {
            return;
        }

        // Terminal item display grid (0..44)
        if (rawSlot < 45) {
            ItemStack template = holder.getTemplateAt(rawSlot);
            if (template == null) {
                return;
            }
            handleGridClick(player, holder, station, template, click);
            return;
        }

        // Control bar (45..53)
        if (rawSlot < 54) {
            handleControlClick(player, holder, station, rawSlot, click);
            return;
        }

        // Player's own inventory at the bottom
        Inventory clickedInv = event.getClickedInventory();
        if (clickedInv != null && clickedInv.equals(player.getInventory())) {
            int playerSlot = event.getSlot();
            if (playerSlot < 0 || playerSlot > 35) {
                return;
            }
            ItemStack clickedItem = player.getInventory().getItem(playerSlot);
            if (clickedItem == null || clickedItem.getType().isAir()) {
                return;
            }
            if (click == ClickType.LEFT) {
                terminalService.depositSlot(player, station, playerSlot, clickedItem.getAmount());
                terminalService.refreshHolder(holder);
            } else if (click == ClickType.RIGHT) {
                terminalService.depositSlot(player, station, playerSlot, 1);
                terminalService.refreshHolder(holder);
            } else if (click == ClickType.SHIFT_LEFT) {
                terminalService.depositAllMatching(player, station, clickedItem);
                terminalService.refreshHolder(holder);
            }
        }
    }

    private void handleGridClick(Player player, TerminalHolder holder, StationData station, ItemStack template, ClickType click) {
        if (click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
            terminalService.highlightChestsWithItem(player, station, template);
            return;
        }
        if (click == ClickType.SHIFT_LEFT || click == ClickType.MIDDLE) {
            int available = terminalService.countAvailable(station, template);
            int freeSpace = terminalService.calculateFreeSpace(player.getInventory(), template);
            terminalService.getDialogService().openCustomAmountDialog(player, holder.getSession(), template, available, freeSpace);
            return;
        }
        if (click == ClickType.LEFT) {
            terminalService.withdrawItem(player, station, template, Math.max(1, template.getMaxStackSize()));
            terminalService.refreshHolder(holder);
            return;
        }
        if (click == ClickType.RIGHT) {
            int half = Math.max(1, (template.getMaxStackSize() + 1) / 2);
            terminalService.withdrawItem(player, station, template, half);
            terminalService.refreshHolder(holder);
            return;
        }
        if (click == ClickType.SHIFT_RIGHT) {
            terminalService.withdrawItem(player, station, template, 1);
            terminalService.refreshHolder(holder);
        }
    }

    private void handleControlClick(Player player, TerminalHolder holder, StationData station, int slot, ClickType click) {
        TerminalSession session = holder.getSession();
        switch (slot) {
            case 45 -> {
                if (session.getPage() > 0) {
                    session.setPage(session.getPage() - 1);
                    terminalService.refreshHolder(holder);
                    EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.0f, plugin.isSoundsEnabled());
                }
            }
            case 46 -> {
                session.setSortMode(session.getSortMode().next());
                session.setPage(0);
                terminalService.refreshHolder(holder);
                EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.1f, plugin.isSoundsEnabled());
            }
            case 47 -> {
                if (click == ClickType.RIGHT) {
                    if (session.hasSearchQuery()) {
                        session.setSearchQuery("");
                        session.setPage(0);
                        terminalService.reopenWithUpdatedTitle(player, holder);
                        EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 0.9f, plugin.isSoundsEnabled());
                    }
                } else {
                    terminalService.getDialogService().openSearchDialog(player, session);
                }
            }
            case 48 -> {
                session.setCategoryFilter(session.getCategoryFilter().next());
                session.setPage(0);
                terminalService.refreshHolder(holder);
                EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.1f, plugin.isSoundsEnabled());
            }
            case 49 -> {
                EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.4f, 1.0f, plugin.isSoundsEnabled());
            }
            case 50 -> {
                plugin.getQuickStackService().quickStack(player, station);
                terminalService.refreshHolder(holder);
            }
            case 51 -> {
                terminalService.refreshHolder(holder);
                EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.2f, plugin.isSoundsEnabled());
            }
            case 52 -> {
                player.closeInventory();
            }
            case 53 -> {
                if (session.getPage() + 1 < holder.getTotalPages()) {
                    session.setPage(session.getPage() + 1);
                    terminalService.refreshHolder(holder);
                    EffectUtil.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.0f, plugin.isSoundsEnabled());
                }
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof TerminalHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof TerminalHolder holder) {
            terminalService.handleInventoryClose(event.getPlayer().getUniqueId(), holder);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        terminalService.handleQuit(event.getPlayer().getUniqueId());
    }
}
