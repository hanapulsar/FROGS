package net.hanapulsar.frogs;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

public class BlockPlaceListener implements Listener {

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        // Get the block that was just placed
        Block placedBlock = event.getBlock();

        // Get the location of the placed block
        Location placedBlockLocation = placedBlock.getLocation();

        // Calculate the location for the block above it
        Location blockAboveLocation = placedBlockLocation.add(0, 1, 0);

        // Set the block above to be a stone block (you can change this)
        blockAboveLocation.getBlock().setType(Material.DIRT);
    }
}