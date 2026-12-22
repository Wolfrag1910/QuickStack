package com.quickstack.terminal;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.BlockKey;
import com.quickstack.model.CategoryFilter;
import com.quickstack.model.SortMode;
import com.quickstack.model.StationData;
import com.quickstack.model.TerminalSession;
import com.quickstack.util.ChestUtil;
import com.quickstack.util.EffectUtil;
import com.quickstack.util.ItemSearchUtil;
import com.quickstack.util.Messages;
import com.quickstack.util.RangeUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TerminalService {

    private static final int GRID_SIZE = 45;
    private static final int GUI_SIZE = 54;

    private record ChestEntry(BlockKey canonicalKey, Inventory inventory) {
    }

    private record ScanResult(List<ChestEntry> validChests, int unloaded, int outOfRange, int staleRemoved) {
    }

    private static final class AggregatedItem {
        final ItemStack template;
        final String displayName;
        final Set<BlockKey> chests = new LinkedHashSet<>();
        int totalCount;

        AggregatedItem(ItemStack template) {
            this.template = template;
            this.displayName = ItemSearchUtil.getDisplayName(template);
        }
    }

    private final QuickStackPlugin plugin;
    private final TerminalDialogService dialogService;
    private final Map<UUID, TerminalHolder> activeViewers = new HashMap<>();

    public TerminalService(QuickStackPlugin plugin) {
        this.plugin = plugin;
        this.dialogService = new TerminalDialogService(plugin, this);
    }

    public TerminalDialogService getDialogService() {
        return dialogService;
    }

    public void openTerminal(Player player, StationData station, BlockKey terminalLocation) {
        TerminalSession session = new TerminalSession(station.getId(), terminalLocation, plugin.getDefaultTerminalSort());
        openWithSession(player, session);
    }

    public void openWithSession(Player player, TerminalSession session) {
        StationData station = plugin.getStationManager().getStationById(session.getStationId());
        if (station == null) {
            Messages.sendActionBar(player, "<red>The linked Quick Stack Station no longer exists.</red>");
            return;
        }

        TerminalHolder holder = new TerminalHolder(player.getUniqueId(), session);
        Inventory inv = Bukkit.createInventory(holder, GUI_SIZE, buildTitle(session));
        holder.setInventory(inv);
        populateGui(holder, station);

        activeViewers.put(player.getUniqueId(), holder);
        player.openInventory(inv);
    }

    public void refreshHolder(TerminalHolder holder) {
        StationData station = plugin.getStationManager().getStationById(holder.getSession().getStationId());
        if (station == null) {
            Player p = Bukkit.getPlayer(holder.getPlayerId());
            if (p != null && p.isOnline()) {
                p.closeInventory();
                Messages.sendActionBar(p, "<red>The linked Quick Stack Station was removed.</red>");
            }
            activeViewers.remove(holder.getPlayerId());
            return;
        }
        populateGui(holder, station);
    }

    public void refreshViewersForStation(UUID stationId, UUID excludePlayer) {
        List<TerminalHolder> toRefresh = new ArrayList<>();
        for (TerminalHolder holder : activeViewers.values()) {
            if (holder.getSession().getStationId().equals(stationId)
                    && (excludePlayer == null || !holder.getPlayerId().equals(excludePlayer))) {
                toRefresh.add(holder);
            }
        }
        for (TerminalHolder holder : toRefresh) {
            Player viewer = Bukkit.getPlayer(holder.getPlayerId());
            if (viewer != null && viewer.isOnline()
                    && viewer.getOpenInventory().getTopInventory().getHolder() instanceof TerminalHolder open
                    && open == holder) {
                refreshHolder(holder);
            } else {
                activeViewers.remove(holder.getPlayerId());
            }
        }
    }

    public void closeViewersForStation(UUID stationId) {
        List<UUID> toClose = new ArrayList<>();
        for (Map.Entry<UUID, TerminalHolder> entry : activeViewers.entrySet()) {
            if (entry.getValue().getSession().getStationId().equals(stationId)) {
                toClose.add(entry.getKey());
            }
        }
        for (UUID uuid : toClose) {
            activeViewers.remove(uuid);
            Player viewer = Bukkit.getPlayer(uuid);
            if (viewer != null && viewer.isOnline()
                    && viewer.getOpenInventory().getTopInventory().getHolder() instanceof TerminalHolder) {
                viewer.closeInventory();
                Messages.sendActionBar(viewer, "<red>Storage Terminal closed: linked Station was removed.</red>");
            }
        }
    }

    public void closeAllViewers() {
        List<UUID> all = new ArrayList<>(activeViewers.keySet());
        activeViewers.clear();
        for (UUID uuid : all) {
            Player viewer = Bukkit.getPlayer(uuid);
            if (viewer != null && viewer.isOnline()
                    && viewer.getOpenInventory().getTopInventory().getHolder() instanceof TerminalHolder) {
                viewer.closeInventory();
            }
        }
    }

    public void handleInventoryClose(UUID playerId, TerminalHolder closedHolder) {
        TerminalHolder current = activeViewers.get(playerId);
        if (current == closedHolder) {
            activeViewers.remove(playerId);
        }
    }

    public void handleQuit(UUID playerId) {
        activeViewers.remove(playerId);
    }

    public void reopenWithUpdatedTitle(Player player, TerminalHolder holder) {
        openWithSession(player, holder.getSession());
    }

    public void withdrawAndReopen(Player player, TerminalSession session, ItemStack cleanTemplate, int requested) {
        StationData station = plugin.getStationManager().getStationById(session.getStationId());
        if (station == null) {
            Messages.sendActionBar(player, "<red>The linked Quick Stack Station no longer exists.</red>");
            return;
        }
        withdrawItem(player, station, cleanTemplate, requested);
        openWithSession(player, session);
    }

    public int countAvailable(StationData station, ItemStack cleanTemplate) {
        ScanResult scan = scanLinkedChests(station);
        int total = 0;
        for (ChestEntry chest : scan.validChests()) {
            Inventory inv = chest.inventory();
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (stack != null && !stack.getType().isAir() && stack.isSimilar(cleanTemplate)) {
                    total += stack.getAmount();
                }
            }
        }
        return total;
    }

    public int calculateFreeSpace(PlayerInventory inv, ItemStack template) {
        int maxStack = Math.max(1, template.getMaxStackSize());
        int space = 0;
        for (int slot = 0; slot <= 35; slot++) {
            ItemStack existing = inv.getItem(slot);
            if (existing == null || existing.getType().isAir()) {
                space += maxStack;
            } else if (existing.isSimilar(template)) {
                space += Math.max(0, maxStack - existing.getAmount());
            }
        }
        return space;
    }

    public int withdrawItem(Player player, StationData station, ItemStack cleanTemplate, int requestedAmount) {
        if (requestedAmount <= 0) {
            return 0;
        }
        ScanResult scan = scanLinkedChests(station);
        int freeSpace = calculateFreeSpace(player.getInventory(), cleanTemplate);
        if (freeSpace <= 0) {
            Messages.sendActionBar(player, "<red>Your inventory is full!</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return 0;
        }

        int target = Math.min(requestedAmount, freeSpace);
        int remaining = target;
        List<ItemStack> pulledStacks = new ArrayList<>();
        Set<BlockKey> chestsTouched = new LinkedHashSet<>();

        for (ChestEntry chest : scan.validChests()) {
            if (remaining <= 0) break;
            Inventory inv = chest.inventory();
            for (int i = inv.getSize() - 1; i >= 0 && remaining > 0; i--) {
                ItemStack existing = inv.getItem(i);
                if (existing == null || existing.getType().isAir() || !existing.isSimilar(cleanTemplate)) {
                    continue;
                }
                int take = Math.min(remaining, existing.getAmount());
                ItemStack taken = existing.clone();
                taken.setAmount(take);
                pulledStacks.add(taken);

                int left = existing.getAmount() - take;
                if (left <= 0) {
                    inv.setItem(i, null);
                } else {
                    existing.setAmount(left);
                    inv.setItem(i, existing);
                }
                remaining -= take;
                chestsTouched.add(chest.canonicalKey());
            }
        }

        if (pulledStacks.isEmpty()) {
            Messages.sendActionBar(player, "<yellow>Item is no longer stored in linked chests.</yellow>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.9f, plugin.isSoundsEnabled());
            return 0;
        }

        int actuallyGiven = 0;
        List<ItemStack> leftovers = new ArrayList<>();
        for (ItemStack pulled : pulledStacks) {
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(pulled);
            int overflowAmount = 0;
            for (ItemStack ov : overflow.values()) {
                overflowAmount += ov.getAmount();
                leftovers.add(ov);
            }
            actuallyGiven += (pulled.getAmount() - overflowAmount);
        }

        if (!leftovers.isEmpty()) {
            // Re-insert any unexpected leftovers back into linked chests (or drop safely if unavailable).
            for (ItemStack leftover : leftovers) {
                int rem = leftover.getAmount();
                for (ChestEntry chest : scan.validChests()) {
                    if (rem <= 0) break;
                    Map<Integer, ItemStack> notFit = chest.inventory().addItem(leftover);
                    if (notFit.isEmpty()) {
                        rem = 0;
                    } else {
                        int still = 0;
                        for (ItemStack nf : notFit.values()) still += nf.getAmount();
                        rem = still;
                        leftover.setAmount(rem);
                    }
                }
                if (rem > 0) {
                    leftover.setAmount(rem);
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                }
            }
        }

        if (actuallyGiven > 0) {
            String itemName = ItemSearchUtil.getDisplayName(cleanTemplate);
            Messages.sendActionBar(player, "<green>Withdrew <white>" + String.format(Locale.ROOT, "%,d", actuallyGiven)
                    + "x</white> " + itemName + "</green>");
            EffectUtil.playSound(player, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.15f, plugin.isSoundsEnabled());
            refreshViewersForStation(station.getId(), player.getUniqueId());
        }
        return actuallyGiven;
    }

    public int depositSlot(Player player, StationData station, int playerSlot, int maxAmount) {
        PlayerInventory playerInv = player.getInventory();
        ItemStack source = playerInv.getItem(playerSlot);
        if (source == null || source.getType().isAir()) {
            return 0;
        }
        if (plugin.getItemFactory().isWandItem(source)) {
            Messages.sendActionBar(player, "<yellow>You can't deposit the Quick Stack Linker from this menu.</yellow>");
            return 0;
        }

        ScanResult scan = scanLinkedChests(station);
        if (scan.validChests().isEmpty()) {
            Messages.sendActionBar(player, "<red>No loaded in-range chests linked to this Station.</red>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f, plugin.isSoundsEnabled());
            return 0;
        }

        int attempt = Math.min(source.getAmount(), Math.max(1, maxAmount));
        DepositOutcome outcome = depositIntoChests(scan.validChests(), source, attempt);

        if (outcome.moved <= 0) {
            String reason = outcome.hadMatch
                    ? "<yellow>Matching chests are full (or overflow is disabled).</yellow>"
                    : "<yellow>No empty chest slot available for this new item.</yellow>";
            Messages.sendActionBar(player, reason);
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.9f, plugin.isSoundsEnabled());
            return 0;
        }

        String name = ItemSearchUtil.getDisplayName(source);
        int leftInSlot = source.getAmount() - outcome.moved;
        if (leftInSlot <= 0) {
            playerInv.setItem(playerSlot, null);
        } else {
            source.setAmount(leftInSlot);
            playerInv.setItem(playerSlot, source);
        }
        String tag = outcome.seededNew ? " <aqua>(new item seeded!)</aqua>" : "";
        Messages.sendActionBar(player, "<green>Stored <white>" + String.format(Locale.ROOT, "%,d", outcome.moved)
                + "x</white> " + name + " in " + outcome.chestsTouched.size() + " chest"
                + (outcome.chestsTouched.size() == 1 ? "" : "s") + ".</green>" + tag);
        EffectUtil.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.3f, plugin.isSoundsEnabled());
        for (BlockKey chestKey : outcome.chestsTouched) {
            EffectUtil.spawnLinkBeam(station.getLocation(), chestKey, Particle.END_ROD, plugin.isParticlesEnabled());
        }
        refreshViewersForStation(station.getId(), player.getUniqueId());
        return outcome.moved;
    }

    public int depositAllMatching(Player player, StationData station, ItemStack reference) {
        if (reference == null || reference.getType().isAir()) {
            return 0;
        }
        if (plugin.getItemFactory().isWandItem(reference)) {
            Messages.sendActionBar(player, "<yellow>You can't deposit the Quick Stack Linker from this menu.</yellow>");
            return 0;
        }

        ScanResult scan = scanLinkedChests(station);
        if (scan.validChests().isEmpty()) {
            Messages.sendActionBar(player, "<red>No loaded in-range chests linked to this Station.</red>");
            return 0;
        }

        ItemStack matchRef = reference.clone();
        String name = ItemSearchUtil.getDisplayName(matchRef);
        PlayerInventory playerInv = player.getInventory();
        int totalMoved = 0;
        boolean anySeeded = false;
        Set<BlockKey> touched = new LinkedHashSet<>();

        for (int slot = 0; slot <= 35; slot++) {
            ItemStack item = playerInv.getItem(slot);
            if (item == null || item.getType().isAir() || !item.isSimilar(matchRef)) {
                continue;
            }
            DepositOutcome outcome = depositIntoChests(scan.validChests(), item, item.getAmount());
            if (outcome.moved <= 0) {
                break;
            }
            int left = item.getAmount() - outcome.moved;
            if (left <= 0) {
                playerInv.setItem(slot, null);
            } else {
                item.setAmount(left);
                playerInv.setItem(slot, item);
            }
            totalMoved += outcome.moved;
            if (outcome.seededNew) anySeeded = true;
            touched.addAll(outcome.chestsTouched);
        }

        if (totalMoved > 0) {
            String tag = anySeeded ? " <aqua>(new item seeded!)</aqua>" : "";
            Messages.sendActionBar(player, "<green>Stored <white>" + String.format(Locale.ROOT, "%,d", totalMoved)
                    + "x</white> " + name + " across " + touched.size() + " chest"
                    + (touched.size() == 1 ? "" : "s") + ".</green>" + tag);
            EffectUtil.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.3f, plugin.isSoundsEnabled());
            for (BlockKey chestKey : touched) {
                EffectUtil.spawnLinkBeam(station.getLocation(), chestKey, Particle.END_ROD, plugin.isParticlesEnabled());
            }
            refreshViewersForStation(station.getId(), player.getUniqueId());
        } else {
            Messages.sendActionBar(player, "<yellow>No room in linked chests for " + name + ".</yellow>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.9f, plugin.isSoundsEnabled());
        }
        return totalMoved;
    }

    public void highlightChestsWithItem(Player player, StationData station, ItemStack cleanTemplate) {
        ScanResult scan = scanLinkedChests(station);
        int foundChests = 0;
        for (ChestEntry chest : scan.validChests()) {
            Inventory inv = chest.inventory();
            boolean has = false;
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s != null && !s.getType().isAir() && s.isSimilar(cleanTemplate)) {
                    has = true;
                    break;
                }
            }
            if (has) {
                foundChests++;
                EffectUtil.spawnLinkBeam(station.getLocation(), chest.canonicalKey(), Particle.HAPPY_VILLAGER, plugin.isParticlesEnabled());
                EffectUtil.spawnBurst(chest.canonicalKey().toCenterLocation(), Particle.END_ROD, 12, plugin.isParticlesEnabled());
            }
        }
        String name = ItemSearchUtil.getDisplayName(cleanTemplate);
        Messages.sendActionBar(player, "<aqua>Highlighted <white>" + foundChests + "</white> chest"
                + (foundChests == 1 ? "" : "s") + " holding " + name + ".</aqua>");
        EffectUtil.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.3f, plugin.isSoundsEnabled());
    }

    private record DepositOutcome(int moved, boolean hadMatch, boolean seededNew, Set<BlockKey> chestsTouched) {
    }

    private DepositOutcome depositIntoChests(List<ChestEntry> chests, ItemStack source, int amountToDeposit) {
        int remaining = amountToDeposit;
        int moved = 0;
        Set<BlockKey> touched = new LinkedHashSet<>();

        List<ChestEntry> matchingChests = new ArrayList<>();
        List<ChestEntry> otherChests = new ArrayList<>();

        for (ChestEntry chest : chests) {
            boolean matches = false;
            Inventory inv = chest.inventory();
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s != null && !s.getType().isAir() && s.isSimilar(source)) {
                    matches = true;
                    break;
                }
            }
            if (matches) {
                matchingChests.add(chest);
            } else {
                otherChests.add(chest);
            }
        }

        boolean hadMatch = !matchingChests.isEmpty();

        // Tier 1: Top up existing partial stacks of the exact same item
        for (ChestEntry chest : matchingChests) {
            if (remaining <= 0) break;
            Inventory inv = chest.inventory();
            for (int i = 0; i < inv.getSize() && remaining > 0; i++) {
                ItemStack existing = inv.getItem(i);
                if (existing == null || existing.getType().isAir() || !existing.isSimilar(source)) {
                    continue;
                }
                int space = existing.getMaxStackSize() - existing.getAmount();
                if (space <= 0) {
                    continue;
                }
                int move = Math.min(remaining, space);
                existing.setAmount(existing.getAmount() + move);
                inv.setItem(i, existing);
                remaining -= move;
                moved += move;
                touched.add(chest.canonicalKey());
            }
        }

        // Tier 2: Fill empty slots inside chests that already contain that item
        if (remaining > 0 && plugin.isFillEmptySlots()) {
            for (ChestEntry chest : matchingChests) {
                if (remaining <= 0) break;
                int placed = placeIntoEmptySlots(chest, source, remaining, touched);
                remaining -= placed;
                moved += placed;
            }
        }

        // Tier 3: Seed a brand-new item OR overflow into any other linked chest with free space
        boolean seededNew = false;
        boolean allowTier3 = (!hadMatch && plugin.isTerminalAllowNewItemsDeposit())
                || (hadMatch && plugin.isTerminalAllowOverflowToEmptyChest());
        if (remaining > 0 && allowTier3) {
            int beforeTier3 = moved;
            for (ChestEntry chest : otherChests) {
                if (remaining <= 0) break;
                int placed = placeIntoEmptySlots(chest, source, remaining, touched);
                remaining -= placed;
                moved += placed;
            }
            if (!hadMatch && moved > beforeTier3) {
                seededNew = true;
            }
        }

        return new DepositOutcome(moved, hadMatch, seededNew, touched);
    }

    private int placeIntoEmptySlots(ChestEntry chest, ItemStack source, int remaining, Set<BlockKey> touched) {
        Inventory inv = chest.inventory();
        int maxStack = Math.max(1, source.getMaxStackSize());
        int placed = 0;
        for (int i = 0; i < inv.getSize() && remaining > 0; i++) {
            ItemStack existing = inv.getItem(i);
            if (existing != null && !existing.getType().isAir()) {
                continue;
            }
            int move = Math.min(remaining, maxStack);
            ItemStack deposit = source.clone();
            deposit.setAmount(move);
            inv.setItem(i, deposit);
            remaining -= move;
            placed += move;
            touched.add(chest.canonicalKey());
        }
        return placed;
    }

    private ScanResult scanLinkedChests(StationData station) {
        int effectiveRange = station.getEffectiveRange(plugin.getDefaultRange(), plugin.getMaxRange());
        String mode = plugin.getDistanceMode();

        List<ChestEntry> valid = new ArrayList<>();
        Set<BlockKey> seenCanonical = new LinkedHashSet<>();
        List<BlockKey> staleLinks = new ArrayList<>();
        int unloaded = 0;
        int outOfRange = 0;

        for (BlockKey chestKey : station.getLinkedChests()) {
            if (!chestKey.isChunkLoaded()) {
                unloaded++;
                continue;
            }
            Block block = chestKey.toBlock();
            if (!ChestUtil.isSupportedContainer(block, plugin.getAllowedContainers())) {
                staleLinks.add(chestKey);
                continue;
            }
            BlockKey canonical = ChestUtil.getCanonicalKey(block);
            if (!seenCanonical.add(canonical)) {
                continue;
            }
            if (!RangeUtil.isInRange(station.getLocation(), canonical, effectiveRange, mode)
                    && !RangeUtil.isInRange(station.getLocation(), chestKey, effectiveRange, mode)) {
                outOfRange++;
                continue;
            }
            Inventory inv = ChestUtil.getLiveInventory(block);
            if (inv == null) {
                staleLinks.add(chestKey);
                continue;
            }
            valid.add(new ChestEntry(canonical, inv));
        }

        if (!staleLinks.isEmpty()) {
            for (BlockKey stale : staleLinks) {
                station.unlinkChest(stale);
            }
            plugin.getStationManager().save();
        }

        return new ScanResult(valid, unloaded, outOfRange, staleLinks.size());
    }

    private void populateGui(TerminalHolder holder, StationData station) {
        Inventory inv = holder.getInventory();
        TerminalSession session = holder.getSession();

        inv.clear();
        holder.clearSlotMappings();

        ScanResult scan = scanLinkedChests(station);
        List<AggregatedItem> aggregated = aggregateItems(scan.validChests());

        int totalUniqueAll = aggregated.size();
        long totalItemsAll = 0;
        for (AggregatedItem agg : aggregated) {
            totalItemsAll += agg.totalCount;
        }

        // Apply category + search filters
        List<AggregatedItem> filtered = new ArrayList<>();
        CategoryFilter cat = session.getCategoryFilter();
        String query = session.getSearchQuery();
        for (AggregatedItem agg : aggregated) {
            int maxStack = agg.template.getMaxStackSize();
            if (cat == CategoryFilter.STACKABLE && maxStack <= 1) {
                continue;
            }
            if (cat == CategoryFilter.UNSTACKABLE && maxStack > 1) {
                continue;
            }
            if (!ItemSearchUtil.matchesQuery(agg.template, query)) {
                continue;
            }
            filtered.add(agg);
        }

        // Sort
        Comparator<AggregatedItem> comparator = switch (session.getSortMode()) {
            case COUNT_DESC -> Comparator.comparingInt((AggregatedItem a) -> a.totalCount).reversed()
                    .thenComparing(a -> a.displayName, String.CASE_INSENSITIVE_ORDER);
            case COUNT_ASC -> Comparator.comparingInt((AggregatedItem a) -> a.totalCount)
                    .thenComparing(a -> a.displayName, String.CASE_INSENSITIVE_ORDER);
            case NAME_ASC -> Comparator.comparing((AggregatedItem a) -> a.displayName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Comparator.comparingInt((AggregatedItem a) -> a.totalCount).reversed());
            case TYPE -> Comparator.comparing((AggregatedItem a) -> a.template.getType().name())
                    .thenComparing(a -> a.displayName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Comparator.comparingInt((AggregatedItem a) -> a.totalCount).reversed());
        };
        filtered.sort(comparator);

        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) GRID_SIZE));
        holder.setTotalPages(totalPages);
        if (session.getPage() >= totalPages) {
            session.setPage(totalPages - 1);
        }

        int startIndex = session.getPage() * GRID_SIZE;
        int endIndex = Math.min(filtered.size(), startIndex + GRID_SIZE);

        for (int i = startIndex; i < endIndex; i++) {
            int slot = i - startIndex;
            AggregatedItem agg = filtered.get(i);
            holder.setSlotEntry(slot, agg.template, agg.totalCount);
            inv.setItem(slot, buildDisplayIcon(agg));
        }

        renderControlBar(inv, holder, station, scan, totalUniqueAll, totalItemsAll, filtered.size());
    }

    private List<AggregatedItem> aggregateItems(List<ChestEntry> chests) {
        Map<Material, List<AggregatedItem>> byMaterial = new HashMap<>();
        List<AggregatedItem> all = new ArrayList<>();

        for (ChestEntry chest : chests) {
            Inventory inv = chest.inventory();
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (stack == null || stack.getType().isAir()) {
                    continue;
                }
                List<AggregatedItem> bucket = byMaterial.computeIfAbsent(stack.getType(), k -> new ArrayList<>());
                AggregatedItem match = null;
                for (AggregatedItem candidate : bucket) {
                    if (candidate.template.isSimilar(stack)) {
                        match = candidate;
                        break;
                    }
                }
                if (match == null) {
                    ItemStack cleanTemplate = stack.clone();
                    cleanTemplate.setAmount(1);
                    match = new AggregatedItem(cleanTemplate);
                    bucket.add(match);
                    all.add(match);
                }
                match.totalCount += stack.getAmount();
                match.chests.add(chest.canonicalKey());
            }
        }
        return all;
    }

    private ItemStack buildDisplayIcon(AggregatedItem agg) {
        ItemStack icon = agg.template.clone();
        int visualStack = Math.min(Math.max(1, agg.totalCount), Math.max(1, agg.template.getMaxStackSize()));
        icon.setAmount(visualStack);

        ItemMeta meta = icon.getItemMeta();
        if (meta != null) {
            List<Component> lore = (meta.hasLore() && meta.lore() != null)
                    ? new ArrayList<>(meta.lore())
                    : new ArrayList<>();
            lore.add(Component.empty());
            lore.add(Component.text("Total: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
                    .append(Component.text(String.format(Locale.ROOT, "%,d", agg.totalCount), NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false))
                    .append(Component.text(" across " + agg.chests.size() + " chest" + (agg.chests.size() == 1 ? "" : "s"), NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)));
            lore.add(Component.text("Left-click: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
                    .append(Component.text("Take stack  |  ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))
                    .append(Component.text("Right-click: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false))
                    .append(Component.text("Take half", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
            lore.add(Component.text("Shift+Right: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
                    .append(Component.text("Take 1  |  ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))
                    .append(Component.text("Shift+Left / Mid: ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false))
                    .append(Component.text("Custom amount", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
            lore.add(Component.text("Drop (Q): ", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
                    .append(Component.text("Highlight chest(s)", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
            meta.lore(lore);
            icon.setItemMeta(meta);
        }
        return icon;
    }

    private void renderControlBar(Inventory inv, TerminalHolder holder, StationData station, ScanResult scan,
                                  int totalUniqueAll, long totalItemsAll, int filteredCount) {
        TerminalSession session = holder.getSession();
        ItemStack filler = makeControlItem(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "));
        for (int s = 45; s <= 53; s++) {
            inv.setItem(s, filler);
        }

        // Slot 45: Previous Page
        if (session.getPage() > 0) {
            inv.setItem(45, makeControlItem(
                    Material.ARROW,
                    Component.text("Previous Page", NamedTextColor.YELLOW),
                    Component.text("Go to page " + session.getPage() + " of " + holder.getTotalPages(), NamedTextColor.GRAY)
            ));
        }

        // Slot 46: Sort toggle
        List<Component> sortLore = new ArrayList<>();
        for (SortMode m : SortMode.values()) {
            if (m == session.getSortMode()) {
                sortLore.add(Component.text("▸ " + m.getLabel(), NamedTextColor.GREEN));
            } else {
                sortLore.add(Component.text("  " + m.getLabel(), NamedTextColor.DARK_GRAY));
            }
        }
        sortLore.add(Component.empty());
        sortLore.add(Component.text("Click to cycle sort order", NamedTextColor.GRAY));
        inv.setItem(46, makeControlItem(Material.COMPASS, Component.text("Sort Order", NamedTextColor.GOLD), sortLore));

        // Slot 47: Search Dialog button
        List<Component> searchLore = new ArrayList<>();
        if (session.hasSearchQuery()) {
            searchLore.add(Component.text("Active: ", NamedTextColor.GRAY)
                    .append(Component.text("\"" + session.getSearchQuery() + "\"", NamedTextColor.YELLOW)));
        } else {
            searchLore.add(Component.text("Active: None", NamedTextColor.DARK_GRAY));
        }
        searchLore.add(Component.empty());
        searchLore.add(Component.text("Left-click: Open search pop-up", NamedTextColor.AQUA));
        searchLore.add(Component.text("Right-click: Clear filter", NamedTextColor.GRAY));
        inv.setItem(47, makeControlItem(Material.SPYGLASS, Component.text("Search Items", NamedTextColor.AQUA), searchLore));

        // Slot 48: Category filter
        List<Component> catLore = new ArrayList<>();
        for (CategoryFilter cf : CategoryFilter.values()) {
            if (cf == session.getCategoryFilter()) {
                catLore.add(Component.text("▸ " + cf.getLabel(), NamedTextColor.GREEN));
            } else {
                catLore.add(Component.text("  " + cf.getLabel(), NamedTextColor.DARK_GRAY));
            }
        }
        catLore.add(Component.empty());
        catLore.add(Component.text("Click to cycle category", NamedTextColor.GRAY));
        inv.setItem(48, makeControlItem(session.getCategoryFilter().getIcon(), Component.text("Category Filter", NamedTextColor.LIGHT_PURPLE), catLore));

        // Slot 49: Station info
        int effRange = station.getEffectiveRange(plugin.getDefaultRange(), plugin.getMaxRange());
        List<Component> infoLore = new ArrayList<>();
        infoLore.add(Component.text("Page: ", NamedTextColor.GRAY)
                .append(Component.text((session.getPage() + 1) + " / " + holder.getTotalPages(), NamedTextColor.WHITE)));
        infoLore.add(Component.text("Showing: ", NamedTextColor.GRAY)
                .append(Component.text(filteredCount + " / " + totalUniqueAll + " item types", NamedTextColor.WHITE)));
        infoLore.add(Component.text("Total items: ", NamedTextColor.GRAY)
                .append(Component.text(String.format(Locale.ROOT, "%,d", totalItemsAll), NamedTextColor.YELLOW)));
        infoLore.add(Component.text("Chests: ", NamedTextColor.GRAY)
                .append(Component.text(scan.validChests().size() + " active", NamedTextColor.GREEN))
                .append(Component.text(" / " + station.getLinkedChestCount() + " linked", NamedTextColor.DARK_GRAY)));
        if (scan.unloaded() > 0 || scan.outOfRange() > 0) {
            infoLore.add(Component.text("Skipped: " + scan.unloaded() + " unloaded, " + scan.outOfRange() + " out of range", NamedTextColor.RED));
        }
        infoLore.add(Component.text("Range: ", NamedTextColor.GRAY)
                .append(Component.text(effRange + " blocks (" + plugin.getDistanceMode() + ")", NamedTextColor.WHITE)));
        infoLore.add(Component.empty());
        infoLore.add(Component.text("Click items in YOUR inventory:", NamedTextColor.DARK_AQUA));
        infoLore.add(Component.text("Left: Store stack | Right: Store 1", NamedTextColor.GRAY));
        infoLore.add(Component.text("Shift+Left: Store all matching", NamedTextColor.GRAY));
        inv.setItem(49, makeControlItem(Material.BOOK, Component.text("Storage Overview", NamedTextColor.GOLD), infoLore));

        // Slot 50: Quick Stack button
        inv.setItem(50, makeControlItem(
                Material.HOPPER,
                Component.text("Quick Stack", NamedTextColor.GREEN),
                Component.text("Deposit matching items from your", NamedTextColor.GRAY),
                Component.text("inventory into linked chests.", NamedTextColor.GRAY)
        ));

        // Slot 51: Refresh
        inv.setItem(51, makeControlItem(
                Material.SUNFLOWER,
                Component.text("Refresh", NamedTextColor.YELLOW),
                Component.text("Re-scan all loaded linked chests", NamedTextColor.GRAY)
        ));

        // Slot 52: Close
        inv.setItem(52, makeControlItem(
                Material.BARRIER,
                Component.text("Close", NamedTextColor.RED)
        ));

        // Slot 53: Next Page
        if (session.getPage() + 1 < holder.getTotalPages()) {
            inv.setItem(53, makeControlItem(
                    Material.ARROW,
                    Component.text("Next Page", NamedTextColor.YELLOW),
                    Component.text("Go to page " + (session.getPage() + 2) + " of " + holder.getTotalPages(), NamedTextColor.GRAY)
            ));
        }
    }

    private Component buildTitle(TerminalSession session) {
        if (session.hasSearchQuery()) {
            String shown = session.getSearchQuery();
            if (shown.length() > 14) {
                shown = shown.substring(0, 14) + "…";
            }
            return Component.text("Terminal • ", NamedTextColor.DARK_PURPLE)
                    .append(Component.text("\"" + shown + "\"", NamedTextColor.DARK_AQUA));
        }
        return Component.text("Storage Terminal", NamedTextColor.DARK_PURPLE);
    }

    private ItemStack makeControlItem(Material mat, Component name, Component... lore) {
        return makeControlItem(mat, name, List.of(lore));
    }

    private ItemStack makeControlItem(Material mat, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name.decoration(TextDecoration.ITALIC, false));
            if (lore != null && !lore.isEmpty()) {
                List<Component> cleanLore = new ArrayList<>(lore.size());
                for (Component line : lore) {
                    cleanLore.add(line.decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(cleanLore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }
}
