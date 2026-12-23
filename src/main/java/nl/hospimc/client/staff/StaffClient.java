package nl.hospimc.client.staff;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import nl.hospimc.client.boss.BossRenderer;
import nl.hospimc.helper.HelperEntity;
import nl.hospimc.helper.Helpers;
import nl.hospimc.world.GuardEntity;
import nl.hospimc.world.Guards;

public class StaffClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(StaffModel.LAYER, StaffModel::createLayer);
        BossRenderer.registerLayers();
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(Helpers.HELPER), (EntityRendererProvider<HelperEntity>) HelperRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(Guards.GUARD), (EntityRendererProvider<GuardEntity>) GuardRenderer::new);
    }
}
