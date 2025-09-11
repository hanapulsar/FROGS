package net.hanapulsar.frogs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;

public class EatBlockGoal extends Goal {

    private final Frog frog;
    private final ServerLevel level;
    private BlockPos targetBlock;

    public EatBlockGoal(Frog frog) {
        this.frog = frog;
        this.level = (ServerLevel) frog.level();
    }

    @Override
    public boolean canUse() {
        BlockPos posBelow = frog.blockPosition().below();
        BlockState state = level.getBlockState(posBelow);

        // Debug log (console)
        System.out.println("[DEBUG][canUse] Frog at " + frog.blockPosition() +
                " checking block below: " + state.getBlock().getName().getString());

        // Debug chat
        sendDebugChat("Frog checking block below: " + state.getBlock().getName().getString());

        if (!level.isEmptyBlock(posBelow)) {
            this.targetBlock = posBelow;

            // More debug info
            System.out.println("[DEBUG][canUse] Target set to " + targetBlock);
            sendDebugChat("Target block found at " + targetBlock);

            return true;
        }

        // If no block found
        System.out.println("[DEBUG][canUse] No block to eat.");
        sendDebugChat("No block to eat.");
        return false;
    }

    @Override
    public void start() {
        System.out.println("[DEBUG][start] Goal started. Target = " + targetBlock);
        sendDebugChat("Goal started. Target = " + targetBlock);

        this.frog.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (targetBlock != null) {
            BlockState state = level.getBlockState(targetBlock);

            System.out.println("[DEBUG][tick] Frog eating block: " + state.getBlock().getName().getString());
            sendDebugChat("Frog eating block: " + state.getBlock().getName().getString());

            // Break the block
            level.destroyBlock(targetBlock, true, this.frog);

            // Spawn particles
            for (int i = 0; i < 10; i++) {
                double x = targetBlock.getX() + 0.5 + (level.random.nextDouble() - 0.5);
                double y = targetBlock.getY() + 1.0;
                double z = targetBlock.getZ() + 0.5 + (level.random.nextDouble() - 0.5);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 1, 0, 0, 0, 0.0D);
            }

            stop();
        }
    }

    @Override
    public void stop() {
        System.out.println("[DEBUG][stop] Goal stopped. Clearing target.");
        sendDebugChat("Goal stopped. Clearing target.");

        this.targetBlock = null;
    }

    private void sendDebugChat(String msg) {
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.literal("§a[DEBUG] " + msg));
        }
    }
}
