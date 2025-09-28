package com.yourname.barrierwalls.manager;

import com.yourname.barrierwalls.BarrierWallsPlugin;
import com.yourname.barrierwalls.model.Wall;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Enhanced WallManager with multi-language support, anti-spam, and team bypass system
 */
public class WallManager {
    
    private final BarrierWallsPlugin plugin;
    private final Map<String, Wall> walls;
    private final Map<UUID, Location> firstCornerSelections;
    private final Map<UUID, Location> secondCornerSelections;
    
    // Anti-spam system
    private final Map<UUID, Long> lastMessageTime;
    private final Map<String, Long> lastConsoleMessageTime;
    private static final long MESSAGE_COOLDOWN = 2500; // 2.5 seconds
    private static final long CONSOLE_COOLDOWN = 8000; // 8 seconds
    
    // Configuration cache
    private boolean wallsEnabled;
    private boolean debugEnabled;
    private Material selectionTool;
    private Map<String, String> messages;
    
    // Team bypass system
    private Set<String> bypassTeams;
    private boolean teamBypassEnabled;
    
    // Teleportation settings
    private int minSafeDistance;
    private int maxSearchDistance;
    private int searchRadius;
    private int verticalSearchRange;
    private boolean checkGround;
    
    // Elytra settings
    private boolean elytraBounceEnabled;
    private double bounceStrength;
    private double highSpeedThreshold;
    private double lowSpeedThreshold;
    private double upwardMomentum;
    private long elytraCollisionCooldown;
    private boolean elytraEffectsEnabled;
    private int damageImmunityTime;
    
    public WallManager(BarrierWallsPlugin plugin) {
        this.plugin = plugin;
        this.walls = new HashMap<>();
        this.firstCornerSelections = new HashMap<>();
        this.secondCornerSelections = new HashMap<>();
        this.lastMessageTime = new HashMap<>();
        this.lastConsoleMessageTime = new HashMap<>();
        this.messages = new HashMap<>();
        this.bypassTeams = new HashSet<>();
        
        loadConfig();
        startSelectionIndicator();
    }
    
