package com.quickstack.listener;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.BlockKey;
import com.quickstack.model.StationData;
import com.quickstack.util.ChestUtil;
import com.quickstack.util.EffectUtil;
import com.quickstack.util.Messages;
import com.quickstack.util.RangeUtil;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class StationListener implements Listener {

    private final QuickStackPlugin plugin;

    public StationListener(QuickStackPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        ItemStack inHand = event.getItemInHand();
        Player player = event.getPlayer();
        BlockKey key = BlockKey.fromBlock(event.getBlockPlaced());

        if (plugin.getItemFactory().isStationItem(inHand)) {
            plugin.getStationManager().createStation(key, player.getUniqueId());
            EffectUtil.spawnBurst(key.toCenterLocation(), Particle.END_ROD, 16, plugin.isParticlesEnabled());
            EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.0f, plugin.isSoundsEnabled());
            Messages.send(player, "<green>Quick Stack Station placed!</green> Right-click it with a <aqua>Quick Stack Linker</aqua> to start linking chests and terminals.");
            return;
        }

        if (plugin.getItemFactory().isTerminalItem(inHand)) {
            plugin.getStationManager().registerTerminal(key);
            EffectUtil.spawnBurst(key.toCenterLocation(), Particle.END_ROD, 16, plugin.isParticlesEnabled());
            EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.25f, plugin.isSoundsEnabled());
            Messages.send(player, "<light_purple>Storage Terminal placed!</light_purple> Select a Station with a <aqua>Quick Stack Linker</aqua>, then right-click this Terminal to link it.");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        BlockKey clickedKey = BlockKey.fromBlock(block);

        StationData stationAtBlock = plugin.getStationManager().getStationAt(clickedKey);
        if (stationAtBlock != null) {
            event.setCancelled(true);
            if (!player.hasPermission("quickstack.use")) {
                Messages.send(player, "<red>You don't have permission to use Quick Stack Stations.</red>");
                return;
            }
            if (plugin.getItemFactory().isWandItem(held)) {
                if (player.isSneaking()) {
                    inspectStation(player, stationAtBlock);
                } else {
                    plugin.getItemFactory().setSelectedStation(held, stationAtBlock);
                    EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.3f, plugin.isSoundsEnabled());
                    EffectUtil.spawnBurst(clickedKey.toCenterLocation(), Particle.HAPPY_VILLAGER, 8, plugin.isParticlesEnabled());
                    Messages.sendActionBar(player, "<aqua>Selected Station:</aqua> <white>" + clickedKey.formatCoords()
                            + "</white> <gray>(" + stationAtBlock.getLinkedChestCount() + " chests, "
                            + stationAtBlock.getLinkedTerminalCount() + " terminals, range "
                            + stationAtBlock.getEffectiveRange(plugin.getDefaultRange(), plugin.getMaxRange()) + ")</gray>");
                }
            } else if (player.isSneaking()) {
                inspectStation(player, stationAtBlock);
            } else {
                plugin.getQuickStackService().quickStack(player, stationAtBlock);
            }
            return;
        }

        if (plugin.getStationManager().isTerminalAt(clickedKey)) {
            event.setCancelled(true);
            if (!player.hasPermission("quickstack.use")) {
                Messages.send(player, "<red>You don't have permission to use Storage Terminals.</red>");
                return;
            }
            if (plugin.getItemFactory().isWandItem(held)) {
                handleTerminalLinking(player, held, clickedKey);
            } else if (player.isSneaking()) {
                inspectTerminal(player, clickedKey);
            } else {
                StationData linked = plugin.getStationManager().getLinkedStationForTerminal(clickedKey);
                if (linked == null) {
                    Messages.sendActionBar(player, "<yellow>Not linked yet! Select a Station with a Quick Stack Linker, then right-click this Terminal.</yellow>");
                    EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f, plugin.isSoundsEnabled());
                    return;
                }
                int maxTermRange = plugin.getEffectiveTerminalLinkRange(linked);
                if (!RangeUtil.isInRange(linked.getLocation(), clickedKey, maxTermRange, plugin.getDistanceMode())) {
                    double dist = RangeUtil.distance(linked.getLocation(), clickedKey, plugin.getDistanceMode());
                    Messages.sendActionBar(player, "<red>Terminal is out of range of its Station (" + String.format(Locale.ROOT, "%.1f", dist) + "/" + maxTermRange + ").</red>");
                    EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
                    return;
                }
                EffectUtil.playSound(player, Sound.BLOCK_CHEST_OPEN, 0.5f, 1.15f, plugin.isSoundsEnabled());
                plugin.getTerminalService().openTerminal(player, linked, clickedKey);
            }
            return;
        }

        if (plugin.getItemFactory().isWandItem(held)
                && ChestUtil.isSupportedContainer(block, plugin.getAllowedContainers())) {
            event.setCancelled(true);
            if (!player.hasPermission("quickstack.use")) {
                Messages.send(player, "<red>You don't have permission to link Magic Chests.</red>");
                return;
            }
            handleChestLinking(player, held, block);
        }
    }

    private void handleTerminalLinking(Player player, ItemStack wand, BlockKey terminalKey) {
        UUID selectedId = plugin.getItemFactory().getSelectedStationId(wand);
        if (selectedId == null) {
            Messages.sendActionBar(player, "<yellow>Right-click a Quick Stack Station first to select it!</yellow>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f, plugin.isSoundsEnabled());
            return;
        }

        StationData selectedStation = plugin.getStationManager().getStationById(selectedId);
        if (selectedStation == null) {
            plugin.getItemFactory().setSelectedStation(wand, null);
            Messages.sendActionBar(player, "<red>Selected station no longer exists. Selection cleared.</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        if (selectedStation.hasTerminal(terminalKey)) {
            plugin.getStationManager().unlinkTerminal(terminalKey);
            EffectUtil.spawnBurst(terminalKey.toCenterLocation(), Particle.PORTAL, 10, plugin.isParticlesEnabled());
            EffectUtil.playSound(player, Sound.BLOCK_LEVER_CLICK, 0.7f, 0.8f, plugin.isSoundsEnabled());
            Messages.sendActionBar(player, "<yellow>Unlinked Storage Terminal.</yellow>");
            return;
        }

        if (!selectedStation.getLocation().world().equals(terminalKey.world())) {
            Messages.sendActionBar(player, "<red>Terminal must be in the same world as the Station!</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        int range = plugin.getEffectiveTerminalLinkRange(selectedStation);
        double dist = RangeUtil.distance(selectedStation.getLocation(), terminalKey, plugin.getDistanceMode());
        if (dist > range + 1e-6) {
            Messages.sendActionBar(player, "<red>Too far! " + String.format(Locale.ROOT, "%.1f", dist) + " blocks away (max range: " + range + ").</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        plugin.getStationManager().linkTerminalToStation(terminalKey, selectedStation);
        EffectUtil.spawnBurst(terminalKey.toCenterLocation(), Particle.HAPPY_VILLAGER, 10, plugin.isParticlesEnabled());
        EffectUtil.spawnLinkBeam(selectedStation.getLocation(), terminalKey, Particle.END_ROD, plugin.isParticlesEnabled());
        EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.4f, plugin.isSoundsEnabled());
        Messages.sendActionBar(player, "<green>Linked Storage Terminal!</green> <gray>(" + selectedStation.getLinkedTerminalCount()
                + " terminal" + (selectedStation.getLinkedTerminalCount() == 1 ? "" : "s") + ", distance "
                + String.format(Locale.ROOT, "%.1f", dist) + "/" + range + ")</gray>");
    }

    private void handleChestLinking(Player player, ItemStack wand, Block chestBlock) {
        UUID selectedId = plugin.getItemFactory().getSelectedStationId(wand);
        if (selectedId == null) {
            Messages.sendActionBar(player, "<yellow>Right-click a Quick Stack Station first to select it!</yellow>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f, plugin.isSoundsEnabled());
            return;
        }

        StationData station = plugin.getStationManager().getStationById(selectedId);
        if (station == null) {
            plugin.getItemFactory().setSelectedStation(wand, null);
            Messages.sendActionBar(player, "<red>Selected station no longer exists. Selection cleared.</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        List<BlockKey> halves = ChestUtil.getAllHalves(chestBlock);
        boolean alreadyLinked = false;
        for (BlockKey half : halves) {
            if (station.unlinkChest(half)) {
                alreadyLinked = true;
            }
        }

        if (alreadyLinked) {
            plugin.getStationManager().save();
            EffectUtil.spawnBurst(chestBlock.getLocation().add(0.5, 0.5, 0.5), Particle.PORTAL, 10, plugin.isParticlesEnabled());
            EffectUtil.playSound(player, Sound.BLOCK_LEVER_CLICK, 0.7f, 0.8f, plugin.isSoundsEnabled());
            Messages.sendActionBar(player, "<yellow>Unlinked chest.</yellow> <gray>(" + station.getLinkedChestCount() + " linked)</gray>");
            plugin.getTerminalService().refreshViewersForStation(station.getId(), null);
            return;
        }

        BlockKey canonical = ChestUtil.getCanonicalKey(chestBlock);
        int range = station.getEffectiveRange(plugin.getDefaultRange(), plugin.getMaxRange());
        String mode = plugin.getDistanceMode();

        if (!station.getLocation().world().equals(canonical.world())) {
            Messages.sendActionBar(player, "<red>Chest must be in the same world as the station!</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        double dist = RangeUtil.distance(station.getLocation(), canonical, mode);
        if (dist > range + 1e-6) {
            String formatted = String.format(Locale.ROOT, "%.1f", dist);
            Messages.sendActionBar(player, "<red>Too far! " + formatted + " blocks away (max range: " + range + ").</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        int maxChests = plugin.getMaxChestsPerStation();
        if (maxChests > 0 && station.getLinkedChestCount() >= maxChests) {
            Messages.sendActionBar(player, "<red>This station reached its limit of " + maxChests + " linked chests.</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return;
        }

        station.linkChest(canonical);
        plugin.getStationManager().save();
        EffectUtil.spawnBurst(canonical.toCenterLocation(), Particle.HAPPY_VILLAGER, 10, plugin.isParticlesEnabled());
        EffectUtil.spawnLinkBeam(station.getLocation(), canonical, Particle.END_ROD, plugin.isParticlesEnabled());
        EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.4f, plugin.isSoundsEnabled());
        Messages.sendActionBar(player, "<green>Linked Magic Chest!</green> <gray>(" + station.getLinkedChestCount()
                + " linked, distance " + String.format(Locale.ROOT, "%.1f", dist) + "/" + range + ")</gray>");
        plugin.getTerminalService().refreshViewersForStation(station.getId(), null);
    }

    private void inspectStation(Player player, StationData station) {
        int range = station.getEffectiveRange(plugin.getDefaultRange(), plugin.getMaxRange());
        String mode = plugin.getDistanceMode();

        Messages.send(player, "<gold>Quick Stack Station</gold> at <white>" + station.getLocation().formatCoords() + "</white>");
        Messages.send(player, "<gray>Range:</gray> <white>" + range + " blocks</white> <dark_gray>(" + mode + ")</dark_gray> <gray>| Chests:</gray> <white>"
                + station.getLinkedChestCount() + "</white> <gray>| Terminals:</gray> <white>" + station.getLinkedTerminalCount() + "</white>");

        for (BlockKey chestKey : station.getLinkedChests()) {
            boolean inRange = RangeUtil.isInRange(station.getLocation(), chestKey, range, mode);
            Particle p = inRange ? Particle.HAPPY_VILLAGER : Particle.CRIT;
            EffectUtil.spawnLinkBeam(station.getLocation(), chestKey, p, plugin.isParticlesEnabled());
        }
        int termRange = plugin.getEffectiveTerminalLinkRange(station);
        for (BlockKey termKey : station.getLinkedTerminals()) {
            boolean inRange = RangeUtil.isInRange(station.getLocation(), termKey, termRange, mode);
            Particle p = inRange ? Particle.END_ROD : Particle.CRIT;
            EffectUtil.spawnLinkBeam(station.getLocation(), termKey, p, plugin.isParticlesEnabled());
        }
        EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.1f, plugin.isSoundsEnabled());
    }

    private void inspectTerminal(Player player, BlockKey terminalKey) {
        StationData linked = plugin.getStationManager().getLinkedStationForTerminal(terminalKey);
        if (linked == null) {
            Messages.send(player, "<light_purple>Storage Terminal</light_purple> at <white>" + terminalKey.formatCoords() + "</white> — <yellow>Not linked to any Station.</yellow>");
            return;
        }
        int termRange = plugin.getEffectiveTerminalLinkRange(linked);
        double dist = RangeUtil.distance(linked.getLocation(), terminalKey, plugin.getDistanceMode());
        boolean inRange = dist <= termRange + 1e-6;
        Messages.send(player, "<light_purple>Storage Terminal</light_purple> linked to Station at <white>" + linked.getLocation().formatCoords() + "</white>");
        Messages.send(player, "<gray>Distance:</gray> <white>" + String.format(Locale.ROOT, "%.1f", dist) + "/" + termRange
                + "</white> <gray>| Chests:</gray> <white>" + linked.getLinkedChestCount() + "</white>"
                + (inRange ? "" : " <red>(out of range)</red>"));
        EffectUtil.spawnLinkBeam(terminalKey, linked.getLocation(), inRange ? Particle.END_ROD : Particle.CRIT, plugin.isParticlesEnabled());
        EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.2f, plugin.isSoundsEnabled());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        BlockKey key = BlockKey.fromBlock(block);

        StationData removed = plugin.getStationManager().removeStation(key);
        if (removed != null) {
            plugin.getTerminalService().closeViewersForStation(removed.getId());
            if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
                event.setDropItems(false);
                block.getWorld().dropItemNaturally(
                        block.getLocation().add(0.5, 0.5, 0.5),
                        plugin.getItemFactory().createStationItem()
                );
            }
            Messages.send(event.getPlayer(), "<yellow>Removed Quick Stack Station</yellow> <gray>("
                    + removed.getLinkedChestCount() + " chest links and "
                    + removed.getLinkedTerminalCount() + " terminal links cleared).</gray>");
            return;
        }

        if (plugin.getStationManager().removeTerminal(key)) {
            if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
                event.setDropItems(false);
                block.getWorld().dropItemNaturally(
                        block.getLocation().add(0.5, 0.5, 0.5),
                        plugin.getItemFactory().createTerminalItem()
                );
            }
            Messages.send(event.getPlayer(), "<yellow>Removed Storage Terminal.</yellow>");
            return;
        }

        if (ChestUtil.isSupportedContainer(block, plugin.getAllowedContainers())) {
            BlockKey survivingHalf = ChestUtil.getOtherHalf(block);
            plugin.getStationManager().handleChestRemoved(key, survivingHalf);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        handleExplosion(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        handleExplosion(event.blockList());
    }

    private void handleExplosion(List<Block> blocks) {
        Set<BlockKey> destroyedKeys = new HashSet<>();
        for (Block block : blocks) {
            destroyedKeys.add(BlockKey.fromBlock(block));
        }
        for (Block block : blocks) {
            BlockKey key = BlockKey.fromBlock(block);
            StationData removedStation = plugin.getStationManager().removeStation(key);
            if (removedStation != null) {
                plugin.getTerminalService().closeViewersForStation(removedStation.getId());
            }
            plugin.getStationManager().removeTerminal(key);
            if (ChestUtil.isSupportedContainer(block, plugin.getAllowedContainers())) {
                BlockKey other = ChestUtil.getOtherHalf(block);
                if (other != null && destroyedKeys.contains(other)) {
                    other = null;
                }
                plugin.getStationManager().handleChestRemoved(key, other);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) {
            BlockKey key = BlockKey.fromBlock(block);
            if (plugin.getStationManager().getStationAt(key) != null || plugin.getStationManager().isTerminalAt(key)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block block : event.getBlocks()) {
            BlockKey key = BlockKey.fromBlock(block);
            if (plugin.getStationManager().getStationAt(key) != null || plugin.getStationManager().isTerminalAt(key)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (ItemStack ingredient : event.getInventory().getMatrix()) {
            if (plugin.getItemFactory().isWandItem(ingredient)
                    || plugin.getItemFactory().isStationItem(ingredient)
                    || plugin.getItemFactory().isTerminalItem(ingredient)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }
}
