package nl.hospimc.gear;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.gamerules.GameRules;
import nl.hospimc.HospiMC;
import nl.hospimc.item.BackpackItem;
import nl.hospimc.item.GearTier;
import nl.hospimc.item.TrinketItem;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Calls;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Trinkets and backpacks: three extra slots in a column right next to your character in the inventory screen.
 * <ul>
 *   <li>Two trinket slots: small lucky charms with a passive bonus (Common to Legendary, like weapons).</li>
 *   <li>One backpack slot: extra storage you open with B (or /rugzak).</li>
 * </ul>
 * Extraction rules: everything in these slots counts as carried. It drops when you die (unless keepInventory is on),
 * Ereloonnota's in your backpack get filed when you get home, and the pathologist's autopsy finds them too.
 */
public final class Gear {
    public static final int TRINKET_A = 0, TRINKET_B = 1, BACKPACK = 2, SIZE = 3;
    /** Inventory screen position of the column (between the character and the crafting grid, above the off-hand). */
    public static final int SLOT_X = 77, SLOT_Y = 8;
    public static final int CHEAT_DEATH_COOLDOWN = 20 * 60 * 5;
    public static final float CALL_LOOT_BONUS = 0.25f;

    /** Antigif ampoule: what Poison and Wither damage is multiplied by. */
    public static final float VENOM_DAMAGE = 0.5f;
    /** Oordopjes: what explosion damage is multiplied by. */
    private static final float EXPLOSION_DAMAGE = 0.75f;
    /** Vergeten Wattenstaafje: what damage to a call's mini-boss is multiplied by. */
    private static final float BOSS_DAMAGE = 1.10f;
    /** Tweede Paar Handschoenen: ticks until they block the next bad effect. */
    public static final int GLOVES_COOLDOWN = 20 * 60;
    /** Trouwring uit de Buik: every kill heals this much and adds this much damage, for STREAK_TICKS after the last kill. */
    public static final float STREAK_HEAL = 1f, STREAK_DAMAGE = 0.03f;
    public static final int STREAK_MAX = 5, STREAK_TICKS = 20 * 15;

    /** Kills that count for the Trouwring, and the server tick when they stop counting. */
    private record Streak(int kills, long until) {}

    private static final Map<UUID, Long> LAST_REVIVE = new HashMap<>();
    private static final Map<UUID, Long> GLOVES_READY = new HashMap<>();
    private static final Map<UUID, Streak> STREAKS = new HashMap<>();

    public static void clear() {
        LAST_REVIVE.clear();
        GLOVES_READY.clear();
        STREAKS.clear();
    }

    private Gear() {}

    public static SimpleContainer of(Player p) {
        return ((GearHolder) p).hospimc$gear();
    }

