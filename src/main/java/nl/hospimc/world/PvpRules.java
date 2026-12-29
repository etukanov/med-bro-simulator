package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import nl.hospimc.Config;
import nl.hospimc.career.Career;
import nl.hospimc.career.CareerData;
import nl.hospimc.career.Rank;
import nl.hospimc.item.MedicalWeapon;
import nl.hospimc.item.Medication;
import nl.hospimc.registry.ModItems;

/** Combat and base rules: weapon licences, PvP toggle, kill rewards, mob drops and base protection. */
public final class PvpRules {
    private static final ThreadLocal<Boolean> BORON_HIT = ThreadLocal.withInitial(() -> false);

    /** Healing medication from any hostile mob: rarer than a bandage (12%), the stronger one rarest. */
    private static final float DAFALGAN_CHANCE = 0.04f, BAXTER_CHANCE = 0.02f;

    private PvpRules() {}

    public static void init() {
        // AFTER_DAMAGE skips the hit that kills.
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (source.getEntity() instanceof ServerPlayer p) nl.hospimc.item.ClassKit.cellSaver(p, victim, source);
        });
        // Specialist set bonuses that work with any melee weapon.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked || taken <= 0 || BORON_HIT.get() || nl.hospimc.item.ClassKit.isSweepHit()) return;
            if (!(source.getEntity() instanceof ServerPlayer atk) || source.getDirectEntity() != atk) return;
            if (!source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) || !(victim.level() instanceof ServerLevel sl)) return;
            nl.hospimc.item.ClassKit.cellSaver(atk, victim, source);   // before the set's own bleeding: the first cut only opens the patient
            if (ArmorSets.surgeonSet(atk)) {
                var cur = victim.getEffect(nl.hospimc.registry.ModEffects.BLEEDING);
                if (cur == null || cur.getAmplifier() == 0)
                    victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(nl.hospimc.registry.ModEffects.BLEEDING, 60, 0), atk);
            }
            if (ArmorSets.huisartsSet(atk)) {
                var look = victim.getViewVector(1f);
                var toAtk = atk.position().subtract(victim.position()).normalize();
                if (look.dot(toAtk) < -0.3) {
                    BORON_HIT.set(true);
                    try {
                        victim.damageCooldownTime = 0;
                        victim.hurtServer(sl, sl.damageSources().playerAttack(atk), 3f);
                    } finally {
                        BORON_HIT.set(false);
                    }
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, victim.getX(), victim.getY() + 1, victim.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
                }
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            // de Boron: swap the snowball's empty hit for a proper textbook to the head.
            if (source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(nl.hospimc.item.DeBoronItem.TAG)
                    && victim.level() instanceof ServerLevel bl && !BORON_HIT.get()) {
                var book = source.getDirectEntity();
                book.removeTag(nl.hospimc.item.DeBoronItem.TAG);
                if (source.getEntity() instanceof ServerPlayer thrower && victim != thrower && !nl.hospimc.item.DeBoronItem.mayHit(thrower, victim)) return false;
                BORON_HIT.set(true);
                try {
                    if (source.getEntity() instanceof ServerPlayer thrower) nl.hospimc.item.DeBoronItem.hurt(bl, book, thrower, victim, nl.hospimc.item.DeBoronItem.DAMAGE);
                    else victim.hurtServer(bl, bl.damageSources().thrown(book, source.getEntity()), nl.hospimc.item.DeBoronItem.BOSS_DAMAGE);
                } finally {
                    BORON_HIT.set(false);
                }
                nl.hospimc.item.DeBoronItem.overload(victim);
                if (source.getEntity() instanceof ServerPlayer thrower) {
                    nl.hospimc.item.DeBoronItem.splash(bl, book, thrower, victim);
                    if (victim != thrower) Advancements.grant(thrower, "boron_hit");
                }
                if (victim instanceof ServerPlayer vp) vp.sendOverlayMessage(Component.literal("📕 Hit by Boron & Boulpaep (4th edition). Information overload!").withStyle(ChatFormatting.DARK_RED));
                bl.playSound(null, victim.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PUT, net.minecraft.sounds.SoundSource.PLAYERS, 1.5f, 0.7f);
                return false;
            }
            if (victim instanceof ServerPlayer fp && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && ArmorSets.noFallDamage(fp)) return false;
            // Hospital badge and thrown scalpel: real damage instead of the snowball's empty hit.
            if (source.getDirectEntity() != null && victim.level() instanceof ServerLevel tl && !BORON_HIT.get()) {
                var proj = source.getDirectEntity();
                boolean badge = proj.entityTags().contains(nl.hospimc.item.BadgeItem.TAG);
                boolean blade = proj.entityTags().contains(nl.hospimc.item.Weapons.Scalpel.TAG);
                boolean scissors = proj.entityTags().contains(nl.hospimc.item.ScissorsItem.TAG);
                if (scissors) {
                    proj.removeTag(nl.hospimc.item.ScissorsItem.TAG);
                    if (source.getEntity() instanceof ServerPlayer thrower && victim != thrower && !nl.hospimc.item.ClassKit.mayHurt(thrower, victim)) return false;
                    BORON_HIT.set(true);
                    try {
                        victim.damageCooldownTime = 0;   // all three blades of a fan can land
                        victim.hurtServer(tl, tl.damageSources().thrown(proj, source.getEntity()), nl.hospimc.item.ScissorsItem.DAMAGE);
                    } finally {
                        BORON_HIT.set(false);
                    }
                    victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(nl.hospimc.registry.ModEffects.BLEEDING, 40, 0));
                    return false;
                }
                if (badge || blade) {
                    proj.removeTag(badge ? nl.hospimc.item.BadgeItem.TAG : nl.hospimc.item.Weapons.Scalpel.TAG);
                    if (source.getEntity() instanceof ServerPlayer thrower && victim != thrower && !nl.hospimc.item.ClassKit.mayHurt(thrower, victim)) return false;
                    BORON_HIT.set(true);
                    try {
                        nl.hospimc.item.ClassKit.with(nl.hospimc.item.ClassKit.thrownFactor(proj),
                                () -> victim.hurtServer(tl, tl.damageSources().thrown(proj, source.getEntity()), badge ? 5f : 10f));
                    } finally {
                        BORON_HIT.set(false);
                    }
                    if (blade) victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(nl.hospimc.registry.ModEffects.BLEEDING, 80, 0));
                    return false;
                }
            }
            // Prescription pad: no damage, just the prescription.
            if (source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(nl.hospimc.item.Weapons.PrescriptionPad.TAG)
                    && victim.level() instanceof ServerLevel rl && source.getEntity() instanceof ServerPlayer doc) {
                source.getDirectEntity().removeTag(nl.hospimc.item.Weapons.PrescriptionPad.TAG);
                nl.hospimc.item.ClassKit.with(nl.hospimc.item.ClassKit.thrownFactor(source.getDirectEntity()), () -> {
                    nl.hospimc.item.Weapons.PrescriptionPad.prescribe(rl, doc, victim);
                    return true;
                });
                return false;
            }
            // Colleagues can't hurt each other (swords, fists, arrows, TNT...), unless their hospital allows it in its settings.
            if (victim instanceof ServerPlayer mate && source.getEntity() instanceof ServerPlayer hitter && HospitalSettings.protectedColleagues(hitter, mate)) {
                if (source.getDirectEntity() == hitter) hitter.sendOverlayMessage(Component.literal("🤝 " + mate.getPlainTextName()
                        + " is a colleague. Take it up with HR (or the hospital settings).").withStyle(ChatFormatting.YELLOW));
                return false;
            }
            if (!(source.getEntity() instanceof ServerPlayer attacker) || source.getDirectEntity() != attacker) return true;
            ItemStack held = attacker.getMainHandItem();
            if (held.getItem() instanceof MedicalWeapon w && !w.canUse(attacker)) {
                w.denyMessage(attacker);
                return false;
            }
            if (victim instanceof ServerPlayer && victim != attacker && !Config.get().pvpEnabled) return false;
            return true;
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> Pandemic.onDamage(entity, source));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level)) return;
            ServerPlayer killerPlayer = source.getEntity() instanceof ServerPlayer kp ? kp : null;
            NightShift.onDeath(entity, killerPlayer);
            Exams.onDeath(entity, level.getServer());
            if (entity instanceof ServerPlayer victim) {
                Career.set(victim, Career.get(victim).addDeath());
                if (source.getEntity() instanceof ServerPlayer killer && killer != victim) onPlayerKill(level, killer, victim);
                return;
            }
            // Hostile mobs killed by a player can drop blood samples, bandages and (rarer) healing medication; zombies also drop klevertjes.
            // On a call, what your hired helper kills drops them too.
            ServerPlayer finder = nl.hospimc.helper.Helpers.killer(source, entity);
            if (entity instanceof Enemy && finder != null && !entity.entityTags().contains(Calls.BACKUP_TAG)) {
                var r = level.getRandom();
                if (r.nextFloat() < 0.35f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.BLOOD_SAMPLE));
                if (r.nextFloat() < 0.12f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.BANDAGE));
                if (r.nextFloat() < DAFALGAN_CHANCE) Block.popResource(level, entity.blockPosition(), Medication.DAFALGAN.stack(1));
                if (r.nextFloat() < BAXTER_CHANCE) Block.popResource(level, entity.blockPosition(), Medication.PERFUSIE.stack(1));
                if (r.nextFloat() < 0.04f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.ECTS));
                // Boron & Boulpaep: very rare, only found (never crafted or bought). 1 in 2000 hostile kills.
                if (r.nextFloat() < 0.0005f) {
                    Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.DE_BORON));
                    finder.sendSystemMessage(Component.literal("📕 The mob dropped a Boron & Boulpaep! Someone never returned it to the library.").withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                // Zombies are escaped patients: half of them still carry a mutualiteit klevertje (or two).
                if (entity instanceof net.minecraft.world.entity.monster.zombie.Zombie && r.nextFloat() < 0.5f)
                    Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.KLEVERTJE, 1 + r.nextInt(2)));
            }
        });

        ServerPlayerEvents.JOIN.register(p -> {
            CareerData d = Career.get(p);
            if (!d.starterGiven()) {
                Career.set(p, d.withStarterGiven());
                Career.give(p, new ItemStack(ModItems.EXAM_PENCIL));
                Career.give(p, new ItemStack(ModItems.BANDAGE, 4));
                Guide.give(p);
                p.sendSystemMessage(Component.literal("━━━ Welcome to Med-bro Simulator ━━━").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
                p.sendSystemMessage(Component.literal("You start as a Geneeskunde-aspirant. Any rank can work in a hospital: ask an owner for an invite, or open your own praktijk at a Reception Desk.").withStyle(ChatFormatting.GRAY));
                p.sendSystemMessage(Component.literal("Gather resources in the world (chests, mobs, patients, supply crates) and study them at a Study Desk (book + planks) for XP.").withStyle(ChatFormatting.GRAY));
                p.sendSystemMessage(Component.literal("Careful: whatever you carry is lost when you die! Not sure what to do? Open the Med-bro Survival Guide in your inventory: page 1 is always your next step (lost it? /medbro guide).").withStyle(ChatFormatting.GRAY));
            }
            Career.applyStats(p);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            Career.applyStats(newP);
            if (!alive) icuRespawn(newP);
        });
        ServerPlayerEvents.LEAVE.register(p -> { Hud.remove(p); Border.forget(p); });

        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
            // A bound reception desk: only its owner (or an operator, per the config) may break it, members included.
            if (state.is(nl.hospimc.registry.ModBlocks.RECEPTION_DESK) && player instanceof ServerPlayer dp && level instanceof net.minecraft.server.level.ServerLevel dl
                    && Claims.ownerOfCore(dl, pos) != null)
                return nl.hospimc.block.HospitalCoreBlock.mayBreak(dp, dl, pos);
            if (state.is(nl.hospimc.registry.ModBlocks.ARCHIEFKAST) && player instanceof ServerPlayer ap && !nl.hospimc.block.ArchiveBlock.mayBreak(ap, level, pos)) return false;
            if (Claims.mayEdit(player, level, pos)) return true;
            if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("This is " + Claims.ownerName(Claims.ownerAt(level, pos)) + "'s base.").withStyle(ChatFormatting.RED));
            return false;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide()) return InteractionResult.PASS;
            // Anyone may click a desk (it tells you whose base it is).
            if (level.getBlockState(hit.getBlockPos()).is(nl.hospimc.registry.ModBlocks.RECEPTION_DESK)) return InteractionResult.PASS;
            // And a visitor may take a number (not sneaking: that would use the item in their hand).
            if (level.getBlockState(hit.getBlockPos()).is(nl.hospimc.registry.ModBlocks.TICKET_MACHINE) && !player.isSecondaryUseActive()) return InteractionResult.PASS;
            // Hospital doors have their own rule and message: staff only, also when base protection is off.
            if (level.getBlockState(hit.getBlockPos()).getBlock() instanceof nl.hospimc.block.HospitalDoorBlock
                    && !nl.hospimc.block.HospitalDoorBlock.mayOpen(player, level, hit.getBlockPos())) {
                nl.hospimc.block.HospitalDoorBlock.refuse(player, level, hit.getBlockPos());
                return InteractionResult.FAIL;
            }
            if (Claims.mayEdit(player, level, hit.getBlockPos()) && Claims.mayEdit(player, level, hit.getBlockPos().relative(hit.getDirection()))) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("No entry: this is someone else's base.").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        });
    }

    /** Killing another doctor: you take their patient files (worth XP) and sometimes their registration. */
    private static void onPlayerKill(ServerLevel level, ServerPlayer killer, ServerPlayer victim) {
        Career.set(killer, Career.get(killer).addKill());
        Advancements.grant(killer, "rival_down");
        if (Claims.isInOwnClaim(victim) && !Claims.isMember(killer, Claims.ownedBy(victim.getUUID()))) Rooms.raid(level, victim, killer);
        Rank vr = Career.rank(victim);
        Block.popResource(level, victim.blockPosition(), new ItemStack(ModItems.PATIENT_FILE, 1 + vr.tier));
        if (vr.tier >= 4 && level.getRandom().nextFloat() < 0.25f) {
            Block.popResource(level, victim.blockPosition(), new ItemStack(ModItems.TRAINING_POSITION));
        }
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("⚔ ")
                .append(Career.rankTag(Career.rank(killer))).append(" " + killer.getPlainTextName())
                .append(Component.literal(" took down ").withStyle(ChatFormatting.GRAY))
                .append(Career.rankTag(vr)).append(" " + victim.getPlainTextName())
                .append(Component.literal("!").withStyle(ChatFormatting.GRAY)), false);
    }

    /** Respawning at a bed inside a hospital with an ICU (as a member): wake up patched up. */
    private static void icuRespawn(ServerPlayer p) {
        java.util.UUID owner = Claims.ownerAt(p.level(), p.blockPosition());
        if (owner == null || !Claims.isMember(p, owner) || !Rooms.active(owner, Rooms.Room.ICU)) return;
        boolean bed = false;
        for (net.minecraft.core.BlockPos b : net.minecraft.core.BlockPos.betweenClosed(p.blockPosition().offset(-2, -1, -2), p.blockPosition().offset(2, 1, 2))) {
            if (p.level().getBlockState(b).getBlock() instanceof net.minecraft.world.level.block.BedBlock) { bed = true; break; }
        }
        if (!bed) return;
        int lvl = Rooms.level(owner, Rooms.Room.ICU), mult = lvl >= 2 ? 2 : 1;
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 600 * mult, lvl >= 3 ? 2 : 1));
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 1200 * mult, lvl >= 3 ? 3 : 1));
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 600 * mult, lvl >= 3 ? 1 : 0));
        if (lvl >= 3) p.setHealth(p.getMaxHealth());
        p.sendSystemMessage(Component.literal("🛏 You wake up in the ICU, patched up and ready to go.").withStyle(ChatFormatting.AQUA));
    }
}
