package net.hanapulsar.frogs;

import org.bukkit.craftbukkit.v1_21_R5.entity.CraftFrog;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Frog;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;

public class FrogSpawnListener implements Listener {

    @EventHandler
    public void onFrogSpawn(EntitySpawnEvent event) {
        if (event.getEntityType() != EntityType.FROG) {
            return;
        }

        // Get the CraftBukkit Frog and then the underlying NMS Frog
        Frog bukkitFrog = (Frog) event.getEntity();
        net.minecraft.world.entity.animal.frog.Frog nmsFrog = ((CraftFrog) bukkitFrog).getHandle();

        // Add our custom goal to the frog's AI brain with a priority of 3 (example)
        nmsFrog.goalSelector.addGoal(3, new EatBlockGoal(nmsFrog));
    }
}