    /**
     * Load configuration and messages with complete defaults
     */
    public void loadConfig() {
        plugin.reloadConfig();
        
        // Load global settings
        this.wallsEnabled = plugin.getConfig().getBoolean("enabled", true);
        this.debugEnabled = plugin.getConfig().getBoolean("debug", false);
        
        // Load teleportation settings
        this.minSafeDistance = plugin.getConfig().getInt("safe_teleport.min_safe_distance", 6);
        this.maxSearchDistance = plugin.getConfig().getInt("safe_teleport.max_search_distance", 12);
        this.searchRadius = plugin.getConfig().getInt("safe_teleport.search_radius", 8);
        this.verticalSearchRange = plugin.getConfig().getInt("safe_teleport.vertical_search_range", 7);
        this.checkGround = plugin.getConfig().getBoolean("safe_teleport.check_ground", true);
        
        // Load elytra settings
        this.elytraBounceEnabled = plugin.getConfig().getBoolean("elytra_settings.enable_bounce", true);
        this.bounceStrength = plugin.getConfig().getDouble("elytra_settings.bounce_strength", 0.6);
        this.highSpeedThreshold = plugin.getConfig().getDouble("elytra_settings.high_speed_threshold", 1.5);
        this.lowSpeedThreshold = plugin.getConfig().getDouble("elytra_settings.low_speed_threshold", 0.5);
        this.upwardMomentum = plugin.getConfig().getDouble("elytra_settings.upward_momentum", 0.4);
        this.elytraCollisionCooldown = plugin.getConfig().getLong("elytra_settings.collision_cooldown", 1000);
        this.elytraEffectsEnabled = plugin.getConfig().getBoolean("elytra_settings.enable_effects", true);
        this.damageImmunityTime = plugin.getConfig().getInt("elytra_settings.damage_immunity_time", 20);
        
        // Load team bypass settings
        this.teamBypassEnabled = plugin.getConfig().getBoolean("team_bypass.enabled", false);
        this.bypassTeams = new HashSet<>(plugin.getConfig().getStringList("team_bypass.allowed_teams"));
        
        String toolName = plugin.getConfig().getString("tool", "minecraft:wooden_axe");
        try {
            this.selectionTool = Material.matchMaterial(toolName);
            if (this.selectionTool == null) {
                plugin.getLogger().warning("Invalid tool material: " + toolName + ", using wooden_axe");
                this.selectionTool = Material.WOODEN_AXE;
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error parsing tool material, using wooden_axe: " + e.getMessage());
            this.selectionTool = Material.WOODEN_AXE;
        }
        
        // Load messages with complete defaults
        loadMessages();
        
        // Clear existing walls
        walls.clear();
        
        // Load walls from config
        ConfigurationSection wallsSection = plugin.getConfig().getConfigurationSection("walls");
        if (wallsSection != null) {
            for (String wallName : wallsSection.getKeys(false)) {
                try {
                    loadWallFromConfig(wallName, wallsSection.getConfigurationSection(wallName));
                } catch (Exception e) {
                    if (debugEnabled) {
                        plugin.getLogger().severe("Error loading wall '" + wallName + "': " + e.getMessage());
                    }
                }
            }
        }
        
        if (debugEnabled) {
            plugin.getLogger().info("Loaded " + walls.size() + " walls. Walls enabled: " + wallsEnabled);
            plugin.getLogger().info("Teleport settings: min=" + minSafeDistance + ", max=" + maxSearchDistance + ", radius=" + searchRadius);
            plugin.getLogger().info("Elytra bounce: " + (elytraBounceEnabled ? "enabled" : "disabled") + ", strength=" + bounceStrength);
        }
    }
    
    /**
     * Load ALL messages with complete defaults
     */
    private void loadMessages() {
        messages.clear();
        ConfigurationSection messagesSection = plugin.getConfig().getConfigurationSection("messages");
        
        // Complete default messages map
        Map<String, String> defaults = new HashMap<>();
        
        // Player messages
        defaults.put("barrier_detected", "&c⚠ Barrier detected!");
        defaults.put("protection_zone", "&6⚠ Protected zone - You have been moved to safety");
        defaults.put("teleport_blocked", "&c🚫 Teleportation blocked by barrier!");
        defaults.put("enderpearl_bounced", "&c⚡ Your ender pearl bounced off a barrier!");
        defaults.put("enderpearl_info", "&7→ Ender pearls bounce off barriers");
        defaults.put("vehicle_blocked", "&c⚠ You cannot cross this barrier!");
        defaults.put("projectile_blocked", "&7Your projectile was blocked by a barrier.");
        defaults.put("entity_interaction_blocked", "&cYou cannot interact with entities inside barrier walls!");
        defaults.put("rideable_removed", "&c⚠ Your rideable entity was removed by a barrier wall!");
        
        // Selection messages
        defaults.put("selection_pos1", "&6✓ First corner selected: &e%x%, %y%, %z%");
        defaults.put("selection_pos2", "&6✓ Second corner selected: &e%x%, %y%, %z%");
        defaults.put("selection_cleared", "&7Selections cleared.");
        defaults.put("selection_complete", "&a✓ Selection complete! Use &e/wall create <n> &ato create your wall!");
        defaults.put("selection_reset", "&6↻ Selection reset. First corner: &e%x%, %y%, %z%");
        
        // Admin messages
        defaults.put("wall_created", "&a✓ Wall '&e%name%&a' created successfully!");
        defaults.put("wall_deleted", "&c✗ Wall '&e%name%&c' deleted!");
        defaults.put("wall_already_exists", "&cA wall named '&e%name%&c' already exists!");
        defaults.put("wall_not_found", "&cWall '&e%name%&c' not found!");
        defaults.put("walls_enabled", "&a✓ Walls enabled!");
        defaults.put("walls_disabled", "&c✗ Walls disabled!");
        defaults.put("walls_reloaded", "&a✓ Configuration reloaded! %count% walls loaded.");
        defaults.put("no_permission", "&cYou don't have permission to use this command!");
        defaults.put("invalid_usage", "&cUsage: %usage%");
        defaults.put("must_select_corners", "&cYou must select TWO corners first!");
        defaults.put("use_tool_or_commands", "&7Use your &e%tool% &7to select corners, or use &e/wall pos1 &7and &e/wall pos2 &7commands.");
        defaults.put("same_world_required", "&cBoth corners must be in the same world!");
        defaults.put("creation_failed", "&cFailed to create wall!");
        
        // Team bypass messages
        defaults.put("team_bypass_enabled", "&a✓ Team bypass enabled!");
        defaults.put("team_bypass_disabled", "&c✗ Team bypass disabled!");
        defaults.put("team_added", "&aTeam '&e%team%&a' added to bypass list!");
        defaults.put("team_removed", "&cTeam '&e%team%&c' removed from bypass list!");
        defaults.put("team_already_exists", "&cTeam '&e%team%&c' is already in bypass list!");
        defaults.put("team_not_found", "&cTeam '&e%team%&c' not found in bypass list!");
        defaults.put("no_bypass_teams", "&7No teams have bypass permission.");
        defaults.put("bypass_teams_list", "&6Bypass Teams: &e%teams%");
        
        // Console messages
        defaults.put("console.plugin_enabled", "BarrierWalls plugin has been enabled!");
        defaults.put("console.plugin_disabled", "BarrierWalls plugin has been disabled!");
        defaults.put("console.walls_loaded", "Loaded %count% barrier walls.");
        defaults.put("console.features_info", "Features: Visual selection, Smart teleport, Entity protection, Anti-spam");
        defaults.put("console.entity_removed", "Removed entity %type% at %location%");
        defaults.put("console.rideable_removed", "Removed rideable %type% at %location% (reason: %reason%, wall: %wall%)");
        defaults.put("console.wall_load_error", "Error loading wall: %error%");
        defaults.put("console.config_error", "Configuration error: %error%");
        defaults.put("console.emergency_teleport", "Emergency teleport executed for player %player%");
        
        // Load from config or use defaults
        for (Map.Entry<String, String> entry : defaults.entrySet()) {
            String key = entry.getKey();
            String defaultValue = entry.getValue();
            
            String configValue = defaultValue; // Use default as fallback
            if (messagesSection != null) {
                if (key.contains(".")) {
                    // Handle nested keys like console.plugin_enabled
                    String[] parts = key.split("\\.", 2);
                    ConfigurationSection subSection = messagesSection.getConfigurationSection(parts[0]);
                    if (subSection != null) {
                        configValue = subSection.getString(parts[1], defaultValue);
                    }
                } else {
                    configValue = messagesSection.getString(key, defaultValue);
                }
            }
            
            messages.put(key, ChatColor.translateAlternateColorCodes('&', configValue));
        }
    }
    
    /**
     * Get localized message with fallback
     */
    public String getMessage(String key) {
        String message = messages.get(key);
        if (message == null) {
            // Fallback for missing messages
            switch (key) {
                case "barrier_detected": return ChatColor.RED + "⚠ Barrier detected!";
                case "protection_zone": return ChatColor.GOLD + "⚠ Protected zone - You have been moved to safety";
                case "selection_pos1": return ChatColor.GOLD + "✓ First corner selected: " + ChatColor.YELLOW + "%x%, %y%, %z%";
                case "selection_pos2": return ChatColor.GOLD + "✓ Second corner selected: " + ChatColor.YELLOW + "%x%, %y%, %z%";
                default: return ChatColor.GRAY + "[Missing message: " + key + "]";
            }
        }
        return message;
    }
    
    /**
     * Send message to player with anti-spam
     */
    public void sendMessage(Player player, String messageKey) {
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        
        // Check cooldown per player
        Long lastTime = lastMessageTime.get(playerId);
        if (lastTime != null && (currentTime - lastTime) < MESSAGE_COOLDOWN) {
            return; // Skip message due to spam protection
        }
        
        // Send message and update cooldown
        player.sendMessage(getMessage(messageKey));
        lastMessageTime.put(playerId, currentTime);
    }
    
    /**
     * Send message with placeholder replacement
     */
    public void sendMessage(Player player, String messageKey, Map<String, String> placeholders) {
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        
        // Check cooldown per player
        Long lastTime = lastMessageTime.get(playerId);
        if (lastTime != null && (currentTime - lastTime) < MESSAGE_COOLDOWN) {
            return;
        }
        
        String message = getMessage(messageKey);
        
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        
        player.sendMessage(message);
        lastMessageTime.put(playerId, currentTime);
    }
    
    /**
     * Log to console with anti-spam
     */
    public void logConsole(String messageKey, String fallbackMessage) {
        // Only log console messages if debug is enabled OR it's an important message
        boolean isImportant = messageKey.contains("error") || messageKey.contains("warning") || 
                             messageKey.equals("console.plugin_enabled") || messageKey.equals("console.plugin_disabled");
        
        if (!debugEnabled && !isImportant) {
            return; // Skip non-important console messages if debug is disabled
        }
        
        long currentTime = System.currentTimeMillis();
        
        // Check cooldown for this specific message type
        Long lastTime = lastConsoleMessageTime.get(messageKey);
        if (lastTime != null && (currentTime - lastTime) < CONSOLE_COOLDOWN) {
            return; // Skip due to spam protection
        }
        
        String message = messages.getOrDefault(messageKey, fallbackMessage);
        plugin.getLogger().info(ChatColor.stripColor(message));
        lastConsoleMessageTime.put(messageKey, currentTime);
    }
    
    /**
     * Check if debug is enabled
     */
    public boolean isDebugEnabled() {
        return debugEnabled;
    }
    
    /**
     * Check if player's team has bypass permission
     */
    public boolean isPlayerTeamBypassed(Player player) {
        if (!teamBypassEnabled || bypassTeams.isEmpty()) {
            return false;
        }
        
        // Get player's team using Bukkit Scoreboard API
        org.bukkit.scoreboard.Scoreboard scoreboard = player.getScoreboard();
        if (scoreboard == null) {
            // Try main scoreboard if player doesn't have custom one
            scoreboard = plugin.getServer().getScoreboardManager().getMainScoreboard();
        }
        
        org.bukkit.scoreboard.Team team = scoreboard.getEntryTeam(player.getName());
        if (team == null) {
            return false; // Player not in any team
        }
        
        return bypassTeams.contains(team.getName());
    }
    
    /**
     * Add team to bypass list
     */
    public boolean addBypassTeam(String teamName) {
        if (bypassTeams.add(teamName)) {
            saveConfig();
            return true;
        }
        return false; // Team already existed
    }
    
    /**
     * Remove team from bypass list
     */
    public boolean removeBypassTeam(String teamName) {
        if (bypassTeams.remove(teamName)) {
            saveConfig();
            return true;
        }
        return false; // Team didn't exist
    }
    
    /**
     * Get all bypass teams
     */
    public Set<String> getBypassTeams() {
        return new HashSet<>(bypassTeams);
    }
    
    /**
     * Toggle team bypass system
     */
    public boolean toggleTeamBypass() {
        teamBypassEnabled = !teamBypassEnabled;
        saveConfig();
        return teamBypassEnabled;
    }
    
    /**
     * Check if team bypass is enabled
     */
    public boolean isTeamBypassEnabled() {
        return teamBypassEnabled;
    }
    
    /**
     * Enhanced smart teleport with configurable distances
     */
    public void smartTeleportPlayer(Player player, Location from, Location dangerousLocation) {
        Location safeLocation = findSafeTeleportLocation(player, from, dangerousLocation);
        
        if (safeLocation != null) {
            // Preserve player's view direction
            safeLocation.setYaw(from.getYaw());
            safeLocation.setPitch(from.getPitch());
            
            // Smooth teleport
            player.teleport(safeLocation);
            
            // Reduce velocity to prevent jarring movement
            Vector velocity = player.getVelocity();
            velocity.multiply(0.2);
            player.setVelocity(velocity);
            
            // Visual and audio feedback
            showTeleportEffect(safeLocation);
            
            // Send anti-spam message
            sendMessage(player, "protection_zone");
            
        } else {
            // Fallback to world spawn
            Location spawn = player.getWorld().getSpawnLocation();
            player.teleport(spawn);
            sendMessage(player, "protection_zone");
            
            if (debugEnabled) {
                logConsole("console.emergency_teleport", 
                    "Emergency teleport for player " + player.getName() + " - no safe location found");
            }
        }
    }
    
    /**
     * Find safe teleport location using configurable distances
     */
    private Location findSafeTeleportLocation(Player player, Location from, Location dangerousLocation) {
        // Calculate direction from dangerous location to safe location
        Vector direction = from.toVector().subtract(dangerousLocation.toVector()).normalize();
        
        // Try configured safe distance first
        for (int distance = minSafeDistance; distance <= maxSearchDistance; distance++) {
            Location testLocation = from.clone().add(direction.clone().multiply(distance));
            
            if (isSafeLocation(testLocation)) {
                return testLocation;
            }
        }
        
        // Try different Y levels with configured range
        int halfRange = verticalSearchRange / 2;
        for (int yOffset = -halfRange; yOffset <= halfRange; yOffset++) {
            for (int distance = minSafeDistance; distance <= maxSearchDistance; distance++) {
                Location testLocation = from.clone()
                    .add(direction.clone().multiply(distance))
                    .add(0, yOffset, 0);
                
                if (isSafeLocation(testLocation)) {
                    return testLocation;
                }
            }
        }
        
        // Last resort: try in all directions from original position using configured radius
        for (int x = -searchRadius; x <= searchRadius; x += 2) {
            for (int z = -searchRadius; z <= searchRadius; z += 2) {
                for (int y = -2; y <= 3; y++) {
                    Location testLocation = from.clone().add(x, y, z);
                    if (isSafeLocation(testLocation)) {
                        return testLocation;
                    }
                }
            }
        }
        
        return null; // No safe location found
    }
    
    /**
     * Check if a location is safe for teleporting
     */
    private boolean isSafeLocation(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        
        // Check if location is inside any wall
        if (isInsideAnyWall(location)) {
            return false;
        }
        
        Block feetBlock = location.getBlock();
        Block headBlock = location.clone().add(0, 1, 0).getBlock();
        Block groundBlock = location.clone().add(0, -1, 0).getBlock();
        
        // Must have air for feet and head, solid ground below
        return feetBlock.getType().isAir() && 
               headBlock.getType().isAir() && 
               groundBlock.getType().isSolid();
    }
    
    /**
     * Show teleport visual effect
     */
    private void showTeleportEffect(Location location) {
        location.getWorld().spawnParticle(Particle.END_ROD, 
            location.clone().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.1);
        
        location.getWorld().spawnParticle(Particle.PORTAL, 
            location.clone().add(0, 0.5, 0), 12, 0.5, 0.8, 0.5, 0.5);
    }
    
    /**
     * Start visual indicator for selections
     */
    private void startSelectionIndicator() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, Location> entry : firstCornerSelections.entrySet()) {
                    Player player = plugin.getServer().getPlayer(entry.getKey());
                    if (player != null && player.isOnline()) {
                        Location loc = entry.getValue();
                        loc.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, 
                            loc.add(0.5, 1, 0.5), 3, 0.2, 0.2, 0.2, 0);
                        loc.subtract(0.5, 1, 0.5);
                    }
                }
                
                for (Map.Entry<UUID, Location> entry : secondCornerSelections.entrySet()) {
                    Player player = plugin.getServer().getPlayer(entry.getKey());
                    if (player != null && player.isOnline()) {
                        Location loc = entry.getValue();
                        loc.getWorld().spawnParticle(Particle.VILLAGER_ANGRY, 
                            loc.add(0.5, 1, 0.5), 3, 0.2, 0.2, 0.2, 0);
                        loc.subtract(0.5, 1, 0.5);
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }
    
    private void loadWallFromConfig(String name, ConfigurationSection section) {
        String worldName = section.getString("world");
        String corner1Str = section.getString("corner1");
        String corner2Str = section.getString("corner2");
        
        if (worldName == null || corner1Str == null || corner2Str == null) {
            throw new IllegalArgumentException("Missing required fields for wall: " + name);
        }
        
        World world = plugin.getServer().getWorld(worldName);
        if (world == null) {
            if (debugEnabled) {
                plugin.getLogger().warning("World '" + worldName + "' not found for wall '" + name + "'");
            }
            return;
        }
        
        Location corner1 = Wall.stringToLocation(world, corner1Str);
        Location corner2 = Wall.stringToLocation(world, corner2Str);
        
        Wall wall = new Wall(name, worldName, corner1, corner2);
        walls.put(name, wall);
    }
    
    public void saveConfig() {
        plugin.getConfig().set("enabled", wallsEnabled);
        plugin.getConfig().set("debug", debugEnabled);
        plugin.getConfig().set("tool", selectionTool.name().toLowerCase());
        
        // Save team bypass settings
        plugin.getConfig().set("team_bypass.enabled", teamBypassEnabled);
        plugin.getConfig().set("team_bypass.allowed_teams", new ArrayList<>(bypassTeams));
        
        plugin.getConfig().set("walls", null);
        
        for (Wall wall : walls.values()) {
            String path = "walls." + wall.getName();
            plugin.getConfig().set(path + ".world", wall.getWorldName());
            plugin.getConfig().set(path + ".corner1", Wall.locationToString(wall.getCorner1()));
            plugin.getConfig().set(path + ".corner2", Wall.locationToString(wall.getCorner2()));
        }
        
        plugin.saveConfig();
    }
    
    public boolean handleToolSelection(Player player, Location location) {
        UUID playerId = player.getUniqueId();
        
        if (!firstCornerSelections.containsKey(playerId)) {
            firstCornerSelections.put(playerId, location);
            
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("x", String.valueOf((int) location.getX()));
            placeholders.put("y", String.valueOf((int) location.getY()));
            placeholders.put("z", String.valueOf((int) location.getZ()));
            
            sendMessage(player, "selection_pos1", placeholders);
            showSelectionEffect(location, Particle.VILLAGER_HAPPY, player);
            return false;
            
        } else if (!secondCornerSelections.containsKey(playerId)) {
            secondCornerSelections.put(playerId, location);
            
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("x", String.valueOf((int) location.getX()));
            placeholders.put("y", String.valueOf((int) location.getY()));
            placeholders.put("z", String.valueOf((int) location.getZ()));
            
            sendMessage(player, "selection_pos2", placeholders);
            showSelectionEffect(location, Particle.VILLAGER_ANGRY, player);
            showWallPreview(player, firstCornerSelections.get(playerId), location);
            return true;
        } else {
            secondCornerSelections.remove(playerId);
            firstCornerSelections.put(playerId, location);
            
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("x", String.valueOf((int) location.getX()));
            placeholders.put("y", String.valueOf((int) location.getY()));
            placeholders.put("z", String.valueOf((int) location.getZ()));
            
            sendMessage(player, "selection_reset", placeholders);
            showSelectionEffect(location, Particle.VILLAGER_HAPPY, player);
            return false;
        }
    }
    
    private void showSelectionEffect(Location location, Particle particle, Player player) {
        Location effectLoc = location.clone().add(0.5, 1, 0.5);
        effectLoc.getWorld().spawnParticle(particle, effectLoc, 20, 0.5, 0.5, 0.5, 0.1);
        player.playSound(location, org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.5f);
    }
    
    private void showWallPreview(Player player, Location corner1, Location corner2) {
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= 60) {
                    cancel();
                    return;
                }
                showCuboidOutline(corner1, corner2);
                ticks += 4;
            }
        }.runTaskTimer(plugin, 0L, 4L);
    }
    
    /**
     * Show cuboid outline with proper particle handling
     */
    private void showCuboidOutline(Location corner1, Location corner2) {
        World world = corner1.getWorld();
        
        double minX = Math.min(corner1.getX(), corner2.getX());
        double maxX = Math.max(corner1.getX(), corner2.getX());
        double minY = Math.min(corner1.getY(), corner2.getY());
        double maxY = Math.max(corner1.getY(), corner2.getY());
        double minZ = Math.min(corner1.getZ(), corner2.getZ());
        double maxZ = Math.max(corner1.getZ(), corner2.getZ());
        
        // Show corners with END_ROD particles
        world.spawnParticle(Particle.END_ROD, minX, minY, minZ, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.END_ROD, maxX, maxY, maxZ, 1, 0, 0, 0, 0);
        
        // Use FLAME particles instead of REDSTONE to avoid DustOptions requirement
        for (double x = minX; x <= maxX; x += 2) {
            world.spawnParticle(Particle.FLAME, x, minY, minZ, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.FLAME, x, maxY, maxZ, 1, 0, 0, 0, 0);
        }
        
        for (double z = minZ; z <= maxZ; z += 2) {
            world.spawnParticle(Particle.FLAME, minX, minY, z, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.FLAME, maxX, maxY, z, 1, 0, 0, 0, 0);
        }
    }
    
    // Getters and utility methods
    public void setFirstCorner(Player player, Location location) {
        firstCornerSelections.put(player.getUniqueId(), location);
        showSelectionEffect(location, Particle.VILLAGER_HAPPY, player);
    }
    
    public void setSecondCorner(Player player, Location location) {
        secondCornerSelections.put(player.getUniqueId(), location);
        showSelectionEffect(location, Particle.VILLAGER_ANGRY, player);
        
        Location firstCorner = getFirstCorner(player);
        if (firstCorner != null) {
            showWallPreview(player, firstCorner, location);
        }
    }
    
    public Location getFirstCorner(Player player) {
        return firstCornerSelections.get(player.getUniqueId());
    }
    
    public Location getSecondCorner(Player player) {
        return secondCornerSelections.get(player.getUniqueId());
    }
    
    public boolean createWall(String name, Location corner1, Location corner2) {
        if (walls.containsKey(name)) {
            return false;
        }
        
        Wall wall = new Wall(name, corner1.getWorld().getName(), corner1, corner2);
        walls.put(name, wall);
        saveConfig();
        return true;
    }
    
    public boolean deleteWall(String name) {
        if (walls.remove(name) != null) {
            saveConfig();
            return true;
        }
        return false;
    }
    
    public Wall getWall(String name) {
        return walls.get(name);
    }
    
    public Set<String> getWallNames() {
        return walls.keySet();
    }
    
    public int getWallCount() {
        return walls.size();
    }
    
    public boolean crossesAnyWall(Location from, Location to) {
        if (!wallsEnabled || walls.isEmpty()) {
            return false;
        }
        
        if (!from.getWorld().equals(to.getWorld())) {
            return false;
        }
        
        for (Wall wall : walls.values()) {
            if (wall.crossesWall(from, to)) {
                return true;
            }
        }
        return false;
    }
    
    public boolean isInsideAnyWall(Location location) {
        if (!wallsEnabled || walls.isEmpty()) {
            return false;
        }
        
        for (Wall wall : walls.values()) {
            if (wall.contains(location)) {
                return true;
            }
        }
        return false;
    }
    
    public Wall getNearestWall(Location location) {
        if (!wallsEnabled) return null;
        
        for (Wall wall : walls.values()) {
            if (wall.contains(location)) {
                return wall;
            }
        }
        return null;
    }
    
    public boolean toggleWalls() {
        wallsEnabled = !wallsEnabled;
        saveConfig();
        return wallsEnabled;
    }
    
    public void setSelectionTool(Material tool) {
        this.selectionTool = tool;
        saveConfig();
    }
    
    public void clearSelection(Player player) {
        UUID playerId = player.getUniqueId();
        firstCornerSelections.remove(playerId);
        secondCornerSelections.remove(playerId);
        sendMessage(player, "selection_cleared");
    }
    
    public boolean hasBothCorners(Player player) {
        UUID playerId = player.getUniqueId();
        return firstCornerSelections.containsKey(playerId) && secondCornerSelections.containsKey(playerId);
    }
    
    // Getters for configuration values
    public boolean areWallsEnabled() { return wallsEnabled; }
    public Material getSelectionTool() { return selectionTool; }
    public BarrierWallsPlugin getPlugin() { return plugin; }
    
    // Teleportation getters
    public int getMinSafeDistance() { return minSafeDistance; }
    public int getMaxSearchDistance() { return maxSearchDistance; }
    public int getSearchRadius() { return searchRadius; }
    public int getVerticalSearchRange() { return verticalSearchRange; }
    public boolean shouldCheckGround() { return checkGround; }
    
    // Elytra getters
    public boolean isElytraBounceEnabled() { return elytraBounceEnabled; }
    public double getBounceStrength() { return bounceStrength; }
    public double getHighSpeedThreshold() { return highSpeedThreshold; }
    public double getLowSpeedThreshold() { return lowSpeedThreshold; }
    public double getUpwardMomentum() { return upwardMomentum; }
    public long getElytraCollisionCooldown() { return elytraCollisionCooldown; }
    public boolean isElytraEffectsEnabled() { return elytraEffectsEnabled; }
    public int getDamageImmunityTime() { return damageImmunityTime; }
}