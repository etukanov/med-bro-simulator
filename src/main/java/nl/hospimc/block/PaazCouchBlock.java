package nl.hospimc.block;

import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Rooms;

/** The PAAZ's room block: a therapy couch that you can lie on (see nl.hospimc.world.Paaz), with your head at the head end. */
public class PaazCouchBlock extends LongRoomBlock {
    public static final double SEAT_HEIGHT = 9 / 16.0;
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 9, 16);

    public PaazCouchBlock(Properties props, Rooms.Room room) {
        super(props, room, SHAPE, SHAPE);
    }
}
