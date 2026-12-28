package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.gear.Gear;
import nl.hospimc.helper.VisitorEntity;
import nl.hospimc.item.GearTier;
import nl.hospimc.menu.PharmaRepMenu;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Farma-rep on tour: five things for sale next to the reception desk, each once. One of the five is always a placebo, never the most
 * expensive one, and what the rep says about it gives it away if you listen.
 */
public final class EventPharmaRep extends RandomEvents.Event {
    public static final class Deal {
        public final ItemStack stack;
        public final int euros;
        /** What Didier says about it. */
        public final String pitch;
        private final boolean placebo;
        private String buyer;

        private Deal(ItemStack stack, int euros, String pitch, boolean placebo) {
            this.stack = stack;
            this.euros = euros;
            this.pitch = pitch;
            this.placebo = placebo;
        }

        public String buyer() { return buyer; }
    }

    private static final String[] PITCHES = {"Fell off a truck. Our truck. It's fine.", "My boss doesn't know I'm selling this.", "Comes with a free pen. I'm out of pens.", "Side effects may include owning it.",
            "Last one! I have forty more in the car.", "Only used once, by a professor.", "Approved in three countries. Don't ask which.", "Buy it today and I'll never call again. Probably.",
            "Ethics committee? Never heard of her."};
    /** Each of these is what somebody would only say about sugar. */
    private static final String[] PLACEBO_PITCHES = {"In the trial nobody could tell the difference.", "Works for 30% of people. If they believe in it.", "Zero side effects. Zero anything, really.",
            "It's the thought that counts, clinically.", "Also available in strawberry."};
    private static final String[] LINES = {"I also do lunches.", "Have you heard of our new molecule? Neither have we.", "I'm not allowed to give gifts. This is a loan.", "Your colleague bought three."};

    private final List<Deal> deals = new ArrayList<>();
    private VisitorEntity rep;

    EventPharmaRep(Collection<UUID> hospitals) { super(RandomEvents.Kind.FARMA_REP, hospitals); }

    @Override
    boolean begin() {
        BlockPos goal = Doctors.standNear(level, desk());
        rep = goal == null ? null : arrive("farma_rep", Component.literal("💼 Didier from Pharma").withStyle(ChatFormatting.LIGHT_PURPLE), goal);
        if (rep == null) return false;
        rep.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.PILL_STRIP));
        stock();
        return true;
    }

    /** Prices always stay above what the Facturation department pays for the same thing. */
    private void stock() {
        var r = level.getRandom();
        List<ItemStack> goods = new ArrayList<>();
        List<Integer> prices = new ArrayList<>();
        for (GearTier tier : List.of(GearTier.UNCOMMON, GearTier.RARE)) {
            Item trinket = Gear.rollTrinket(r, 2);
            for (int i = 0; i < 100 && GearTier.of(trinket) != tier; i++) trinket = Gear.rollTrinket(r, 2);
            goods.add(new ItemStack(trinket));
            prices.add(price(GearTier.of(trinket)));
        }
        Item odd = Gear.rollOddArmor(r, 3);
        goods.add(new ItemStack(odd));
        prices.add(price(GearTier.of(odd)));
        Shop.Offer pills = Shop.PHARMACY.get(r.nextInt(Shop.PHARMACY.size()));
        goods.add(new ItemStack(pills.item().get(), pills.count() * 2));
        prices.add(Math.max(2, pills.euros()));   // two for the price of one
        goods.add(new ItemStack(ModItems.COFFEE, 6));
        prices.add(9);
        int dearest = 0;
        for (int i = 1; i < prices.size(); i++) if (prices.get(i) > prices.get(dearest)) dearest = i;
        int fake = r.nextInt(goods.size() - 1);
        if (fake >= dearest) fake++;
        List<String> pitches = new ArrayList<>(List.of(PITCHES));
        Collections.shuffle(pitches, new Random(r.nextLong()));
        for (int i = 0; i < goods.size(); i++)
            deals.add(new Deal(goods.get(i), prices.get(i), i == fake ? RandomEvents.pick(PLACEBO_PITCHES) : pitches.get(i), i == fake));
        Collections.shuffle(deals, new Random(r.nextLong()));
    }

    private static int price(GearTier tier) {
        return switch (tier) {
            case COMMON -> 12;
            case UNCOMMON -> 25;
            case RARE -> 60;
            default -> 140;
        };
    }

    @Override
    List<String> intro() {
        return List.of("A pharma rep has set up shop next to your reception desk. Rare things, suspicious prices, each only once.",
                "One of the five is always a placebo. Listen to what Didier says about it.");
    }

    @Override String subtitle() { return "\"Just five minutes of your time.\""; }

    @Override
    String objective() {
        long left = deals.stream().filter(d -> d.buyer == null).count();
        return left + (left == 1 ? " deal left" : " deals left") + ", one is sugar";
    }

    @Override void second() {}

    @Override
    void click(ServerPlayer p, VisitorEntity who) {
        RandomEvents.say(p, who, RandomEvents.pick(LINES));
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new PharmaRepMenu(id, inv, this), Component.literal("Didier's special offers")));
    }

    public List<Deal> deals() { return deals; }

    public boolean reachable(net.minecraft.world.entity.player.Player p) { return RandomEvents.current() == this && rep.isAlive() && rep.level() == p.level() && rep.distanceTo(p) < 8; }

    public void buy(ServerPlayer p, Deal d) {
        if (!reachable(p) || d.buyer != null) return;
        if (!Wallet.spend(p, d.euros)) {
            RandomEvents.refuse(p, "That costs " + Wallet.format(d.euros) + ". You have " + Wallet.format(Wallet.balance(p)) + ".");
            return;
        }
        d.buyer = p.getPlainTextName();
        level.playSound(null, rep.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, d.placebo ? 1.4f : 1f);
        if (d.placebo) {
            Career.give(p, sugar(d));
            tell(d.buyer + " bought the placebo. " + d.buyer + " says it's already working.", ChatFormatting.LIGHT_PURPLE);
        } else {
            Career.give(p, d.stack.copy());
            p.sendSystemMessage(Component.literal("💼 It's real! ").withStyle(ChatFormatting.GREEN).append(d.stack.getHoverName()).append(Component.literal(", for " + Wallet.format(d.euros) + ".").withStyle(ChatFormatting.GREEN)));
            Advancements.grant(p, "surprise_events", kind.id());
        }
        if (deals.stream().allMatch(x -> x.buyer != null)) {
            tell("Didier is sold out. He has never been this happy, or this confused.", ChatFormatting.GREEN);
            RandomEvents.end(this);
        }
    }

    private static ItemStack sugar(Deal d) {
        ItemStack s = new ItemStack(Items.SUGAR);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Not ").append(d.stack.getHoverName().copy()).withStyle(x -> x.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE)));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Placebo. 100% sugar, " + Wallet.format(d.euros) + ".").withStyle(ChatFormatting.GRAY),
                Component.literal("You do feel a bit better.").withStyle(ChatFormatting.DARK_GRAY))));
        return s;
    }

    @Override void timeUp() { tell("Didier packed up. He left eleven pens and a brochure.", ChatFormatting.GRAY); }
}
