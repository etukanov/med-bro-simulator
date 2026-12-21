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

    public static void set(ServerPlayer p, CareerData d) { p.setAttached(DATA, d); }

    public static Rank rank(ServerPlayer p) { return get(p).rank(); }

    public static Component rankTag(Rank r) {
        return Component.literal("[" + r.displayName + "]").withStyle(r.isProfessor() ? new ChatFormatting[]{r.color, ChatFormatting.BOLD} : new ChatFormatting[]{r.color});
    }

    /** Re-applies the max-health and damage bonus for the player's tier. */
    public static void applyStats(ServerPlayer p) {
        int tier = rank(p).tier;
        Config c = Config.get();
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
     * Turns raw XP (from items on a study desk) into career XP, with the Lab (+25%) and
     * White Coat set (+10%) bonuses. The same amount goes to the player's hospital. Returns XP gained.
     */
    public static int study(ServerPlayer p, int raw) {
        if (raw <= 0) return 0;
        java.util.UUID hospital = Claims.hospitalOf(p);
        int pct = 100;
        pct += switch (nl.hospimc.world.Rooms.working(hospital, nl.hospimc.world.Rooms.Room.LAB)) { case 1 -> 25; case 2 -> 40; case 3 -> 60; default -> 0; };
        if (nl.hospimc.world.Hospital.hasStaff(hospital, nl.hospimc.world.Hospital.Staff.LAB_TECHNICIAN)) pct += 10;
        if (hospital != null && nl.hospimc.world.Hospital.tier(hospital) == nl.hospimc.world.Hospital.Tier.UZ) pct += 10;
        else if (hospital != null && nl.hospimc.world.Hospital.tier(hospital) == nl.hospimc.world.Hospital.Tier.ZIEKENHUISNETWERK) pct += 5;
        if (nl.hospimc.world.ArmorSets.wearsCoatSet(p)) pct += 10;
        pct += hospitalStudyBonusPct(p);
        pct += Phd.studyBonusPct(p);
        pct += SubSpecialty.studyBonus(p);
        int gained = raw * pct / 100;
        set(p, get(p).addXp(gained));
        nl.hospimc.world.Rooms.addHospitalXp(hospital, gained);
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 0.8f);
        p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.4, 0.3, 0.4, 0);
        return gained;
    }

    // ---- Endgame hospital bonuses (tier 7-8). They count while the Diensthoofd / Kringvoorzitter / Professor
    // is online and a member of your hospital: the boss has to actually show up to the staff meeting.

    /** The best rank among online members of p's hospital (p included), or p's own rank if they have no hospital. */
    private static java.util.List<Rank> hospitalRanks(ServerPlayer p) {
        java.util.UUID h = Claims.hospitalOf(p);
        if (h == null) return List.of(rank(p));
        java.util.List<Rank> out = new java.util.ArrayList<>();
        for (ServerPlayer o : p.level().getServer().getPlayerList().getPlayers()) {
            if (o == p || o.getUUID().equals(h) || Claims.isMember(o, h)) out.add(rank(o));
        }
        return out;
    }

    /**
     * Extra study XP % for everyone in the hospital: +10% with a Diensthoofd ("verplichte stafvergadering"),
     * +15% with a Professor ("gastcollege"). The best one counts; they don't stack.
     */
    public static int hospitalStudyBonusPct(ServerPlayer p) {
        int best = 0;
        for (Rank r : hospitalRanks(p)) {
            if (r.isProfessor()) best = Math.max(best, 15);
            else if (r.isDiensthoofd()) best = Math.max(best, 10);
        }
        return best;
    }

    /**
     * Extra euro % on trade-ins for everyone in the hospital: +10% with a Kringvoorzitter ("kringtarief")
     * or a Professor ("expert fee"). Doesn't stack.
     */
    public static int hospitalEuroBonusPct(ServerPlayer p) {
        for (Rank r : hospitalRanks(p)) if (r.isProfessor() || r == Rank.KRINGVOORZITTER) return 10;
        return 0;
    }

    /** One line per perk that a rank adds, for the study desk and /medbro. */
    public static List<String> perksOf(Rank r) {
        return switch (r) {
            case STAFLID_INTERNE, STAFLID_HEELKUNDE, STAFLID_ANESTHESIE, STAFLID_RADIOLOGIE -> List.of("Second sub-specialty slot", "Ereloonsupplement +5% (\"with my experience...\")");
            case PRAKTIJKHOUDER -> List.of("Second sub-specialty slot", "Ereloonsupplement +5% (your own patients, finally)");
            case DIENSTHOOFD_INTERNE, DIENSTHOOFD_HEELKUNDE, DIENSTHOOFD_ANESTHESIE, DIENSTHOOFD_RADIOLOGIE -> List.of("Whole hospital: +10% study XP while you're online (verplichte stafvergadering)");
            case KRINGVOORZITTER -> List.of("Whole hospital: +10% euros on trade-ins while you're online (kringtarief)");
            case PROFESSOR_INTERNE, PROFESSOR_HEELKUNDE, PROFESSOR_HUISARTS, PROFESSOR_ANESTHESIE, PROFESSOR_RADIOLOGIE -> List.of(
                    "Whole hospital: +15% study XP and +10% euros on trade-ins while you're online",
                    "A free Lecture Podium and the \"Prof.\" title", "Bragging rights for life");
            default -> List.of();
        };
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
        set(p, get(p).withRank(target));
        applyStats(p);
        SubSpecialty.apply(p);
        Claims.rememberTier(p);
        p.heal(p.getMaxHealth());
        if (target.isEndgame()) {
            p.sendSystemMessage(Component.literal("⭐ New perks:").withStyle(ChatFormatting.GOLD));
            for (String perk : perksOf(target)) p.sendSystemMessage(Component.literal(" • " + perk).withStyle(ChatFormatting.YELLOW));
            if (target.isProfessor()) give(p, new ItemStack(nl.hospimc.registry.ModBlocks.LECTURE_PODIUM.asItem()));
        } else {
            sendInstrumentRecipes(p, target);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
        p.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 60, 0.5, 1, 0.5, 0.3);
        p.level().getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("🎓 ").append(p.getName().copy().withStyle(ChatFormatting.BOLD))
                        .append(Component.literal(" is now ").withStyle(ChatFormatting.GRAY))
                        .append(rankTag(target)), false);
    }

    /** The instruments that a rank unlocks; their recipes are shown on promotion and with /medbro instrument. */
    public static List<Item> instrumentsFor(Rank r) {
        return switch (r) {
            case ASPIRANT -> List.of(ModItems.EXAM_PENCIL);
            case STUDENT -> List.of(ModItems.REFLEX_HAMMER, ModItems.TONGUE_DEPRESSOR);
            case STAGIAIR -> List.of(ModItems.STETHOSCOPE);
            case CO_ASSISTENT -> List.of(ModItems.SYRINGE);
            case ASO -> List.of(ModItems.SUTURE_NEEDLE);
            case HAIO -> List.of(ModItems.BLOOD_PRESSURE_CUFF);
            case ANIOS -> List.of(ModItems.PAGER);
            case SPECIALIST_INTERNE -> List.of(ModItems.DEFIBRILLATOR);
            case SPECIALIST_ANESTHESIE -> List.of(ModItems.OXYGEN_TANK, ModItems.LARYNGOSCOPE);
            case SPECIALIST_RADIOLOGIE -> List.of(ModItems.XRAY_GUN);
            case SPECIALIST_HEELKUNDE -> List.of(ModItems.SCALPEL, ModItems.BONE_SAW);
            case HUISARTS -> List.of(ModItems.DOCTORS_BAG, ModItems.PRESCRIPTION_PAD);
            default -> List.of(); // endgame ranks keep the instruments of their branch
        };
    }

    /** Shapeless crafting recipe of each instrument, as shown in chat (instruments are crafted, never handed out). */
    public static String recipeText(Item it) {
        if (it == ModItems.EXAM_PENCIL) return "Stick + Coal";
        if (it == ModItems.TONGUE_DEPRESSOR) return "2 Sticks + Planks";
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
        return "see the encyclopedia";
    }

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
        p.sendSystemMessage(Component.literal("Class: ").withStyle(ChatFormatting.GRAY).append(rankTag(d.rank()))
                .append(Component.literal(d.rank().isProfessor() ? "  " + d.rank().fullName() : "").withStyle(ChatFormatting.DARK_GRAY)));
        for (Rank r : Rank.values()) {
            if (r.isEndgame() && r.branch() == d.rank().branch() && r.tier <= d.rank().tier)
                for (String perk : perksOf(r)) p.sendSystemMessage(Component.literal("  ⭐ " + perk).withStyle(ChatFormatting.YELLOW));
        }
        p.sendSystemMessage(Component.literal("XP: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(d.xp())).withStyle(ChatFormatting.GREEN))
                .append(Component.literal("   Kills: " + d.kills() + "   Deaths: " + d.deaths()).withStyle(ChatFormatting.DARK_GRAY)));
        p.sendSystemMessage(Wallet.balanceLine(p));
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
            p.sendSystemMessage(Component.literal("None yet. Place a Reception Desk and right-click it to open a Praktijk, or get invited (/medbro hospital accept).").withStyle(ChatFormatting.GRAY));
            return;
        }
        var core = Claims.coreOf(h);
        p.sendSystemMessage(Component.literal(Claims.baseName(h) + "  (owner: " + Claims.ownerName(h) + ")").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(core == null ? "" : "  at " + core.pos().toShortString()).withStyle(ChatFormatting.DARK_GRAY)));
        p.sendSystemMessage(Component.literal("Hospital XP: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(nl.hospimc.world.Rooms.hospitalXp(h))).withStyle(ChatFormatting.GREEN))
                .append(Component.literal("   Area: " + (2 * Claims.radius(h) + 1) + "×" + (2 * Claims.radius(h) + 1)).withStyle(ChatFormatting.DARK_GRAY)));
        List<String> rooms = nl.hospimc.world.Rooms.of(h).stream().map(r -> r.displayName + (nl.hospimc.world.Rooms.active(h, r) ? "" : " (not working)")).toList();
        p.sendSystemMessage(Component.literal("Staff: " + nl.hospimc.world.Hospital.staffText(h) + " (" + nl.hospimc.world.Hospital.staffCount(h) + "/"
                + nl.hospimc.world.Hospital.tier(h).maxStaff + ")").withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.literal("Upgrades: " + (rooms.isEmpty() ? "none" : String.join(", ", rooms))).withStyle(ChatFormatting.GRAY));
        List<String> online = p.level().getServer().getPlayerList().getPlayers().stream()
                .filter(o -> Claims.isMember(o, h)).map(ServerPlayer::getPlainTextName).toList();
        p.sendSystemMessage(Component.literal("Members online: " + String.join(", ", online)).withStyle(ChatFormatting.GRAY));
    }
}
