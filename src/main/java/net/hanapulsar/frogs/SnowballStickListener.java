package net.hanapulsar.frogs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.craftbukkit.v1_21_R5.CraftWorld;
import org.bukkit.craftbukkit.v1_21_R5.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class SnowballStickListener implements Listener {

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack itemInHand = player.getInventory().getItemInMainHand();

        // --- MODIFICATION START ---
        // 1. Check if the item is a stick and has a display name
        if (itemInHand.getType() != Material.STICK || !itemInHand.hasItemMeta() || !itemInHand.getItemMeta().hasDisplayName()) {
            return;
        }

        // 2. Check if the stick's name matches our desired name.
        // We use ChatColor.stripColor to ignore color codes in the name.
        String itemName = ChatColor.stripColor(itemInHand.getItemMeta().getDisplayName());
        if (!itemName.equalsIgnoreCase("Wand of Power")) { // You can change "Wand of Power" to anything!
            return;
        }
        // --- MODIFICATION END ---


        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {

            CraftPlayer craftPlayer = (CraftPlayer) player;
            ServerPlayer serverPlayer = craftPlayer.getHandle();
            ServerLevel serverLevel = ((CraftWorld) player.getWorld()).getHandle();

            SuperSnowball superSnowball = new SuperSnowball(serverLevel, serverPlayer);

            player.getWorld().playSound(
                    player.getLocation(),
                    Sound.ENTITY_PLAYER_ATTACK_SWEEP, // A nice "swoosh" sound for casting
                    SoundCategory.PLAYERS,
                    1.0F,
                    1.0F
            );

            superSnowball.shootFromRotation(serverPlayer, player.getLocation().getPitch(), player.getLocation().getYaw(), 0.0F, 2.0F, 1.0F); // Increased speed slightly

            serverLevel.addFreshEntity(superSnowball);
        }
    }
}