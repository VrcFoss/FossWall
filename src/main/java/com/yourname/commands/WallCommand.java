package com.yourname.barrierwalls.commands;

import com.yourname.barrierwalls.BarrierWallsPlugin;
import com.yourname.barrierwalls.manager.WallManager;
import com.yourname.barrierwalls.model.Wall;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Complete Fixed WallCommand with proper team management
 */
public class WallCommand implements CommandExecutor, TabCompleter {
    
    private final BarrierWallsPlugin plugin;
    private final WallManager wallManager;
    
    public WallCommand(BarrierWallsPlugin plugin, WallManager wallManager) {
        this.plugin = plugin;
        this.wallManager = wallManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("barrierwalls.admin")) {
            sender.sendMessage(wallManager.getMessage("no_permission"));
            return true;
        }
        
        if (args.length == 0) {
            sendHelpMessage(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "create":
                return handleCreateCommand(sender, args);
            case "delete":
                return handleDeleteCommand(sender, args);
            case "list":
                return handleListCommand(sender);
            case "reload":
                return handleReloadCommand(sender);
            case "toggle":
                return handleToggleCommand(sender);
            case "tool":
                return handleToolCommand(sender, args);
            case "pos1":
                return handlePos1Command(sender);
            case "pos2":
                return handlePos2Command(sender);
            case "debug":
                return handleDebugCommand(sender);
            case "team":
                return handleTeamCommand(sender, args);
            default:
                sendHelpMessage(sender);
                return true;
        }
    }
    