    /** A fresh gear container for a player (PlayerMixin). Notifies the open inventory screen when it changes. */
    public static SimpleContainer create() {
        return new SimpleContainer(SIZE) {
            @Override
            public int getMaxStackSize() { return 1; }

            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) { return fits(this, slot, stack); }
        };
    }

    /** Trinkets in the trinket slots (no two of the same), backpacks in the backpack slot. */
    public static boolean fits(Container gear, int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (slot == BACKPACK) return stack.getItem() instanceof BackpackItem;
        if (!(stack.getItem() instanceof TrinketItem)) return false;
        int other = slot == TRINKET_A ? TRINKET_B : TRINKET_A;
        return gear.getItem(other).getItem() != stack.getItem();
    }

    // ───────────────────────────── setup ─────────────────────────────

    /** Sent by the client when the backpack key (B) is pressed. */
    public record OpenBackpack() implements CustomPacketPayload {
        public static final Type<OpenBackpack> TYPE = new Type<>(HospiMC.id("open_backpack"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenBackpack> CODEC = StreamCodec.unit(new OpenBackpack());

        @Override
        public Type<OpenBackpack> type() { return TYPE; }
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(OpenBackpack.TYPE, OpenBackpack.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenBackpack.TYPE, (payload, ctx) -> openBackpack(ctx.player()));

        // Respawn: the slots were emptied on death (their items are on the floor), unless keepInventory kept them.
        ServerPlayerEvents.COPY_FROM.register((oldP, newP, alive) -> {
            SimpleContainer from = of(oldP), to = of(newP);
            for (int i = 0; i < SIZE; i++) {
                to.setItem(i, from.getItem(i));
                from.setItem(i, ItemStack.EMPTY);
            }
        });

        // Bob sleutelhanger: cheats death once every 5 minutes. Registered before every other death hook so the
        // pathologist's autopsy doesn't empty your pockets for a death that didn't happen.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer p) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            if (!has(p, TrinketItem.Perk.CHEAT_DEATH)) return true;
            long now = p.level().getGameTime();
            Long last = LAST_REVIVE.get(p.getUUID());
            if (last != null && now - last < CHEAT_DEATH_COOLDOWN) return true;
            LAST_REVIVE.put(p.getUUID(), now);
            p.setHealth(6f);
            p.removeAllEffects();
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
            ServerLevel level = (ServerLevel) p.level();
            level.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1.3f);
            level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1, p.getZ(), 20, 0.5, 0.8, 0.5, 0.1);
            p.sendSystemMessage(Component.literal("💓 Bob did 30:2 on you. You live! (Bob needs 5 minutes to recover.)")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            return false;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (victim instanceof ServerPlayer dead) STREAKS.remove(dead.getUUID());
            if (source.getEntity() instanceof ServerPlayer p && p != victim && (victim instanceof Enemy || victim instanceof Player)) onKill(p);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 3) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
        });

        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> {
            d.register(Commands.literal("rugzak").executes(c -> { openBackpack(c.getSource().getPlayerOrException()); return 1; }));
            d.register(Commands.literal("backpack").executes(c -> { openBackpack(c.getSource().getPlayerOrException()); return 1; }));
        });
    }

    // ───────────────────────────── trinkets ─────────────────────────────

    public static List<TrinketItem> worn(Player p) {
        SimpleContainer g = of(p);
        List<TrinketItem> out = new ArrayList<>(2);
        for (int i : new int[]{TRINKET_A, TRINKET_B}) {
            if (g.getItem(i).getItem() instanceof TrinketItem t && !out.contains(t)) out.add(t);
        }
        return out;
    }

    public static boolean has(Player p, TrinketItem.Perk perk) {
        for (TrinketItem t : worn(p)) if (t.perk == perk) return true;
        return false;
    }

    /** Extra loot chance on calls (Gelukspieper): 0.25 = +25%. */
    public static float callLootBonus(ServerPlayer killer) {
        return killer != null && has(killer, TrinketItem.Perk.CALL_LOOT) ? CALL_LOOT_BONUS : 0f;
    }

    /** The trinkets that change how hard a hit lands, before armor (LivingEntityMixin). */
    public static float scaleDamage(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        if (victim instanceof ServerPlayer p) {
            if (source.is(DamageTypeTags.IS_EXPLOSION) && has(p, TrinketItem.Perk.EARPLUGS)) amount *= EXPLOSION_DAMAGE;
            if (source.is(DamageTypes.WITHER) && has(p, TrinketItem.Perk.ANTIVENOM)) amount *= VENOM_DAMAGE;   // poison: PoisonMobEffectMixin
        }
        if (source.getEntity() instanceof ServerPlayer atk && atk != victim) {
            if (victim.entityTags().contains(Calls.BOSS_TAG) && has(atk, TrinketItem.Perk.BOSS_DAMAGE)) amount *= BOSS_DAMAGE;
            amount *= 1f + STREAK_DAMAGE * streak(atk);
        }
        return amount;
    }

    /** Antigif ampoule and Kersenpitkussen: their bad effects last half as long. */
    public static MobEffectInstance filterEffect(ServerPlayer p, MobEffectInstance e) {
        if (e.isInfiniteDuration() || e.getDuration() < 2) return e;
        boolean shorter = (e.is(MobEffects.POISON) || e.is(MobEffects.WITHER)) && has(p, TrinketItem.Perk.ANTIVENOM)
                || e.is(MobEffects.SLOWNESS) && has(p, TrinketItem.Perk.WARM);
        return shorter ? new MobEffectInstance(e.getEffect(), e.getDuration() / 2, e.getAmplifier(), e.isAmbient(), e.isVisible(), e.showIcon()) : e;
    }

    /**
     * Tweede Paar Handschoenen: true if they stop this effect. Only an effect the player doesn't have yet, or they would be
     * used up on one that is already there; burnout has its own rules.
     */
    public static boolean blocksEffect(ServerPlayer p, MobEffectInstance e) {
        if (e.isInfiniteDuration() || e.is(ModEffects.BURNOUT) || e.getEffect().value().getCategory() != MobEffectCategory.HARMFUL
                || p.hasEffect(e.getEffect()) || !has(p, TrinketItem.Perk.DOUBLE_GLOVED)) return false;
        long now = p.level().getServer().getTickCount();
        if (now < GLOVES_READY.getOrDefault(p.getUUID(), 0L)) return false;
        GLOVES_READY.put(p.getUUID(), now + GLOVES_COOLDOWN);
        p.sendOverlayMessage(Component.literal("🧤 ").append(e.getEffect().value().getDisplayName())
                .append(" only got the outer pair. New gloves in 60 s.").withStyle(ChatFormatting.AQUA));
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
        return true;
    }

    /** Trouwring uit de Buik: a kill heals a little and adds to the streak. */
    private static void onKill(ServerPlayer p) {
        if (!p.isAlive() || !has(p, TrinketItem.Perk.KILL_STREAK)) return;
        STREAKS.put(p.getUUID(), new Streak(Math.min(STREAK_MAX, streak(p) + 1), p.level().getServer().getTickCount() + STREAK_TICKS));
        p.heal(STREAK_HEAL);
    }

    /** How many kills count for the Trouwring right now (0 without it). */
    public static int streak(ServerPlayer p) {
        Streak s = STREAKS.get(p.getUUID());
        return s == null || p.level().getServer().getTickCount() >= s.until || !has(p, TrinketItem.Perk.KILL_STREAK) ? 0 : s.kills;
    }

    private static Identifier modifierId(TrinketItem t, int i) {
        return HospiMC.id("trinket_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(t).getPath() + "_" + i);
    }

    /** Once a second: put the worn trinkets' stat bonuses on, take off the others, refresh the Penlampje. */
    static void tick(ServerPlayer p) {
        if (!p.isAlive()) return;
        List<TrinketItem> worn = worn(p);
        for (TrinketItem t : ModItems.TRINKETS) {
            boolean on = worn.contains(t);
            for (int i = 0; i < t.bonuses.size(); i++) {
                TrinketItem.Bonus b = t.bonuses.get(i);
                AttributeInstance inst = p.getAttribute(b.attribute());
                if (inst == null) continue;
                Identifier id = modifierId(t, i);
                if (on) {
                    AttributeModifier cur = inst.getModifier(id);
                    // Saved with the player, so extra hearts aren't lost by logging out.
                    if (cur == null || cur.amount() != b.amount()) inst.addOrReplacePermanentModifier(new AttributeModifier(id, b.amount(), b.operation()));
                } else if (inst.hasModifier(id)) {
                    inst.removeModifier(id);
                }
            }
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        if (worn.stream().anyMatch(t -> t.perk == TrinketItem.Perk.NIGHT_VISION)) {
            MobEffectInstance nv = p.getEffect(MobEffects.NIGHT_VISION);
            if (nv == null || nv.getDuration() < 220) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        }
    }

    // ───────────────────────────── backpack ─────────────────────────────

    public static void openBackpack(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) return;
        ItemStack bag = of(p).getItem(BACKPACK);
        if (!(bag.getItem() instanceof BackpackItem)) {
            p.sendSystemMessage(Component.literal("🎒 You're not wearing a backpack. Put one in the backpack slot, right next to your character in the inventory.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> BackpackMenu.create(id, inv, p, bag), bag.getHoverName()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7f, 1.2f);
    }

    /** Right-click with a backpack: put it on if the backpack slot is empty, otherwise open the one you wear. */
    public static void useBackpackInHand(ServerPlayer p, InteractionHand hand) {
        ItemStack held = p.getItemInHand(hand);
        SimpleContainer g = of(p);
        if (g.getItem(BACKPACK).isEmpty()) {
            g.setItem(BACKPACK, held.split(1));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1f, 1f);
            p.sendSystemMessage(Component.literal("🎒 You put on the " + g.getItem(BACKPACK).getHoverName().getString() + ". Press B (or /rugzak) to open it.")
                    .withStyle(ChatFormatting.GREEN));
            return;
        }
        openBackpack(p);
    }

    /** How many of item are in the worn backpack. */
    public static int countInBackpack(Player p, Item item) {
        ItemStack bag = of(p).getItem(BACKPACK);
        if (!(bag.getItem() instanceof BackpackItem)) return 0;
        if (p.containerMenu instanceof BackpackMenu m && m.bag == bag) {
            int n = 0;
            for (int i = 0; i < m.contents.getContainerSize(); i++) if (m.contents.getItem(i).getItem() == item) n += m.contents.getItem(i).getCount();
            return n;
        }
        int n = 0;
        for (ItemStack s : bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList()) {
            if (s.getItem() == item) n += s.getCount();
        }
        return n;
    }

    /** Takes up to count of item out of the worn backpack; returns how many it took. */
    public static int removeFromBackpack(Player p, Item item, int count) {
        ItemStack bag = of(p).getItem(BACKPACK);
        if (count <= 0 || !(bag.getItem() instanceof BackpackItem bp)) return 0;
        if (p.containerMenu instanceof BackpackMenu m && m.bag == bag) {   // open right now: go through the screen
            int took = 0;
            for (int i = 0; i < m.contents.getContainerSize() && took < count; i++) {
                ItemStack s = m.contents.getItem(i);
                if (s.getItem() != item) continue;
                int t = Math.min(count - took, s.getCount());
                m.contents.removeItem(i, t);
                took += t;
            }
            return took;
        }
        net.minecraft.core.NonNullList<ItemStack> list = net.minecraft.core.NonNullList.withSize(bp.size(), ItemStack.EMPTY);
        bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(list);
        int took = 0;
        for (int i = 0; i < list.size() && took < count; i++) {
            ItemStack s = list.get(i);
            if (s.getItem() != item) continue;
            int t = Math.min(count - took, s.getCount());
            s.shrink(t);
            if (s.isEmpty()) list.set(i, ItemStack.EMPTY);
            took += t;
        }
        if (took > 0) {
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(list));
            of(p).setChanged();
        }
        return took;
    }

    // ───────────────────────────── death ─────────────────────────────

    /** Player.dropEquipment (PlayerMixin): the slots drop with the rest of your stuff, unless keepInventory is on. */
    public static void dropOnDeath(Player p, ServerLevel level) {
        if (level.getGameRules().get(GameRules.KEEP_INVENTORY)) return;
        if (p.containerMenu instanceof BackpackMenu m) m.save();
        SimpleContainer g = of(p);
        for (int i = 0; i < SIZE; i++) {
            ItemStack s = g.removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            ItemEntity drop = p.createItemStackToDrop(s, true, false);
            if (drop != null) level.addFreshEntity(drop);
        }
    }

    // ───────────────────────────── loot ─────────────────────────────

    /**
     * A random trinket for call loot. level 0 (Groen) to 4 (Code Zwart) shifts the odds up the tiers;
     * Legendary only drops at level 4 (structure calls).
     */
    public static Item rollTrinket(RandomSource r, int level) {
        return rollFrom(ModItems.TRINKETS, rollTier(r, level), r);
    }

    /** A random armor piece that belongs to no set, with the same odds per tier (there are no Legendary ones, so those become Epic). */
    public static Item rollOddArmor(RandomSource r, int level) {
        GearTier tier = rollTier(r, level);
        return rollFrom(ModItems.ODD_ARMOR, tier == GearTier.LEGENDARY ? GearTier.EPIC : tier, r);
    }

    private static GearTier rollTier(RandomSource r, int level) {
        // weights for Common, Uncommon, Rare, Epic, Legendary
        int[][] w = {
                {60, 30, 9, 1, 0},
                {40, 35, 20, 5, 0},
                {20, 35, 30, 15, 0},
                {5, 25, 40, 30, 0},
                {0, 10, 40, 42, 8}};
        int[] row = w[Math.max(0, Math.min(4, level))];
        int total = 0;
        for (int x : row) total += x;
        int pick = r.nextInt(total);
        for (int i = 0; i < row.length; i++) {
            if (pick < row[i]) return GearTier.values()[i];
            pick -= row[i];
        }
        return GearTier.COMMON;
    }

    private static Item rollFrom(List<? extends Item> all, GearTier tier, RandomSource r) {
        List<Item> pool = new ArrayList<>();
        for (Item i : all) if (GearTier.of(i) == tier) pool.add(i);
        if (pool.isEmpty()) pool.addAll(all);
        return pool.get(r.nextInt(pool.size()));
    }
}
