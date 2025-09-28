package com.yourname.barrierwalls;

import com.yourname.barrierwalls.commands.WallCommand;
import com.yourname.barrierwalls.listeners.PlayerEventListener;
import com.yourname.barrierwalls.listeners.VehicleEventListener;
import com.yourname.barrierwalls.listeners.BlockEventListener;
import com.yourname.barrierwalls.listeners.EntityEventListener;
import com.yourname.barrierwalls.manager.WallManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * BarrierWalls Plugin for Minecraft Paper 1.20.4+
 * 
 * Main plugin class that initializes all components and manages the plugin lifecycle.
 * This plugin allows staff to create invisible barrier walls that prevent players
 * and entities from crossing between defined cuboid regions.
 * 
 * VERSION RENFORCÉE avec:
 * - Indications visuelles de sélection avec particules
 * - Système de téléportation forcée 
 * - Protection contre les entités
 * - Détection améliorée des tentatives de contournement
 */
public class BarrierWallsPlugin extends JavaPlugin {
    
    private WallManager wallManager;
    
    @Override
    public void onEnable() {
        // Initialize configuration
        saveDefaultConfig();
        
        // Initialize wall manager with this plugin instance
        this.wallManager = new WallManager(this);
        
        // Register commands
        registerCommands();
        
        // Register event listeners
        registerEventListeners();
        
        getLogger().info("BarrierWalls plugin has been enabled!");
        getLogger().info("Loaded " + wallManager.getWallCount() + " barrier walls.");
        getLogger().info("Features: Visual selection, Force teleport, Entity protection");
    }
    
    @Override
    public void onDisable() {
        // Save any pending changes
        if (wallManager != null) {
            wallManager.saveConfig();
        }
        getLogger().info("BarrierWalls plugin has been disabled!");
    }
    
    /**
     * Register all plugin commands
     */
    private void registerCommands() {
        WallCommand wallCommand = new WallCommand(this, wallManager);
        getCommand("wall").setExecutor(wallCommand);
        getCommand("wall").setTabCompleter(wallCommand);
    }
    
    /**
     * Register all event listeners - VERSION MISE À JOUR
     */
    private void registerEventListeners() {
        getServer().getPluginManager().registerEvents(new PlayerEventListener(wallManager), this);
        getServer().getPluginManager().registerEvents(new VehicleEventListener(wallManager), this);
        getServer().getPluginManager().registerEvents(new BlockEventListener(wallManager), this);
        getServer().getPluginManager().registerEvents(new EntityEventListener(wallManager), this); // NOUVEAU
    }
    
    /**
     * Get the wall manager instance
     * @return WallManager instance
     */
    public WallManager getWallManager() {
        return wallManager;
    }
}