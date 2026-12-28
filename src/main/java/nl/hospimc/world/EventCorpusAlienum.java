package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.gear.Gear;
import nl.hospimc.helper.VisitorEntity;
import nl.hospimc.menu.StuckPatientMenu;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Corpus alienum: somebody walks in with something stuck somewhere. Three ideas, two tries. They pay with whatever is in their bag. */
public final class EventCorpusAlienum extends RandomEvents.Event {
    /** methods: the first one is the right one; the menu shuffles them. */
    public record Stuck(String who, String look, String complaint, Item object, String souvenir, String... methods) {}

    private static final List<Stuck> ALL = List.of(
            new Stuck("Kevin", "patient_gymbro", "\"There's a light bulb in my mouth. It went in FINE.\"", Items.REDSTONE_LAMP, "Light Bulb, Slightly Used", "Relax the jaw first, then wiggle it out", "Plug him in and see if it still works", "Pull. Harder."),
            new Stuck("Meneer Achiel", "patient_senior", "\"My head is in this bucket. Don't ask. Is it still Tuesday?\"", Items.BUCKET, "The Bucket", "Soap, patience and a quarter turn", "Knock on it and ask who's there", "Fill it with water, so it slides"),
            new Stuck("Meneer Peeters", "patient_office", "\"I fell. On a carrot. I was cooking. Without trousers.\"", Items.CARROT, "Exhibit A", "Say nothing. Gloves. Say nothing.", "Ask him to show exactly how he fell", "Call the whole ward to have a look"),
            new Stuck("Yasmina", "patient_student", "\"I put a button up my nose for a TikTok. It has 11 views.\"", Items.STONE_BUTTON, "Viral Button", "Close the other nostril and blow", "Push it further, it has to end somewhere", "Press the button"),
            new Stuck("Günther", "patient_tourist", "\"Mein finger is in ze bottle. Ze bottle was full before.\"", Items.GLASS_BOTTLE, "Bottle, Now Empty", "Oil on the finger and turn slowly", "Offer him a second bottle for the other hand", "Fill it up again and wait"),
            new Stuck("Mevrouw Janssens", "patient_office", "\"The ring won't come off. The divorce is at three.\"", Items.GOLD_NUGGET, "Somebody's Wedding Ring", "Wind a thread around the finger and unroll it", "Suggest couples therapy", "Ask if she needs the finger"),
            new Stuck("Boer Jef", "patient_farmer", "\"I caught a big one. It's my ear.\"", Items.TRIPWIRE_HOOK, "Catch of the Day", "Push the hook through, cut the barb, pull it back", "Reel him in", "Throw him back, he's too small"),
            new Stuck("Big Tom", "patient_gymbro", "\"I swallowed my DECT. It's still ringing. It's my wife.\"", Items.CLOCK, "Pager, Do Not Lick", "Send him for a gastroscopy, on silent", "Answer it", "Wait until the battery is dead"));

    private static final Item[] ODD = {Items.PUFFERFISH, Items.SADDLE, Items.NAME_TAG, Items.RABBIT_FOOT, Items.PHANTOM_MEMBRANE, Items.EXPERIENCE_BOTTLE, Items.SPYGLASS, Items.HONEY_BOTTLE,
            Items.COOKIE, Items.POISONOUS_POTATO, Items.GLOW_INK_SAC, Items.LEAD, Items.MUSIC_DISC_CAT, Items.ENDER_PEARL, Items.COBWEB, Items.FIREWORK_ROCKET};
    private static final int EUROS = 20, XP = 15, TRIES = 2;
    private static final float TRINKET = 0.25f;

    private Stuck patient;
    private VisitorEntity entity;
    private final List<String> methods = new ArrayList<>();
    private final List<String> tried = new ArrayList<>();

    EventCorpusAlienum(Collection<UUID> hospitals) { super(RandomEvents.Kind.CORPUS_ALIENUM, hospitals); }

