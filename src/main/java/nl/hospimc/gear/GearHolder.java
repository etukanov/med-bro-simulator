package nl.hospimc.gear;

import net.minecraft.world.SimpleContainer;

/** Added to every Player by PlayerMixin: the trinket and backpack slots (see {@link Gear}). */
public interface GearHolder {
    SimpleContainer hospimc$gear();
}
