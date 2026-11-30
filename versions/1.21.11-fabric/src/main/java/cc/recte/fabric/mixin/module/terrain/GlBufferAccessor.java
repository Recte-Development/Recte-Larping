package cc.recte.fabric.mixin.module.terrain;

import com.mojang.blaze3d.opengl.GlBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The OpenGL name of a buffer, for binding the material parameters to Sodium's program. */
@Mixin(GlBuffer.class)
public interface GlBufferAccessor {
    @Accessor("handle")
    int recte$terrain$handle();
}