    /**
     * Handle wall creation command with proper messaging
     */
    private boolean handleCreateCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cThis command can only be used by players!");
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(wallManager.getMessage("invalid_usage")
                .replace("%usage%", "/wall create <name>"));
            return true;
        }
        
        Player player = (Player) sender;
        String wallName = args[1];
        
        // Check if wall already exists
        if (wallManager.getWall(wallName) != null) {
            player.sendMessage(wallManager.getMessage("wall_already_exists")
                .replace("%name%", wallName));
            return true;
        }
        
        // Get BOTH corners from selections
        Location firstCorner = wallManager.getFirstCorner(player);
        Location secondCorner = wallManager.getSecondCorner(player);
        
        if (firstCorner == null || secondCorner == null) {
            player.sendMessage(wallManager.getMessage("must_select_corners"));
            
            String toolName = wallManager.getSelectionTool().name().toLowerCase().replace('_', ' ');
            player.sendMessage(wallManager.getMessage("use_tool_or_commands")
                .replace("%tool%", toolName));
            
            // Debug info
            player.sendMessage("§7DEBUG - First corner: " + (firstCorner != null ? "✓" : "✗"));
            player.sendMessage("§7DEBUG - Second corner: " + (secondCorner != null ? "✓" : "✗"));
            
            return true;
        }
        
        // Ensure both corners are in the same world
        if (!firstCorner.getWorld().equals(secondCorner.getWorld())) {
            player.sendMessage(wallManager.getMessage("same_world_required"));
            return true;
        }
        
        // Create the wall
        boolean created = wallManager.createWall(wallName, firstCorner, secondCorner);
        
        if (created) {
            player.sendMessage(wallManager.getMessage("wall_created")
                .replace("%name%", wallName));
            
            player.sendMessage("§7Corner 1: §f" + formatLocation(firstCorner));
            player.sendMessage("§7Corner 2: §f" + formatLocation(secondCorner));
            
            // Calculate volume for info
            int volume = calculateVolume(firstCorner, secondCorner);
            player.sendMessage("§7Volume: §f" + volume + " blocks");
            player.sendMessage("§7Protection zone: §f" + (volume * 8) + " blocks (with 2-block buffer)");
            
            // Clear the selections
            wallManager.clearSelection(player);
            
            // Test the wall immediately
            if (wallManager.isDebugEnabled()) {
                testWallFunctionality(player, wallName);
            }
            
        } else {
            player.sendMessage(wallManager.getMessage("creation_failed"));
        }
        
        return true;
    }
    
    /**
     * Test wall functionality immediately after creation
     */
    private void testWallFunctionality(Player player, String wallName) {
        Wall wall = wallManager.getWall(wallName);
        if (wall == null) {
            player.sendMessage("§c[TEST] Wall not found after creation!");
            return;
        }
        
        Location playerLoc = player.getLocation();
        
        // Test containment
        boolean inCore = wall.contains(playerLoc);
        boolean inProtection = wall.isInProtectionZone(playerLoc);
        
        player.sendMessage("§7[TEST] Your position relative to wall:");
        player.sendMessage("§7- In core zone: " + (inCore ? "§aYES" : "§cNO"));
        player.sendMessage("§7- In protection zone: " + (inProtection ? "§aYES" : "§cNO"));
        
        if (inProtection && !inCore) {
            player.sendMessage("§e[TEST] You're in protection zone - you should be moved!");
        }
    }
    
    /**
     * Handle pos1 command
     */
    private boolean handlePos1Command(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cThis command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        Location location = player.getLocation().getBlock().getLocation();
        
        wallManager.setFirstCorner(player, location);
        
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("x", String.valueOf((int) location.getX()));
        placeholders.put("y", String.valueOf((int) location.getY()));
        placeholders.put("z", String.valueOf((int) location.getZ()));
        
        wallManager.sendMessage(player, "selection_pos1", placeholders);
        
        return true;
    }
    
    /**
     * Handle pos2 command
     */
    private boolean handlePos2Command(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cThis command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        Location location = player.getLocation().getBlock().getLocation();
        
        wallManager.setSecondCorner(player, location);
        
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("x", String.valueOf((int) location.getX()));
        placeholders.put("y", String.valueOf((int) location.getY()));
        placeholders.put("z", String.valueOf((int) location.getZ()));
        
        wallManager.sendMessage(player, "selection_pos2", placeholders);
        
        return true;
    }
    
    /**
     * Handle debug command
     */
    private boolean handleDebugCommand(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cThis command can only be used by players!");
            return true;
        }
        
        Player player = (Player) sender;
        Location playerLoc = player.getLocation();
        
        player.sendMessage("§6=== DEBUG INFORMATION ===");
        player.sendMessage("§7Your location: §f" + formatLocation(playerLoc));
        player.sendMessage("§7Walls enabled: " + (wallManager.areWallsEnabled() ? "§aYES" : "§cNO"));
        player.sendMessage("§7Debug mode: " + (wallManager.isDebugEnabled() ? "§aYES" : "§cNO"));
        player.sendMessage("§7Team bypass: " + (wallManager.isTeamBypassEnabled() ? "§aYES" : "§cNO"));
        player.sendMessage("§7Total walls: §f" + wallManager.getWallCount());
        
        // Check player team
        org.bukkit.scoreboard.Scoreboard scoreboard = player.getScoreboard();
        org.bukkit.scoreboard.Team team = scoreboard.getEntryTeam(player.getName());
        if (team != null) {
            boolean teamBypassed = wallManager.isPlayerTeamBypassed(player);
            player.sendMessage("§7Your team: §e" + team.getName() + 
                " §7(Bypass: " + (teamBypassed ? "§aYES" : "§cNO") + "§7)");
        } else {
            player.sendMessage("§7Your team: §7None");
        }
        
        // Check all walls
        for (String wallName : wallManager.getWallNames()) {
            Wall wall = wallManager.getWall(wallName);
            if (wall != null) {
                boolean inCore = wall.contains(playerLoc);
                boolean inProtection = wall.isInProtectionZone(playerLoc);
                
                player.sendMessage("§7Wall '§e" + wallName + "§7':");
                player.sendMessage("§8  - In core: " + (inCore ? "§aYES" : "§cNO"));
                player.sendMessage("§8  - In protection: " + (inProtection ? "§aYES" : "§cNO"));
            }
        }
        
        return true;
    }
    
    /**
     * Handle team management commands
     */
    private boolean handleTeamCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c/wall team <add|remove|list|toggle> [team_name]");
            return true;
        }
        
        String teamAction = args[1].toLowerCase();
        
        switch (teamAction) {
            case "add":
                if (args.length < 3) {
                    sender.sendMessage(wallManager.getMessage("invalid_usage")
                        .replace("%usage%", "/wall team add <team_name>"));
                    return true;
                }
                String addTeamName = args[2];
                if (wallManager.addBypassTeam(addTeamName)) {
                    sender.sendMessage(wallManager.getMessage("team_added")
                        .replace("%team%", addTeamName));
                } else {
                    sender.sendMessage(wallManager.getMessage("team_already_exists")
                        .replace("%team%", addTeamName));
                }
                break;
                
            case "remove":
                if (args.length < 3) {
                    sender.sendMessage(wallManager.getMessage("invalid_usage")
                        .replace("%usage%", "/wall team remove <team_name>"));
                    return true;
                }
                String removeTeamName = args[2];
                if (wallManager.removeBypassTeam(removeTeamName)) {
                    sender.sendMessage(wallManager.getMessage("team_removed")
                        .replace("%team%", removeTeamName));
                } else {
                    sender.sendMessage(wallManager.getMessage("team_not_found")
                        .replace("%team%", removeTeamName));
                }
                break;
                
            case "list":
                Set<String> teams = wallManager.getBypassTeams();
                sender.sendMessage("§6=== Team Bypass System ===");
                sender.sendMessage("§7Status: " + (wallManager.isTeamBypassEnabled() ? "§aEnabled" : "§cDisabled"));
                
                if (teams.isEmpty()) {
                    sender.sendMessage(wallManager.getMessage("no_bypass_teams"));
                } else {
                    String teamsList = String.join("§7, §e", teams);
                    sender.sendMessage(wallManager.getMessage("bypass_teams_list")
                        .replace("%teams%", teamsList));
                }
                break;
                
            case "toggle":
                boolean newState = wallManager.toggleTeamBypass();
                if (newState) {
                    sender.sendMessage(wallManager.getMessage("team_bypass_enabled"));
                } else {
                    sender.sendMessage(wallManager.getMessage("team_bypass_disabled"));
                }
                break;
                
            default:
                sender.sendMessage("§c/wall team <add|remove|list|toggle> [team_name]");
                break;
        }
        
        return true;
    }
    
    /**
     * Handle wall deletion command
     */
    private boolean handleDeleteCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(wallManager.getMessage("invalid_usage")
                .replace("%usage%", "/wall delete <name>"));
            return true;
        }
        
        String wallName = args[1];
        
        if (wallManager.deleteWall(wallName)) {
            sender.sendMessage(wallManager.getMessage("wall_deleted")
                .replace("%name%", wallName));
        } else {
            sender.sendMessage(wallManager.getMessage("wall_not_found")
                .replace("%name%", wallName));
        }
        
        return true;
    }
    
    /**
     * Handle wall listing command
     */
    private boolean handleListCommand(CommandSender sender) {
        if (wallManager.getWallCount() == 0) {
            sender.sendMessage("§7No walls have been created.");
            return true;
        }
        
        sender.sendMessage("§6=== Barrier Walls ===");
        sender.sendMessage("§7Status: " + (wallManager.areWallsEnabled() ? "§aEnabled" : "§cDisabled"));
        sender.sendMessage("§7Debug: " + (wallManager.isDebugEnabled() ? "§aEnabled" : "§cDisabled"));
        sender.sendMessage("§7Team bypass: " + (wallManager.isTeamBypassEnabled() ? "§aEnabled" : "§cDisabled"));
        sender.sendMessage("§7Tool: §e" + wallManager.getSelectionTool().name().toLowerCase().replace('_', ' '));
        sender.sendMessage("§7Walls (" + wallManager.getWallCount() + "):");
        
        for (String wallName : wallManager.getWallNames()) {
            Wall wall = wallManager.getWall(wallName);
            sender.sendMessage("§8 - §e" + wallName + " §7in §f" + wall.getWorldName());
        }
        
        return true;
    }
    
    /**
     * Handle configuration reload command
     */
    private boolean handleReloadCommand(CommandSender sender) {
        try {
            wallManager.loadConfig();
            sender.sendMessage(wallManager.getMessage("walls_reloaded")
                .replace("%count%", String.valueOf(wallManager.getWallCount())));
        } catch (Exception e) {
            sender.sendMessage("§cError reloading configuration: " + e.getMessage());
            plugin.getLogger().severe("Error reloading config: " + e.getMessage());
        }
        
        return true;
    }
    
    /**
     * Handle global toggle command
     */
    private boolean handleToggleCommand(CommandSender sender) {
        boolean newState = wallManager.toggleWalls();
        
        if (newState) {
            sender.sendMessage(wallManager.getMessage("walls_enabled"));
        } else {
            sender.sendMessage(wallManager.getMessage("walls_disabled"));
        }
        
        return true;
    }
    
    /**
     * Handle tool selection command
     */
    private boolean handleToolCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(wallManager.getMessage("invalid_usage")
                .replace("%usage%", "/wall tool <minecraft:item>"));
            sender.sendMessage("§7Example: /wall tool minecraft:stick");
            return true;
        }
        
        String toolName = args[1];
        Material tool = Material.matchMaterial(toolName);
        
        if (tool == null) {
            sender.sendMessage("§cInvalid item: " + toolName);
            return true;
        }
        
        wallManager.setSelectionTool(tool);
        sender.sendMessage("§aSelection tool changed to: §e" + tool.name().toLowerCase().replace('_', ' '));
        
        return true;
    }
    
    /**
     * Send help message showing all available commands
     */
    private void sendHelpMessage(CommandSender sender) {
        sender.sendMessage("§6=== FossWalls Commands ===");
        sender.sendMessage("§e/wall create <name> §7- Create a wall using selected corners");
        sender.sendMessage("§e/wall delete <name> §7- Delete an existing wall");
        sender.sendMessage("§e/wall list §7- List all existing walls");
        sender.sendMessage("§e/wall reload §7- Reload configuration");
        sender.sendMessage("§e/wall toggle §7- Enable/disable all walls");
        sender.sendMessage("§e/wall tool <item> §7- Change selection tool");
        sender.sendMessage("§6=== Selection Commands ===");
        sender.sendMessage("§e/wall pos1 §7- Set first corner to your location");
        sender.sendMessage("§e/wall pos2 §7- Set second corner to your location");
        sender.sendMessage("§6=== Team Bypass Commands ===");
        sender.sendMessage("§e/wall team toggle §7- Enable/disable team bypass system");
        sender.sendMessage("§e/wall team add <team> §7- Add team to bypass list");
        sender.sendMessage("§e/wall team remove <team> §7- Remove team from bypass list");
        sender.sendMessage("§e/wall team list §7- List all bypass teams");
        sender.sendMessage("§6=== Debug Commands ===");
        sender.sendMessage("§e/wall debug §7- Show debug information");
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (!sender.hasPermission("barrierwalls.admin")) {
            return completions;
        }
        
        if (args.length == 1) {
            // First argument - subcommands
            List<String> subCommands = Arrays.asList("create", "delete", "list", "reload", "toggle", "tool", "pos1", "pos2", "debug", "team");
            String partial = args[0].toLowerCase();
            
            for (String subCommand : subCommands) {
                if (subCommand.startsWith(partial)) {
                    completions.add(subCommand);
                }
            }
        } else if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            
            if ("delete".equals(subCommand)) {
                // Tab complete wall names for deletion
                String partial = args[1].toLowerCase();
                for (String wallName : wallManager.getWallNames()) {
                    if (wallName.toLowerCase().startsWith(partial)) {
                        completions.add(wallName);
                    }
                }
            } else if ("tool".equals(subCommand)) {
                // Tab complete common tools
                List<String> tools = Arrays.asList("minecraft:wooden_axe", "minecraft:stick", 
                    "minecraft:golden_axe", "minecraft:iron_axe", "minecraft:blaze_rod");
                String partial = args[1].toLowerCase();
                
                for (String tool : tools) {
                    if (tool.startsWith(partial)) {
                        completions.add(tool);
                    }
                }
            } else if ("team".equals(subCommand)) {
                // Tab complete team subcommands
                List<String> teamCommands = Arrays.asList("add", "remove", "list", "toggle");
                String partial = args[1].toLowerCase();
                
                for (String teamCommand : teamCommands) {
                    if (teamCommand.startsWith(partial)) {
                        completions.add(teamCommand);
                    }
                }
            }
        } else if (args.length == 3 && "team".equals(args[0].toLowerCase())) {
            String teamAction = args[1].toLowerCase();
            
            if ("remove".equals(teamAction)) {
                // Tab complete existing bypass teams for removal
                String partial = args[2].toLowerCase();
                for (String teamName : wallManager.getBypassTeams()) {
                    if (teamName.toLowerCase().startsWith(partial)) {
                        completions.add(teamName);
                    }
                }
            } else if ("add".equals(teamAction)) {
                // Tab complete existing scoreboard teams for addition
                String partial = args[2].toLowerCase();
                try {
                    org.bukkit.scoreboard.Scoreboard mainScoreboard = plugin.getServer().getScoreboardManager().getMainScoreboard();
                    for (org.bukkit.scoreboard.Team team : mainScoreboard.getTeams()) {
                        if (team.getName().toLowerCase().startsWith(partial) && 
                            !wallManager.getBypassTeams().contains(team.getName())) {
                            completions.add(team.getName());
                        }
                    }
                } catch (Exception e) {
                    // Ignore tab completion errors for teams
                }
            }
        }
        
        return completions;
    }
    
    /**
     * Format location for display
     */
    private String formatLocation(Location loc) {
        return String.format("%.0f, %.0f, %.0f in %s", 
            loc.getX(), loc.getY(), loc.getZ(), loc.getWorld().getName());
    }
    
    /**
     * Calculate volume between two corners
     */
    private int calculateVolume(Location corner1, Location corner2) {
        int dx = Math.abs(corner1.getBlockX() - corner2.getBlockX()) + 1;
        int dy = Math.abs(corner1.getBlockY() - corner2.getBlockY()) + 1;
        int dz = Math.abs(corner1.getBlockZ() - corner2.getBlockZ()) + 1;
        
        return dx * dy * dz;
    }
}