    @Override
    boolean begin() {
        patient = ALL.get(level.getRandom().nextInt(ALL.size()));
        methods.addAll(List.of(patient.methods));
        Collections.shuffle(methods, new Random(level.getRandom().nextLong()));
        BlockPos goal = null;
        for (Rooms.Room room : List.of(Rooms.Room.EMERGENCY, Rooms.Room.WAITING_ROOM)) {
            BlockPos block = goal == null ? Rooms.blockOf(hospital(), room, level) : null;
            if (block != null && level.isPositionEntityTicking(block)) goal = Doctors.standNear(level, block);
        }
        if (goal == null) goal = Doctors.standNear(level, desk());
        if (goal == null) return false;
        entity = arrive(patient.look, Component.literal("🔦 " + patient.who).withStyle(ChatFormatting.YELLOW), goal);
        return entity != null;
    }

    @Override
    List<String> intro() {
        return List.of("It must be a full moon somewhere: " + patient.who + " is walking in, and something is stuck.",
                "Right-click them and pick a method. You have " + TRIES + " tries. They pay with whatever is in their bag.");
    }

    @Override String subtitle() { return "\"You won't believe this, doctor.\""; }

    @Override String objective() { return "help " + patient.who; }

    @Override void second() {}

    @Override void click(ServerPlayer p, VisitorEntity who) {
        if (!hospitals.contains(Claims.hospitalOf(p))) {
            RandomEvents.say(p, who, "I'd rather have a doctor who works here. Look away, please.");
            return;
        }
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new StuckPatientMenu(id, inv, this), Component.literal("Corpus alienum: " + patient.who)));
    }

    public Stuck patient() { return patient; }

    public List<String> methods() { return methods; }

    public boolean tried(String method) { return tried.contains(method); }

    public boolean reachable(net.minecraft.world.entity.player.Player p) { return RandomEvents.current() == this && entity.isAlive() && entity.level() == p.level() && entity.distanceTo(p) < 8; }

    public void treat(ServerPlayer p, String method) {
        if (!reachable(p) || tried(method)) return;
        if (method.equals(patient.methods[0])) {
            solved(p);
            return;
        }
        tried.add(method);
        level.playSound(null, entity.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1f, 1f);
        if (tried.size() < TRIES) {
            RandomEvents.say(p, entity, "Ow! It's deeper now. Are you sure you're a doctor?");
            return;
        }
        tell(patient.who + " left with it. \"I'll try YouTube.\"", ChatFormatting.GOLD);
        p.closeContainer();
        RandomEvents.end(this);
    }

    private void solved(ServerPlayer p) {
        p.closeContainer();
        level.playSound(null, entity.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 1f, 0.6f);
        ItemStack souvenir = new ItemStack(patient.object);
        souvenir.set(DataComponents.CUSTOM_NAME, Component.literal(patient.souvenir).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.YELLOW)));
        souvenir.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Removed from " + patient.who + " by dr. " + p.getPlainTextName() + ".").withStyle(ChatFormatting.GRAY),
                Component.literal("Washed. Twice.").withStyle(ChatFormatting.DARK_GRAY))));
        Career.give(p, souvenir);
        List<Item> odd = new ArrayList<>(List.of(ODD));
        Collections.shuffle(odd, new Random(p.getRandom().nextLong()));
        for (Item i : odd.subList(0, 3)) Career.give(p, new ItemStack(i, i == Items.COOKIE || i == Items.EXPERIENCE_BOTTLE || i == Items.FIREWORK_ROCKET ? 4 : 1));
        boolean trinket = p.getRandom().nextFloat() < TRINKET;
        if (trinket) Career.give(p, new ItemStack(Gear.rollTrinket(p.getRandom(), 1)));
        Wallet.add(p, EUROS);
        MobRewards.pay(p, XP);
        tell("POP. dr. " + p.getPlainTextName() + " got it out. " + patient.who + " paid with " + Wallet.format(EUROS) + " and half their bag" + (trinket ? ", a trinket too." : "."), ChatFormatting.GREEN);
        RandomEvents.finish(this, List.of(p));
    }

    @Override void timeUp() { tell(patient.who + " got tired of waiting and went home with it.", ChatFormatting.GOLD); }
}
