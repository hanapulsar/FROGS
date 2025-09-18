package net.hanapulsar.frogs;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class FlashbangDisplay extends ItemDisplay {

    private static final int ANIMATION_TICKS = 4;
    private static final float START_SCALE = 10.0f;

    // --- NEW: Define the final transformation so we don't have to create it every time ---
    private static final Transformation FINAL_TRANSFORMATION = new Transformation(
            null, null, new Vector3f(0.0f, 0.0f, 0.0f), null
    );

    private int lifeTicks = 0;

    public FlashbangDisplay(Level world, Vec3 position) {
        super(EntityType.ITEM_DISPLAY, world);

        this.setItemStack(new ItemStack(Items.SNOW_BLOCK));
        this.setPos(position);

        Transformation startTransformation = new Transformation(
                null, null, new Vector3f(START_SCALE, START_SCALE, START_SCALE), null
        );

        this.setTransformationInterpolationDuration(ANIMATION_TICKS);
        this.setTransformationInterpolationDelay(0);
        this.setTransformation(startTransformation);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        if (lifeTicks == 1) {
            // --- CHANGE: Use our new zero-scale transformation ---
            this.setTransformation(FINAL_TRANSFORMATION);
        }

        if (lifeTicks > ANIMATION_TICKS + 5) {
            this.discard();
        }
    }
}