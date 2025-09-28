package com.yourname.barrierwalls.listeners;

import com.yourname.barrierwalls.manager.WallManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Handles block-related events to prevent players from breaking or placing
 * blocks within barrier wall regions to bypass the walls.
 */
public class BlockEventListener implements Listener {
    
    private final WallManager wallManager;
    
    public BlockEventListener(WallManager wallManager) {
        this.wallManager = wallManager;
    }
    
    /**
     * Prevent players from breaking blocks inside barrier walls
     * This prevents creating tunnels or holes to bypass the walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent event) {
        // Skip if walls are disabled
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        // Allow admins to break blocks for maintenance
        if (event.getPlayer().hasPermission("barrierwalls.admin")) {
            return;
        }
        
        // Check if block is inside any wall region
        if (wallManager.isInsideAnyWall(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§c⚠️ You cannot break blocks in a barrier wall!");
        }
    }
    
    /**
     * Prevent players from placing blocks inside barrier walls
     * This prevents building bridges or platforms to bypass the walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockPlace(BlockPlaceEvent event) {
        // Skip if walls are disabled
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        // Allow admins to place blocks for maintenance
        if (event.getPlayer().hasPermission("barrierwalls.admin")) {
            return;
        }
        
        // Check if block is being placed inside any wall region
        if (wallManager.isInsideAnyWall(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§c⚠️ You cannot place blocks in a barrier wall!");
        }
    }
}