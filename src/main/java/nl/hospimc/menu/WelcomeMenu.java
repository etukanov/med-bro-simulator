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

/** Typing the hospital's welcome message, opened from the Settings tab. An empty text turns it off. */
public class WelcomeMenu extends TextMenu {
    /** Filled in when there is no message yet, so there is something to laugh at (or keep). */
    private static final String EXAMPLE = "Bezoekuur is van 14u tot 14u05.";
    private final UUID hospital;

    public WelcomeMenu(int id, Inventory inv, UUID hospital) {
        super(id, inv, ContainerLevelAccess.NULL);   // works anywhere, not only at a desk
        this.hospital = hospital;
        String now = HospitalSettings.welcome(hospital);
        start(now.isEmpty() ? EXAMPLE : now);
    }

    @Override
    ItemStack result(String text) {
        String s = HospitalSettings.clean(text);
        ItemStack out = new ItemStack(s.isEmpty() ? Items.BARRIER : Items.WRITABLE_BOOK);
        out.set(DataComponents.CUSTOM_NAME, Component.literal(s.isEmpty() ? "No welcome message" : s).withStyle(st -> st.withItalic(false)));
        out.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(s.isEmpty() ? "Click to turn it off" : "Click to save")
                .withStyle(st -> st.withColor(ChatFormatting.YELLOW).withItalic(false)))));
        return out;
    }

    @Override
    boolean confirm(ServerPlayer p, String text) {
        if (!HospitalSettings.setWelcome(p, hospital, text)) return false;
        p.closeContainer();
        Dossier.openHospital(p);   // back to the Settings tab
        return true;
    }
}
