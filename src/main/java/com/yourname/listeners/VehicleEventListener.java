package com.yourname.barrierwalls.listeners;

import com.yourname.barrierwalls.manager.WallManager;
import org.bukkit.Location;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.vehicle.VehicleMoveEvent;

/**
 * Handles vehicle movement events to prevent vehicles (boats, minecarts, horses, etc.)
 * from crossing barrier walls.
 */
public class VehicleEventListener implements Listener {
    
    private final WallManager wallManager;
    
    public VehicleEventListener(WallManager wallManager) {
        this.wallManager = wallManager;
    }
    
    /**
     * Handle vehicle movement to prevent crossing walls
     * This includes boats, minecarts, horses, and any other rideable entities
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onVehicleMove(VehicleMoveEvent event) {
        // Skip if walls are disabled
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Location from = event.getFrom();
        Location to = event.getTo();
        
        // Skip if vehicle hasn't actually moved to a different block
        if (from.getBlockX() == to.getBlockX() && 
            from.getBlockY() == to.getBlockY() && 
            from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        
        // Check if movement crosses any wall
        if (wallManager.crossesAnyWall(from, to)) {
            Vehicle vehicle = event.getVehicle();
            
            // Stop the vehicle movement
            vehicle.setVelocity(vehicle.getVelocity().multiply(0));
            vehicle.teleport(from);
            
            // Notify passengers if any
            if (!vehicle.getPassengers().isEmpty()) {
                vehicle.getPassengers().forEach(passenger -> {
                    if (passenger instanceof org.bukkit.entity.Player) {
                        passenger.sendMessage("§c⚠️ You cannot cross this barrier!");
                    }
                });
            }
        }
    }
}