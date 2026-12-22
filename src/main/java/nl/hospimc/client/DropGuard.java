package nl.hospimc.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.client.settings.HudSettings;
import nl.hospimc.item.DeBoronItem;
import nl.hospimc.item.GearTier;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/**
 * Stops the drop key (Q) from throwing away Legendary gear or the Boron & Boulpaep by accident: the first press only
 * warns, a second press within 2 seconds drops it. Dragging an item out of the inventory is never blocked.
 * Client only (see MinecraftMixin and AbstractContainerScreenMixin), so it works on any server.
 */
public final class DropGuard {
    private static final long WINDOW_MS = 2000;
    private static final String SETTING = "confirmLegendaryDrop";

    private static boolean on = true;

    /** What the first press was on: the item and where it was (the open screen, or null in the game, and its slot). */
    private static Item item;
    private static Object place;
    private static int slot;
    private static long until;
    /** The drop key came up since the first press. Holding the key repeats it, and that must not count as the second press. */
    private static boolean released;

    private DropGuard() {}

    static void init() {
        load();
        HudSettings.register(new HudSettings.Section("Gear", List.of(
                new HudSettings.Row("Legendary drop lock", "Legendary gear and the Boron need two presses to drop",
                        () -> on ? "On" : "Off",
                        d -> { on = !on; item = null; save(); }))));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (!mc.options.keyDrop.isDown()) released = true; });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> item = null);
        // the message above the hotbar is hard to see behind an open inventory, so the tooltip says it too
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (place instanceof Slot s && armed() && s.getItem() == stack) lines.addAll(Math.min(1, lines.size()), warning());
        });
    }

    /** The drop key was pressed in the game with stack in hand. True: go ahead and drop it. */
    public static boolean allowInGame(ItemStack stack, int hotbarSlot) {
        return allow(stack, null, hotbarSlot, !released);
    }

    /** The drop key was pressed on a slot of an open inventory. repeat: the key is being held. */
    public static boolean allowInScreen(Slot in, boolean repeat) {
        return allow(in.getItem(), in, in.index, repeat);
    }

    private static boolean allow(ItemStack stack, Object where, int index, boolean held) {
        if (!on || !isProtected(stack)) return true;
        if (armed() && stack.is(item) && place == where && slot == index) {
            if (held) return false;
            item = null;
            return true;
        }
        item = stack.getItem();
        place = where;
        slot = index;
        until = Util.getMillis() + WINDOW_MS;
        released = false;
        Minecraft mc = Minecraft.getInstance();
        List<Component> w = warning();
        if (mc.player != null) mc.player.sendOverlayMessage(w.get(0).copy().append(" ").append(w.get(1)));
        return false;
    }

    private static boolean armed() { return item != null && Util.getMillis() < until; }

    private static boolean isProtected(ItemStack stack) {
        return !stack.isEmpty() && (GearTier.of(stack.getItem()) == GearTier.LEGENDARY || stack.getItem() instanceof DeBoronItem);
    }

    private static List<Component> warning() {
        Component key = Minecraft.getInstance().options.keyDrop.getTranslatedKeyMessage();
        return List.of(Component.literal("Zeker? Dit wordt niet terugbetaald door het RIZIV.").withStyle(ChatFormatting.RED),
                Component.literal("Press ").append(key).append(" again to drop.").withStyle(ChatFormatting.YELLOW));
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("hospimc-client.properties"); }

    private static Properties read() throws java.io.IOException {
        Properties p = new Properties();
        if (Files.exists(file())) try (Reader r = Files.newBufferedReader(file())) { p.load(r); }
        return p;
    }

    private static void load() {
        try {
            on = Boolean.parseBoolean(read().getProperty(SETTING, "true"));
        } catch (Exception ignored) {
            // a broken file just means defaults
        }
    }

    private static void save() {
        try {
            Properties p = read();   // the minimap keeps its settings in this file too
            p.setProperty(SETTING, Boolean.toString(on));
            try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "HospiMC HUD settings"); }
        } catch (Exception ignored) {
            // not worth crashing over
        }
    }
}
