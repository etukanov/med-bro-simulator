package nl.hospimc.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;

/** The big map's terrain as one picture: a whole explored region would be far too many separate fills per frame. */
final class MapTexture implements AutoCloseable {
    private TextureResources texture;
    private int width, height;

    void upload(int[] argb, int w, int h) {
        try (NativeImage image = new NativeImage(w, h, false)) {
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixel(x, y, argb[y * w + x]);
            if (texture != null && width == w && height == h) {
                image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
                return;
            }
            close();
            texture = TextureResources.from2dImage(() -> "HospiMC map", image);
            width = w;
            height = h;
        }
    }

    void draw(GuiGraphicsExtractor g, int x, int y) {
        if (texture != null) g.blit(texture.textureView(), texture.sampler(), x, y, x + width, y + height, 0, 1, 0, 1);
    }

    @Override
    public void close() {
        if (texture != null) texture.close();
        texture = null;
    }
}
