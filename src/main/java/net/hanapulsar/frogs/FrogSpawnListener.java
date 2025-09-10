package net.hanapulsar.frogs;

import org.bukkit.entity.EntityType;
import org.bukkit.entity.Frog;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;

public class FrogSpawnListener implements Listener {

    @EventHandler
    public void onFrogSpawn(EntitySpawnEvent event) {
        if (event.getEntityType() == EntityType.FROG) {
            Frog frog = (Frog) event.getEntity();
            // This is where you would add your custom AI goal to the frog.
            // The Spigot API for directly adding AI goals can be complex,
            // so this part often requires more advanced techniques.
        }
    }
}