// ================== Wall.java AMÉLIORÉ ==================

package com.yourname.barrierwalls.model;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.Bukkit;

/**
 * Represents a barrier wall with expanded protection zone
 */
public class Wall {
    
    private final String name;
    private final String worldName;
    private final Location corner1;
    private final Location corner2;
    
    // Cached boundary values for performance
    private final double minX, maxX, minY, maxY, minZ, maxZ;
    
    // Protection zone boundaries (2 blocks larger on each side)
    private final double protectionMinX, protectionMaxX;
    private final double protectionMinY, protectionMaxY;  
    private final double protectionMinZ, protectionMaxZ;
    
    public Wall(String name, String worldName, Location corner1, Location corner2) {
        this.name = name;
        this.worldName = worldName;
        this.corner1 = corner1.clone();
        this.corner2 = corner2.clone();
        
        // Calculate core boundaries
        this.minX = Math.min(corner1.getX(), corner2.getX());
        this.maxX = Math.max(corner1.getX(), corner2.getX());
        this.minY = Math.min(corner1.getY(), corner2.getY());
        this.maxY = Math.max(corner1.getY(), corner2.getY());
        this.minZ = Math.min(corner1.getZ(), corner2.getZ());
        this.maxZ = Math.max(corner1.getZ(), corner2.getZ());
        
        // Calculate protection zone (2 blocks expanded)
        this.protectionMinX = minX - 2;
        this.protectionMaxX = maxX + 2;
        this.protectionMinY = minY - 2;
        this.protectionMaxY = maxY + 2;
        this.protectionMinZ = minZ - 2;
        this.protectionMaxZ = maxZ + 2;
    }
    
    /**
     * Check if location is in core wall region
     */
    public boolean contains(Location location) {
        if (!location.getWorld().getName().equals(worldName)) {
            return false;
        }
        
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
        
        return x >= minX && x <= maxX &&
               y >= minY && y <= maxY &&
               z >= minZ && z <= maxZ;
    }
    
    /**
     * Check if location is in protection zone (core + 2 blocks)
     */
    public boolean isInProtectionZone(Location location) {
        if (!location.getWorld().getName().equals(worldName)) {
            return false;
        }
        
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
        
        return x >= protectionMinX && x <= protectionMaxX &&
               y >= protectionMinY && y <= protectionMaxY &&
               z >= protectionMinZ && z <= protectionMaxZ;
    }
    
    /**
     * Get safe location outside protection zone
     */
    public Location getSafeLocationFrom(Location playerLocation) {
        double x = playerLocation.getX();
        double y = playerLocation.getY();
        double z = playerLocation.getZ();
        
        // Find the closest edge of protection zone
        double pushX = 0, pushZ = 0;
        
        // Determine which side to push the player to
        if (x < (protectionMinX + protectionMaxX) / 2) {
            // Player is on the west side, push west
            pushX = protectionMinX - 1;
        } else {
            // Player is on the east side, push east
            pushX = protectionMaxX + 1;
        }
        
        if (z < (protectionMinZ + protectionMaxZ) / 2) {
            // Player is on the north side, push north
            pushZ = protectionMinZ - 1;
        } else {
            // Player is on the south side, push south
            pushZ = protectionMaxZ + 1;
        }
        
        return new Location(playerLocation.getWorld(), pushX, y, pushZ);
    }
    
    /**
     * Check if movement crosses the wall or protection zone
     */
    public boolean crossesWall(Location from, Location to) {
        if (!from.getWorld().getName().equals(worldName) || 
            !to.getWorld().getName().equals(worldName)) {
            return false;
        }
        
        boolean fromInside = contains(from) || isInProtectionZone(from);
        boolean toInside = contains(to) || isInProtectionZone(to);
        
        return fromInside != toInside;
    }
    
    // Getters
    public String getName() { return name; }
    public String getWorldName() { return worldName; }
    public Location getCorner1() { return corner1.clone(); }
    public Location getCorner2() { return corner2.clone(); }
    public World getWorld() { return Bukkit.getWorld(worldName); }
    
    public static String locationToString(Location corner) {
        return String.format("%.1f,%.1f,%.1f", corner.getX(), corner.getY(), corner.getZ());
    }
    
    public static Location stringToLocation(World world, String locationStr) {
        String[] parts = locationStr.split(",");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid location format: " + locationStr);
        }
        
        double x = Double.parseDouble(parts[0]);
        double y = Double.parseDouble(parts[1]);
        double z = Double.parseDouble(parts[2]);
        
        return new Location(world, x, y, z);
    }
}