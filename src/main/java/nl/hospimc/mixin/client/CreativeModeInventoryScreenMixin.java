package nl.hospimc.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import nl.hospimc.HospiMC;
import nl.hospimc.gear.Gear;
import nl.hospimc.gear.GearHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;

/**
 * The creative inventory tab copies every survival slot, and lays out the ones it doesn't know (our trinket and
 * backpack slots) on top of the hotbar. This moves them to a row of their own right of the character, and draws
 * their frames. Creative edits reach the server through ServerGamePacketListenerImplMixin.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private static CreativeModeTab selectedTab;

    @Shadow protected abstract void updateSlotWidgets();

    @Unique private static final Identifier HOSPIMC_SLOT_FRAME = HospiMC.id("container/slot/frame");
    /** Top-left of the first gear slot in the creative inventory tab; the others follow to the right. */
    @Unique private static final int HOSPIMC_X = 127, HOSPIMC_Y = 20;
    @Unique private static Constructor<?> hospimc$wrapperNew;
    @Unique private static Field hospimc$wrapperTarget;

    private CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "showTab", at = @At("TAIL"))
    private void hospimc$placeGearSlots(CreativeModeTab tab, CallbackInfo ci) {
        if (selectedTab.getType() != CreativeModeTab.Type.INVENTORY || minecraft == null || minecraft.player == null) return;
        var gear = ((GearHolder) minecraft.player).hospimc$gear();
        try {
            if (hospimc$wrapperNew == null) {
                Class<?> c = Class.forName("net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$SlotWrapper");
                hospimc$wrapperNew = c.getDeclaredConstructor(Slot.class, int.class, int.class, int.class);
                hospimc$wrapperNew.setAccessible(true);
                hospimc$wrapperTarget = c.getDeclaredField("target");
                hospimc$wrapperTarget.setAccessible(true);
            }
            List<Slot> slots = this.menu.slots;
            boolean changed = false;
            for (int i = 0; i < slots.size(); i++) {
                Slot s = slots.get(i);
                if (s.container != gear || !hospimc$wrapperNew.getDeclaringClass().isInstance(s)) continue;
                Slot target = (Slot) hospimc$wrapperTarget.get(s);
                int n = target.getContainerSlot();
                slots.set(i, (Slot) hospimc$wrapperNew.newInstance(target, target.index, HOSPIMC_X + n * 18, HOSPIMC_Y));
                changed = true;
            }
            if (changed) updateSlotWidgets();
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Fall back to hiding them, so the hotbar stays usable.
            HospiMC.LOGGER.warn("Couldn't place the gear slots in the creative inventory", e);
            this.menu.slots.removeIf(s -> s.container == gear);
            updateSlotWidgets();
        }
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void hospimc$drawGearFrames(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (selectedTab.getType() != CreativeModeTab.Type.INVENTORY) return;
        for (int i = 0; i < Gear.SIZE; i++)
            graphics.blitSprite(GuiPipeline.TEXTURED, HOSPIMC_SLOT_FRAME, this.leftPos + HOSPIMC_X - 1 + i * 18, this.topPos + HOSPIMC_Y - 1, 18, 18);
    }
}
