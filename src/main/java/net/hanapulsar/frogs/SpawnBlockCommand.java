package net.hanapulsar.frogs;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Vector3f; // IMPORTANT: Use the joml Vector3f

public class SpawnBlockCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be run by a player.");
            return true;
        }

        Player player = (Player) sender;
        Location spawnLocation = player.getLocation().add(0, 3, 0);

        // Spawn the BlockDisplay entity
        BlockDisplay flatPlane = (BlockDisplay) player.getWorld().spawnEntity(spawnLocation, EntityType.BLOCK_DISPLAY);

        // Set its appearance to a solid color block
        flatPlane.setBlock(Material.RED_CONCRETE.createBlockData());

        // --- This is the new part for scaling ---

        // 1. Get the current transformation (or create a new one)
        Transformation transformation = flatPlane.getTransformation();

        // 2. Define the scale. We want it 5 blocks wide (X), 0.1 blocks tall (Y), and 5 blocks long (Z).
        Vector3f scale = new Vector3f(5.0f, 0.1f, 5.0f);

        // 3. Apply the scale to the transformation
        transformation.getScale().set(scale);

        // 4. Set the entity's transformation
        flatPlane.setTransformation(transformation);

        player.sendMessage("Spawned a flat plane in the air!");

        return true;
    }
}