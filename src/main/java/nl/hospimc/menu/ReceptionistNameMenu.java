package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.HospitalSettings;

import java.util.List;
import java.util.UUID;

/** Typing the receptionist's name, opened from the Settings tab. An empty text gives them their own name back. */
public class ReceptionistNameMenu extends TextMenu {
    private final UUID hospital;

    public ReceptionistNameMenu(int id, Inventory inv, UUID hospital, String now) {
        super(id, inv, ContainerLevelAccess.NULL);   // works anywhere, not only at a desk
        this.hospital = hospital;
        start(now.isEmpty() ? "Receptionist " : now);
    }

    @Override
    ItemStack result(String text) {
        String s = HospitalSettings.clean(text, HospitalSettings.NAME_MAX);
        ItemStack out = new ItemStack(s.isEmpty() ? Items.BARRIER : Items.NAME_TAG);
        out.set(DataComponents.CUSTOM_NAME, Component.literal(s.isEmpty() ? "Their own name" : s).withStyle(st -> st.withItalic(false)));
        out.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(s.isEmpty() ? "Click to let them pick" : "Click to save")
                .withStyle(st -> st.withColor(ChatFormatting.YELLOW).withItalic(false)))));
        return out;
    }

    @Override
    boolean confirm(ServerPlayer p, String text) {
        if (!HospitalSettings.setReceptionistName(p, hospital, text)) return false;
        p.closeContainer();
        Dossier.open(p, Dossier.Source.POCKET, null, hospital, "receptionist");
        return true;
    }
}
