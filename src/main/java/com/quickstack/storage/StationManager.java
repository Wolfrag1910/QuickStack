package com.quickstack.storage;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.BlockKey;
import com.quickstack.model.StationData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class StationManager {

    private final QuickStackPlugin plugin;
    private final File file;
    private final Map<UUID, StationData> stationsById = new LinkedHashMap<>();
    private final Map<BlockKey, StationData> stationsByLocation = new HashMap<>();
    private final Set<BlockKey> placedTerminals = new LinkedHashSet<>();
    private final Map<BlockKey, UUID> terminalToStation = new HashMap<>();

    public StationManager(QuickStackPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stations.yml");
    }

    public void load() {
        stationsById.clear();
        stationsByLocation.clear();
        placedTerminals.clear();
        terminalToStation.clear();

        if (!file.exists()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        for (String termRaw : yaml.getStringList("terminals")) {
            BlockKey termKey = BlockKey.deserialize(termRaw);
            if (termKey != null) {
                placedTerminals.add(termKey);
            }
        }

        ConfigurationSection section = yaml.getConfigurationSection("stations");
        if (section != null) {
            for (String idRaw : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(idRaw);
                if (entry == null) {
                    continue;
                }

                UUID id;
                try {
                    id = UUID.fromString(idRaw);
                } catch (IllegalArgumentException ex) {
                    plugin.getLogger().warning("Skipping station with invalid UUID: " + idRaw);
                    continue;
                }

                BlockKey location = BlockKey.deserialize(entry.getString("location"));
                if (location == null) {
                    plugin.getLogger().warning("Skipping station with invalid location: " + idRaw);
                    continue;
                }

                UUID owner = null;
                String ownerRaw = entry.getString("owner");
                if (ownerRaw != null && !ownerRaw.isBlank()) {
                    try {
                        owner = UUID.fromString(ownerRaw);
                    } catch (IllegalArgumentException ignored) {
                        owner = null;
                    }
                }

                Integer customRange = entry.contains("custom-range") ? entry.getInt("custom-range") : null;
                StationData data = new StationData(id, location, owner, customRange);

                for (String chestRaw : entry.getStringList("linked-chests")) {
                    BlockKey chestKey = BlockKey.deserialize(chestRaw);
                    if (chestKey != null) {
                        data.linkChest(chestKey);
                    }
                }

                for (String termRaw : entry.getStringList("linked-terminals")) {
                    BlockKey termKey = BlockKey.deserialize(termRaw);
                    if (termKey != null) {
                        if (terminalToStation.containsKey(termKey)) {
                            plugin.getLogger().warning("Terminal at " + termKey.formatCoords() + " was linked to multiple stations; keeping first link.");
                            continue;
                        }
                        placedTerminals.add(termKey);
                        data.linkTerminal(termKey);
                        terminalToStation.put(termKey, id);
                    }
                }

                stationsById.put(id, data);
                stationsByLocation.put(location, data);
            }
        }

        plugin.getLogger().info("Loaded " + stationsById.size() + " Quick Stack Station(s) and " + placedTerminals.size() + " Storage Terminal(s).");
    }

    public void save() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data folder to save stations.yml.");
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();

        List<String> terminalList = new ArrayList<>();
        for (BlockKey term : placedTerminals) {
            terminalList.add(term.serialize());
        }
        yaml.set("terminals", terminalList);

        for (StationData station : stationsById.values()) {
            String path = "stations." + station.getId();
            yaml.set(path + ".location", station.getLocation().serialize());
            if (station.getOwner() != null) {
                yaml.set(path + ".owner", station.getOwner().toString());
            }
            if (station.getCustomRange() != null) {
                yaml.set(path + ".custom-range", station.getCustomRange());
            }

            List<String> chestList = new ArrayList<>();
            for (BlockKey chest : station.getLinkedChests()) {
                chestList.add(chest.serialize());
            }
            yaml.set(path + ".linked-chests", chestList);

            List<String> linkedTermList = new ArrayList<>();
            for (BlockKey term : station.getLinkedTerminals()) {
                linkedTermList.add(term.serialize());
            }
            yaml.set(path + ".linked-terminals", linkedTermList);
        }

        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save stations.yml: " + ex.getMessage());
        }
    }

    public StationData createStation(BlockKey location, UUID owner) {
        StationData existing = stationsByLocation.get(location);
        if (existing != null) {
            return existing;
        }
        StationData station = new StationData(UUID.randomUUID(), location, owner, null);
        stationsById.put(station.getId(), station);
        stationsByLocation.put(location, station);
        save();
        return station;
    }

    public StationData removeStation(BlockKey location) {
        StationData removed = stationsByLocation.remove(location);
        if (removed != null) {
            stationsById.remove(removed.getId());
            for (BlockKey termKey : removed.getLinkedTerminals()) {
                terminalToStation.remove(termKey);
            }
            save();
        }
        return removed;
    }

    public StationData getStationById(UUID id) {
        return (id == null) ? null : stationsById.get(id);
    }

    public StationData getStationAt(BlockKey location) {
        return (location == null) ? null : stationsByLocation.get(location);
    }

    public Collection<StationData> getAllStations() {
        return Collections.unmodifiableCollection(stationsById.values());
    }

    public void registerTerminal(BlockKey location) {
        if (location != null && placedTerminals.add(location)) {
            save();
        }
    }

    public boolean isTerminalAt(BlockKey location) {
        return location != null && placedTerminals.contains(location);
    }

    public StationData getLinkedStationForTerminal(BlockKey terminalLocation) {
        if (terminalLocation == null) {
            return null;
        }
        UUID stationId = terminalToStation.get(terminalLocation);
        if (stationId == null) {
            return null;
        }
        return stationsById.get(stationId);
    }

    public void linkTerminalToStation(BlockKey terminalLocation, StationData station) {
        placedTerminals.add(terminalLocation);
        UUID previousId = terminalToStation.put(terminalLocation, station.getId());
        if (previousId != null && !previousId.equals(station.getId())) {
            StationData previous = stationsById.get(previousId);
            if (previous != null) {
                previous.unlinkTerminal(terminalLocation);
            }
        }
        station.linkTerminal(terminalLocation);
        save();
    }

    public boolean unlinkTerminal(BlockKey terminalLocation) {
        UUID stationId = terminalToStation.remove(terminalLocation);
        if (stationId == null) {
            return false;
        }
        StationData station = stationsById.get(stationId);
        if (station != null) {
            station.unlinkTerminal(terminalLocation);
        }
        save();
        return true;
    }

    public boolean removeTerminal(BlockKey terminalLocation) {
        boolean existed = placedTerminals.remove(terminalLocation);
        UUID stationId = terminalToStation.remove(terminalLocation);
        if (stationId != null) {
            StationData station = stationsById.get(stationId);
            if (station != null) {
                station.unlinkTerminal(terminalLocation);
            }
            existed = true;
        }
        if (existed) {
            save();
        }
        return existed;
    }

    public int handleChestRemoved(BlockKey brokenKey, BlockKey survivingOtherHalf) {
        int changed = 0;
        for (StationData station : stationsById.values()) {
            if (station.unlinkChest(brokenKey)) {
                if (survivingOtherHalf != null) {
                    station.linkChest(survivingOtherHalf);
                }
                changed++;
            }
        }
        if (changed > 0) {
            save();
        }
        return changed;
    }
}
