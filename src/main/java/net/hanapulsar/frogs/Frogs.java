package net.hanapulsar.frogs;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Marker; // Import the Marker entity
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.World;

import java.util.HashSet;
import java.util.Set;

public final class Frogs extends JavaPlugin {

    // Keep track of blocks that are already being targeted to avoid issues.
    private final Set<Block> targetedBlocks = new HashSet<>();

    @Override
    public void onEnable() {
        // Plugin startup logic
        getServer().getPluginManager().registerEvents(new BlockPlaceListener(), this);

        // Schedule a task to run every second (20 ticks)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            // Assuming we are operating in the server's main world.
            // For a multi-world server, you'd loop through all worlds.
            World mainWorld = Bukkit.getServer().getWorlds().get(0);

            for (Frog frog : mainWorld.getEntitiesByClass(Frog.class)) {
                // Check if the frog is already trying to eat something
                if (frog.getTongueTarget() != null) {
                    continue; // Skip to the next frog
                }

                // Get the block the frog is looking at (within 5 blocks)
                Block targetBlock = frog.getTargetBlock(5); // Simplified method call

                // Check if the block is "tasty" and not already being targeted
                if (targetBlock != null && targetBlock.getType() == Material.DIRT && !targetedBlocks.contains(targetBlock)) {

                    // Mark this block as targeted
                    targetedBlocks.add(targetBlock);

                    // Calculate the center of the block for the marker
                    Location markerLocation = targetBlock.getLocation().add(0.5, 0.5, 0.5);

                    // Spawn the invisible marker entity
                    Marker marker = mainWorld.spawn(markerLocation, Marker.class);

                    // Tell the frog to eat the marker!
                    frog.setTongueTarget(marker);

                    // Schedule the block to disappear and the marker to be removed
                    Bukkit.getScheduler().runTaskLater(this, () -> {
                        targetBlock.setType(Material.AIR);
                        marker.remove(); // IMPORTANT: Always remove the marker
                        targetedBlocks.remove(targetBlock); // Un-mark the block
                    }, 10L); // 10 ticks = half a second delay
                }
            }
        }, 0L, 20L);
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
    }
}