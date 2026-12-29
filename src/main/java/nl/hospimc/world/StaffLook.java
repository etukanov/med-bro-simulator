package nl.hospimc.world;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModItems;

import java.util.Locale;

/**
 * What a hospital NPC looks like. They stay villagers on the server, so old worlds keep theirs; the look's name is sent to
 * the client, which draws them with its own model and textures/entity/staff/&lt;look&gt;.png (painted by tools/staff_looks.py).
 */
public final class StaffLook {
    /** How far somebody with this model sinks into a seat (players: -0.6). Without it their feet stand on the seat and they float above the chair. */
    public static final float SIT = -0.65f;

    /** Not saved: it follows from the NPC's tags, and is set again each time the NPC loads. */
    public static final AttachmentType<String> LOOK = AttachmentRegistry.create(HospiMC.id("staff_look"),
            b -> b.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

    private StaffLook() {}

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> apply(entity));
    }

    /** Dresses a hospital NPC. Does nothing to anyone else. */
    static void apply(Entity e) {
        if (!(e instanceof Villager v)) return;
        Doctors.Role role = Doctors.Role.of(v);
        String look;
        ItemStack held;
        if (role != null) {
            look = role.name().toLowerCase(Locale.ROOT);
            held = new ItemStack(role.held.get());
            if (role == Doctors.Role.BOEKHOUDER) held.set(DataComponents.ITEM_MODEL, HospiMC.id("stamp"));   // not an item of its own
        } else if (v.entityTags().contains(Receptionist.TAG)) {
            look = Receptionist.dress(v).texture;
            held = new ItemStack(ModItems.PAGER);   // the DECT
        } else return;
        v.setAttached(LOOK, look);
        StaffNoise.apply(v);
        v.setItemSlot(EquipmentSlot.MAINHAND, held);
        // NPCs from before they had a look wore (invisible) armor
        v.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        v.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        v.setDropChance(EquipmentSlot.MAINHAND, 0f);
    }
}
