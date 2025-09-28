package com.yourname.barrierwalls.listeners;

import com.yourname.barrierwalls.manager.WallManager;
import com.yourname.barrierwalls.model.Wall;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles entity-related events with enhanced rideable entity removal
 * VERSION COMPATIBLE Paper 1.20.4 avec suppression des entités montables
 */
public class EntityEventListener implements Listener {
    
    private final WallManager wallManager;
    private final Map<UUID, Location> lastEntityLocations;
    
    public EntityEventListener(WallManager wallManager) {
        this.wallManager = wallManager;
        this.lastEntityLocations = new HashMap<>();
        
        // Start entity movement monitoring task
        startEntityMonitoringTask();
    }
    
    /**
     * Start periodic task to monitor entity positions
     */
    private void startEntityMonitoringTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!wallManager.areWallsEnabled()) {
                    return;
                }
                
                // Check all entities in loaded worlds
                for (org.bukkit.World world : wallManager.getPlugin().getServer().getWorlds()) {
                    for (Entity entity : world.getEntities()) {
                        // Skip players (handled elsewhere)
                        if (entity instanceof Player) {
                            continue;
                        }
                        
                        checkEntityPosition(entity);
                    }
                }
                
                // Clean up old entries to prevent memory leaks
                lastEntityLocations.entrySet().removeIf(entry -> {
                    Entity entity = wallManager.getPlugin().getServer().getEntity(entry.getKey());
                    return entity == null || !entity.isValid();
                });
            }
        }.runTaskTimer(wallManager.getPlugin(), 20L, 10L); // Every 0.5 seconds
    }
    
    /**
     * Check entity position and handle wall violations
     */
    private void checkEntityPosition(Entity entity) {
        if (entity == null || !entity.isValid()) {
            return;
        }
        
        // Skip players (handled elsewhere)
        if (entity instanceof Player) {
            return;
        }
        
        Location currentLocation = entity.getLocation();
        
        // Check if entity is in protection zone of any wall
        Wall wall = findWallWithProtectionZone(currentLocation);
        if (wall != null) {
            handleEntityInProtectionZone(entity, wall);
            return;
        }
        
        Location lastLocation = lastEntityLocations.get(entity.getUniqueId());
        
        // Check if entity moved through a wall
        if (lastLocation != null && !lastLocation.getWorld().equals(currentLocation.getWorld())) {
            // World changed, update location
            lastEntityLocations.put(entity.getUniqueId(), currentLocation);
            return;
        }
        
        if (lastLocation != null && wallManager.crossesAnyWall(lastLocation, currentLocation)) {
            handleEntityWallViolation(entity, lastLocation);
            return;
        }
        
        // Update last known position
        lastEntityLocations.put(entity.getUniqueId(), currentLocation);
    }
    
    /**
     * Find wall with protection zone containing location
     */
    private Wall findWallWithProtectionZone(Location location) {
        if (!wallManager.areWallsEnabled()) return null;
        
        for (String wallName : wallManager.getWallNames()) {
            Wall wall = wallManager.getWall(wallName);
            if (wall != null && wall.isInProtectionZone(location)) {
                return wall;
            }
        }
        return null;
    }
    
    /**
     * Handle entity in protection zone - ENHANCED FOR RIDEABLE ENTITIES
     */
    private void handleEntityInProtectionZone(Entity entity, Wall wall) {
        // Remove ALL rideable entities (horses, pigs, boats, minecarts, etc.)
        if (isRideableEntity(entity)) {
            removeRideableEntity(entity, wall, "protection zone");
            return;
        }
        
        // For other entities, try to teleport out
        Location safeLocation = findSafeLocationNear(entity.getLocation());
        if (safeLocation != null) {
            entity.teleport(safeLocation);
            lastEntityLocations.put(entity.getUniqueId(), safeLocation);
        } else {
            // If no safe location, remove entity
            entity.remove();
            lastEntityLocations.remove(entity.getUniqueId());
        }
    }
    
    /**
     * Handle entity that crossed through a wall - ENHANCED FOR RIDEABLE ENTITIES
     */
    private void handleEntityWallViolation(Entity entity, Location lastSafeLocation) {
        // Remove rideable entities that cross walls
        if (isRideableEntity(entity)) {
            Wall crossedWall = findWallWithProtectionZone(entity.getLocation());
            removeRideableEntity(entity, crossedWall, "wall crossing");
            return;
        }
        
        // For other entities, teleport back
        entity.teleport(lastSafeLocation);
        entity.setVelocity(entity.getVelocity().multiply(0));
        lastEntityLocations.put(entity.getUniqueId(), lastSafeLocation);
    }
    
    /**
     * Check if entity is rideable/mountable
     */
    private boolean isRideableEntity(Entity entity) {
        return entity instanceof Horse ||
               entity instanceof Donkey ||
               entity instanceof Mule ||
               entity instanceof Llama ||
               entity instanceof Pig ||
               entity instanceof Strider ||
               entity instanceof Camel ||
               entity instanceof Boat ||
               entity instanceof Minecart ||
               entity instanceof AbstractHorse ||
               (entity instanceof Animals && ((Animals) entity).canBreed()); // Most breedable animals are rideable
    }
    
    /**
     * Remove rideable entity with effects and logging
     */
    private void removeRideableEntity(Entity entity, Wall wall, String reason) {
        // Eject passengers first to prevent them from being removed
        if (entity instanceof Vehicle) {
            Vehicle vehicle = (Vehicle) entity;
            for (Entity passenger : vehicle.getPassengers()) {
                vehicle.removePassenger(passenger);
                
                // Notify player passengers
                if (passenger instanceof Player) {
                    Player player = (Player) passenger;
                    player.sendMessage("§c⚠ Your rideable entity was removed by a barrier wall!");
                }
            }
        }
        
        // Visual effect before removal - FIXED: Using CLOUD instead of POOF
        entity.getWorld().spawnParticle(org.bukkit.Particle.CLOUD, entity.getLocation(), 15, 0.5, 0.5, 0.5, 0.1);
        entity.getWorld().spawnParticle(org.bukkit.Particle.SMOKE_NORMAL, entity.getLocation(), 10, 0.3, 0.3, 0.3, 0.05);
        
        // Sound effect
        entity.getWorld().playSound(entity.getLocation(), org.bukkit.Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.7f, 1.2f);
        
        // Log for admins - SIMPLIFIED LOGGING
        String wallName = wall != null ? wall.getName() : "unknown";
        wallManager.getPlugin().getLogger().info(
            String.format("Removed rideable entity %s at %s (reason: %s, wall: %s)",
                entity.getType().name(), 
                formatLocation(entity.getLocation()),
                reason,
                wallName));
        
        // Remove entity
        entity.remove();
        lastEntityLocations.remove(entity.getUniqueId());
        
        // Notify nearby admins
        notifyNearbyAdmins(entity.getLocation(), entity.getType().name(), wallName);
    }
    
    /**
     * Notify nearby admins of entity removal
     */
    private void notifyNearbyAdmins(Location location, String entityType, String wallName) {
        for (Player player : location.getWorld().getPlayers()) {
            if (player.hasPermission("barrierwalls.admin") && 
                player.getLocation().distanceSquared(location) <= 2500) { // 50 blocks radius
                
                player.sendMessage(String.format("§7[BarrierWalls] Removed %s near wall '%s'", 
                    entityType.toLowerCase(), wallName));
            }
        }
    }
    
    /**
     * Prevent entity spawning inside walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Entity entity = event.getEntity();
        Location spawnLocation = entity.getLocation();
        
        // Allow players to spawn (handled elsewhere)
        if (entity instanceof Player) {
            return;
        }
        
        // Check if spawning inside a wall
        if (wallManager.isInsideAnyWall(spawnLocation)) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Prevent creature spawning inside walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        LivingEntity entity = event.getEntity();
        Location spawnLocation = entity.getLocation();
        
        // Check if spawning inside a wall
        if (wallManager.isInsideAnyWall(spawnLocation)) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Prevent projectiles from crossing walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Projectile projectile = event.getEntity();
        Location hitLocation = projectile.getLocation();
        
        // If projectile is inside a wall, remove it
        if (wallManager.isInsideAnyWall(hitLocation)) {
            projectile.remove();
            
            // Notify shooter if it's a player
            if (projectile.getShooter() instanceof Player) {
                Player shooter = (Player) projectile.getShooter();
                shooter.sendMessage("§c⚠ Your projectile was blocked by a barrier wall!");
            }
        }
    }
    
    /**
     * Handle entity teleportation (endermen, etc.)
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityTeleport(EntityTeleportEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Entity entity = event.getEntity();
        Location from = event.getFrom();
        Location to = event.getTo();
        
        if (to == null) {
            return;
        }
        
        // Skip players (handled elsewhere)
        if (entity instanceof Player) {
            return;
        }
        
        // Check if teleportation crosses wall or goes into wall
        if (wallManager.crossesAnyWall(from, to) || wallManager.isInsideAnyWall(to)) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Prevent placing entities (item frames, armor stands, etc.) in walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Entity entity = event.getRightClicked();
        Player player = event.getPlayer();
        
        // Skip for admins
        if (player.hasPermission("barrierwalls.admin")) {
            return;
        }
        
        // Check if entity is inside a wall
        if (wallManager.isInsideAnyWall(entity.getLocation())) {
            event.setCancelled(true);
            player.sendMessage("§c⚠ You cannot interact with entities inside barrier walls!");
        }
    }
    
    /**
     * Handle entity damage events in walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Entity entity = event.getEntity();
        
        // Skip players (they have their own handling)
        if (entity instanceof Player) {
            return;
        }
        
        // If entity is inside a wall, handle it
        if (wallManager.isInsideAnyWall(entity.getLocation())) {
            // For tamed animals, try to teleport them out
            if (entity instanceof Tameable && ((Tameable) entity).isTamed()) {
                Location safeLocation = findSafeLocationNear(entity.getLocation());
                if (safeLocation != null) {
                    entity.teleport(safeLocation);
                    event.setCancelled(true);
                    return;
                }
            }
            
            // For rideable entities, remove them
            if (isRideableEntity(entity)) {
                Wall wall = findWallWithProtectionZone(entity.getLocation());
                removeRideableEntity(entity, wall, "damage while in wall");
                event.setCancelled(true);
                return;
            }
            
            // For other entities, remove them to prevent glitching
            if (!(entity instanceof Player)) {
                event.setCancelled(true);
                entity.remove();
            }
        }
    }
    
    /**
     * Handle entity explosion events
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Location explosionLocation = event.getLocation();
        
        // If explosion is inside a wall, cancel it
        if (wallManager.isInsideAnyWall(explosionLocation)) {
            event.setCancelled(true);
            
            // Remove the exploding entity
            Entity entity = event.getEntity();
            if (entity != null) {
                entity.remove();
            }
        } else {
            // Remove any blocks from the explosion that are inside walls
            event.blockList().removeIf(block -> wallManager.isInsideAnyWall(block.getLocation()));
        }
    }
    
    /**
     * Handle item spawning to prevent items in walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (!wallManager.areWallsEnabled()) {
            return;
        }
        
        Item item = event.getEntity();
        Location spawnLocation = item.getLocation();
        
        // If item spawns inside a wall, try to move it to a safe location
        if (wallManager.isInsideAnyWall(spawnLocation)) {
            Location safeLocation = findSafeLocationNear(spawnLocation);
            if (safeLocation != null) {
                item.teleport(safeLocation);
            } else {
                // If no safe location found, cancel the spawn
                event.setCancelled(true);
            }
        }
    }
    
    /**
     * Find a safe location near the given location
     */
    private Location findSafeLocationNear(Location center) {
        for (int radius = 1; radius <= 10; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    for (int y = -5; y <= 5; y++) {
                        Location testLoc = center.clone().add(x, y, z);
                        
                        if (!wallManager.isInsideAnyWall(testLoc) && 
                            testLoc.getBlock().getType().isAir() &&
                            testLoc.clone().add(0, 1, 0).getBlock().getType().isAir()) {
                            return testLoc;
                        }
                    }
                }
            }
        }
        
        return null; // No safe location found
    }
    
    /**
     * Format location for logging
     */
    private String formatLocation(Location loc) {
        return String.format("%.1f,%.1f,%.1f in %s", 
            loc.getX(), loc.getY(), loc.getZ(), loc.getWorld().getName());
    }
}