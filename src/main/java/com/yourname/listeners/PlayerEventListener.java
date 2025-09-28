package com.yourname.barrierwalls.listeners;

import com.yourname.barrierwalls.manager.WallManager;
import com.yourname.barrierwalls.model.Wall;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.block.Action;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Enhanced Player Event Listener with smart teleportation and anti-spam messaging
 */
public class PlayerEventListener implements Listener {
    
    private final WallManager wallManager;
    private final Map<UUID, Location> lastSafeLocations;
    private final Map<UUID, Long> lastViolationTime;
    private final Map<UUID, Integer> violationCount;
    
    public PlayerEventListener(WallManager wallManager) {
        this.wallManager = wallManager;
        this.lastSafeLocations = new HashMap<>();
        this.lastViolationTime = new HashMap<>();
        this.violationCount = new HashMap<>();
        
        startProtectionZoneMonitoring();
    }
    
    /**
     * Active monitoring of protection zones with reduced spam
     */
    private void startProtectionZoneMonitoring() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!wallManager.areWallsEnabled()) return;
                
                for (Player player : wallManager.getPlugin().getServer().getOnlinePlayers()) {
                    if (player.hasPermission("barrierwalls.bypass")) continue;
                    
                    checkPlayerInProtectionZone(player);
                }
            }
        }.runTaskTimer(wallManager.getPlugin(), 10L, 8L); // REDUCED: Every 0.4 seconds instead of 0.25
    }
    
    /**
     * Check if player is in protection zone and handle smartly
     */
    private void checkPlayerInProtectionZone(Player player) {
        Location playerLoc = player.getLocation();
        Wall nearestWall = findWallWithProtectionZone(playerLoc);
        
        if (nearestWall != null) {
            // Special handling for elytra flight
            if (player.isGliding()) {
                handleElytraBarrierCollision(player, nearestWall);
                return;
            }
            
            // Regular teleportation for other cases
            Location lastSafe = lastSafeLocations.get(player.getUniqueId());
            if (lastSafe != null && lastSafe.getWorld().equals(playerLoc.getWorld())) {
                // Use smart teleport with last safe location as reference
                wallManager.smartTeleportPlayer(player, lastSafe, playerLoc);
            } else {
                // Fallback to wall's safe location method
                Location safeLocation = nearestWall.getSafeLocationFrom(playerLoc);
                wallManager.smartTeleportPlayer(player, safeLocation, playerLoc);
            }
            
            // Show protection effect (reduced frequency to avoid spam)
            showProtectionEffect(player, playerLoc);
            
        } else {
            // Safe zone - update last safe location
            lastSafeLocations.put(player.getUniqueId(), playerLoc.clone());
        }
    }
    
    /**
     * Handle elytra collision with barrier - ANTI-SPAM IMPROVED
     */
    private void handleElytraBarrierCollision(Player player, Wall wall) {
        Location playerLoc = player.getLocation();
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        
        // Use configurable cooldown - FIXED: Use specific key for elytra
        long cooldown = wallManager.getElytraCollisionCooldown();
        String elytraKey = playerId + ":elytra_collision";
        Long lastElytraTime = lastViolationTime.get(playerId);
        if (lastElytraTime != null && (currentTime - lastElytraTime) < cooldown) {
            // Still apply velocity change but no messages/effects
            Vector currentVelocity = player.getVelocity();
            Vector reverseVelocity = new Vector(
                -currentVelocity.getX() * 0.6,  // Reduced strength during cooldown
                Math.max(-currentVelocity.getY() * 0.3, 0.2),
                -currentVelocity.getZ() * 0.6
            );
            player.setVelocity(reverseVelocity);
            return;
        }
        
        // Check if elytra bounce is enabled
        if (!wallManager.isElytraBounceEnabled()) {
            Location safeLocation = wall.getSafeLocationFrom(playerLoc);
            wallManager.smartTeleportPlayer(player, safeLocation, playerLoc);
            return;
        }
        
        // SIMPLIFIED: Just reverse the player's movement
        Vector currentVelocity = player.getVelocity();
        
        Vector reverseVelocity = new Vector(
            -currentVelocity.getX() * 0.8,
            Math.max(-currentVelocity.getY() * 0.5, 0.5),
            -currentVelocity.getZ() * 0.8
        );
        
        player.setVelocity(reverseVelocity);
        player.setNoDamageTicks(wallManager.getDamageImmunityTime());
        
        // Effects and messages (only during non-cooldown)
        if (wallManager.isElytraEffectsEnabled()) {
            playerLoc.getWorld().spawnParticle(Particle.EXPLOSION_NORMAL, playerLoc, 8, 0.5, 0.5, 0.5, 0.1);
            playerLoc.getWorld().spawnParticle(Particle.CLOUD, playerLoc, 10, 0.6, 0.6, 0.6, 0.1);
            player.playSound(playerLoc, Sound.ENTITY_GENERIC_EXPLODE, 0.4f, 1.2f);
        }
        
        // Anti-spam message - will be handled by WallManager cooldown
        wallManager.sendMessage(player, "barrier_detected");
        
        // Update cooldown
        lastViolationTime.put(playerId, currentTime);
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
     * Enhanced protection effect with reduced spam
     */
    private void showProtectionEffect(Player player, Location location) {
        long currentTime = System.currentTimeMillis();
        UUID playerId = player.getUniqueId();
        
        // Limit effect frequency per player (every 2 seconds)
        Long lastEffect = lastViolationTime.get(playerId);
        if (lastEffect != null && (currentTime - lastEffect) < 2000) {
            return; // Skip effect to reduce spam
        }
        
        // Visual effect
        location.getWorld().spawnParticle(Particle.END_ROD, 
            location.add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.1);
        
        // Gentle sound
        player.playSound(location, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.3f, 1.5f);
        
        lastViolationTime.put(playerId, currentTime);
    }
    
    /**
     * Handle projectile launches with enhanced ender pearl monitoring
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!wallManager.areWallsEnabled()) return;
        
        Projectile projectile = event.getEntity();
        
        if (projectile instanceof EnderPearl) {
            startEnderPearlMonitoring((EnderPearl) projectile);
        }
    }
    
    /**
     * Enhanced ender pearl monitoring with smart bouncing
     */
    private void startEnderPearlMonitoring(EnderPearl pearl) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!pearl.isValid() || pearl.isOnGround()) {
                    cancel();
                    return;
                }
                
                Location pearlLoc = pearl.getLocation();
                Wall hitWall = findWallWithProtectionZone(pearlLoc);
                
                if (hitWall != null) {
                    bounceEnderPearl(pearl);
                    cancel();
                }
            }
        }.runTaskTimer(wallManager.getPlugin(), 1L, 1L);
    }
    
    /**
     * Smart ender pearl bouncing with messaging
     */
    private void bounceEnderPearl(EnderPearl pearl) {
        Vector velocity = pearl.getVelocity();
        
        // Smart bounce calculation
        velocity.multiply(-0.8);
        velocity.add(new Vector(
            (Math.random() - 0.5) * 0.2,
            0.2, // Slight upward boost
            (Math.random() - 0.5) * 0.2
        ));
        
        pearl.setVelocity(velocity);
        
        // Enhanced visual effects
        Location location = pearl.getLocation();
        location.getWorld().spawnParticle(Particle.EXPLOSION_NORMAL, location, 8, 0.3, 0.3, 0.3, 0);
        location.getWorld().spawnParticle(Particle.END_ROD, location, 5, 0.2, 0.2, 0.2, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_GLASS_HIT, 0.8f, 1.2f);
        
        // Notify shooter with anti-spam messaging
        if (pearl.getShooter() instanceof Player) {
            Player shooter = (Player) pearl.getShooter();
            wallManager.sendMessage(shooter, "enderpearl_bounced");
            
            // Additional info message (less frequent)
            UUID shooterId = shooter.getUniqueId();
            Long lastInfo = lastViolationTime.get(shooterId);
            long currentTime = System.currentTimeMillis();
            
            if (lastInfo == null || (currentTime - lastInfo) > 10000) { // Every 10 seconds max
                shooter.sendMessage(wallManager.getMessage("enderpearl_info"));
                lastViolationTime.put(shooterId, currentTime);
            }
        }
    }
    
    /**
     * Handle player movement with PRIORITY on elytra detection
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!wallManager.areWallsEnabled()) return;
        
        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();
        
        if (to == null || player.hasPermission("barrierwalls.bypass")) return;
        
        // Check team bypass FIRST
        if (wallManager.isPlayerTeamBypassed(player)) {
            return; // Team has bypass permission
        }
        
        // PRIORITY: Handle elytra flight IMMEDIATELY when crossing walls
        if (player.isGliding()) {
            if (wallManager.crossesAnyWall(from, to)) {
                event.setCancelled(true);
                
                // Force immediate pushback for elytra
                handleElytraMovementBlocking(player, from, to);
                return;
            }
        }
        
        // Regular wall crossing detection for walking/running
        if (wallManager.crossesAnyWall(from, to)) {
            event.setCancelled(true);
            wallManager.sendMessage(player, "barrier_detected");
            
            // Light visual effect
            to.getWorld().spawnParticle(Particle.BLOCK_CRACK, to, 3, 0.2, 0.2, 0.2, 0, 
                org.bukkit.Material.BARRIER.createBlockData());
            
            // Update safe location
            lastSafeLocations.put(player.getUniqueId(), from.clone());
        }
    }
    
    /**
     * Handle elytra movement blocking directly in movement event
     */
    private void handleElytraMovementBlocking(Player player, Location from, Location to) {
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        
        // Check elytra-specific cooldown
        Long lastElytraTime = lastViolationTime.get(playerId);
        long cooldown = wallManager.getElytraCollisionCooldown();
        
        // Always apply physics, but limit messages/effects
        Vector currentVelocity = player.getVelocity();
        Vector pushBack = new Vector(
            -currentVelocity.getX() * 0.9,  // Strong pushback
            Math.max(-currentVelocity.getY() * 0.4, 0.6),  // Upward push
            -currentVelocity.getZ() * 0.9
        );
        
        player.setVelocity(pushBack);
        player.setNoDamageTicks(20); // 1 second immunity
        
        // Only show effects/messages if not in cooldown
        if (lastElytraTime == null || (currentTime - lastElytraTime) > cooldown) {
            if (wallManager.isElytraEffectsEnabled()) {
                to.getWorld().spawnParticle(Particle.EXPLOSION_NORMAL, to, 12, 0.7, 0.7, 0.7, 0.1);
                to.getWorld().spawnParticle(Particle.CLOUD, to, 15, 0.8, 0.8, 0.8, 0.1);
                player.playSound(to, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.1f);
            }
            
            wallManager.sendMessage(player, "barrier_detected");
            player.sendMessage("§c⚡ Elytra blocked by barrier!");
            
            lastViolationTime.put(playerId, currentTime);
        }
        
        // Update safe location
        lastSafeLocations.put(playerId, from.clone());
    }
    
    /**
     * Handle teleportation attempts
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (!wallManager.areWallsEnabled()) return;
        
        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();
        
        if (to == null || player.hasPermission("barrierwalls.bypass")) return;
        
        // Check if teleportation crosses barrier
        if (wallManager.crossesAnyWall(from, to)) {
            event.setCancelled(true);
            
            // Send appropriate message based on teleport cause
            if (event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) {
                wallManager.sendMessage(player, "enderpearl_bounced");
            } else {
                wallManager.sendMessage(player, "teleport_blocked");
            }
        }
    }
    
    /**
     * Handle tool selection for admins
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        
        if (!player.hasPermission("barrierwalls.admin")) return;
        
        if (event.getItem() == null || 
            event.getItem().getType() != wallManager.getSelectionTool()) return;
        
        if (event.getAction() != Action.LEFT_CLICK_BLOCK && 
            event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        
        if (event.getClickedBlock() == null) return;
        
        event.setCancelled(true);
        
        Location clickedLocation = event.getClickedBlock().getLocation();
        wallManager.handleToolSelection(player, clickedLocation);
    }
    
    /**
     * Handle player join with safety check
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Location joinLocation = player.getLocation();
        
        // Check if player spawns in protected zone
        Wall wall = findWallWithProtectionZone(joinLocation);
        if (wall != null) {
            // Use smart teleportation for spawn safety
            Location safeLocation = wall.getSafeLocationFrom(joinLocation);
            wallManager.smartTeleportPlayer(player, safeLocation, joinLocation);
            
            // Send welcome message with anti-spam
            wallManager.sendMessage(player, "protection_zone");
        }
        
        // Initialize safe location tracking
        lastSafeLocations.put(player.getUniqueId(), player.getLocation().clone());
    }
    
    /**
     * Clean up data on player quit
     */
    @EventHandler
    public void onPlayerQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        lastSafeLocations.remove(playerId);
        lastViolationTime.remove(playerId);
        violationCount.remove(playerId);
    }
    
    /**
     * Handle projectile hits in walls
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!wallManager.areWallsEnabled()) return;
        
        Projectile projectile = event.getEntity();
        Location hitLocation = projectile.getLocation();
        
        // If projectile hits inside a wall, remove it
        if (wallManager.isInsideAnyWall(hitLocation)) {
            projectile.remove();
            
            // Notify shooter with anti-spam messaging
            if (projectile.getShooter() instanceof Player) {
                Player shooter = (Player) projectile.getShooter();
                wallManager.sendMessage(shooter, "projectile_blocked");
            }
        }
    }
}