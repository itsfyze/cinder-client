/* Entity association adapted from Meteor Client, Copyright (c) Meteor Development, GPL-3.0.
 * Commit 48030717dc0d4898a195a713fb048bf597fc5b54. */
package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.EspEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import java.lang.ref.WeakReference;
@Mixin(EntityRenderState.class)
abstract class EspEntityRenderStateMixin implements EspEntityRenderState {
    @Unique private WeakReference<Entity> cinder$entity;
    public Entity cinder$entity() { return cinder$entity == null ? null : cinder$entity.get(); }
    public void cinder$setEntity(Entity entity) { cinder$entity = new WeakReference<>(entity); }
}
