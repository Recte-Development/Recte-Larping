package cc.recte.fabric.platform;

import cc.recte.font.Page;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.system.MemoryUtil;

/** GPU copies of {@link cc.recte.font.FontAtlas} pages, uploaded again whenever a page has gained glyphs. */
final class FontPageTextures {
    private static final Map<Page, PageTexture> TEXTURES = new IdentityHashMap<>();

    private FontPageTextures() {
    }

    /** The page as a texture that holds every glyph looked up before this call. */
    static GpuTextureView view(Page page) {
        PageTexture texture = TEXTURES.computeIfAbsent(page, PageTexture::new);
        int version = page.version();
        if (texture.uploadedVersion != version) {
            NativeImage pixels = texture.texture.getPixels();
            // Page texels are white, so their ARGB ints read the same as the ABGR ints NativeImage stores.
            MemoryUtil.memIntBuffer(pixels.getPointer(), page.width() * page.height()).put(page.argb());
            texture.texture.upload();
            texture.uploadedVersion = version;
        }
        return texture.texture.getTextureView();
    }

    private static final class PageTexture {
        final DynamicTexture texture;
        int uploadedVersion = -1;

        PageTexture(Page page) {
            texture = new DynamicTexture(() -> "Recte font page", page.width(), page.height(), false);
        }
    }
}
