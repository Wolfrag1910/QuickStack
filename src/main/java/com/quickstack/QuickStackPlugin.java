package com.quickstack;

import com.quickstack.command.QuickStackCommand;
import com.quickstack.listener.StationListener;
import com.quickstack.listener.TerminalGuiListener;
import com.quickstack.logic.QuickStackService;
import com.quickstack.model.SortMode;
import com.quickstack.model.StationData;
import com.quickstack.storage.StationManager;
import com.quickstack.terminal.TerminalService;
import com.quickstack.util.ItemFactory;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class QuickStackPlugin extends JavaPlugin {

    private ItemFactory itemFactory;
    private StationManager stationManager;
    private QuickStackService quickStackService;
    private TerminalService terminalService;

    private NamespacedKey stationRecipeKey;
    private NamespacedKey terminalRecipeKey;
    private NamespacedKey wandRecipeKey;

    private int defaultRange = 16;
    private int maxRange = 64;
    private String distanceMode = "SPHERE";
    private int maxChestsPerStation = -1;
    private boolean includeHotbar = false;
    private boolean fillEmptySlots = true;
    private boolean allowUnstackables = false;
    private boolean particlesEnabled = true;
    private boolean soundsEnabled = true;
    private boolean craftingEnabled = true;
    private Set<Material> allowedContainers = EnumSet.of(Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL);

    private boolean terminalAllowNewItemsDeposit = true;
    private boolean terminalAllowOverflowToEmptyChest = true;
    private SortMode defaultTerminalSort = SortMode.COUNT_DESC;
    private int terminalSliderMax = 256;
    private int terminalMaxLinkRange = -1;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.itemFactory = new ItemFactory(this);
        this.stationManager = new StationManager(this);
        this.quickStackService = new QuickStackService(this);
        this.terminalService = new TerminalService(this);

        this.stationRecipeKey = new NamespacedKey(this, "quick_stack_station_recipe");
        this.terminalRecipeKey = new NamespacedKey(this, "storage_terminal_recipe");
        this.wandRecipeKey = new NamespacedKey(this, "quick_stack_linker_recipe");

        reloadSettings();
        stationManager.load();

        getServer().getPluginManager().registerEvents(new StationListener(this), this);
        getServer().getPluginManager().registerEvents(new TerminalGuiListener(this, terminalService), this);

        QuickStackCommand cmd = new QuickStackCommand(this);
        PluginCommand pluginCommand = getCommand("quickstack");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(cmd);
            pluginCommand.setTabCompleter(cmd);
        }

        getLogger().info("QuickStack " + getPluginMeta().getVersion() + " enabled! Default range: " + defaultRange + " (" + distanceMode + ").");
    }

    @Override
    public void onDisable() {
        if (terminalService != null) {
            terminalService.closeAllViewers();
        }
        if (stationManager != null) {
            stationManager.save();
        }
    }

    public void reloadSettings() {
        reloadConfig();

        maxRange = Math.max(1, getConfig().getInt("max-range", 64));
        defaultRange = Math.max(1, Math.min(getConfig().getInt("default-range", 16), maxRange));
        String mode = getConfig().getString("distance-mode", "SPHERE");
        distanceMode = "CUBE".equalsIgnoreCase(mode) ? "CUBE" : "SPHERE";
        maxChestsPerStation = getConfig().getInt("max-chests-per-station", -1);
        includeHotbar = getConfig().getBoolean("include-hotbar", false);
        fillEmptySlots = getConfig().getBoolean("fill-empty-slots-in-matching-chest", true);
        allowUnstackables = getConfig().getBoolean("allow-unstackables", false);
        particlesEnabled = getConfig().getBoolean("effects.particles", true);
        soundsEnabled = getConfig().getBoolean("effects.sounds", true);
        craftingEnabled = getConfig().getBoolean("crafting.enabled", true);

        terminalAllowNewItemsDeposit = getConfig().getBoolean("terminal.allow-new-items-deposit", true);
        terminalAllowOverflowToEmptyChest = getConfig().getBoolean("terminal.allow-overflow-to-empty-chest", true);
        defaultTerminalSort = SortMode.fromConfig(getConfig().getString("terminal.default-sort", "COUNT_DESC"));
        terminalSliderMax = Math.max(2, getConfig().getInt("terminal.custom-amount-slider-max", 256));
        terminalMaxLinkRange = getConfig().getInt("terminal.max-link-range", -1);

        Set<Material> parsed = EnumSet.noneOf(Material.class);
        List<String> rawContainers = getConfig().getStringList("allowed-containers");
        for (String name : rawContainers) {
            Material mat = Material.matchMaterial(name);
            if (mat != null && mat.isBlock()) {
                parsed.add(mat);
            } else {
                getLogger().warning("Ignoring unknown container material in config.yml: " + name);
            }
        }
        if (parsed.isEmpty()) {
            parsed = EnumSet.of(Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL);
        }
        allowedContainers = parsed;

        syncRecipes();
    }

    private void syncRecipes() {
        Bukkit.removeRecipe(stationRecipeKey);
        Bukkit.removeRecipe(terminalRecipeKey);
        Bukkit.removeRecipe(wandRecipeKey);

        if (!craftingEnabled) {
            return;
        }

        ShapedRecipe stationRecipe = new ShapedRecipe(stationRecipeKey, itemFactory.createStationItem());
        stationRecipe.shape("SPS", "ACA", "SSS");
        stationRecipe.setIngredient('S', Material.STONE_BRICKS);
        stationRecipe.setIngredient('P', Material.ENDER_PEARL);
        stationRecipe.setIngredient('A', Material.AMETHYST_SHARD);
        stationRecipe.setIngredient('C', Material.CHEST);
        Bukkit.addRecipe(stationRecipe);

        ShapedRecipe terminalRecipe = new ShapedRecipe(terminalRecipeKey, itemFactory.createTerminalItem());
        terminalRecipe.shape("GPG", "ALA", "BCB");
        terminalRecipe.setIngredient('G', Material.GLASS_PANE);
        terminalRecipe.setIngredient('P', Material.ENDER_PEARL);
        terminalRecipe.setIngredient('A', Material.AMETHYST_SHARD);
        terminalRecipe.setIngredient('L', Material.LECTERN);
        terminalRecipe.setIngredient('B', Material.STONE_BRICKS);
        terminalRecipe.setIngredient('C', Material.CHEST);
        Bukkit.addRecipe(terminalRecipe);

        ShapedRecipe wandRecipe = new ShapedRecipe(wandRecipeKey, itemFactory.createWandItem());
        wandRecipe.shape("P", "A", "R");
        wandRecipe.setIngredient('P', Material.ENDER_PEARL);
        wandRecipe.setIngredient('A', Material.AMETHYST_SHARD);
        wandRecipe.setIngredient('R', Material.STICK);
        Bukkit.addRecipe(wandRecipe);
    }

    public int getEffectiveTerminalLinkRange(StationData station) {
        if (terminalMaxLinkRange > 0) {
            return terminalMaxLinkRange;
        }
        return station.getEffectiveRange(defaultRange, maxRange);
    }

    public ItemFactory getItemFactory() {
        return itemFactory;
    }

    public StationManager getStationManager() {
        return stationManager;
    }

    public QuickStackService getQuickStackService() {
        return quickStackService;
    }

    public TerminalService getTerminalService() {
        return terminalService;
    }

    public int getDefaultRange() {
        return defaultRange;
    }

    public int getMaxRange() {
        return maxRange;
    }

    public String getDistanceMode() {
        return distanceMode;
    }

    public int getMaxChestsPerStation() {
        return maxChestsPerStation;
    }

    public boolean isIncludeHotbar() {
        return includeHotbar;
    }

    public boolean isFillEmptySlots() {
        return fillEmptySlots;
    }

    public boolean isAllowUnstackables() {
        return allowUnstackables;
    }

    public boolean isParticlesEnabled() {
        return particlesEnabled;
    }

    public boolean isSoundsEnabled() {
        return soundsEnabled;
    }

    public Set<Material> getAllowedContainers() {
        return allowedContainers;
    }

    public boolean isTerminalAllowNewItemsDeposit() {
        return terminalAllowNewItemsDeposit;
    }

    public boolean isTerminalAllowOverflowToEmptyChest() {
        return terminalAllowOverflowToEmptyChest;
    }

    public SortMode getDefaultTerminalSort() {
        return defaultTerminalSort;
    }

    public int getTerminalSliderMax() {
        return terminalSliderMax;
    }
}
