/*
 * Copyright © Wynntils 2022-2026.
 * This file is released under LGPLv3. See LICENSE for full license details.
 */
package com.wynntils.models.abilities;

import com.wynntils.core.WynntilsMod;
import com.wynntils.core.components.Model;
import com.wynntils.core.text.StyledText;
import com.wynntils.mc.event.MobEffectEvent;
import com.wynntils.mc.event.PlayerTeleportEvent;
import com.wynntils.mc.event.SubtitleSetTextEvent;
import com.wynntils.mc.event.TitleSetTextEvent;
import com.wynntils.models.abilities.event.ShamanMaskTitlePacketEvent;
import com.wynntils.models.abilities.type.ShamanMaskType;
import com.wynntils.models.character.event.CharacterDeathEvent;
import com.wynntils.models.character.event.CharacterUpdateEvent;
import com.wynntils.models.worlds.event.CutsceneStartedEvent;
import com.wynntils.models.worlds.event.WorldStateEvent;
import com.wynntils.utils.mc.McUtils;
import java.util.List;
import net.minecraft.core.Position;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;

public final class ShamanMaskModel extends Model {
    private static final String BLACKOUT_TITLE = "\uE000\uE001\uE000";
    private static final String DEATH_TITLE = "\uE000\uE002\uE000";
    private static final double TELEPORT_DISTANCE_THRESHOLD_SQ = 10.0 * 10.0;
    private static final long CORRELATION_WINDOW_MS = 5000;

    private ShamanMaskType currentMaskType = ShamanMaskType.NONE;
    private long lastBlackoutTime = 0;
    private long lastTeleportTime = 0;

    public ShamanMaskModel() {
        super(List.of());
    }

    @SubscribeEvent
    public void onTitle(TitleSetTextEvent event) {
        String title = event.getComponent().getString();
        if (title.contains(BLACKOUT_TITLE) || title.contains(DEATH_TITLE)) {
            triggerBlackout();
        }
    }

    @SubscribeEvent
    public void onSubtitle(SubtitleSetTextEvent event) {
        StyledText title = StyledText.fromComponent(event.getComponent());

        if (title.getString().contains(BLACKOUT_TITLE) || title.getString().contains(DEATH_TITLE)) {
            triggerBlackout();
            return;
        }

        if (title.contains("➤")) {
            parseMask(title);

            if (currentMaskType == null) return;

            ShamanMaskTitlePacketEvent maskEvent = new ShamanMaskTitlePacketEvent();
            WynntilsMod.postEvent(maskEvent);

            if (maskEvent.isCanceled()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onMobEffect(MobEffectEvent.Update event) {
        if (event.getEntity() == McUtils.player() && event.getEffect() == MobEffects.DARKNESS.value()) {
            triggerBlackout();
        }
    }

    @SubscribeEvent
    public void onCutsceneStarted(CutsceneStartedEvent event) {
        triggerBlackout();
    }

    @SubscribeEvent
    public void onCharacterDeath(CharacterDeathEvent event) {
        resetMask();
    }

    @SubscribeEvent
    public void onWorldStateChange(WorldStateEvent event) {
        resetMask();
    }

    @SubscribeEvent
    public void onClassChange(CharacterUpdateEvent event) {
        resetMask();
    }

    @SubscribeEvent
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (McUtils.player() == null) return;

        Vec3 currentPos = McUtils.player().position();
        Position newPos = event.getNewPosition();
        double dx = currentPos.x - newPos.x();
        double dy = currentPos.y - newPos.y();
        double dz = currentPos.z - newPos.z();
        double distSq = dx * dx + dy * dy + dz * dz;

        // Only register significant teleports
        if (distSq > TELEPORT_DISTANCE_THRESHOLD_SQ) {
            triggerTeleport();
        }
    }

    private void triggerBlackout() {
        lastBlackoutTime = System.currentTimeMillis();
        if (System.currentTimeMillis() - lastTeleportTime < CORRELATION_WINDOW_MS) {
            resetMask();
        }
    }

    private void triggerTeleport() {
        lastTeleportTime = System.currentTimeMillis();
        if (System.currentTimeMillis() - lastBlackoutTime < CORRELATION_WINDOW_MS) {
            resetMask();
        }
    }

    private void resetMask() {
        currentMaskType = ShamanMaskType.NONE;
        lastBlackoutTime = 0;
        lastTeleportTime = 0;
    }

    private void parseMask(StyledText title) {
        ShamanMaskType parsedMask = ShamanMaskType.NONE;

        for (ShamanMaskType type : ShamanMaskType.values()) {
            if (type.getParseStyledText() == null) continue;

            if (title.contains(type.getParseStyledText())) {
                parsedMask = type;
                break;
            }
        }

        currentMaskType = parsedMask;
    }

    public ShamanMaskType getCurrentMaskType() {
        return currentMaskType;
    }
}
