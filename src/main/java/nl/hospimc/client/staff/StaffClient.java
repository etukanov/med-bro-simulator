package nl.hospimc.client.staff;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import nl.hospimc.HospiMC;
import nl.hospimc.block.SpoedbordBlockEntity;
import nl.hospimc.client.SpoedbordRenderer;

import nl.hospimc.block.BenchSeat;
import nl.hospimc.client.boss.BossRenderer;
import nl.hospimc.helper.HelperEntity;
import nl.hospimc.helper.Helpers;
import nl.hospimc.helper.AngryPatient;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.world.GuardEntity;
import nl.hospimc.world.Guards;
import nl.hospimc.world.RandomEvents;
import nl.hospimc.world.Spreekuur;

public class StaffClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(StaffModel.LAYER, StaffModel::createLayer);
        BossRenderer.registerLayers();
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(Helpers.HELPER), (EntityRendererProvider<HelperEntity>) HelperRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, HospiMC.id("spoedbord"), (BlockEntityRendererProvider<SpoedbordBlockEntity, SpoedbordRenderer.State>) SpoedbordRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, HospiMC.id("number"), (BlockEntityRendererProvider<nl.hospimc.block.NumberBlock.Entity, nl.hospimc.client.NumberRenderer.State>) nl.hospimc.client.NumberRenderer::new);

        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, HospiMC.id("hospital_clock"), (BlockEntityRendererProvider<nl.hospimc.block.HospitalClockBlock.Entity, nl.hospimc.client.ClockRenderer.State>) nl.hospimc.client.ClockRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, HospiMC.id("teaching_skeleton"), (BlockEntityRendererProvider<nl.hospimc.block.TeachingSkeletonBlock.Entity, nl.hospimc.client.SkeletonRenderer.State>) nl.hospimc.client.SkeletonRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(BenchSeat.TYPE), (EntityRendererProvider<BenchSeat>) NoopRenderer::new);   // nothing to see

        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(Guards.GUARD), (EntityRendererProvider<GuardEntity>) GuardRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(Spreekuur.PATIENT), (EntityRendererProvider<PatientEntity>) PatientRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(RandomEvents.VISITOR), (EntityRendererProvider<PatientEntity>) PatientRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(Spreekuur.ANGRY), (EntityRendererProvider<AngryPatient>) AngryPatientRenderer::new);
    }
}
