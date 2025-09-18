package net.hanapulsar.frogs;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3; // Import the Vec3 class
import org.bukkit.event.entity.EntityRemoveEvent;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class SuperSnowball extends Snowball {

    private int lifeTicks = 0;
    private final double SPIRAL_RADIUS = 0.7;
    private final double SPIRAL_SPEED = 0.45;

    // ... (Your constructor code remains the same) ...
    public SuperSnowball(Level world, LivingEntity shooter) {
        this(world, shooter, new ItemStack(Items.SNOWBALL));
    }

    public SuperSnowball(Level world, LivingEntity shooter, ItemStack item) {
        super(world, shooter, item);
        this.setNoGravity(true);
    }


    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        // We only run this logic on the server to send particles to players.
        if (this.level() instanceof ServerLevel serverLevel) {

            // --- NEW PERPENDICULAR SPIRAL LOGIC ---

            // 1. Get the direction the projectile is moving and normalize it (make its length 1).
            Vec3 forward = this.getDeltaMovement().normalize();

            // 2. Calculate the "right" vector.
            // A cross product finds a vector perpendicular to the first two.
            // We handle the edge case where the projectile is flying straight up or down.
            Vec3 right = forward.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 1.0E-7) { // If it's basically a zero vector...
                right = forward.cross(new Vec3(1, 0, 0)); // ...use the X-axis instead.
            }
            right = right.normalize();

            // 3. Calculate the projectile's local "up" vector.
            Vec3 up = right.cross(forward).normalize();

            // 4. Calculate the current angle for the animation.
            double angle = lifeTicks * SPIRAL_SPEED;

            // 5. Calculate the position of the particle on the 2D plane defined by our 'up' and 'right' vectors.
            double spiralX = SPIRAL_RADIUS * Math.cos(angle);
            double spiralY = SPIRAL_RADIUS * Math.sin(angle);

            // 6. Combine the vectors to get the final offset from the snowball's center.
            Vec3 particleOffset = right.scale(spiralX).add(up.scale(spiralY));
            Vec3 particlePos = this.position().add(particleOffset);
            Vec3 oppositeParticlePos = this.position().subtract(particleOffset); // For the second tail

            // 7. Send the particles to all nearby clients.
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, particlePos.x, particlePos.y, particlePos.z, 1, 0, 0, 0, 0);
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, oppositeParticlePos.x, oppositeParticlePos.y, oppositeParticlePos.z, 1, 0, 0, 0, 0);
        }

        // Auto-delete timer
        if (lifeTicks >= 80) {
            this.discard(EntityRemoveEvent.Cause.DESPAWN);
        }
    }

    protected void onHit(HitResult hitResult) {
        if (this.level().isClientSide) {
            return; // Do nothing on the client
        }

        // --- NEW LOGIC TO PREVENT CLIPPING ---
        Vec3 spawnPosition = hitResult.getLocation(); // Get the exact impact point

        // Check if the projectile hit a block
        if (hitResult instanceof BlockHitResult blockHitResult) {
            // Get the direction of the face that was hit (e.g., UP, NORTH, EAST)
            Direction hitDirection = blockHitResult.getDirection();

            // Create a tiny vector pushing away from that face (0.01 blocks)
            Vec3 offset = Vec3.atLowerCornerOf(hitDirection.getUnitVec3i()).scale(0.01);

            // Add the tiny offset to our spawn position
            spawnPosition = spawnPosition.add(offset);
        }
            // --- SPAWN THE NEW FLASHBANG EFFECT ---
            FlashbangDisplay flash = new FlashbangDisplay(this.level(), this.position());
            this.level().addFreshEntity(flash);
            // --- END OF NEW CODE ---


            // --- (Optional) You can still spawn your frost cloud as well! ---
            AreaEffectCloud cloud = new AreaEffectCloud(this.level(), this.getX(), this.getY(), this.getZ());
            cloud.setOwner((LivingEntity) this.getOwner());
            cloud.setRadius(3.0F);
            cloud.setDuration(100);
            cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
            cloud.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
            cloud.setCustomParticle(ParticleTypes.SNOWFLAKE);
            this.level().addFreshEntity(cloud);


            // Remove the projectile itself after it hits.
            this.discard(EntityRemoveEvent.Cause.HIT);
    }
}