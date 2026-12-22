package com.quickstack.terminal;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.TerminalSession;
import com.quickstack.util.ItemSearchUtil;
import com.quickstack.util.Messages;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TerminalDialogService {

    private static final int SEARCH_MAX_LENGTH = 64;
    private static final int AMOUNT_TEXT_MAX_LENGTH = 12;

    private final QuickStackPlugin plugin;
    private final TerminalService terminalService;

    public TerminalDialogService(QuickStackPlugin plugin, TerminalService terminalService) {
        this.plugin = plugin;
        this.terminalService = terminalService;
    }

    private ClickCallback.Options singleUseOptions() {
        return ClickCallback.Options.builder()
                .uses(1)
                .lifetime(Duration.ofMinutes(2))
                .build();
    }

    public void openSearchDialog(Player player, TerminalSession session) {
        String initial = session.getSearchQuery();
        if (initial.length() > SEARCH_MAX_LENGTH) {
            initial = initial.substring(0, SEARCH_MAX_LENGTH);
        }

        List<DialogBody> bodies = List.of(
                DialogBody.plainMessage(
                        Component.text("Matches item names, custom names, lore, enchantments, and potion types. Separate words with spaces.", NamedTextColor.GRAY)
                )
        );

        List<DialogInput> inputs = List.of(
                DialogInput.text("query", Component.text("Search Filter", NamedTextColor.AQUA))
                        .width(240)
                        .initial(initial)
                        .maxLength(SEARCH_MAX_LENGTH)
                        .build()
        );

        ActionButton searchBtn = ActionButton.builder(Component.text("Search", NamedTextColor.GREEN))
                .tooltip(Component.text("Apply this search filter", NamedTextColor.GRAY))
                .width(100)
                .action(DialogAction.customClick((view, audience) -> {
                    String query = (view != null) ? view.getText("query") : "";
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        session.setSearchQuery(query);
                        session.setPage(0);
                        terminalService.openWithSession(player, session);
                    });
                }, singleUseOptions()))
                .build();

        ActionButton clearBtn = ActionButton.builder(Component.text("Clear Filter", NamedTextColor.YELLOW))
                .tooltip(Component.text("Show all items again", NamedTextColor.GRAY))
                .width(100)
                .action(DialogAction.customClick((view, audience) -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        session.setSearchQuery("");
                        session.setPage(0);
                        terminalService.openWithSession(player, session);
                    });
                }, singleUseOptions()))
                .build();

        ActionButton cancelBtn = ActionButton.builder(Component.text("Cancel", NamedTextColor.RED))
                .tooltip(Component.text("Return to the Storage Terminal", NamedTextColor.GRAY))
                .width(100)
                .action(DialogAction.customClick((view, audience) -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        terminalService.openWithSession(player, session);
                    });
                }, singleUseOptions()))
                .build();

        DialogBase base = DialogBase.builder(Component.text("Search Storage Terminal", NamedTextColor.GOLD))
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .body(bodies)
                .inputs(inputs)
                .build();

        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(base)
                .type(DialogType.multiAction(List.of(searchBtn, clearBtn))
                        .exitAction(cancelBtn)
                        .columns(2)
                        .build()));

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.showDialog(dialog);
            }
        });
    }

    public void openCustomAmountDialog(Player player, TerminalSession session, ItemStack cleanTemplate, int availableInChests, int freeSpaceInInv) {
        int maxWithdrawable = Math.max(0, Math.min(availableInChests, freeSpaceInInv));
        if (maxWithdrawable <= 0) {
            String reason = (availableInChests <= 0)
                    ? "<red>That item is no longer available in linked chests.</red>"
                    : "<red>Your inventory has no free space for that item.</red>";
            Messages.sendActionBar(player, reason);
            return;
        }

        int sliderCap = Math.max(2, plugin.getTerminalSliderMax());
        int sliderMax = Math.min(maxWithdrawable, sliderCap);
        int defaultAmount = Math.min(cleanTemplate.getMaxStackSize(), maxWithdrawable);
        String itemName = ItemSearchUtil.getDisplayName(cleanTemplate);

        ItemStack preview = cleanTemplate.clone();
        preview.setAmount(1);

        List<DialogBody> bodies = new ArrayList<>();
        bodies.add(DialogBody.item(preview)
                .description(DialogBody.plainMessage(
                        Component.text(itemName, NamedTextColor.GOLD)
                ))
                .showDecorations(false)
                .showTooltip(true)
                .build());
        bodies.add(DialogBody.plainMessage(
                Component.text("Stored: " + String.format(Locale.ROOT, "%,d", availableInChests)
                        + "  |  Fits in inventory: " + String.format(Locale.ROOT, "%,d", freeSpaceInInv), NamedTextColor.GRAY)
        ));

        List<DialogInput> inputs = new ArrayList<>();
        boolean showSlider = sliderMax >= 2;
        if (showSlider) {
            float initialSlider = Math.max(1f, Math.min((float) defaultAmount, (float) sliderMax));
            inputs.add(DialogInput.numberRange("amount_slider", Component.text("Slider Amount", NamedTextColor.AQUA), 1f, (float) sliderMax)
                    .width(240)
                    .step(1f)
                    .initial(initialSlider)
                    .build());
        } else {
            bodies.add(DialogBody.plainMessage(
                    Component.text("Maximum withdrawable right now: 1", NamedTextColor.YELLOW)
            ));
        }

        inputs.add(DialogInput.text("amount_text", Component.text("Exact Amount (optional, or 'all')", NamedTextColor.AQUA))
                .width(240)
                .initial("")
                .maxLength(AMOUNT_TEXT_MAX_LENGTH)
                .build());

        ActionButton withdrawBtn = ActionButton.builder(Component.text("Withdraw", NamedTextColor.GREEN))
                .tooltip(Component.text("Withdraw the chosen amount", NamedTextColor.GRAY))
                .width(105)
                .action(DialogAction.customClick((view, audience) -> {
                    String rawText = (view != null) ? view.getText("amount_text") : null;
                    Float sliderVal = (view != null && showSlider) ? view.getFloat("amount_slider") : null;

                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;

                        int requested;
                        if (rawText != null && !rawText.isBlank()) {
                            String cleaned = rawText.trim().replace(",", "");
                            if ("all".equalsIgnoreCase(cleaned) || "max".equalsIgnoreCase(cleaned)) {
                                requested = Integer.MAX_VALUE;
                            } else {
                                try {
                                    requested = Integer.parseInt(cleaned);
                                } catch (NumberFormatException ex) {
                                    Messages.sendActionBar(player, "<red>Invalid amount: '" + rawText.trim() + "'. Enter a positive number or 'all'.</red>");
                                    terminalService.openWithSession(player, session);
                                    return;
                                }
                            }
                            if (requested <= 0) {
                                Messages.sendActionBar(player, "<red>Amount must be at least 1.</red>");
                                terminalService.openWithSession(player, session);
                                return;
                            }
                        } else if (sliderVal != null) {
                            requested = Math.max(1, Math.round(sliderVal));
                        } else {
                            requested = Math.max(1, defaultAmount);
                        }

                        terminalService.withdrawAndReopen(player, session, cleanTemplate, requested);
                    });
                }, singleUseOptions()))
                .build();

        ActionButton withdrawAllBtn = ActionButton.builder(Component.text("Withdraw All", NamedTextColor.AQUA))
                .tooltip(Component.text("Pull as many as fit in your inventory", NamedTextColor.GRAY))
                .width(105)
                .action(DialogAction.customClick((view, audience) -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        terminalService.withdrawAndReopen(player, session, cleanTemplate, Integer.MAX_VALUE);
                    });
                }, singleUseOptions()))
                .build();

        ActionButton backBtn = ActionButton.builder(Component.text("Back", NamedTextColor.RED))
                .tooltip(Component.text("Return to the Storage Terminal", NamedTextColor.GRAY))
                .width(105)
                .action(DialogAction.customClick((view, audience) -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        terminalService.openWithSession(player, session);
                    });
                }, singleUseOptions()))
                .build();

        DialogBase base = DialogBase.builder(Component.text("Withdraw Custom Amount", NamedTextColor.GOLD))
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .body(bodies)
                .inputs(inputs)
                .build();

        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(base)
                .type(DialogType.multiAction(List.of(withdrawBtn, withdrawAllBtn))
                        .exitAction(backBtn)
                        .columns(2)
                        .build()));

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.showDialog(dialog);
            }
        });
    }
}
