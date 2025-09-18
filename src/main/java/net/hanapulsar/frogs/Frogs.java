package net.hanapulsar.frogs;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class Frogs extends JavaPlugin {

    @Override
    public void onEnable() {
        // Plugin startup logic
        getServer().getPluginManager().registerEvents(new SnowballStickListener(), this);
        Objects.requireNonNull(this.getCommand("spawnsolidblock")).setExecutor(new SpawnBlockCommand());
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
    }
}