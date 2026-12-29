package nl.hospimc.block;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.shapes.Shapes;

/** A drawer of the morgue wall. It slides open when you look inside, and holds nine stacks of whatever you don't want to explain. */
public class MorgueDrawerBlock extends StorageFurnitureBlock {
    public MorgueDrawerBlock(Properties props) { super(props, Shapes.block(), 1); }

    @Override
    protected Component title() { return Component.literal("⚰ Morgue Drawer"); }

    @Override
    protected SoundEvent sound(boolean open) { return open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE; }
}
