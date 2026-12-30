/* Entity association adapted from Meteor Client, Copyright (c) Meteor Development, GPL-3.0.
 * Commit 48030717dc0d4898a195a713fb048bf597fc5b54. */
package dev.cinder.fabric.effects;
import net.minecraft.entity.Entity;
public interface EspEntityRenderState {
    Entity cinder$entity();
    void cinder$setEntity(Entity entity);
}
