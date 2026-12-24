package nl.hospimc.career;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.core.particles.ParticleTypes;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Claims;

import java.util.List;

/** All career logic: reading/writing player data, studying resources, promotions and rank bonuses. */
public final class Career {
    public static final AttachmentType<CareerData> DATA = AttachmentRegistry.create(
            HospiMC.id("career"),
            b -> b.persistent(CareerData.CODEC).copyOnDeath().initializer(() -> CareerData.DEFAULT));

    private static final Identifier HEALTH_MOD = HospiMC.id("rank_health");
    private static final Identifier DAMAGE_MOD = HospiMC.id("rank_damage");

    private Career() {}

    public static void init() { /* forces the attachment type to register */ }

    public static CareerData get(ServerPlayer p) {
        CareerData d = p.getAttached(DATA);
        return d == null ? CareerData.DEFAULT : d;
    }

    public static void set(ServerPlayer p, CareerData d) {
        CareerData old = get(p);
        p.setAttached(DATA, d);
        // all XP comes through here, so this is where you hear that you have enough for the next tier
        if (d.rank() == old.rank() && d.xp() > old.xp()) announceNextTier(p, old.xp());
    }

    /** Tells the player which next ranks they now have the XP for; ranks they already had it for at xpBefore stay quiet. */
    private static void announceNextTier(ServerPlayer p, int xpBefore) {
        CareerData d = get(p);
        List<Rank> ready = d.rank().next().stream().filter(r -> xpBefore < r.xpRequired && d.xp() >= r.xpRequired).toList();
        if (ready.isEmpty()) return;
        MutableComponent names = Component.empty();
        for (int i = 0; i < ready.size(); i++) {
            if (i > 0) names.append(Component.literal(i == ready.size() - 1 ? " or " : ", ").withStyle(ChatFormatting.GOLD));
            names.append(rankTag(ready.get(i)));
        }
        p.sendSystemMessage(Component.literal("🎓 You have enough XP to become ").withStyle(ChatFormatting.GOLD).append(names)
                .append(Component.literal("! Take the exam at a Study Desk. Your mother has already told the neighbours.").withStyle(ChatFormatting.GOLD)));
        // the next ranks of one class all ask for the same things
        Rank first = ready.getFirst();
        List<String> missing = new java.util.ArrayList<>();
        Item key = first.keyItem();
        if (key != null && countItem(p, key) < 1) missing.add("a " + new ItemStack(key).getHoverName().getString());
        if (first.isProfessor() && !Phd.isDoctor(p)) missing.add("a PhD");
        if (!missing.isEmpty()) p.sendSystemMessage(Component.literal("   You still need " + String.join(" and ", missing) + ".").withStyle(ChatFormatting.GRAY));
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1f, 1.2f);
    }

    public static Rank rank(ServerPlayer p) { return get(p).rank(); }

    public static Component rankTag(Rank r) {
        return Component.literal("[" + r.displayName + "]").withStyle(r.isProfessor() ? new ChatFormatting[]{r.color, ChatFormatting.BOLD} : new ChatFormatting[]{r.color});
    }

    /** The name as chat shows it: "[Chirurg] name". */
    public static Component chatName(ServerPlayer p, Component name) {
        return Component.empty().append(rankTag(rank(p))).append(" ").append(name);
    }

    /**
     * Re-applies the max-health and damage bonus for the player's tier. It only grows up to
     * Config.rankStatMaxTier (default 1): reaching a rank gives no stat buffs, sub-specialties and gear do that.
     */
    public static void applyStats(ServerPlayer p) {
        Config c = Config.get();
        int tier = Math.max(0, Math.min(c.rankStatMaxTier, rank(p).tier));
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            double extra = tier * c.healthPerTier;
            hp.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_MOD, extra, AttributeModifier.Operation.ADD_VALUE));
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        AttributeInstance dmg = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.addOrReplacePermanentModifier(new AttributeModifier(DAMAGE_MOD, tier * c.damagePerTier, AttributeModifier.Operation.ADD_VALUE));
        }
        Phd.applyStats(p);
        Phd.updateTitle(p);
    }

    /**
     * Turns raw XP (from items on a study desk) into career XP, with the Lab (+25%), Lecture Hall (+10%) and
     * White Coat set (+10%) bonuses. Returns XP gained.
     */
    public static int study(ServerPlayer p, int raw) {
        if (raw <= 0) return 0;
        java.util.UUID hospital = Claims.hospitalOf(p);
        int pct = 100;
        pct += switch (nl.hospimc.world.Rooms.working(hospital, nl.hospimc.world.Rooms.Room.LAB)) { case 1 -> 25; case 2 -> 50; case 3 -> 70; default -> 0; };
        if (nl.hospimc.world.Rooms.active(hospital, nl.hospimc.world.Rooms.Room.LECTURE_HALL)) pct += 10;
        if (hospital != null && nl.hospimc.world.Hospital.tier(hospital) == nl.hospimc.world.Hospital.Tier.UZ) pct += 10;
        else if (hospital != null && nl.hospimc.world.Hospital.tier(hospital) == nl.hospimc.world.Hospital.Tier.ZIEKENHUISNETWERK) pct += 5;
        if (nl.hospimc.world.ArmorSets.wearsCoatSet(p)) pct += 10;
        pct += Phd.studyBonusPct(p);
        pct += SubSpecialty.studyBonus(p);
        int gained = raw * pct / 100;
        set(p, get(p).addXp(gained));
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 0.8f);
        p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.4, 0.3, 0.4, 0);
        return gained;
    }

    /**
     * One line per perk that a rank adds, for the study desk and /medbro. Ranks give no buffs (Eldar: the
     * sub-specialties already do that); the endgame ranks unlock a Fellowship (second sub-specialty) and hospital tiers.
     */
    public static List<String> perksOf(Rank r) {
        return switch (r) {
            case STAFLID_INTERNE, STAFLID_HEELKUNDE, STAFLID_ANESTHESIE, STAFLID_RADIOLOGIE -> List.of("Fellowship: a second sub-specialty", "Your name on the staff list (\"with my experience...\")");
            case PRAKTIJKHOUDER -> List.of("Fellowship: a second sub-specialty", "Your own patients, finally");
            case DIENSTHOOFD_INTERNE, DIENSTHOOFD_HEELKUNDE, DIENSTHOOFD_ANESTHESIE, DIENSTHOOFD_RADIOLOGIE -> List.of("Your hospital can become a Ziekenhuisnetwerk", "You chair the verplichte stafvergadering");
            case KRINGVOORZITTER -> List.of("Your hospital can become a Ziekenhuisnetwerk", "You decide the kringtarief (in theory)");
            case PROFESSOR_INTERNE -> professorPerks("Grand rounds every Monday at 7:00. Attendance is \"optional\".");
            case PROFESSOR_HEELKUNDE -> professorPerks("Your OR schedule is now everyone else's problem.");
            case PROFESSOR_HUISARTS -> professorPerks("You finally get to say \"in de echte wereld...\" to the specialists.");
            case PROFESSOR_ANESTHESIE -> professorPerks("Your lectures put the whole auditorium under. Professionally.");
            case PROFESSOR_RADIOLOGIE -> professorPerks("You teach in a dark room. Nobody can tell if the students are awake.");
            default -> List.of();
        };
    }

    private static List<String> professorPerks(String joke) {
        return List.of("Your hospital can become a UZ", "A free Lecture Podium and the \"Prof.\" title", joke);
    }

    /** Why the player can't be promoted to target right now, or null if they can. */
    public static String promotionBlocker(ServerPlayer p, Rank target) {
        return promotionBlocker(p, target, get(p).xp());
    }

    /** Same, but with a given XP total (the study desk counts the items you are about to bank). */
    public static String promotionBlocker(ServerPlayer p, Rank target, int xp) {
        CareerData d = get(p);
        if (!d.rank().next().contains(target)) return "You can't go from " + d.rank().displayName + " to " + target.displayName + ".";
        if (xp < target.xpRequired) return "You need " + target.xpRequired + " XP (you have " + xp + ").";
        if (target.isProfessor() && !Phd.isDoctor(p)) return "You need a PhD first (Study Desk, PhD button).";
        Item key = target.keyItem();
        if (key != null && countItem(p, key) < 1) return "You need a " + new ItemStack(key).getHoverName().getString() + ".";
        if (nl.hospimc.world.Exams.inExam(p)) return "You are already taking an exam.";
        return null;
    }

    // ---- Switching class within the same tier ----

    /** Classes of the same tier you can switch to (tier 4 and 5 only). */
    public static java.util.List<Rank> switchTargets(Rank from) {
        if (from.tier < 4) return java.util.List.of();
        java.util.List<Rank> out = new java.util.ArrayList<>();
        for (Rank r : Rank.values()) if (r.tier == from.tier && r != from) out.add(r);
        return out;
    }

    /** What a switch costs: tier 4 = 6 Patient Files; tier 5 = 1 Training Position + 6 Patient Files. No exam. */
    public static String switchCostText(Rank target) {
        return target.tier >= 5 ? "1× Training Position + 6× Patient File" : "6× Patient File";
    }

    public static String switchBlocker(ServerPlayer p, Rank target) {
        CareerData d = get(p);
        if (!switchTargets(d.rank()).contains(target)) return "You can only switch to another class of your own tier.";
        if (d.xp() < target.xpRequired) return "You need " + target.xpRequired + " XP (you have " + d.xp() + ").";
        if (countItem(p, ModItems.PATIENT_FILE) < 6) return "You need 6 Patient Files.";
        if (target.tier >= 5 && countItem(p, ModItems.TRAINING_POSITION) < 1) return "You need a Training Position.";
        if (nl.hospimc.world.Exams.inExam(p)) return "You are taking an exam.";
        return null;
    }

    public static boolean switchClass(ServerPlayer p, Rank target) {
        String why = switchBlocker(p, target);
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        removeItem(p, ModItems.PATIENT_FILE, 6);
        if (target.tier >= 5) removeItem(p, ModItems.TRAINING_POSITION, 1);
        p.sendSystemMessage(Component.literal("🔄 You retrained as " + target.fullName() + ".").withStyle(ChatFormatting.AQUA));
        applyPromotion(p, target);
        nl.hospimc.world.Advancements.grant(p, "retrained");
        return true;
    }

    /** Checks the requirements and, if met, starts the exam (a boss fight). force skips everything (admin). */
    public static boolean promote(ServerPlayer p, Rank target, boolean force) {
        if (force) {
            applyPromotion(p, target);
            return true;
        }
        String why = promotionBlocker(p, target);
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        return nl.hospimc.world.Exams.start(p, target);
    }

    /** Called when the examiner is defeated: uses up the key item and promotes. */
    public static void finishPromotion(ServerPlayer p, Rank target) {
        Item key = target.keyItem();
        if (key != null) {
            if (countItem(p, key) < 1) {
                p.sendSystemMessage(Component.literal("You passed, but you no longer carry the "
                        + new ItemStack(key).getHoverName().getString() + ". Bring it and try again.").withStyle(ChatFormatting.RED));
                return;
            }
            if (target.consumesKey()) removeItem(p, key, 1);
        }
        applyPromotion(p, target);
    }

    private static void applyPromotion(ServerPlayer p, Rank target) {
        boolean wasProfessor = rank(p).isProfessor();
        set(p, get(p).withRank(target));
        applyStats(p);
        SubSpecialty.apply(p);
        Claims.rememberTier(p);
        p.heal(p.getMaxHealth());
        if (target.isEndgame()) {
            p.sendSystemMessage(Component.literal("⭐ New perks:").withStyle(ChatFormatting.GOLD));
            for (String perk : perksOf(target)) p.sendSystemMessage(Component.literal(" • " + perk).withStyle(ChatFormatting.YELLOW));
            if (target.isProfessor() && !wasProfessor) give(p, new ItemStack(nl.hospimc.registry.ModBlocks.LECTURE_PODIUM.asItem()));
        } else {
            sendInstrumentRecipes(p, target);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
        p.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 60, 0.5, 1, 0.5, 0.3);
        p.level().getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("🎓 ").append(p.getName().copy().withStyle(ChatFormatting.BOLD))
                        .append(Component.literal(" is now ").withStyle(ChatFormatting.GRAY))
                        .append(rankTag(target)), false);
        // banked more XP than this exam needed? Then the next one may be open already
        announceNextTier(p, -1);
    }

    /**
     * Admin: back to Geneeskunde-aspirant with nothing: rank, XP, euros, kills, deaths, PhD, sub-specialties and burnout.
     * Items and the hospital stay, and the starter kit isn't handed out a second time.
     */
    public static void reset(ServerPlayer p) {
        nl.hospimc.world.Exams.cancel(p);   // or winning it would still promote them
        CareerData old = get(p);
        CareerData fresh = CareerData.DEFAULT.withLastReissue(old.lastReissue());
        set(p, old.starterGiven() ? fresh.withStarterGiven() : fresh);
        Phd.reset(p);
        SubSpecialty.reset(p);
        nl.hospimc.world.Burnout.reset(p);
        nl.hospimc.world.Shop.reset(p);
        nl.hospimc.helper.Helpers.forget(p);
        nl.hospimc.helper.Students.forget(p);
        nl.hospimc.world.Advancements.reset(p);
        applyStats(p);
        Claims.rememberTier(p);
        Claims.rememberRank(p);
    }

    /** The instruments that a rank unlocks; their recipes are shown on promotion and with /medbro instrument. */
    public static List<Item> instrumentsFor(Rank r) {
        return switch (r) {
            case ASPIRANT -> List.of(ModItems.EXAM_PENCIL);
            case STUDENT -> List.of(ModItems.REFLEX_HAMMER, ModItems.TONGUE_DEPRESSOR);
            case STAGIAIR -> List.of(ModItems.STETHOSCOPE);
            case CO_ASSISTENT -> List.of(ModItems.SYRINGE);
            case ASO -> List.of(ModItems.SUTURE_NEEDLE, ModItems.OVERDRACHTSLIJST, ModItems.WONDHAAK, ModItems.FIETSPOMP);
            case HAIO -> List.of(ModItems.BLOOD_PRESSURE_CUFF, ModItems.OVERDRACHTSLIJST, ModItems.WONDHAAK, ModItems.FIETSPOMP);
            case ANIOS -> List.of(ModItems.PAGER, ModItems.OVERDRACHTSLIJST, ModItems.WONDHAAK, ModItems.FIETSPOMP);
            case SPECIALIST_INTERNE -> List.of(ModItems.GLUCOMETER, ModItems.DEFIBRILLATOR, ModItems.ENDOSCOPE, ModItems.DIALYSIS_FILTER);
            case SPECIALIST_ANESTHESIE -> List.of(ModItems.AMBU_BAG, ModItems.OXYGEN_TANK, ModItems.LARYNGOSCOPE, ModItems.NITROUS_TANK);
            case SPECIALIST_RADIOLOGIE -> List.of(ModItems.CONTRAST_INJECTOR, ModItems.XRAY_GUN, ModItems.ULTRASOUND_PROBE, ModItems.PACS_MOUSE);
            case SPECIALIST_HEELKUNDE -> List.of(ModItems.SKIN_STAPLER, ModItems.SCALPEL, ModItems.BONE_SAW, ModItems.CAUTERY_PEN);
            case HUISARTS -> List.of(ModItems.RECTAL_THERMOMETER, ModItems.DOCTORS_BAG, ModItems.PRESCRIPTION_PAD, ModItems.COFFEE_THERMOS);
            default -> List.of(); // endgame ranks keep the instruments of their branch
        };
    }

    /** Shapeless crafting recipe of each instrument, as shown in chat (instruments are crafted, never handed out). */
    public static String recipeText(Item it) {
        if (it == ModItems.EXAM_PENCIL) return "2 Sticks + Coal";
        if (it == ModItems.TONGUE_DEPRESSOR) return "2 Sticks + Wooden Slab";
        if (it == ModItems.REFLEX_HAMMER) return "Iron Ingot + Slime Ball + Stick";
        if (it == ModItems.STETHOSCOPE) return "2 Iron Ingots + 2 String + Copper Ingot";
        if (it == ModItems.SYRINGE) return "Sterile Steel + Glass Bottle + Pill Strip + Blood Sample";
        if (it == ModItems.SUTURE_NEEDLE) return "2 Sterile Steel + Diamond + String + Bandage";
        if (it == ModItems.BLOOD_PRESSURE_CUFF) return "2 Medical Fabric + Diamond + Sterile Steel";
        if (it == ModItems.PAGER) return "Circuit Board + Diamond + 2 Iron Ingots";
        if (it == ModItems.DEFIBRILLATOR) return "2 Circuit Boards + 2 Diamonds + 2 Copper Ingots + Patient File";
        if (it == ModItems.OXYGEN_TANK) return "2 Iron Blocks + 2 Sterile Steel + 2 Diamonds + Patient File";
        if (it == ModItems.LARYNGOSCOPE) return "2 Sterile Steel + 2 Diamonds + Glowstone Dust + Iron Ingot + Patient File";
        if (it == ModItems.XRAY_GUN) return "Circuit Board + 2 Sterile Steel + 2 Diamonds + Glass + Patient File";
        if (it == ModItems.SCALPEL) return "Surgical Kit + 2 Sterile Steel + 2 Diamonds + Patient File";
        if (it == ModItems.BONE_SAW) return "Surgical Kit + 2 Sterile Steel + 2 Diamonds + Bone Block + Patient File";
        if (it == ModItems.DOCTORS_BAG) return "3 Leather + Medical Fabric + Surgical Kit + 2 Diamonds + Patient File";
        if (it == ModItems.PRESCRIPTION_PAD) return "3 Paper + Book + Ink Sac + 2 Diamonds + Patient File";
        for (Recipe r : NEW_RECIPES) if (r.item().get() == it) return r.text();
        return "see the guide book";
    }

    private record Recipe(java.util.function.Supplier<Item> item, String text) {}
    /** Recipes of the tier 4 Epics and the second wave of tier-5 weapons (Rare: 1 diamond, Epic: 2 diamonds + a Patient File). */
    private static final List<Recipe> NEW_RECIPES = List.of(
            new Recipe(() -> ModItems.OVERDRACHTSLIJST, "3 Paper + Book + Sterile Steel + 2 Diamonds + Patient File"),
            new Recipe(() -> ModItems.WONDHAAK, "Surgical Kit + Sterile Steel + 2 Diamonds + Stick + Patient File"),
            new Recipe(() -> ModItems.FIETSPOMP, "2 Iron Blocks + 2 Diamonds + Leather + Slime Ball + Patient File"),
            new Recipe(() -> ModItems.SKIN_STAPLER, "2 Sterile Steel + Diamond + Iron Ingot + Bandage"),
            new Recipe(() -> ModItems.CAUTERY_PEN, "Surgical Kit + Sterile Steel + 2 Diamonds + Blaze Powder + Patient File"),
            new Recipe(() -> ModItems.GLUCOMETER, "Circuit Board + Diamond + Sugar + Blood Sample"),
            new Recipe(() -> ModItems.ENDOSCOPE, "Circuit Board + 2 Sterile Steel + 2 Diamonds + String + Patient File"),
            new Recipe(() -> ModItems.DIALYSIS_FILTER, "Circuit Board + Sterile Steel + 2 Diamonds + Glass Bottle + Charcoal + Patient File"),
            new Recipe(() -> ModItems.AMBU_BAG, "2 Medical Fabric + Diamond + Leather + Sterile Steel"),
            new Recipe(() -> ModItems.NITROUS_TANK, "2 Iron Blocks + Sterile Steel + 2 Diamonds + Gunpowder + Patient File"),
            new Recipe(() -> ModItems.CONTRAST_INJECTOR, "Sterile Steel + Diamond + Glass Bottle + Glowstone Dust"),
            new Recipe(() -> ModItems.ULTRASOUND_PROBE, "Circuit Board + Sterile Steel + 2 Diamonds + Slime Ball + Patient File"),
            new Recipe(() -> ModItems.PACS_MOUSE, "2 Circuit Boards + 2 Diamonds + Redstone + Patient File"),
            new Recipe(() -> ModItems.RECTAL_THERMOMETER, "Glass + Diamond + Sterile Steel + Redstone"),
            new Recipe(() -> ModItems.COFFEE_THERMOS, "2 Sterile Steel + 2 Diamonds + 2 Coffee + Patient File"));

    /** Tells the player which instruments their rank unlocks and how to craft them. */
    public static void sendInstrumentRecipes(ServerPlayer p, Rank r) {
        p.sendSystemMessage(Component.literal("🔧 Instruments you can now craft and use:").withStyle(ChatFormatting.GOLD));
        for (Item it : instrumentsFor(r)) {
            p.sendSystemMessage(Component.literal(" • ").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable(it.getDescriptionId()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal(": " + recipeText(it)).withStyle(ChatFormatting.GRAY)));
        }
    }

    public static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    public static int countItem(ServerPlayer p, Item item) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() == item) n += s.getCount();
        }
        return n + nl.hospimc.gear.Gear.countInBackpack(p, item);   // the backpack counts as carried
    }

    public static void removeItem(ServerPlayer p, Item item, int count) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() == item) {
                int take = Math.min(count, s.getCount());
                inv.removeItem(i, take);
                count -= take;
            }
        }
        if (count > 0) nl.hospimc.gear.Gear.removeFromBackpack(p, item, count);
    }

    /** /medbro: information only. Your class and XP, and your hospital. Exams are taken at a Study Desk. */
    public static void sendStatus(ServerPlayer p) {
        CareerData d = get(p);
        p.sendSystemMessage(Component.literal("━━━ Your career ━━━").withStyle(ChatFormatting.DARK_AQUA));
        p.sendSystemMessage(Component.literal("Class: ").withStyle(ChatFormatting.GRAY).append(rankTag(d.rank())));
        for (Rank r : Rank.values()) {
            if (r.isEndgame() && r.branch() == d.rank().branch() && r.tier <= d.rank().tier)
                for (String perk : perksOf(r)) p.sendSystemMessage(Component.literal("  ⭐ " + perk).withStyle(ChatFormatting.YELLOW));
        }
        p.sendSystemMessage(Component.literal("XP: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(d.xp())).withStyle(ChatFormatting.GREEN))
                .append(Component.literal("   Kills: " + d.kills() + "   Deaths: " + d.deaths()).withStyle(ChatFormatting.DARK_GRAY)));
        p.sendSystemMessage(Wallet.balanceLine(p));
        if (nl.hospimc.Config.get().burnoutEnabled)
            p.sendSystemMessage(Component.literal("Burnout: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(nl.hospimc.world.Burnout.statusText(p)).withStyle(ChatFormatting.DARK_PURPLE)));
        Phd.PhdData phd = Phd.get(p);
        p.sendSystemMessage(Component.literal("PhD: ").withStyle(ChatFormatting.GRAY).append(Component.literal(
                phd.stage() >= 2 ? "Dr. (done)" : phd.stage() == 1 ? "enrolled, papers " + phd.papers() + "/" + Phd.PAPERS_NEEDED + " (PhD salary: trade-ins -" + Phd.SALARY_CUT_PCT + "%)"
                        : Phd.mayEnroll(d.rank()) ? "not started (Study Desk)" : "from ASO / HAIO / ANIOS").withStyle(ChatFormatting.LIGHT_PURPLE)));
        List<Rank> next = d.rank().next();
        if (next.isEmpty()) {
            p.sendSystemMessage(Component.literal("You are a Professor. There is nothing left to learn (says you).").withStyle(ChatFormatting.GOLD));
        } else {
            for (Rank r : next) {
                MutableComponent req = Component.literal(" " + r.xpRequired + " XP");
                Item key = r.keyItem();
                if (key != null) req.append(" + " + (r.consumesKey() ? "1× " : "own a ") + new ItemStack(key).getHoverName().getString());
                boolean ready = promotionBlocker(p, r) == null;
                p.sendSystemMessage(Component.literal("  Next: ").withStyle(ChatFormatting.GRAY).append(rankTag(r))
                        .append(req.withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.literal(ready ? "  ✔ ready" : "").withStyle(ChatFormatting.GREEN)));
            }
            p.sendSystemMessage(Component.literal("  Study and take exams at a Study Desk.").withStyle(ChatFormatting.DARK_GRAY));
        }

        java.util.UUID h = Claims.hospitalOf(p);
        p.sendSystemMessage(Component.literal("━━━ Your hospital ━━━").withStyle(ChatFormatting.DARK_AQUA));
        if (h == null) {
            p.sendSystemMessage(Component.literal("None yet. At tier 5 (specialist or huisarts), place a Reception Desk and right-click it to open a Praktijk. Any tier can get invited (/medbro hospital accept).").withStyle(ChatFormatting.GRAY));
            return;
        }
        var core = Claims.coreOf(h);
        p.sendSystemMessage(Component.literal(Claims.baseName(h) + "  (owner: " + Claims.ownerName(h) + ")").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(core == null ? "" : "  at " + core.pos().toShortString()).withStyle(ChatFormatting.DARK_GRAY)));
        p.sendSystemMessage(Component.literal("Tier: " + nl.hospimc.world.Hospital.tier(h).prefix).withStyle(ChatFormatting.GRAY)
                .append(Component.literal("   Area: " + (2 * Claims.radius(h) + 1) + "×" + (2 * Claims.radius(h) + 1)).withStyle(ChatFormatting.DARK_GRAY)));
        List<String> rooms = nl.hospimc.world.Rooms.of(h).stream().map(r -> r.displayName + (nl.hospimc.world.Rooms.active(h, r) ? "" : " (not working)")).toList();
        p.sendSystemMessage(Component.literal("Upgrades: " + (rooms.isEmpty() ? "none" : String.join(", ", rooms))).withStyle(ChatFormatting.GRAY));
        List<String> online = p.level().getServer().getPlayerList().getPlayers().stream()
                .filter(o -> Claims.isMember(o, h)).map(ServerPlayer::getPlainTextName).toList();
        p.sendSystemMessage(Component.literal("Members online: " + String.join(", ", online)).withStyle(ChatFormatting.GRAY));
    }
}
