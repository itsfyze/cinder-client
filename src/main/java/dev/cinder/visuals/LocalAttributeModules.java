package dev.cinder.visuals;

import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;

public final class LocalAttributeModules {
    private LocalAttributeModules() {}

    public abstract static class AttributeModule extends VisualModule {
        public abstract RegistryEntry<EntityAttribute> attribute();
        public abstract double factor();
    }

    public static final class Speed extends AttributeModule {
        public enum Mode { Vanilla, Strafe, LegacyAttribute }
        public Mode mode = Mode.Vanilla;
        public float multiplier = 1.3f;
        public float vanillaSpeed = 5.6F;
        public float strafeSpeed = 1.6F;
        public boolean inLiquids = false;
        public boolean whenSneaking = false;
        public boolean onlyOnGround = false;

        @Override public String id() { return "speed"; }
        @Override public RegistryEntry<EntityAttribute> attribute() { return EntityAttributes.MOVEMENT_SPEED; }
        @Override public double factor() { return mode == Mode.LegacyAttribute ? multiplier : 1; }
    }

    public static final class HighJump extends AttributeModule {
        public float multiplier = 1.5f;

        @Override public String id() { return "high_jump"; }
        @Override public RegistryEntry<EntityAttribute> attribute() { return EntityAttributes.JUMP_STRENGTH; }
        @Override public double factor() { return multiplier; }
    }

    public static final class Step extends AttributeModule {
        public float multiplier = 1.67f;

        @Override public String id() { return "step"; }
        @Override public RegistryEntry<EntityAttribute> attribute() { return EntityAttributes.STEP_HEIGHT; }
        @Override public double factor() { return multiplier; }
    }

    public static final class FastBreak extends AttributeModule {
        public enum Mode { Damage, Haste }
        public Mode mode = Mode.Damage;
        public int speedPercent = 140;
        public int haste = 2;
        public boolean noBreakDelay = true;

        @Override public String id() { return "fast_break"; }
        @Override public RegistryEntry<EntityAttribute> attribute() { return EntityAttributes.BLOCK_BREAK_SPEED; }
        @Override public double factor() { return mode == Mode.Damage ? dev.cinder.acoff.SourceMovementBridge.side().mine(mode.name(),speedPercent,haste,noBreakDelay).damageFactor() : 1; }
    }

    public static final class NoFall extends AttributeModule {
        @Override public String id() { return "no_fall"; }
        @Override public RegistryEntry<EntityAttribute> attribute() { return EntityAttributes.FALL_DAMAGE_MULTIPLIER; }
        @Override public double factor() { return 0; }
    }
}
