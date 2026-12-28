package nl.hospimc;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import nl.hospimc.career.Career;
import nl.hospimc.command.CareerCommand;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Burnout;
import nl.hospimc.world.Claims;
import nl.hospimc.world.LootHooks;
import nl.hospimc.world.PvpRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HospiMC implements ModInitializer {
    public static final String MOD_ID = "hospimc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Config.load();
        // Vanilla stops at 1024 max health; the toughest Code Zwart boss passes that, above all with colleagues around
        ((nl.hospimc.mixin.RangedAttributeAccessor) net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH.value()).hospimc$setMaxValue(10_000);
        ModEffects.init();
        ModBlocks.init();
        nl.hospimc.worldgen.BouwwerfStructure.init();
        nl.hospimc.worldgen.RaidStructure.init();
        nl.hospimc.worldgen.PlaceStructure.init();
        nl.hospimc.block.BenchSeat.init();
        ModItems.init();
        nl.hospimc.world.Bijscholing.init();
        nl.hospimc.gear.Gear.init();   // before Doctors: Bob sleutelhanger must get the first say on a death
        Career.init();
        nl.hospimc.career.Phd.init();
        nl.hospimc.career.SubSpecialty.init();
        nl.hospimc.ui.Dossier.init();
        nl.hospimc.world.Receptionist.init();
        Claims.init();
        nl.hospimc.world.HospitalSettings.init();
        nl.hospimc.world.Kas.init();
        nl.hospimc.world.Annexes.init();
        nl.hospimc.world.Shop.init();
        nl.hospimc.world.ClockIn.init();
        LootHooks.init();
        nl.hospimc.world.StructureCrates.init();
        nl.hospimc.item.ClassKit.init();
        nl.hospimc.world.Rooms.init();
        nl.hospimc.world.Prefs.init();
        nl.hospimc.world.Pandemic.init();
        nl.hospimc.world.Patients.init();
        nl.hospimc.world.ThemedMobs.init();
        nl.hospimc.world.Kerstwacht.init();
        nl.hospimc.world.OnCall.init();
        nl.hospimc.world.Hospital.init();
        nl.hospimc.world.Calls.init();
        nl.hospimc.block.SpoedbordBlock.init();
        nl.hospimc.helper.Helpers.init();
        nl.hospimc.helper.Students.init();
        nl.hospimc.world.Guards.init();
        nl.hospimc.world.Rampenplan.init();
        nl.hospimc.world.Spreekuur.init();
        nl.hospimc.world.RandomEvents.init();
        nl.hospimc.world.Ward.init();
        nl.hospimc.world.Beds.init();
        nl.hospimc.world.Ambulance.clear(); // loads the class so its attachment registers at startup
        nl.hospimc.world.MugRide.init();
        nl.hospimc.world.SiteLock.init();
        nl.hospimc.world.Places.init();
        nl.hospimc.world.MobRewards.init();
        nl.hospimc.world.Doctors.init();
        nl.hospimc.world.StaffLook.init();
        nl.hospimc.world.BossMoves.init();
        Burnout.init();
        nl.hospimc.world.Paaz.init();
        nl.hospimc.map.MapSync.init();
        nl.hospimc.hud.HudSync.init();
        nl.hospimc.world.Leftovers.init();
        nl.hospimc.world.Advancements.init();
        PvpRules.init();
        nl.hospimc.world.PotionBan.init();
        nl.hospimc.world.Guide.init();

        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> CareerCommand.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // Phantoms are off: the wachtdienst blocks sleeping, so they would pester everyone every night.
            if (Config.get().disablePhantoms)
                server.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.SPAWN_PHANTOMS, false, server);
            Claims.setServer(server);
            nl.hospimc.world.HospitalSettings.setServer(server);
            nl.hospimc.world.Kas.setServer(server);
            nl.hospimc.world.Annexes.setServer(server);
            nl.hospimc.world.Rooms.setServer(server);
            nl.hospimc.world.Hospital.setServer(server);
            nl.hospimc.world.Calls.setServer(server);
            nl.hospimc.helper.Helpers.setServer(server);
            nl.hospimc.helper.Students.setServer(server);
            nl.hospimc.world.Guards.setServer(server);
            nl.hospimc.world.Rampenplan.setServer(server);
            nl.hospimc.world.Spreekuur.setServer(server);
            nl.hospimc.world.RandomEvents.setServer(server);
            nl.hospimc.world.Ward.setServer(server);
            nl.hospimc.world.Pandemic.setServer(server);
            Claims.validate(server.overworld());
            // Chunks that load before this point don't know the hospitals yet.
            for (java.util.UUID hospital : Claims.cores().keySet()) nl.hospimc.world.Receptionist.refresh(server, hospital);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            nl.hospimc.world.Exams.clear();
            nl.hospimc.world.Leftovers.clear();
            nl.hospimc.world.StructureCrates.clear();
            nl.hospimc.world.NightShift.clear();
            nl.hospimc.world.Border.clear();
            nl.hospimc.world.Hud.clear();
            nl.hospimc.world.Shop.clear();
            nl.hospimc.world.Hospital.clear();
            Burnout.clear();
            nl.hospimc.world.Paaz.clear();
            nl.hospimc.career.SubSpecialty.clear();
            nl.hospimc.gear.Gear.clear();
            nl.hospimc.item.ClassKit.clear();
            nl.hospimc.item.CoffeeItem.clear();
            nl.hospimc.command.HospitalCommand.clear();
            nl.hospimc.world.OnCall.clear();
            nl.hospimc.world.Calls.clear();
            nl.hospimc.world.BossMoves.clear();
            nl.hospimc.world.SiteLock.clear();
            nl.hospimc.world.Places.clear();
            nl.hospimc.helper.Helpers.clear();
            nl.hospimc.helper.Students.clear();
            nl.hospimc.world.Guards.clear();
            nl.hospimc.world.Rampenplan.clear();
            nl.hospimc.world.Spreekuur.clear();
            nl.hospimc.world.RandomEvents.clear();
            nl.hospimc.world.Ward.clear();
            nl.hospimc.map.MapSync.clear();
            nl.hospimc.hud.HudSync.clear();
            nl.hospimc.world.Ambulance.clear();
            nl.hospimc.world.MugRide.clear();
            nl.hospimc.world.Calls.setServer(null);
            nl.hospimc.helper.Helpers.setServer(null);
            nl.hospimc.helper.Students.setServer(null);
            nl.hospimc.world.Guards.setServer(null);
            nl.hospimc.world.Rampenplan.setServer(null);
            nl.hospimc.world.Spreekuur.setServer(null);
            nl.hospimc.world.RandomEvents.setServer(null);
            nl.hospimc.world.Ward.setServer(null);
            Claims.setServer(null);
            nl.hospimc.world.HospitalSettings.setServer(null);
            nl.hospimc.world.Kas.setServer(null);
            nl.hospimc.world.Annexes.setServer(null);
            nl.hospimc.world.Rooms.setServer(null);
            nl.hospimc.world.Hospital.setServer(null);
            nl.hospimc.world.Pandemic.setServer(null);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            nl.hospimc.world.DayLength.tick(server);
            nl.hospimc.world.ArmorSets.tick(server);
            Claims.tick(server);
            nl.hospimc.world.ClockIn.tick(server);
            Burnout.tick(server);
            nl.hospimc.world.Paaz.tick(server);
            nl.hospimc.world.NightShift.tick(server);
            nl.hospimc.world.Exams.tick(server);
            nl.hospimc.world.Patients.tick(server);
            nl.hospimc.world.Rooms.tick(server);
            nl.hospimc.world.Hospital.tick(server);
            nl.hospimc.world.Annexes.tick(server);
            nl.hospimc.world.OnCall.tick(server);
            nl.hospimc.world.Calls.tick(server);
            nl.hospimc.world.BossMoves.tick(server);
            nl.hospimc.helper.Helpers.tick(server);
            nl.hospimc.helper.Students.tick(server);
            nl.hospimc.world.Guards.tick(server);
            nl.hospimc.world.Rampenplan.tick(server);
            nl.hospimc.world.Spreekuur.tick(server);
            nl.hospimc.world.RandomEvents.tick(server);
            nl.hospimc.world.Ward.tick(server);
            nl.hospimc.world.Calls.tickHome(server);
            nl.hospimc.map.MapSync.tick(server);
            nl.hospimc.hud.HudSync.tick(server);
            nl.hospimc.world.Ambulance.tick(server);
            nl.hospimc.world.MugRide.tick(server);
            nl.hospimc.world.SiteLock.tick(server);
            nl.hospimc.world.Places.tick(server);
            nl.hospimc.world.Pandemic.tick(server);
            nl.hospimc.world.Hud.tick(server);
            nl.hospimc.career.SubSpecialty.tick(server);
            nl.hospimc.world.Border.tick(server);
            nl.hospimc.world.Leftovers.tick();
            nl.hospimc.world.StructureCrates.tick();
            nl.hospimc.world.Advancements.tick(server);
        });
        LOGGER.info("Med-bro Simulator loaded: time to become a doctor.");
    }
}
