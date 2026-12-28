package nl.hospimc.ui;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.HospiMC;

import java.util.ArrayList;
import java.util.List;

/**
 * What the server sends to draw one page of "Het Dossier" (the mod menu): a grid of tiles plus tabs and buttons.
 * The server decides everything (texts, colors, what a click does); the client only draws it and sends clicks back.
 */
public record PanelData(String tab, Component title, Component hint, Component footer, int cols, int tileHeight,
                        List<Tab> tabs, List<Tile> tiles, List<Link> links, List<Button> buttons, boolean confirm, boolean live)
        implements CustomPacketPayload {

    public PanelData(String tab, Component title, Component hint, Component footer, int cols, int tileHeight,
                     List<Tab> tabs, List<Tile> tiles, List<Link> links, List<Button> buttons, boolean confirm) {
        this(tab, title, hint, footer, cols, tileHeight, tabs, tiles, links, buttons, confirm, false);
    }

    /** The same page as something nobody clicked for: the client only shows it if that page is still open. */
    public PanelData asLive() { return new PanelData(tab, title, hint, footer, cols, tileHeight, tabs, tiles, links, buttons, confirm, true); }

    public static final Type<PanelData> TYPE = new Type<>(HospiMC.id("panel"));

    /**
     * The tab name of a pop-up question ("Are you sure?"), drawn small on top of the open page. Its one tile holds the
     * question (title), icon and details (tooltip); the button "#back" closes just the pop-up.
     */
    public static final String CONFIRM = "confirm";

    /** A tab at the top. action is sent to the server when clicked. */
    public record Tab(String action, Component label, boolean selected) {}

    /**
     * One tile of the grid at column gx, row gy. status is the colored line at the bottom ("Claimed", "Locked"…),
     * statusColor its ARGB color (also used for the tile border when highlighted). action: "" = not clickable,
     * "pick:..." = selectable (the Confirm button sends "claim:..."), anything else is sent on click.
     */
    public record Tile(int gx, int gy, ItemStack icon, Component title, Component desc, Component status, int statusColor,
                       boolean highlight, boolean dim, String action, List<Component> tooltip) {}

    /** A connector line from tile index from to tile index to (class tree). */
    public record Link(int from, int to, int color) {}

    /** A button in the footer. */
    public record Button(String action, Component label, boolean enabled, List<Component> tooltip) {}

    @Override
    public Type<PanelData> type() { return TYPE; }

    private static final StreamCodec<RegistryFriendlyByteBuf, Component> TEXT = ComponentSerialization.STREAM_CODEC;

    public static final StreamCodec<RegistryFriendlyByteBuf, PanelData> CODEC = StreamCodec.of(PanelData::write, PanelData::read);

    private static void write(RegistryFriendlyByteBuf b, PanelData d) {
        b.writeUtf(d.tab);
        TEXT.encode(b, d.title);
        TEXT.encode(b, d.hint);
        TEXT.encode(b, d.footer);
        b.writeVarInt(d.cols);
        b.writeVarInt(d.tileHeight);
        b.writeVarInt(d.tabs.size());
        for (Tab t : d.tabs) {
            b.writeUtf(t.action);
            TEXT.encode(b, t.label);
            b.writeBoolean(t.selected);
        }
        b.writeVarInt(d.tiles.size());
        for (Tile t : d.tiles) {
            b.writeVarInt(t.gx);
            b.writeVarInt(t.gy);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(b, t.icon);
            TEXT.encode(b, t.title);
            TEXT.encode(b, t.desc);
            TEXT.encode(b, t.status);
            b.writeInt(t.statusColor);
            b.writeBoolean(t.highlight);
            b.writeBoolean(t.dim);
            b.writeUtf(t.action);
            writeLines(b, t.tooltip);
        }
        b.writeVarInt(d.links.size());
        for (Link l : d.links) {
            b.writeVarInt(l.from);
            b.writeVarInt(l.to);
            b.writeInt(l.color);
        }
        b.writeVarInt(d.buttons.size());
        for (Button bt : d.buttons) {
            b.writeUtf(bt.action);
            TEXT.encode(b, bt.label);
            b.writeBoolean(bt.enabled);
            writeLines(b, bt.tooltip);
        }
        b.writeBoolean(d.confirm);
        b.writeBoolean(d.live);
    }

    private static PanelData read(RegistryFriendlyByteBuf b) {
        String tab = b.readUtf();
        Component title = TEXT.decode(b), hint = TEXT.decode(b), footer = TEXT.decode(b);
        int cols = b.readVarInt(), tileHeight = b.readVarInt();
        List<Tab> tabs = new ArrayList<>();
        for (int i = b.readVarInt(); i > 0; i--) tabs.add(new Tab(b.readUtf(), TEXT.decode(b), b.readBoolean()));
        List<Tile> tiles = new ArrayList<>();
        for (int i = b.readVarInt(); i > 0; i--) {
            int gx = b.readVarInt(), gy = b.readVarInt();
            ItemStack icon = ItemStack.OPTIONAL_STREAM_CODEC.decode(b);
            Component t = TEXT.decode(b), desc = TEXT.decode(b), status = TEXT.decode(b);
            int color = b.readInt();
            boolean hl = b.readBoolean(), dim = b.readBoolean();
            String action = b.readUtf();
            tiles.add(new Tile(gx, gy, icon, t, desc, status, color, hl, dim, action, readLines(b)));
        }
        List<Link> links = new ArrayList<>();
        for (int i = b.readVarInt(); i > 0; i--) links.add(new Link(b.readVarInt(), b.readVarInt(), b.readInt()));
        List<Button> buttons = new ArrayList<>();
        for (int i = b.readVarInt(); i > 0; i--) buttons.add(new Button(b.readUtf(), TEXT.decode(b), b.readBoolean(), readLines(b)));
        return new PanelData(tab, title, hint, footer, cols, tileHeight, tabs, tiles, links, buttons, b.readBoolean(), b.readBoolean());
    }

    private static void writeLines(RegistryFriendlyByteBuf b, List<Component> lines) {
        b.writeVarInt(lines.size());
        for (Component c : lines) TEXT.encode(b, c);
    }

    private static List<Component> readLines(RegistryFriendlyByteBuf b) {
        List<Component> out = new ArrayList<>();
        for (int i = b.readVarInt(); i > 0; i--) out.add(TEXT.decode(b));
        return out;
    }

    /** Client → server: the player clicked something in the menu (or pressed the menu key: action "open"). */
    public record Action(String action) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(HospiMC.id("menu_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC =
                StreamCodec.of((b, a) -> b.writeUtf(a.action, 256), b -> new Action(b.readUtf(256)));

        @Override
        public Type<Action> type() { return TYPE; }
    }
}
