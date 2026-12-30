package dev.cinder.fabric.effects;

import dev.cinder.visuals.*;
import dev.cinder.fabric.ui.CinderGlass;
import dev.cinder.fabric.ui.CinderTheme;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import java.util.ArrayList;
import java.util.List;

/** HUD rendering is separate from the registry and uses Cinder's own DrawContext/UI. */
public final class BedwarsHudOverlay {
    private static final int TEXT = CinderTheme.TEXT;
    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static UUID previousTarget;
    private static float displayedHealth;
    private static long healthFrame;
    private BedwarsHudOverlay() {}

    public static void draw(DrawContext ctx, VisualRegistry modules) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.currentScreen != null || mc.options.hudHidden) return;
        if (modules.get("target_hud") instanceof TargetHudModule target && target.enabled()) drawTarget(ctx, mc, target);
        else previousTarget = null;
        if (modules.get("armor_status") instanceof ArmorStatusModule armor && armor.enabled()) drawArmor(ctx, mc, armor);
        if (modules.get("block_counter") instanceof BlockCounterModule blocks && blocks.enabled()) drawBlocks(ctx, mc, blocks);
        if (modules.get("bedwars_team_hud") instanceof BedwarsTeamHudModule teams && teams.enabled()) drawTeams(ctx, mc, teams);
        if (modules.get("item_alert") instanceof ItemAlertModule items && items.enabled()) drawAlert(ctx, mc, items);
    }

    private static void panel(DrawContext ctx, int w, int h, int opacity) {
        int alpha = Math.clamp(opacity, 0, 255);
        int fill = (alpha << 24) | (CinderTheme.PANEL & 0xFFFFFF);
        int rim = (Math.min(alpha, 180) << 24) | (CinderTheme.BORDER & 0xFFFFFF);
        CinderGlass.card(ctx, 0, 0, w, h, 8, (Math.min(alpha, 100) << 24), rim, fill);
        CinderGlass.pill(ctx, 2, 6, 2, Math.max(1, h - 12), (alpha << 24) | (CinderTheme.readable() & 0xFFFFFF));
    }

    private static void drawTarget(DrawContext ctx, MinecraftClient mc, TargetHudModule m) {
        LivingEntity target = m.currentTarget(mc);
        if (target == null) {
            previousTarget = null;
            return;
        }
        float scale = Math.clamp(m.hudScale, .5f, 2f);
        var transform = ctx.getMatrices();
        transform.pushMatrix();
        try {
            int w = m.style == TargetHudModule.Style.COMPACT ? 150 : 182;
            int h = m.style == TargetHudModule.Style.COMPACT ? 40 : 62;
            transform.translate(Math.clamp(m.x, 0, Math.max(0, mc.getWindow().getScaledWidth() - w * scale)),
                    Math.clamp(m.y, 0, Math.max(0, mc.getWindow().getScaledHeight() - h * scale)));
            transform.scale(scale, scale);
            panel(ctx, w, h, Math.round(Math.clamp(m.backgroundOpacity, 0f, 1f) * 255));
            var nameText = target.getName();
            int content = 8;
            if (target instanceof net.minecraft.entity.player.PlayerEntity player) {
                nameText = IdentityCosmeticRuntime.name(player, nameText, IdentityCosmeticRuntime.Context.Hud);
                if (m.showHead && player instanceof AbstractClientPlayerEntity clientPlayer) {
                    PlayerSkinDrawer.draw(ctx, clientPlayer.getSkin(), 8, 9, 22);
                    content = 38;
                }
            }
            String name = nameText.getString();
            ctx.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(name, w - content - 8), content, 7, TEXT, false);
            float current = Math.clamp(target.getHealth(), 0, target.getMaxHealth());
            float fraction = current / Math.max(1f, target.getMaxHealth());
            long now = System.nanoTime();
            if (!target.getUuid().equals(previousTarget)) displayedHealth = fraction;
            else {
                double seconds = Math.clamp((now - healthFrame) * 1e-9, 0, .1);
                displayedHealth += (fraction - displayedHealth) * (1f - (float) Math.exp(-Math.clamp(m.animationSpeed, .1, 40) * seconds));
            }
            previousTarget = target.getUuid();
            healthFrame = now;
            int fill = Math.round((w - content - 8) * displayedHealth);
            int barColor = fraction < .3f ? 0xFFF15D62 : 0xFF76D3A6;
            if (CinderGlass.LINEAR) {
                CinderGlass.pill(ctx, content, 19, w - 8 - content, 4, CinderTheme.BORDER);
                CinderGlass.pill(ctx, content, 19, fill, 4, barColor);
            } else {
                ctx.fill(content, 19, w - 8, 23, CinderTheme.BORDER);
                ctx.fill(content, 19, content + fill, 23, barColor);
            }
            if (m.showHealth) ctx.drawText(mc.textRenderer,
                    Math.round(current * 10) / 10f + " / " + target.getMaxHealth() + " HP", content, 27, CinderTheme.MUTED, false);
            if (m.showDistance && m.style != TargetHudModule.Style.COMPACT) {
                String distance = Math.round(target.distanceTo(mc.player) * 10) / 10f + " m";
                ctx.drawText(mc.textRenderer, distance, w - 8 - mc.textRenderer.getWidth(distance), 27, CinderTheme.MUTED, false);
            }
            if (m.style != TargetHudModule.Style.COMPACT) {
                int x = 8;
                var held = target.getMainHandStack();
                if (!held.isEmpty()) { ctx.drawItem(held, x, 40); x += 20; }
                if (m.showArmor) for (var slot : ARMOR_SLOTS) {
                    var armor = target.getEquippedStack(slot);
                    if (!armor.isEmpty() && x < w - 20) { ctx.drawItem(armor, x, 40); x += 20; }
                }
            }
        } finally { transform.popMatrix(); }
    }

    private static void drawArmor(DrawContext ctx, MinecraftClient mc, ArmorStatusModule m) {
        List<ItemStack> items = new ArrayList<>();
        for (var slot : ARMOR_SLOTS) {
            var piece = mc.player.getEquippedStack(slot);
            if (!piece.isEmpty()) items.add(piece);
        }
        if (m.showHand && !mc.player.getMainHandStack().isEmpty()) items.add(mc.player.getMainHandStack());
        if (items.isEmpty()) return;
        float scale = Math.clamp(m.scale, .5f, 2f);
        var transform = ctx.getMatrices();
        transform.pushMatrix();
        try {
            transform.translate(Math.max(0, m.x), Math.max(0, m.y));
            transform.scale(scale, scale);
            panel(ctx, Math.max(40, items.size() * 25 + 8), m.showDurability ? 40 : 25, 155);
            int x = 6;
            for (var item : items) {
                ctx.drawItem(item, x, 5);
                if (m.showDurability && item.isDamageable()) {
                    int n = m.showPercent ? ArmorStatusModule.percent(item.getMaxDamage(), item.getDamage())
                                            : ArmorStatusModule.remaining(item.getMaxDamage(), item.getDamage());
                    ctx.drawTextWithShadow(mc.textRenderer, Integer.toString(n) + (m.showPercent ? "%" : ""), x, 25,
                        n <= 20 ? 0xFFFF6666 : TEXT);
                }
                x += 25;
            }
        } finally { transform.popMatrix(); }
    }

    private static void drawBlocks(DrawContext ctx, MinecraftClient mc, BlockCounterModule m) {
        int count = BlockCounterModule.blocks(mc.player.getInventory(), m.includeInventory);
        String text = count + (m.showStackCount ? " (" + Math.round(count / 64f * 10f) / 10f + " stacks)" : " blocks");
        int x = m.nearCrosshair ? (mc.getWindow().getScaledWidth() - mc.textRenderer.getWidth(text)) / 2 : Math.max(0, m.x);
        int y = m.nearCrosshair ? mc.getWindow().getScaledHeight() / 2 + Math.max(8, m.y) : Math.max(0, m.y);
        int boxW = mc.textRenderer.getWidth(text) + 8;
        CinderGlass.card(ctx, x - 4, y - 3, boxW, 15, 6, 0x50000000, CinderTheme.BORDER, CinderTheme.PANEL);
        CinderGlass.pill(ctx, x - 2, y, 2, 9, CinderTheme.readable());
        ctx.drawTextWithShadow(mc.textRenderer, text, x + 3, y, TEXT);
    }

    private static void drawTeams(DrawContext ctx, MinecraftClient mc, BedwarsTeamHudModule m) {
        var board = mc.world.getScoreboard();
        var objective = board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return;
        String title = objective.getDisplayName().getString();
        if (m.onlyBedwars && !BedwarsTeamHudModule.matchesBedwars(title)) return;
        var rows = BedwarsTeamHudModule.rows(board, objective);
        if (rows.isEmpty()) return;
        float scale = Math.clamp(m.scale, .5f, 2f);
        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(Math.max(0, m.x), Math.max(0, m.y));
            matrices.scale(scale, scale);
            if (m.background) panel(ctx, 160, Math.min(12, rows.size()) * 12 + 20, 170);
            ctx.drawTextWithShadow(mc.textRenderer, "Bed Wars", 5, 5, CinderTheme.readable());
            int y = 19;
            for (var row : rows) {
                if (y >= 163) break;
                String label = row.color() + " " + row.name() +
                    (m.showBedStatus && !row.bed().equals("?") ? " " + row.bed() : "") +
                    (m.showTeamCount && row.players() >= 0 ? " [" + row.players() + "]" : "");
                ctx.drawTextWithShadow(mc.textRenderer, label, 6, y, TEXT);
                y += 12;
            }
        } finally { matrices.popMatrix(); }
    }

    private static void drawAlert(DrawContext ctx, MinecraftClient mc, ItemAlertModule m) {
        String text = m.alertText();
        if (text.isEmpty()) return;
        int x = (mc.getWindow().getScaledWidth() - mc.textRenderer.getWidth(text)) / 2;
        int y = 48;
        int boxW = mc.textRenderer.getWidth(text) + 16;
        CinderGlass.card(ctx, x - 8, y - 5, boxW, 19, 7, 0x50000000, CinderTheme.BORDER, CinderTheme.PANEL);
        CinderGlass.pill(ctx, x - 6, y - 2, 2, 13, CinderTheme.readable());
        ctx.drawTextWithShadow(mc.textRenderer, text, x, y, TEXT);
    }
}
