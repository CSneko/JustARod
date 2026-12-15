package org.cneko.justarod.body;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.ascaris.AscarisPoseState;
import org.cneko.justarod.block.ascaris.AscarisChymeBlock;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.PylorusBlock;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.AscarisVisualEventPayload;
import org.cneko.justarod.packet.BodyTravelPayload;
import org.cneko.justarod.scale.CuteScaleController;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Server-authoritative entry, return, reset and confinement for the body dimension. */
public final class BodyWorld {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath("justarod", "inside_body"));
    public static final int MOUTH = 0, VAGINA = 1, ANUS = 2, ANYWHERE = 3, GRAB_VAGINA = 4, URETHRA = 5;
    public static final int FLOOR_Y = 80;
    /** 病娇模式下阻拦自愿离开的执念阈值：需先安抚至低于此值，口腔/肛门出口才会重新松开。 */
    public static final int YANDERE_LOCK_OBSESSION = 50;

    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFF9AC2, 0.95f);
    private static final DustParticleOptions WHITE_DUST = new DustParticleOptions(0xFFF2F7, 0.85f);
    private static final DustParticleOptions YANDERE_DUST = new DustParticleOptions(0xC2184E, 1.0f);
    private static final DustParticleOptions WARM_PEACH = new DustParticleOptions(0xFFD8B0, 0.9f);
    private static final Map<UUID, PendingHostSync> PENDING_HOST_SYNCS = new ConcurrentHashMap<>();

    private static final class PendingHostSync {
        final BodyRegionData.Visit visit;
        final int obsession;
        final int hunger;
        int ttlTicks = 50;

        PendingHostSync(BodyRegionData.Visit visit, int obsession, int hunger) {
            this.visit = visit;
            this.obsession = obsession;
            this.hunger = hunger;
        }
    }

    private BodyWorld() { }

    public static void init() {
        BodyChunkPreparation.init();
        AscarisNeuralLinkController.init();
        PlayerWombPeekController.init();
        BodyEntrySequenceController.init();
        ServerPlayNetworking.registerGlobalReceiver(BodyTravelPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    if (payload.route() == BodyTravelPayload.EXIT) {
                        requestHotkeyExit(context.player());
                    } else if (payload.route() == GRAB_VAGINA) {
                        ServerPlayer host = context.player();
                        ServerPlayer target = context.server().getPlayerList().getPlayer(payload.target());
                        if (target != null) {
                            BodyEntrySequenceController.startGrabIn(host, target);
                        } else {
                            fail(host, "body.unavailable");
                        }
                    } else {
                        ServerPlayer visitor = context.player();
                        ServerPlayer host = context.server().getPlayerList().getPlayer(payload.target());
                        if (host != null) {
                            if (payload.route() == VAGINA) {
                                BodyEntrySequenceController.startCrawlIn(visitor, host);
                            } else {
                                requestEnter(visitor, host, payload.route(), entered -> {});
                            }
                        } else if (visitor.level() instanceof ServerLevel sl) {
                            Entity target = sl.getEntity(payload.target());
                            if (target instanceof AscarisEntity ascaris) {
                                requestEnterAscaris(visitor, ascaris, payload.route(), false);
                            } else {
                                fail(visitor, "body.unavailable");
                            }
                        } else {
                            fail(visitor, "body.unavailable");
                        }
                    }
                }));
        ServerTickEvents.END_SERVER_TICK.register(BodyWorld::tick);
    }

    /** 按下 J 快捷键尝试离开体内：在粉白蛔虫娘体内的生存/冒险模式禁用快捷键，引导从口腔/肛门离开！ */
    public static boolean requestHotkeyExit(ServerPlayer visitor) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData.Visit visit = BodyRegionData.get(server).visit(visitor.getUUID());
        if (visit != null && visit.isAscaris() && !visitor.isCreative() && !visitor.isSpectator()) {
            if (visitor.level() instanceof ServerLevel bodyLevel) {
                bodyLevel.playSound(null, visitor.blockPosition(),
                        SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 0.45f, 0.95f);
            }
            AscarisBodyInteractions.silenceZoneHudPublic(visitor, 65);
            visitor.sendOverlayMessage(Component.literal(
                    "§d生存模式下不能按 [J] 直接退出哦~ 请前往前端口腔三唇或尾端肛门空手右键滑出！"));
            return false;
        }
        if (visit != null && !visit.isAscaris() && !visitor.isCreative() && !visitor.isSpectator()
                && visitor.level().dimension().equals(DIMENSION)
                && PlayerBodyReproductive.isInReproductiveRegion(visit.slot(), visitor.getX(), visitor.getZ())
                && (PlayerBodyUterusTick.isClenching(visit.slot())
                || PlayerBodyUterusTick.getLocalStretchPercent(visit.slot(), visitor.getZ()) < 35)) {
            visitor.sendSystemMessage(Component.literal(
                    "§d§o「唔……软壁正紧紧夹着你呢♡」§7（生存模式下无法直接瞬移退出：请先撑开周围软壁、唤起湿润后前往出口括约肌顶开滑出，或等宿主输入 §e/body birth §7把你生出来！）"));
            return false;
        }
        return exit(visitor);
    }

    /** Called at the end of ServerPlayer.die, which does not invoke LivingEntity.die in 26.1.2. */
    public static void onPlayerDeath(ServerPlayer player) {
        AscarisNeuralLinkController.onPlayerDeath(player);
        PlayerWombPeekController.onPlayerDeath(player);
        BodyEntrySequenceController.cancelForPlayer(((ServerLevel) player.level()).getServer(), player.getUUID());
        CuteScaleController.clearNewbornScale(player);
        CuteScaleController.clearSequenceScale(player);
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        if (JRConfig.isInsideBodyEnabled() && data.currentRegion(player.getUUID()) != null) {
            org.cneko.justarod.ascaris.BodyAscarisBridge.despawnForHost(server, player.getUUID());
            reset(server, player.getUUID());
        }
        data.removeVisit(player.getUUID());
        AscarisBodyInteractions.clearPlayerState(player.getUUID());
        PlayerBodyUterusTick.clearVisitor(player.getUUID(), server.getLevel(DIMENSION));
        PlayerBodyLungsTick.clearVisitor(player.getUUID());
        PlayerBodyBladderTick.clearVisitor(player.getUUID());
        ServerPlayNetworking.send(player, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BODY_WARMTH, player.getId(), 0, 0));
        AscarisPhysiologyEngine.clearClientPhysiology(player);
    }

    /** Called when an Ascaris-chan dies: retires her body region and ejects all online visitors safely. */
    public static void onAscarisDeath(AscarisEntity ascaris) {
        if (ascaris == null || ascaris.getBodyHostUuid() != null || !(ascaris.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        UUID ownerUuid = ascaris.getBodyRegionOwnerUuid();
        BodyRegionData data = BodyRegionData.get(server);
        if (JRConfig.isInsideBodyEnabled() && data.currentRegion(ownerUuid) != null) {
            reset(server, ownerUuid);
        } else {
            exitVisitorsOfHost(server, ownerUuid, ascaris, "body.ascaris.host_gone");
        }
    }

    /** 是否有在线存活访客正待在该粉白蛔虫娘的体内世界（含神经视窗连接期间） */
    public static boolean hasVisitorsOfAscaris(AscarisEntity ascaris) {
        if (ascaris == null || !(ascaris.level() instanceof ServerLevel level)) return false;
        MinecraftServer server = level.getServer();
        UUID ownerUuid = ascaris.getBodyRegionOwnerUuid();
        BodyRegionData data = BodyRegionData.get(server);
        for (var entry : data.visits().entrySet()) {
            BodyRegionData.Visit visit = entry.getValue();
            if (!visit.isAscaris() || !visit.host().equals(ownerUuid)) continue;
            ServerPlayer visitor = server.getPlayerList().getPlayer(entry.getKey());
            if (visitor != null && visitor.isAlive()) {
                return true;
            }
        }
        return false;
    }

    /** Called when an Ascaris-chan is permanently discarded (not chunk-unloaded): ejects online visitors without wiping region. */
    public static void onAscarisRemoved(AscarisEntity ascaris) {
        if (ascaris == null || !(ascaris.level() instanceof ServerLevel level)) return;
        exitVisitorsOfHost(level.getServer(), ascaris.getBodyRegionOwnerUuid(), ascaris, "body.ascaris.host_gone");
    }

    /** Ejects visitors when Ascaris-chan enters a player host's body (prevents nested vanish). */
    public static void exitVisitorsOfAscaris(AscarisEntity ascaris, @Nullable String reasonKey) {
        if (ascaris == null || !(ascaris.level() instanceof ServerLevel level)) return;
        exitVisitorsOfHost(level.getServer(), ascaris.getBodyRegionOwnerUuid(), ascaris, reasonKey);
    }

    /** Someone outside fed Ascaris-chan a sweet treat (default flavor). */
    public static void onAscarisFedSweet(AscarisEntity ascaris) {
        onAscarisFedSweet(ascaris, ItemStack.EMPTY);
    }

    /** Someone outside fed Ascaris-chan a specific sweet treat -> replenish matching flavor chyme, gently self-heal walls & share sweetness! */
    public static void onAscarisFedSweet(AscarisEntity ascaris, ItemStack treat) {
        if (ascaris == null || !(ascaris.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        UUID ownerUuid = ascaris.getBodyRegionOwnerUuid();
        Long slot = data.currentRegion(ownerUuid);
        ServerLevel bodyDim = server.getLevel(DIMENSION);
        int flavor = AscarisChymeBlock.flavorForItem(treat);
        int healedBlocks = 0;
        if (slot != null && data.isInitialized(slot) && bodyDim != null) {
            AscarisBodyInteractions.replenishSweetChyme(bodyDim, slot, flavor);
            AscarisPhysiologyEngine.onFoodSwallowed(bodyDim, slot, ascaris, flavor);
            healedBlocks = AscarisAnatomyBuilder.healDamagedAnatomy(bodyDim, slot, 24);
            AscarisPhysiologyEngine.syncBreachesAfterHeal(bodyDim, slot);
        }
        String flavorText = AscarisChymeBlock.flavorLabel(flavor);
        for (var entry : data.visits().entrySet()) {
            BodyRegionData.Visit visit = entry.getValue();
            if (!visit.isAscaris() || !visit.host().equals(ownerUuid)) continue;
            // 同步外侧喂食后的最新执念与饱食度
            data.putVisit(entry.getKey(), visit.withHostStats(ascaris.getObsession(), ascaris.getHunger()));
            ServerPlayer visitor = server.getPlayerList().getPlayer(entry.getKey());
            if (visitor == null || !visitor.isAlive() || !visitor.level().dimension().equals(DIMENSION)) continue;
            visitor.getFoodData().eat(4, 0.35f);
            visitor.heal(2.0f);
            ServerLevel bodyLevel = (ServerLevel) visitor.level();
            bodyLevel.sendParticles(ParticleTypes.HEART, visitor.getX(), visitor.getY() + 1.2, visitor.getZ(), 5, 0.35, 0.25, 0.35, 0.02);
            bodyLevel.playSound(null, visitor.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 0.45f, 1.15f);
            String healHint = healedBlocks > 0 ? "（破损组织也随之悄悄愈合了一点~）" : "";
            visitor.sendOverlayMessage(Component.literal(
                    "§d外面给粉白蛔虫娘喂了甜食，肠道涌出了「" + flavorText + "」食糜~" + healHint + "♡"));
        }
    }

    /** Reverse deworming comedy: feeding pagoda candy / albendazole to Ascaris-chan expels visitors inside her! */
    public static int expelVisitorsFromAscaris(AscarisEntity ascaris, @Nullable net.minecraft.world.entity.player.Player medic, boolean harsh) {
        if (ascaris == null || !(ascaris.level() instanceof ServerLevel level)) return 0;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        UUID ownerUuid = ascaris.getBodyRegionOwnerUuid();
        Long drugSlot = data.currentRegion(ownerUuid);
        ServerLevel bodyDim = server.getLevel(DIMENSION);
        if (drugSlot != null && bodyDim != null) {
            AscarisPhysiologyEngine.administerInternalDrug(bodyDim, drugSlot, ascaris,
                    harsh ? AscarisPhysiologyState.DRUG_ALBENDAZOLE : AscarisPhysiologyState.DRUG_PIPERAZINE,
                    harsh ? 1200 : 900);
        }
        int expelled = 0;
        for (var entry : data.visits().entrySet()) {
            BodyRegionData.Visit visit = entry.getValue();
            if (!visit.isAscaris() || !visit.host().equals(ownerUuid)) continue;
            ServerPlayer visitor = server.getPlayerList().getPlayer(entry.getKey());
            if (visitor == null || !visitor.isAlive()) continue;
            if (forceExit(visitor, ascaris, null, true, harsh)) {
                expelled++;
                String drugName = harsh ? "阿苯达唑" : "宝塔糖";
                visitor.sendSystemMessage(Component.literal(
                        "§d§l有人给粉白蛔虫娘喂了" + drugName + "，你像一条小蛔虫一样被软绵绵地排了出来！"));
                if (medic != null && medic != visitor) {
                    medic.sendSystemMessage(Component.literal(
                            "§d你给粉白蛔虫娘喂下" + drugName + "后，居然把 §f" + visitor.getName().getString() + " §d从她肚子里排了出来！？"));
                }
            }
        }
        return expelled;
    }

    public static boolean enter(ServerPlayer visitor, ServerPlayer host, int route) {
        return enterPlayer(visitor, host, route, null) == EntryStatus.ENTERED;
    }

    static void requestEnter(ServerPlayer visitor, ServerPlayer host, int route, Consumer<Boolean> completion) {
        EntryStatus status = enterPlayer(visitor, host, route, completion);
        if (status != EntryStatus.PREPARING) completion.accept(status == EntryStatus.ENTERED);
    }

    private enum EntryStatus { FAILED, PREPARING, ENTERED }

    private static EntryStatus entryFailed(ServerPlayer visitor, String message) {
        fail(visitor, message);
        return EntryStatus.FAILED;
    }

    private static EntryStatus enterPlayer(ServerPlayer visitor, ServerPlayer host, int route, Consumer<Boolean> completion) {
        if (completion != null && BodyChunkPreparation.isQueued(visitor)) return EntryStatus.FAILED;
        if (!JRConfig.isInsideBodyEnabled()) return entryFailed(visitor, "body.disabled");
        if (host == null || host == visitor || !host.isAlive() || !visitor.isAlive()
                || visitor.level() != host.level() || visitor.level().dimension().equals(DIMENSION)
                || visitor.distanceToSqr(host) > 25 || visitor.isPassenger()) {
            return entryFailed(visitor, "body.unavailable");
        }
        if (route < MOUTH || route > URETHRA || route == GRAB_VAGINA) return EntryStatus.FAILED;
        Pregnant hostPregnant = (Pregnant) (Object) host;
        if (route == VAGINA) {
            if (!hostPregnant.isFemale()) return entryFailed(visitor, "body.unavailable");
            if (hostPregnant.isImperforateHymen()) return entryFailed(visitor, "body.player.imperforate_hymen");
        }
        if (route == ANYWHERE && !visitor.getMainHandItem().is(JRItems.Companion.getBODY_INFILTRATOR())
                && !visitor.getOffhandItem().is(JRItems.Companion.getBODY_INFILTRATOR())) {
            return entryFailed(visitor, "body.item_required");
        }
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return entryFailed(visitor, "body.unavailable");
        BodyRegionData data = BodyRegionData.get(server);
        if (data.visit(visitor.getUUID()) != null) return entryFailed(visitor, "body.unavailable");
        long slot;
        try {
            slot = data.regionFor(host.getUUID());
        } catch (IllegalStateException e) {
            return entryFailed(visitor, "body.full");
        }
        if (completion != null && BodyChunkPreparation.defer(body, playerBuildChunks(data, slot, route), visitor,
                () -> requestEnter(visitor, host, route, completion), () -> completion.accept(false))) {
            return EntryStatus.PREPARING;
        }
        preparePlayerRegion(body, data, slot);
        var layout = data.playerLayout(slot);
        boolean vertical = layout.vertical();
        if (data.hasPlayerAnatomy(slot) && !data.hasPlayerIntestines(slot)) {
            if (PlayerBodyIntestines.build(body, slot, layout)) {
                data.markPlayerIntestines(slot);
            } else {
                visitor.sendSystemMessage(Component.translatable("body.player.intestine_obstructed"));
            }
        }
        if (vertical && data.hasPlayerIntestines(slot)) PlayerBodyPylorus.install(body, slot, layout);
        if (vertical && !data.hasPlayerLungs(slot)) {
            if (PlayerBodyLungs.build(body, slot)) {
                data.markPlayerLungs(slot);
            } else {
                visitor.sendSystemMessage(Component.translatable("body.player.lungs_obstructed"));
            }
        }
        if (route == VAGINA && !data.hasPlayerReproductive(slot)) {
            if (PlayerBodyReproductive.build(body, slot, hostPregnant)) {
                data.markPlayerReproductive(slot);
            } else {
                visitor.sendSystemMessage(Component.translatable("body.player.reproductive_obstructed"));
            }
        } else if (route == VAGINA && data.hasPlayerReproductive(slot)) {
            PlayerBodyReproductive.ensureElasticAnatomyUpgraded(body, slot, hostPregnant);
            PlayerBodyReproductive.syncDynamicAnatomy(body, slot, hostPregnant);
        }
        if (route == URETHRA && !data.hasPlayerBladder(slot)) {
            if (PlayerBodyBladder.build(body, slot, hostPregnant)) {
                data.markPlayerBladder(slot);
            } else {
                visitor.sendSystemMessage(Component.translatable("body.player.bladder_obstructed"));
            }
        } else if (route == URETHRA && data.hasPlayerBladder(slot) && !PlayerBodyBladderTick.isVoiding(slot)) {
            PlayerBodyBladder.ensureAirtightUpgraded(body, slot, hostPregnant);
            int fill = PlayerBodyBladderTick.fillPercentFromHost(hostPregnant);
            PlayerBodyBladder.syncBladderFluidLevel(body, slot, PlayerBodyBladderTick.fluidLayersForFill(fill), false, false);
        }
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        BodyRegionData.Visit visit = new BodyRegionData.Visit(host.getUUID(), slot,
                visitor.level().dimension().identifier().toString(), visitor.getX(), visitor.getY(),
                visitor.getZ(), visitor.getYRot(), visitor.getXRot());
        data.putVisit(visitor.getUUID(), visit);
        server.overworld().getDataStorage().saveAndJoin();
        boolean enterMouth = route == MOUTH && data.hasPlayerAnatomy(slot);
        boolean enterRectum = route == ANUS && data.hasPlayerIntestines(slot);
        boolean enterVagina = route == VAGINA && data.hasPlayerReproductive(slot);
        boolean enterUrethra = route == URETHRA && data.hasPlayerBladder(slot);
        int dx = switch (route) {
            case MOUTH -> enterMouth ? PlayerBodyAnatomy.MOUTH_ENTRY_X : -18;
            case ANUS -> enterRectum ? PlayerBodyIntestines.RECTUM_X : vertical ? PlayerBodyAnatomy.STOMACH_ENTRY_X : 18;
            case VAGINA -> enterVagina ? PlayerBodyReproductive.ENTRY_X : vertical ? PlayerBodyAnatomy.STOMACH_ENTRY_X : 0;
            case URETHRA -> enterUrethra ? PlayerBodyBladder.BASE_X : vertical ? PlayerBodyAnatomy.STOMACH_ENTRY_X : 0;
            default -> vertical ? PlayerBodyAnatomy.STOMACH_ENTRY_X : 0;
        };
        int dz = enterVagina ? PlayerBodyReproductive.ENTRY_Z
                : enterUrethra ? PlayerBodyBladder.ENTRY_Z
                : enterRectum ? PlayerBodyIntestines.rectum(layout).z0()
                : !vertical && route == ANYWHERE ? 18 : 0;
        int y = FLOOR_Y + 1;
        if (vertical && !enterRectum && !enterVagina && !enterUrethra) {
            y = enterMouth ? PlayerBodyAnatomy.MOUTH_FLOOR_Y + 1 : PlayerBodyAnatomy.STOMACH_ENTRY_Y;
        }
        float yaw = (enterVagina || enterUrethra) ? 0f : enterMouth ? -90 : enterRectum ? 180 : visitor.getYRot();
        float pitch = (enterVagina || enterUrethra || enterMouth || enterRectum) ? 0 : visitor.getXRot();
        boolean moved = visitor.teleportTo(body, cx + dx + 0.5, y, cz + dz + 0.5,
                Set.of(), yaw, pitch, false);
        if (!moved) {
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();
            return entryFailed(visitor, "body.unavailable");
        }
        CuteScaleController.refreshBodyScale(visitor);
        visitor.sendSystemMessage(Component.translatable("body.entered", host.getName()));
        if (enterMouth) visitor.sendSystemMessage(Component.translatable(
                vertical ? "body.player.vertical_mouth_guide" : "body.player.mouth_guide"));
        if (enterMouth && data.hasPlayerLungs(slot)) {
            visitor.sendSystemMessage(Component.translatable("body.player.lungs_guide"));
        }
        if (enterMouth && data.hasPlayerIntestines(slot)) {
            String guide = switch (layout) {
                case EXPANDED -> "body.player.expanded_digestive_guide";
                case VERTICAL -> "body.player.pylorus_guide";
                case FLAT -> "body.player.intestine_guide";
            };
            visitor.sendSystemMessage(Component.translatable(guide));
        }
        if (enterRectum) visitor.sendSystemMessage(Component.translatable("body.player.rectal_guide"));
        if (enterVagina) {
            visitor.sendSystemMessage(Component.translatable(hostPregnant.hasUterus()
                    ? "body.player.vagina_guide" : "body.player.vagina_no_uterus_guide"));
            body.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.7f, 1.0f);
            body.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(), 14, 0.4, 0.35, 0.4, 0.02);
            host.sendOverlayMessage(Component.literal(
                    "§d一阵温润滑入了你的产道……§f" + visitor.getName().getString() + " §d钻进你温暖的体内啦♡"));
        }
        if (enterUrethra) {
            visitor.sendSystemMessage(Component.translatable("body.player.urethra_guide"));
            body.playSound(null, visitor.blockPosition(), JRSounds.BODY_BLADDER_DRIP, SoundSource.AMBIENT, 0.7f, 1.0f);
            body.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(), 12, 0.35, 0.3, 0.35, 0.02);
            host.sendOverlayMessage(Component.literal(
                    "§e一阵酥麻滑进了你的尿道……§f" + visitor.getName().getString() + " §e正顺着尿道前往你的膀胱！"));
        }
        Vec3 residentPosition = vertical
                ? new Vec3(cx + PlayerBodyAnatomy.STOMACH_ENTRY_X + 0.5, PlayerBodyAnatomy.STOMACH_ENTRY_Y, cz + 1.5)
                : new Vec3(cx + 10.5, FLOOR_Y + 1, cz + 0.5);
        org.cneko.justarod.ascaris.BodyAscarisBridge.onVisitorEntered(body, slot, host, visitor, residentPosition);
        org.cneko.justarod.maggot.BodyMaggotBridge.onVisitorEntered(body, slot, host, visitor, residentPosition);
        return EntryStatus.ENTERED;
    }

    private static Set<ChunkPos> playerBuildChunks(BodyRegionData data, long slot, int route) {
        var chunks = new LinkedHashSet<ChunkPos>();
        boolean firstBuild = !data.isInitialized(slot);
        if (firstBuild) {
            BodyChunkPreparation.addArea(chunks, slot, -68, -16, 0, 15);
        }
        if (firstBuild || (data.hasPlayerAnatomy(slot) && !data.hasPlayerIntestines(slot))) {
            BodyChunkPreparation.addArea(chunks, slot, -80, -128, 31, 15);
        }
        if (firstBuild || (data.playerLayout(slot).vertical() && !data.hasPlayerLungs(slot))) {
            BodyChunkPreparation.addArea(chunks, slot, PlayerBodyLungs.REGION_MIN_X, 0,
                    PlayerBodyLungs.REGION_MAX_X, PlayerBodyLungs.REGION_MAX_Z);
        }
        if (route == VAGINA) {
            BodyChunkPreparation.addArea(chunks, slot, -38, PlayerBodyReproductive.REGION_MIN_Z, 38, 104);
        } else if (route == URETHRA) {
            BodyChunkPreparation.addArea(chunks, slot, PlayerBodyBladder.REGION_MIN_X, PlayerBodyBladder.REGION_MIN_Z,
                    PlayerBodyBladder.REGION_MAX_X, PlayerBodyBladder.REGION_MAX_Z);
        }
        return chunks;
    }

    public static boolean useRectalExit(ServerPlayer visitor, BlockPos valve) {
        if (!visitor.level().dimension().equals(DIMENSION)) return false;
        BodyRegionData data = BodyRegionData.get(((ServerLevel) visitor.level()).getServer());
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerIntestines(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        BlockPos exit = new BlockPos(BodyRegionData.centerX(visit.slot()) + PlayerBodyIntestines.RECTUM_X,
                FLOOR_Y, BodyRegionData.centerZ(visit.slot()) + PlayerBodyIntestines.rectum(data.playerLayout(visit.slot())).z1());
        return exit.equals(valve) && exit.distToCenterSqr(visitor.position()) <= 25 && exit(visitor);
    }

    /** 访客空手右键阴道前庭出口括约肌，温柔滑出到宿主体外。 */
    public static boolean useVaginalExit(ServerPlayer visitor, BlockPos valve) {
        if (!visitor.level().dimension().equals(DIMENSION)) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        BlockPos exitPos = PlayerBodyReproductive.valvePos(visit.slot());
        if (!exitPos.equals(valve) || exitPos.distToCenterSqr(visitor.position()) > 25) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (!PlayerBodyUterusTick.tryStruggleVaginalExit(visitor, host, visit.slot())) return true;
        return completeRebirthExit(visitor, host, false);
    }

    /** 访客右键子宫颈：扩张宫颈或触发规律宫缩「再分娩」。 */
    public static boolean interactCervix(ServerPlayer visitor, BlockPos pos) {
        return interactCervix(visitor, pos, ItemStack.EMPTY);
    }

    public static boolean interactCervix(ServerPlayer visitor, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactCervix(visitor, host, visit.slot(), pos, tool);
    }

    /** 访客右键子宫内膜：普通右键温柔按摩驱宫寒，潜行右键依偎回血。 */
    public static boolean interactEndometrium(ServerPlayer visitor, BlockPos pos) {
        return interactEndometrium(visitor, pos, ItemStack.EMPTY);
    }

    public static boolean interactEndometrium(ServerPlayer visitor, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactEndometrium(visitor, host, visit.slot(), pos, tool);
    }

    /** 访客右键敏感区（G 点 / A 点 / 子宫底神经丛）。 */
    public static boolean interactSensitiveSpot(ServerPlayer visitor, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactSensitiveSpot(visitor, host, visit.slot(), pos, tool);
    }

    /** 访客右键前庭大腺 / 尿道旁腺：立即激发大量分泌液。 */
    public static boolean interactSecretionGland(ServerPlayer visitor, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactSecretionGland(visitor, host, visit.slot(), pos, tool);
    }

    /** 访客右键轻抚阴道皱襞黏膜。 */
    public static boolean interactVaginalWall(ServerPlayer visitor, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactVaginalWall(visitor, host, visit.slot(), pos, tool);
    }

    /** 访客右键撑开/轻抚弹性可形变软壁。 */
    public static boolean interactElasticWall(ServerPlayer visitor, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactElasticWall(visitor, host, visit.slot(), pos, tool);
    }

    /** 访客右键卵巢视窗探查卵泡或触发排卵释放。 */
    public static boolean interactOvary(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyUterusTick.interactOvary(visitor, host, visit.slot(), pos);
    }

    /** 宿主主动使用 /body birth 触发规律宫缩，温柔「再分娩」当前在自己生殖道内的所有访客。 */
    public static int triggerHostBirth(ServerPlayer host) {
        if (!JRConfig.isInsideBodyEnabled()) return 0;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return 0;
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (slot == null || !data.hasPlayerReproductive(slot)) return 0;
        int started = 0;
        for (ServerPlayer visitor : body.players()) {
            BodyRegionData.Visit visit = data.visit(visitor.getUUID());
            if (visitor.isAlive() && visit != null && !visit.isAscaris()
                    && visit.slot() == slot && host.getUUID().equals(visit.host())
                    && PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) {
                if (PlayerBodyUterusTick.startRebirthContraction(body, slot, visitor, host, false)) {
                    started++;
                }
            }
        }
        return started;
    }

    /** 宿主自然分娩（Pregnant.makeBaby）时联动触发：待在子宫里的访客也会被宫缩波一起顺产送出！ */
    public static void onHostChildbirth(ServerPlayer host) {
        if (!JRConfig.isInsideBodyEnabled()) return;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return;
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (slot == null || !data.hasPlayerReproductive(slot)) return;
        for (ServerPlayer visitor : body.players()) {
            BodyRegionData.Visit visit = data.visit(visitor.getUUID());
            if (visitor.isAlive() && visit != null && !visit.isAscaris()
                    && visit.slot() == slot && host.getUUID().equals(visit.host())
                    && PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) {
                PlayerBodyUterusTick.startRebirthContraction(body, slot, visitor, host, true);
            }
        }
    }

    /** 宿主使用 /body pat 隔肚抚摸子宫内的访客。 */
    public static int patHostBelly(ServerPlayer host) {
        if (!JRConfig.isInsideBodyEnabled()) return 0;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return 0;
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (slot == null || !data.hasPlayerReproductive(slot)) return 0;
        java.util.List<ServerPlayer> visitors = new java.util.ArrayList<>();
        for (ServerPlayer v : body.players()) {
            BodyRegionData.Visit visit = data.visit(v.getUUID());
            if (v.isAlive() && visit != null && !visit.isAscaris()
                    && visit.slot() == slot && host.getUUID().equals(visit.host())
                    && PlayerBodyReproductive.isInReproductiveRegion(slot, v.getX(), v.getZ())) {
                visitors.add(v);
            }
        }
        return PlayerBodyUterusTick.patHostBelly(body, slot, host, visitors);
    }

    /** 宿主切换 /body hold 温柔挽留模式。 */
    public static boolean toggleHostHold(ServerPlayer host) {
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        long slot = data.regionFor(host.getUUID());
        ServerLevel body = server.getLevel(DIMENSION);
        boolean enabled = PlayerBodyUterusTick.toggleHoldMode(body, slot, host);
        host.sendSystemMessage(Component.literal(enabled
                ? "§d§l[挽留模式已开启♡] §f产道将轻柔吸吮留住访客并锁住快捷退出（对方仍可通过冲上巅峰或挣扎脱出，你也可随时 /body birth 放人）。"
                : "§a[挽留模式已关闭] §f通道已恢复自由进出~"));
        if (body != null && data.hasPlayerReproductive(slot)) {
            for (ServerPlayer v : body.players()) {
                BodyRegionData.Visit visit = data.visit(v.getUUID());
                if (v.isAlive() && visit != null && !visit.isAscaris() && visit.slot() == slot
                        && PlayerBodyReproductive.isInReproductiveRegion(slot, v.getX(), v.getZ())) {
                    v.sendSystemMessage(Component.literal(enabled
                            ? "§d§o你感觉四周温暖的产道突然收紧并轻轻把你往深处卷……" + host.getName().getString() + " 开启了「挽留模式」♡"
                            : "§a" + host.getName().getString() + " 放松了挽留，产道重新变得温顺通畅~"));
                }
            }
        }
        return enabled;
    }

    /** 宿主查看 /body belly 当前胎内访客与回胎状态。 */
    public static int inspectHostBelly(ServerPlayer host) {
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (body == null || slot == null || !data.hasPlayerReproductive(slot)) {
            host.sendSystemMessage(Component.literal("§7目前没有访客停留在你的生殖道或子宫内。"));
            return 0;
        }
        int count = 0;
        for (ServerPlayer v : body.players()) {
            BodyRegionData.Visit visit = data.visit(v.getUUID());
            if (v.isAlive() && visit != null && !visit.isAscaris() && visit.slot() == slot
                    && host.getUUID().equals(visit.host())
                    && PlayerBodyReproductive.isInReproductiveRegion(slot, v.getX(), v.getZ())) {
                count++;
                var zone = PlayerBodyReproductive.zoneAt(slot, v.getX(), v.getZ());
                int reg = PlayerBodyUterusTick.getRegressionPercent(v.getUUID());
                String stage = reg >= 80 ? "深度回胎" : reg >= 35 ? "羊膜包裹" : "初入探索";
                host.sendSystemMessage(Component.literal(
                        "§d[胎内状态] §f" + v.getName().getString() + " §7位于 §d" + zone.label
                                + " §7| 回胎 §6" + stage + "(" + reg + "%) §7| 敏感 §d"
                                + PlayerBodyUterusTick.getArousal(slot) + "% §7| 湿润 §b"
                                + PlayerBodyUterusTick.getMoisture(slot) + "%"
                                + (PlayerBodyUterusTick.isHoldMode(slot) ? " §c[挽留中]" : "")));
            }
        }
        if (count == 0) {
            host.sendSystemMessage(Component.literal("§7目前没有访客停留在你的生殖道或子宫内。"));
        }
        return count;
    }

    /** 访客在子宫内使用 /body bless 给外界宿主传送守护生命与吸收护盾。 */
    public static boolean blessHostFromWomb(ServerPlayer visitor) {
        if (!visitor.level().dimension().equals(DIMENSION)) {
            visitor.sendOverlayMessage(Component.literal("§7需要在子宫内才能发动「腹中守护」~"));
            return false;
        }
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())) {
            visitor.sendOverlayMessage(Component.literal("§7需要在玩家宿主的子宫内才能发动「腹中守护」~"));
            return false;
        }
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null || !host.isAlive()) return false;
        return PlayerBodyUterusTick.blessHostFromWomb(visitor, host, visit.slot());
    }

    /** 洪峰体液将访客顺着产道直接冲出宿主体外（大水花 + 暖腹余温 + 回胎新生奖励）。 */
    static boolean completeFluidFlushExit(ServerPlayer visitor, @Nullable ServerPlayer host) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        if (PlayerWombPeekController.isPeeking(visitor.getUUID())) {
            PlayerWombPeekController.endPeek(visitor, false);
        }
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null && !visitor.level().dimension().equals(DIMENSION)) return false;

        int regressionStage = PlayerBodyUterusTick.getRegressionStage(visitor.getUUID());
        AscarisBodyInteractions.clearPlayerState(visitor.getUUID());
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), server.getLevel(DIMENSION));
        PlayerBodyLungsTick.clearVisitor(visitor.getUUID());
        PlayerBodyBladderTick.clearVisitor(visitor.getUUID());

        ServerLevel destination = null;
        double x = 0, y = 0, z = 0;
        float yaw = visitor.getYRot();
        Vec3 splashPush = Vec3.ZERO;

        if (host != null && host.isAlive() && host.level() instanceof ServerLevel hostLevel
                && !hostLevel.dimension().equals(DIMENSION)) {
            Vec3 exitPos = findExitBesideHost(hostLevel, host, 1.15);
            destination = hostLevel;
            x = exitPos.x; y = exitPos.y; z = exitPos.z;
            yaw = host.getYRot() + 180f;
            Vec3 delta = new Vec3(x - host.getX(), 0, z - host.getZ());
            if (delta.lengthSqr() > 0.04) {
                splashPush = delta.normalize().scale(0.28).add(0, 0.14, 0);
            }
        }
        if (destination == null) {
            return forceExit(visitor, null, "body.exited", false, false);
        }

        boolean moved = visitor.teleportTo(destination, x, y, z, Set.of(), yaw, 0f, false);
        if (moved) {
            if (splashPush.lengthSqr() > 0) {
                visitor.setDeltaMovement(splashPush);
                visitor.hurtMarked = true;
            }
            CuteScaleController.refreshBodyScale(visitor);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
            AscarisPhysiologyEngine.clearClientPhysiology(visitor);
            if (visit != null) {
                ServerLevel body = server.getLevel(DIMENSION);
                if (body != null && !visit.isAscaris()) {
                    org.cneko.justarod.ascaris.BodyAscarisBridge.onVisitorExited(body, visit.slot(), visitor, destination);
                }
            }
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();

            visitor.addEffect(new MobEffectInstance(
                    JREffects.Companion.getWARM_BELLY_EFFECT(), 3600, 0, false, true, true));
            PlayerBodyUterusTick.applyNewbornRebirthRewards(visitor, destination, regressionStage);

            destination.playSound(null, visitor.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.9f, 1.08f);
            destination.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.PLAYERS, 0.75f, 1.1f);
            destination.sendParticles(ParticleTypes.SPLASH, visitor.getX(), visitor.getY() + 0.6, visitor.getZ(),
                    34, 0.65, 0.45, 0.65, 0.12);
            destination.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.7, visitor.getZ(),
                    18, 0.5, 0.4, 0.5, 0.04);
            destination.sendParticles(ParticleTypes.HEART, visitor.getX(), visitor.getY() + 1.0, visitor.getZ(),
                    6, 0.4, 0.3, 0.4, 0.02);

            visitor.sendSystemMessage(Component.literal(
                    "§b§l[潮涌冲出♡] §f汹涌的温热体液哗啦一声把你顺着产道直接冲到了 §f"
                            + host.getName().getString() + " §f面前，浑身湿漉漉暖烘烘的~♡"));
            host.sendSystemMessage(Component.literal(
                    "§b§l[潮涌流出♡] §f一阵温热奔涌而出，把里面的 §f"
                            + visitor.getName().getString() + " §f顺着水花一起冲了出来！？♡"));
        }
        return moved;
    }

    /** 完成从阴道产道滑出 / 规律宫缩再分娩：将访客温柔送回宿主面前并赋予「暖腹余温」与回胎新生蜕变。 */
    static boolean completeRebirthExit(ServerPlayer visitor, @Nullable ServerPlayer host, boolean fromNaturalBirth) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        if (PlayerWombPeekController.isPeeking(visitor.getUUID())) {
            PlayerWombPeekController.endPeek(visitor, false);
        }
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null && !visitor.level().dimension().equals(DIMENSION)) return false;

        int regressionStage = PlayerBodyUterusTick.getRegressionStage(visitor.getUUID());
        AscarisBodyInteractions.clearPlayerState(visitor.getUUID());
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), server.getLevel(DIMENSION));
        PlayerBodyLungsTick.clearVisitor(visitor.getUUID());
        PlayerBodyBladderTick.clearVisitor(visitor.getUUID());

        ServerLevel destination = null;
        double x = 0, y = 0, z = 0;
        float yaw = visitor.getYRot(), pitch = 0f;

        if (host != null && host.isAlive() && host.level() instanceof ServerLevel hostLevel
                && !hostLevel.dimension().equals(DIMENSION)) {
            Vec3 exitPos = findExitBesideHost(hostLevel, host, 0.95);
            destination = hostLevel;
            x = exitPos.x; y = exitPos.y; z = exitPos.z;
            yaw = host.getYRot() + 180f;
        }

        if (destination == null) {
            return forceExit(visitor, null, "body.exited", false, false);
        }

        boolean moved = visitor.teleportTo(destination, x, y, z, Set.of(), yaw, pitch, false);
        if (moved) {
            CuteScaleController.refreshBodyScale(visitor);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
            AscarisPhysiologyEngine.clearClientPhysiology(visitor);
            if (visit != null) {
                ServerLevel body = server.getLevel(DIMENSION);
                if (body != null && !visit.isAscaris()) {
                    org.cneko.justarod.ascaris.BodyAscarisBridge.onVisitorExited(body, visit.slot(), visitor, destination);
                }
            }
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();

            visitor.addEffect(new MobEffectInstance(
                    JREffects.Companion.getWARM_BELLY_EFFECT(), 3600, 0, false, true, true));
            PlayerBodyUterusTick.applyNewbornRebirthRewards(visitor, destination, regressionStage);
            destination.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.PLAYERS, 0.85f, 1.05f);
            destination.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.8, visitor.getZ(),
                    18, 0.45, 0.35, 0.45, 0.03);
            destination.sendParticles(ParticleTypes.HEART, visitor.getX(), visitor.getY() + 1.1, visitor.getZ(),
                    6, 0.4, 0.3, 0.4, 0.02);

            if (fromNaturalBirth) {
                visitor.sendSystemMessage(Component.literal(
                        "§d你随着 §f" + host.getName().getString() + " §d的分娩宫缩一起暖融融地重新诞生到了外界，获得了「暖腹余温」~♡"));
                host.sendSystemMessage(Component.literal(
                        "§d分娩时居然连躲在子宫里的 §f" + visitor.getName().getString() + " §d也一起顺产滑出来啦！？♡"));
            } else {
                visitor.sendSystemMessage(Component.literal(
                        "§d你从 §f" + host.getName().getString() + " §d温暖的产道里轻柔滑了出来，身上还留着「暖腹余温」~♡"));
                host.sendSystemMessage(Component.literal(
                        "§d§f" + visitor.getName().getString() + " §d从你暖呼呼的产道里重新滑出来啦~♡"));
            }
        }
        return moved;
    }

    public static boolean inspectPylorus(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        BodyRegionData data = BodyRegionData.get(level.getServer());
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasVerticalPlayerAnatomy(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        if (!PlayerBodyPylorus.isOpening(visit.slot(), data.playerLayout(visit.slot()), pos)
                || pos.distToCenterSqr(visitor.position()) > 25) return false;
        var state = level.getBlockState(pos);
        if (!state.is(JRBlocks.BODY_PYLORUS)) return false;
        long wait = PlayerBodyPylorus.ticksUntilOpen(level.getGameTime(), visit.slot());
        Component message = state.getValue(PylorusBlock.OPEN) || wait == 0
                ? Component.translatable("body.player.pylorus_open")
                : Component.translatable("body.player.pylorus_closed", (wait + 19) / 20);
        visitor.sendSystemMessage(message);
        return true;
    }

    /** 访客右键会厌软骨阀：查看呼吸开放 / 吞咽闭合状态。 */
    public static boolean inspectEpiglottis(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        BodyRegionData data = BodyRegionData.get(level.getServer());
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerLungs(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        return PlayerBodyLungsTick.inspectEpiglottis(visitor, visit.slot(), pos);
    }

    /** 访客右键喉部真声带：拨动声带发出共鸣音并传递喉间酥痒。 */
    public static boolean interactVocalCord(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerLungs(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyLungsTick.interactVocalCord(visitor, host, visit.slot(), pos);
    }

    /** 访客右键呼吸道纤毛上皮：促进黏液纤毛清除。 */
    public static boolean interactRespiratoryCilia(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerLungs(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyLungsTick.interactRespiratoryCilia(visitor, host, visit.slot(), pos);
    }

    /** 访客右键肺泡毛细血管网：促进 O₂/CO₂ 气体交换并帮外界宿主助氧解乏。 */
    public static boolean interactAlveolarCapillary(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerLungs(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyLungsTick.interactAlveolarCapillary(visitor, host, visit.slot(), pos);
    }

    /** 访客右键或重踏膈肌穹窿：触发打嗝反射。 */
    public static boolean interactDiaphragm(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerLungs(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyLungsTick.interactDiaphragm(visitor, host, visit.slot(), pos);
    }

    /** 宿主执行 /body cough 主动咳嗽：在呼吸道内掀起强力呼出气浪，位于口腔/喉部且未潜行的访客会被直接咳出来！ */
    public static int triggerHostCough(ServerPlayer host) {
        if (!JRConfig.isInsideBodyEnabled()) return 0;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return 0;
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (slot == null || !data.hasPlayerLungs(slot)) {
            if (host.level() instanceof ServerLevel hostLevel) {
                hostLevel.playSound(null, host.blockPosition(), JRSounds.BODY_LUNG_COUGH, SoundSource.PLAYERS, 0.85f, 1.0f);
            }
            return 0;
        }
        java.util.List<ServerPlayer> affected = new java.util.ArrayList<>();
        for (ServerPlayer v : body.players()) {
            BodyRegionData.Visit visit = data.visit(v.getUUID());
            if (v.isAlive() && visit != null && !visit.isAscaris()
                    && visit.slot() == slot && host.getUUID().equals(visit.host())) {
                double dx = v.getX() - BodyRegionData.centerX(slot);
                double dz = v.getZ() - BodyRegionData.centerZ(slot);
                boolean inAirwayOrMouth = PlayerBodyLungs.isInRespiratoryRegion(slot, v.getX(), v.getZ())
                        || (dx >= -68.5 && dx <= -52.0 && Math.abs(dz) <= 6.0);
                if (inAirwayOrMouth) {
                    affected.add(v);
                }
            }
        }
        return PlayerBodyLungsTick.triggerCoughReflex(body, slot, host, affected, true,
                "§e[宿主主动咳嗽！] §f" + host.getName().getString() + " §f用力咳了一声，猛烈的呼出气浪把你朝喉口方向吹退！（按住 Shift 可抓紧气道壁）");
    }

    /** 宿主或访客执行 /body breath 查看实时呼吸生理状态与肺内访客位置。 */
    public static int inspectHostBreath(ServerPlayer requester) {
        MinecraftServer server = ((ServerLevel) requester.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        BodyRegionData data = BodyRegionData.get(server);
        ServerPlayer host = requester;
        Long slot = null;

        BodyRegionData.Visit ownVisit = data.visit(requester.getUUID());
        if (ownVisit != null && !ownVisit.isAscaris() && requester.level().dimension().equals(DIMENSION)) {
            slot = ownVisit.slot();
            ServerPlayer resolvedHost = server.getPlayerList().getPlayer(ownVisit.host());
            if (resolvedHost != null) host = resolvedHost;
        } else {
            slot = data.currentRegion(requester.getUUID());
        }
        if (slot == null || !data.hasPlayerLungs(slot)) {
            requester.sendSystemMessage(Component.translatable("body.breath.none"));
            return 0;
        }
        java.util.List<ServerPlayer> lungVisitors = new java.util.ArrayList<>();
        if (body != null) {
            for (ServerPlayer v : body.players()) {
                BodyRegionData.Visit visit = data.visit(v.getUUID());
                if (v.isAlive() && visit != null && !visit.isAscaris()
                        && visit.slot() == slot && host.getUUID().equals(visit.host())
                        && PlayerBodyLungs.isInRespiratoryRegion(slot, v.getX(), v.getZ())) {
                    lungVisitors.add(v);
                }
            }
        }
        return PlayerBodyLungsTick.inspectBreathStatus(requester, host, slot, body, lungVisitors);
    }

    /** 被宿主强烈咳嗽从喉口/口腔安全咳到宿主体外前方！ */
    static boolean completeCoughExit(ServerPlayer visitor, @Nullable ServerPlayer host) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null && !visitor.level().dimension().equals(DIMENSION)) return false;

        AscarisBodyInteractions.clearPlayerState(visitor.getUUID());
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), server.getLevel(DIMENSION));
        PlayerBodyLungsTick.clearVisitor(visitor.getUUID());
        PlayerBodyBladderTick.clearVisitor(visitor.getUUID());

        ServerLevel destination = null;
        double x = 0, y = 0, z = 0;
        float yaw = visitor.getYRot();
        Vec3 coughPush = Vec3.ZERO;

        if (host != null && host.isAlive() && host.level() instanceof ServerLevel hostLevel
                && !hostLevel.dimension().equals(DIMENSION)) {
            Vec3 exitPos = findExitBesideHost(hostLevel, host, 1.2);
            destination = hostLevel;
            x = exitPos.x; y = exitPos.y; z = exitPos.z;
            yaw = host.getYRot() + 180f;
            Vec3 look = host.getLookAngle();
            coughPush = new Vec3(look.x * 0.35, 0.18, look.z * 0.35);
        }
        if (destination == null) {
            return forceExit(visitor, null, "body.exited", false, false);
        }
        boolean moved = visitor.teleportTo(destination, x, y, z, Set.of(), yaw, 0f, false);
        if (moved) {
            if (coughPush.lengthSqr() > 0) {
                visitor.setDeltaMovement(coughPush);
                visitor.hurtMarked = true;
            }
            CuteScaleController.refreshBodyScale(visitor);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
            AscarisPhysiologyEngine.clearClientPhysiology(visitor);
            if (visit != null) {
                ServerLevel body = server.getLevel(DIMENSION);
                if (body != null && !visit.isAscaris()) {
                    org.cneko.justarod.ascaris.BodyAscarisBridge.onVisitorExited(body, visit.slot(), visitor, destination);
                }
            }
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();

            destination.playSound(null, visitor.blockPosition(), JRSounds.BODY_LUNG_COUGH, SoundSource.PLAYERS, 0.9f, 1.05f);
            destination.sendParticles(ParticleTypes.CLOUD, visitor.getX(), visitor.getY() + 0.8, visitor.getZ(),
                    16, 0.4, 0.3, 0.4, 0.08);
            visitor.sendSystemMessage(Component.literal(
                    "§e§l[咳出来啦！] §f" + host.getName().getString() + " §f用力一咳，把你顺着呼出气流一路从口腔咳到了外面！"));
            host.sendSystemMessage(Component.literal(
                    "§e§l[咳出访客！] §f你用力咳嗽一声，居然把 §f" + visitor.getName().getString() + " §f从气管里咳出来了！"));
        }
        return moved;
    }

    /** 访客空手右键尿道外口发光括约肌，顺畅滑出至宿主体外。 */
    public static boolean useUrethralExit(ServerPlayer visitor, BlockPos valve) {
        if (!visitor.level().dimension().equals(DIMENSION)) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerBladder(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        BlockPos exitPos = PlayerBodyBladder.valvePos(visit.slot());
        if (!exitPos.equals(valve) || exitPos.distToCenterSqr(visitor.position()) > 25) return false;
        return exit(visitor);
    }

    /** 访客右键膀胱颈尿道内括约肌：推开通行或（膀胱侧潜行右键）诱发排尿反射。 */
    public static boolean interactUrethralSphincter(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerBladder(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyBladderTick.interactSphincter(visitor, host, visit.slot(), pos);
    }

    /** 访客右键逼尿肌/移行上皮壁：普通右键安抚，潜行右键刺激膀胱三角诱发排尿反射。 */
    public static boolean interactDetrusor(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerBladder(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyBladderTick.interactDetrusor(visitor, host, visit.slot(), pos);
    }

    /** 访客右键输尿管喷尿口：查看肾脏产尿速率并轻激一小股暖流。 */
    public static boolean interactUreterOrifice(ServerPlayer visitor, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return false;
        MinecraftServer server = level.getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerBladder(visit.slot())
                || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) return false;
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null) return false;
        return PlayerBodyBladderTick.interactUreterOrifice(visitor, host, visit.slot(), pos);
    }

    /**
     * 外界宿主触发排尿（排尿热键 / {@code /jr urination release} / 4 期失禁 / {@code /body pee}）时调用：
     * 启动体内膀胱动态逼尿肌收缩波与高压排尿急流！
     */
    public static boolean onHostUrinationStart(ServerPlayer host, int previousUrinationTicks, boolean fromIncontinence) {
        if (!JRConfig.isInsideBodyEnabled() || host == null) return false;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return false;
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (slot == null || !data.hasPlayerBladder(slot)) return false;
        boolean started = PlayerBodyBladderTick.startVoiding(body, slot, host, previousUrinationTicks, fromIncontinence, false);
        if (!started) return false;
        for (ServerPlayer v : body.players()) {
            BodyRegionData.Visit visit = data.visit(v.getUUID());
            if (v.isAlive() && visit != null && !visit.isAscaris()
                    && visit.slot() == slot && host.getUUID().equals(visit.host())
                    && PlayerBodyBladder.isInBladderRegion(slot, v.getX(), v.getZ())) {
                v.sendSystemMessage(Component.literal(fromIncontinence
                        ? "§e§l[宿主失禁排尿！！] §f" + host.getName().getString() + " §f彻底憋不住了！内括约肌骤然弹开、逼尿肌猛烈挤压，滔天金黄洪流正向尿道外口奔涌！（按住 Shift 可死死抓壁）"
                        : "§e§l[宿主开始排尿！] §f" + host.getName().getString() + " §f松开了括约肌！膀胱逼尿肌正波浪式向内挤压收缩，湍急暖流把你拉向尿道出口！（按住 Shift 可抓壁抵抗）"));
            }
        }
        return true;
    }

    /** 宿主执行 /body pee 主动排尿（有访客在膀胱内时即便储尿较少也能立即体验排尿冲刷！） */
    public static boolean triggerHostPee(ServerPlayer host) {
        if (!JRConfig.isInsideBodyEnabled()) return false;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        BodyRegionData data = BodyRegionData.get(server);
        Pregnant hp = (Pregnant) (Object) host;
        int prevTicks = hp.getUrination();
        Long slot = data.currentRegion(host.getUUID());

        boolean hasVisitorInside = false;
        if (body != null && slot != null && data.hasPlayerBladder(slot)) {
            for (ServerPlayer v : body.players()) {
                BodyRegionData.Visit visit = data.visit(v.getUUID());
                if (v.isAlive() && visit != null && !visit.isAscaris()
                        && visit.slot() == slot && host.getUUID().equals(visit.host())
                        && PlayerBodyBladder.isInBladderRegion(slot, v.getX(), v.getZ())) {
                    hasVisitorInside = true;
                    break;
                }
            }
        }

        if (!hasVisitorInside && PlayerBodyBladderTick.fillPercentFromHost(hp) < 12) {
            host.sendSystemMessage(Component.translatable("body.pee.empty"));
            return false;
        }
        hp.setUrination(0);
        if (body != null && slot != null && data.hasPlayerBladder(slot)) {
            PlayerBodyBladderTick.startVoiding(body, slot, host, prevTicks, false, hasVisitorInside);
            for (ServerPlayer v : body.players()) {
                BodyRegionData.Visit visit = data.visit(v.getUUID());
                if (v.isAlive() && visit != null && !visit.isAscaris()
                        && visit.slot() == slot && host.getUUID().equals(visit.host())
                        && PlayerBodyBladder.isInBladderRegion(slot, v.getX(), v.getZ())) {
                    v.sendSystemMessage(Component.literal(
                            "§e§l[宿主开始排尿！] §f" + host.getName().getString() + " §f松开了括约肌！膀胱逼尿肌猛烈向内挤压收缩，汹涌的暖流正向尿道外口奔腾！（按住 Shift 可抓壁抗流）"));
                }
            }
        }
        host.sendSystemMessage(Component.translatable("body.pee.started"));
        return true;
    }

    /** 宿主或访客执行 /body bladder 查看实时膀胱尿动力学状态。 */
    public static int inspectHostBladder(ServerPlayer requester) {
        MinecraftServer server = ((ServerLevel) requester.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        BodyRegionData data = BodyRegionData.get(server);
        ServerPlayer host = requester;
        Long slot;

        BodyRegionData.Visit ownVisit = data.visit(requester.getUUID());
        if (ownVisit != null && !ownVisit.isAscaris() && requester.level().dimension().equals(DIMENSION)) {
            slot = ownVisit.slot();
            ServerPlayer resolvedHost = server.getPlayerList().getPlayer(ownVisit.host());
            if (resolvedHost != null) host = resolvedHost;
        } else {
            slot = data.currentRegion(requester.getUUID());
        }
        if (slot == null || !data.hasPlayerBladder(slot)) {
            requester.sendSystemMessage(Component.translatable("body.bladder.none"));
            return 0;
        }
        java.util.List<ServerPlayer> visitors = new java.util.ArrayList<>();
        if (body != null) {
            for (ServerPlayer v : body.players()) {
                BodyRegionData.Visit visit = data.visit(v.getUUID());
                if (v.isAlive() && visit != null && !visit.isAscaris()
                        && visit.slot() == slot && host.getUUID().equals(visit.host())
                        && PlayerBodyBladder.isInBladderRegion(slot, v.getX(), v.getZ())) {
                    visitors.add(v);
                }
            }
        }
        return PlayerBodyBladderTick.inspectBladderStatus(requester, host, slot, visitors);
    }

    /** 访客在排尿过程中被高压暖流顺着尿道一路冲出宿主体外！ */
    static boolean completeUrinationFlushExit(ServerPlayer visitor, @Nullable ServerPlayer host, boolean fromIncontinence) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null && !visitor.level().dimension().equals(DIMENSION)) return false;

        AscarisBodyInteractions.clearPlayerState(visitor.getUUID());
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), server.getLevel(DIMENSION));
        PlayerBodyLungsTick.clearVisitor(visitor.getUUID());
        PlayerBodyBladderTick.clearVisitor(visitor.getUUID());

        ServerLevel destination = null;
        double x = 0, y = 0, z = 0;
        float yaw = visitor.getYRot();
        Vec3 jetPush = Vec3.ZERO;

        if (host != null && host.isAlive() && host.level() instanceof ServerLevel hostLevel
                && !hostLevel.dimension().equals(DIMENSION)) {
            Vec3 exitPos = findExitBesideHost(hostLevel, host, 1.25);
            destination = hostLevel;
            x = exitPos.x; y = exitPos.y; z = exitPos.z;
            yaw = host.getYRot() + 180f;
            Vec3 delta = new Vec3(x - host.getX(), 0, z - host.getZ());
            if (delta.lengthSqr() > 0.04) {
                jetPush = delta.normalize().scale(0.36).add(0, 0.16, 0);
            }
        }
        if (destination == null) {
            return forceExit(visitor, null, "body.exited", false, false);
        }

        boolean moved = visitor.teleportTo(destination, x, y, z, Set.of(), yaw, 0f, false);
        if (moved) {
            if (jetPush.lengthSqr() > 0) {
                visitor.setDeltaMovement(jetPush);
                visitor.hurtMarked = true;
            }
            CuteScaleController.refreshBodyScale(visitor);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
            AscarisPhysiologyEngine.clearClientPhysiology(visitor);
            if (visit != null) {
                ServerLevel body = server.getLevel(DIMENSION);
                if (body != null && !visit.isAscaris()) {
                    org.cneko.justarod.ascaris.BodyAscarisBridge.onVisitorExited(body, visit.slot(), visitor, destination);
                }
            }
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();

            destination.playSound(null, visitor.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.95f, 1.05f);
            destination.playSound(null, visitor.blockPosition(), JRSounds.BODY_URINATION_STREAM, SoundSource.PLAYERS, 0.85f, 1.05f);
            destination.sendParticles(ParticleTypes.SPLASH, visitor.getX(), visitor.getY() + 0.6, visitor.getZ(),
                    32, 0.6, 0.45, 0.6, 0.12);
            destination.sendParticles(new DustParticleOptions(0xF6D365, 1.0f), visitor.getX(), visitor.getY() + 0.65, visitor.getZ(),
                    20, 0.5, 0.4, 0.5, 0.05);

            visitor.sendSystemMessage(Component.literal(fromIncontinence
                    ? "§e§l[失禁冲出！] §f" + host.getName().getString() + " §f失禁排尿的汹涌暖流把你顺着尿道一口气冲到了外面，浑身湿漉漉的！"
                    : "§e§l[排尿带出！] §f你顺着 §f" + host.getName().getString() + " §f奔涌的排尿水流一路滑出尿道，哗啦一声被冲到了外面！"));
            host.sendSystemMessage(Component.literal(fromIncontinence
                    ? "§e§l[失禁冲出访客！] §f失禁排尿时居然把躲在膀胱里的 §f" + visitor.getName().getString() + " §f顺着水流一起冲出来了！？"
                    : "§e§l[排尿冲出访客！] §f一阵畅快的暖流涌出，居然把膀胱里的 §f" + visitor.getName().getString() + " §f顺水一起带出来了！？"));
        }
        return moved;
    }

    /** Called after the host finishes consuming a food item on the server. */
    public static void onPlayerFinishedEating(ServerPlayer host) {
        if (!JRConfig.isInsideBodyEnabled() || host.level().dimension().equals(DIMENSION)) return;
        MinecraftServer server = ((ServerLevel) host.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        Long slot = data.currentRegion(host.getUUID());
        if (slot == null) return;
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return;
        boolean triggeredDigestion = false;
        if (data.hasPlayerLungs(slot)) {
            PlayerBodyLungsTick.onHostSwallowed(body, slot);
        }
        java.util.List<ServerPlayer> wombVisitors = new java.util.ArrayList<>();
        for (ServerPlayer visitor : body.players()) {
            BodyRegionData.Visit visit = data.visit(visitor.getUUID());
            if (visitor.isAlive() && visit != null && !visit.isAscaris() && visit.slot() == slot
                    && host.getUUID().equals(visit.host())) {
                if (data.hasPlayerReproductive(slot)
                        && PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) {
                    wombVisitors.add(visitor);
                } else if (!triggeredDigestion && data.hasPlayerAnatomy(slot)) {
                    data.playerDigestion.swallow(body, slot, data.hasPlayerIntestines(slot), data.playerLayout(slot));
                    triggeredDigestion = true;
                }
            }
        }
        if (!wombVisitors.isEmpty()) {
            PlayerBodyUterusTick.onHostAteFood(body, slot, host, wombVisitors);
        }
    }

    /** Enter an Ascaris-chan's dedicated pink-white body dimension region (reverse parasitism!). */
    public static boolean enterAscaris(ServerPlayer visitor, AscarisEntity host, int route, boolean bypassRequirements) {
        return enterAscaris(visitor, host, route, bypassRequirements, false);
    }

    public static boolean requestEnterAscaris(ServerPlayer visitor, AscarisEntity host, int route, boolean bypassRequirements) {
        return enterAscaris(visitor, host, route, bypassRequirements, true);
    }

    private static boolean enterAscaris(ServerPlayer visitor, AscarisEntity host, int route, boolean bypassRequirements,
                                       boolean prepareChunks) {
        if (prepareChunks && BodyChunkPreparation.isQueued(visitor)) return false;
        if (!JRConfig.isInsideBodyEnabled()) return fail(visitor, "body.disabled");
        if (host == null || !host.isAlive() || !visitor.isAlive()
                || visitor.level() != host.level() || visitor.level().dimension().equals(DIMENSION)
                || (!bypassRequirements && visitor.distanceToSqr(host) > 25)
                || (visitor.isPassenger() && visitor.getVehicle() != host)) {
            return fail(visitor, "body.ascaris.unavailable");
        }
        if (route < MOUTH || route > URETHRA || route == GRAB_VAGINA) return false;
        if (!bypassRequirements && route == ANYWHERE
                && !visitor.getMainHandItem().is(JRItems.Companion.getBODY_INFILTRATOR())
                && !visitor.getOffhandItem().is(JRItems.Companion.getBODY_INFILTRATOR())) {
            return fail(visitor, "body.item_required");
        }
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        ServerLevel body = server.getLevel(DIMENSION);
        if (body == null) return fail(visitor, "body.ascaris.unavailable");
        BodyRegionData data = BodyRegionData.get(server);
        if (data.visit(visitor.getUUID()) != null) return fail(visitor, "body.ascaris.unavailable");

        UUID regionOwner = host.getBodyRegionOwnerUuid();
        long slot;
        try {
            slot = data.regionFor(regionOwner);
        } catch (IllegalStateException e) {
            return fail(visitor, "body.full");
        }
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        Runnable resume = () -> requestEnterAscaris(visitor, host, route, bypassRequirements);
        if (prepareChunks && data.isInitialized(slot) && BodyChunkPreparation.defer(
                body, Set.of(new ChunkPos(cx >> 4, cz >> 4)), visitor, resume, () -> {})) {
            return true;
        }
        if (!data.isInitialized(slot) || !body.getBlockState(new BlockPos(cx, FLOOR_Y - 1, cz)).is(Blocks.BEDROCK)) {
            if (prepareChunks) {
                var chunks = new LinkedHashSet<ChunkPos>();
                BodyChunkPreparation.addArea(chunks, slot, -48, -32, 47, 31);
                if (BodyChunkPreparation.defer(body, chunks, visitor, resume, () -> {})) return true;
            }
            makeAscarisEntryRoom(body, slot);
            data.markInitialized(slot);
        }

        if (visitor.getVehicle() == host) {
            visitor.stopRiding();
        }
        if (host.getPoseState().isWrapping()) {
            host.releaseTailWrap(false);
        }

        boolean ownedByVisitor = host.isTame() && host.isOwnedBy(visitor);
        boolean yandere = JRConfig.isAscarisYandereEnabled() && ownedByVisitor && host.getObsession() >= YANDERE_LOCK_OBSESSION;
        int projectedObsession = yandere ? Math.min(100, host.getObsession() + 10) : host.getObsession();
        boolean yandereClingEligible = ownedByVisitor && projectedObsession >= YANDERE_LOCK_OBSESSION;

        ServerLevel originLevel = (ServerLevel) visitor.level();
        BodyRegionData.Visit visit = new BodyRegionData.Visit(regionOwner, slot,
                originLevel.dimension().identifier().toString(), visitor.getX(), visitor.getY(),
                visitor.getZ(), visitor.getYRot(), visitor.getXRot(),
                BodyRegionData.HOST_ASCARIS, host.getUUID(), yandereClingEligible,
                projectedObsession, host.getHunger(), ownedByVisitor);
        data.putVisit(visitor.getUUID(), visit);
        server.overworld().getDataStorage().saveAndJoin();

        int dx = switch (route) {
            case MOUTH -> AscarisAnatomyBuilder.MOUTH_DX;
            case VAGINA -> AscarisAnatomyBuilder.VAGINA_DX;
            case ANUS -> AscarisAnatomyBuilder.ANUS_DX;
            default -> AscarisAnatomyBuilder.ANYWHERE_DX;
        };
        int dy = switch (route) {
            case MOUTH -> AscarisAnatomyBuilder.MOUTH_DY;
            case VAGINA -> AscarisAnatomyBuilder.VAGINA_DY;
            case ANUS -> AscarisAnatomyBuilder.ANUS_DY;
            default -> AscarisAnatomyBuilder.ANYWHERE_DY;
        };
        int dz = switch (route) {
            case MOUTH -> AscarisAnatomyBuilder.MOUTH_DZ;
            case VAGINA -> AscarisAnatomyBuilder.VAGINA_DZ;
            case ANUS -> AscarisAnatomyBuilder.ANUS_DZ;
            default -> AscarisAnatomyBuilder.ANYWHERE_DZ;
        };
        float entryYaw = (route == ANUS) ? 90f : -90f;
        boolean moved = visitor.teleportTo(body, cx + dx + 0.5, FLOOR_Y + dy, cz + dz + 0.5,
                Set.of(), entryYaw, 0f, false);
        if (!moved) {
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();
            return fail(visitor, "body.ascaris.unavailable");
        }

        // Spawn welcoming living coelomocytes inside her pseudocoelom & sync initial internal physiology!
        CuteScaleController.refreshBodyScale(visitor);
        AscarisBodyInteractions.ensureCoelomocytesPresent(body, slot);
        AscarisPhysiologyEngine.initFromExternalHost(server, slot, host);
        AscarisPhysiologyEngine.sendPhysiologySync(visitor, data.physiologyFor(slot));

        // Visual & sound feedback outside on Ascaris-chan and inside her anatomical chamber (no bell chimes inside!)
        originLevel.sendParticles(yandere ? YANDERE_DUST : PINK_DUST,
                host.getX(), host.getY() + 0.85, host.getZ(), 18, 0.35, 0.35, 0.35, 0.04);
        originLevel.sendParticles(WHITE_DUST,
                host.getX(), host.getY() + 0.85, host.getZ(), 12, 0.35, 0.35, 0.35, 0.03);
        originLevel.playSound(null, host.blockPosition(), JRSounds.ASCARIS_SLITHER, SoundSource.NEUTRAL, 0.9f, 1.05f);
        body.playSound(null, visitor.blockPosition(), JRSounds.ASCARIS_SLITHER, SoundSource.PLAYERS, 0.65f, 1.05f);
        body.sendParticles(PINK_DUST, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(), 14, 0.4, 0.4, 0.4, 0.03);

        visitor.sendSystemMessage(Component.translatable("body.ascaris.entered", host.getDisplayName()));
        String anatomyHint = switch (route) {
            case MOUTH -> "§7[解剖位置：品字形三唇 · Y 形肌肉咽（前方围咽神经环可安抚 / 潜行右键开启神经视窗）]";
            case VAGINA -> "§7[解剖位置：前 1/3 腹侧阴门 · 阴道（后方分叉为左右双管子宫与盘绕卵巢）]";
            case ANUS -> "§7[解剖位置：尾端直肠 · 肛门（前方贯穿笔直肠道，四周为盘绕丝状卵巢）]";
            default -> "§7[解剖位置：中央假体腔（暖窝软垫可依偎 / 潜行小睡；离开请走前端口腔或尾端肛门）]";
        };
        visitor.sendSystemMessage(Component.literal(anatomyHint));

        if (yandere) {
            host.setObsession(projectedObsession);
            host.playTransientPose(AscarisPoseState.YANDERE_STARE, 90);
            host.playVoice(JRSounds.ASCARIS_VOICE_YANDERE_GIGGLE, 0.9f, 45, true);
            body.playSound(null, visitor.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.55f, 0.95f);
            visitor.sendSystemMessage(Component.literal(
                    "§c§o「原来主人自己躲进我身体里了呀♡ 太好了……不把我哄开心之前，我可不会放你出去哦♡」"));
        } else {
            if (!host.isMovementLocked()) {
                host.playTransientPose(AscarisPoseState.CURL_UP, 64);
            }
            host.playVoice(JRSounds.ASCARIS_VOICE_HOP, 0.88f, 36, true);
            if (ownedByVisitor) {
                visitor.sendSystemMessage(Component.literal(
                        "§d「呜咿？！不是我钻进去，是主人反过来钻到我肚子里来了吗……好痒呀 >~<」"));
            } else {
                visitor.sendSystemMessage(Component.literal(
                        "§d「咿呀？！怎、怎么有人钻进我肚子里了啦 >~<」"));
            }
        }

        // 立刻下发体内暖桃色体温呼吸微晕初始状态
        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), yandere ? 3 : 1, projectedObsession));

        // Easter egg: if the visitor already carries a hosted Ascaris inside themselves!
        if (AscarisHostController.hasHostedAscaris(visitor)) {
            visitor.sendSystemMessage(Component.literal(
                    "§c§o「喂……你肚子里明明还住着我呢，居然跑去钻别的蛔虫身体里？！回来再跟你算账♡」"));
        }
        return true;
    }

    /** 有效执念值（兼容单人模式下主世界区块卸载时的 Visit 缓存） */
    public static int getEffectiveObsession(@Nullable AscarisEntity ascaris, BodyRegionData.Visit visit) {
        if (ascaris != null && ascaris.isAlive()) {
            return ascaris.getObsession();
        }
        return visit.hostObsession();
    }

    /** 有效饱食度 */
    public static int getEffectiveHunger(@Nullable AscarisEntity ascaris, BodyRegionData.Visit visit) {
        if (ascaris != null && ascaris.isAlive()) {
            return ascaris.getHunger();
        }
        return visit.hostHunger();
    }

    /** 访客是否为她的主人（兼容单人区块卸载） */
    public static boolean isOwnedByVisitor(@Nullable AscarisEntity ascaris, BodyRegionData.Visit visit, ServerPlayer visitor) {
        if (ascaris != null) {
            return ascaris.isTame() && ascaris.isOwnedBy(visitor);
        }
        return visit.hostOwnedByVisitor();
    }

    /**
     * 统一同步修改宿主执念/饱食/亲密：同时作用于已加载实体与持久化 Visit（保证单人模式下回主世界也能完整继承体内互动结果）。
     *
     * @return 更新后的执念值 (0..100)
     */
    public static int adjustHostStats(MinecraftServer server, ServerPlayer visitor, BodyRegionData.Visit visit,
                                      int deltaObsession, int deltaHunger, int deltaAffection) {
        AscarisEntity ascaris = findAscarisHost(server, visit);
        int curObs = getEffectiveObsession(ascaris, visit);
        int curHunger = getEffectiveHunger(ascaris, visit);
        int nextObs = Mth.clamp(curObs + deltaObsession, 0, 100);
        int nextHunger = Mth.clamp(curHunger + deltaHunger, 0, 100);

        if (ascaris != null && ascaris.isAlive()) {
            ascaris.setObsession(nextObs);
            ascaris.setHunger(nextHunger);
            if (deltaAffection != 0) {
                ascaris.setAffection(ascaris.getAffection() + deltaAffection);
            }
        }
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit updated = visit.withHostStats(nextObs, nextHunger);
        data.putVisit(visitor.getUUID(), updated);
        server.overworld().getDataStorage().saveAndJoin();

        // 实时同步客户端体温/心跳晕影强度
        if (visitor.level().dimension().equals(DIMENSION) && !AscarisNeuralLinkController.isLinked(visitor.getUUID())) {
            int warmthMode = (JRConfig.isAscarisYandereEnabled() && updated.hostOwnedByVisitor() && nextObs >= YANDERE_LOCK_OBSESSION) ? 3 : 1;
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), warmthMode, nextObs));
        }
        return nextObs;
    }

    public static boolean exit(ServerPlayer visitor) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null && !visitor.level().dimension().equals(DIMENSION)) return false;

        AscarisEntity liveAscaris = (visit != null && visit.isAscaris()) ? findAscarisHost(server, visit) : null;

        // 病娇模式高执念锁定：生存/冒险模式下需先安抚使执念降至 50% 以下；
        // 例外（硬核药理解法）：若体腔处于枸橼酸哌嗪（宝塔糖）神经麻痹或严重失压导致括约肌弛缓松开，则可趁机滑出！
        if (visit != null && visit.isAscaris() && !visitor.isCreative() && !visitor.isSpectator()
                && JRConfig.isAscarisYandereEnabled()) {
            boolean owned = isOwnedByVisitor(liveAscaris, visit, visitor);
            int obsession = getEffectiveObsession(liveAscaris, visit);
            AscarisPhysiologyState phys = data.physiologyFor(visit.slot());
            if (owned && obsession >= YANDERE_LOCK_OBSESSION) {
                if (phys.isSphincterRelaxed()) {
                    adjustHostStats(server, visitor, visit, +12, 0, 0);
                    visitor.sendSystemMessage(Component.literal(
                            "§b[药理弛缓突破] §f出口括约肌在"
                                    + (phys.isParalyzedByPiperazine() ? "枸橼酸哌嗪麻痹" : "静水压严重失压")
                                    + "下失去了张力，你趁机强行滑出了体外！§c§o（她气鼓鼓地记住了这次逃跑……）"));
                } else {
                    ServerLevel bodyLevel = (ServerLevel) visitor.level();
                    // 出口括约肌紧闭，轻柔把玩家推回体内深处并唤醒体腔小细胞看守
                    int dx = (int) Math.floor(visitor.getX()) - BodyRegionData.centerX(visit.slot());
                    double pushX = (dx < 0) ? 0.36 : -0.36;
                    visitor.push(pushX, 0.08, 0.0);
                    visitor.hurtMarked = true;
                    AscarisBodyInteractions.alertCoelomocytesInSlot(bodyLevel, visit.slot(), 90);
                    bodyLevel.playSound(null, visitor.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.65f, 0.92f);
                    bodyLevel.playSound(null, visitor.blockPosition(), JRSounds.ASCARIS_VOICE_YANDERE_CLING, SoundSource.VOICE, 0.9f, 1.0f);
                    bodyLevel.sendParticles(YANDERE_DUST, visitor.getX(), visitor.getY() + 1.0, visitor.getZ(), 18, 0.45, 0.35, 0.45, 0.04);
                    ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                            AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 3, 0));
                    AscarisBodyInteractions.silenceZoneHudPublic(visitor, 80);
                    visitor.sendSystemMessage(Component.literal(
                            "§c§o「不行哦♡ 出口被我紧紧合上了……不把我哄乖之前，怎么能放你走呢？」§7（当前病娇执念 §c"
                                    + obsession + "%§7，需先安抚至 §a" + YANDERE_LOCK_OBSESSION
                                    + "% 以下§7：可右键轻抚围咽神经环、依偎/潜行小睡柔暖软垫或喂甜食；或在咽部用宝塔糖引发哌嗪括约肌麻痹！）"));
                    return false;
                }
            }
        }

        String msgKey = (visit != null && visit.isAscaris()) ? "body.ascaris.exited" : "body.exited";
        return forceExit(visitor, liveAscaris, msgKey, false, false);
    }

    private static boolean forceExit(ServerPlayer visitor, @Nullable AscarisEntity liveAscaris,
                                     @Nullable String messageKey, boolean expelledByDewormer, boolean harshDewormer) {
        if (!visitor.isAlive()) return false;
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        if (AscarisNeuralLinkController.isLinked(visitor.getUUID())) {
            AscarisNeuralLinkController.endLink(visitor, false);
        }
        if (PlayerWombPeekController.isPeeking(visitor.getUUID())) {
            PlayerWombPeekController.endPeek(visitor, false);
        }
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null && !visitor.level().dimension().equals(DIMENSION)) return false;
        AscarisBodyInteractions.clearPlayerState(visitor.getUUID());
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), server.getLevel(DIMENSION));
        PlayerBodyLungsTick.clearVisitor(visitor.getUUID());
        PlayerBodyBladderTick.clearVisitor(visitor.getUUID());

        ServerLevel destination = null;
        double x = 0, y = 0, z = 0;
        float yaw = visitor.getYRot(), pitch = visitor.getXRot();

        // 优先直接出现在当前存活的宿主身边（无论宿主是粉白蛔虫娘还是玩家，哪怕宿主走远、站在草丛/台阶/水里或悬空，都不会误传回出生点！）
        if (visit != null && visit.isAscaris()) {
            AscarisEntity host = liveAscaris != null ? liveAscaris : findAscarisHost(server, visit);
            if (host != null && host.level() instanceof ServerLevel hostLevel && !hostLevel.dimension().equals(DIMENSION)) {
                Vec3 exitPos = findExitBesideHost(hostLevel, host, expelledByDewormer ? 1.2 : 1.0);
                destination = hostLevel;
                x = exitPos.x; y = exitPos.y; z = exitPos.z;
            }
        } else if (visit != null) {
            ServerPlayer hostPlayer = server.getPlayerList().getPlayer(visit.host());
            if (hostPlayer != null && hostPlayer.isAlive()
                    && hostPlayer.level() instanceof ServerLevel hostLevel
                    && !hostLevel.dimension().equals(DIMENSION)) {
                Vec3 exitPos = findExitBesideHost(hostLevel, hostPlayer, 1.0);
                destination = hostLevel;
                x = exitPos.x; y = exitPos.y; z = exitPos.z;
                yaw = hostPlayer.getYRot() + 180f;
                pitch = 0f;
            }
        }

        if (destination == null && visit != null) {
            try {
                Identifier id = Identifier.parse(visit.origin());
                ServerLevel orig = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
                if (orig != null && !orig.dimension().equals(DIMENSION) && canStandAt(orig, visit.x(), visit.y(), visit.z())) {
                    destination = orig;
                    x = visit.x(); y = visit.y(); z = visit.z();
                    yaw = visit.yaw(); pitch = visit.pitch();
                }
            } catch (Exception ignored) { }
        }
        if (destination == null) {
            destination = server.overworld();
            BlockPos spawn = destination.getRespawnData().pos();
            x = spawn.getX() + 0.5; y = spawn.getY() + 1; z = spawn.getZ() + 0.5;
        }

        boolean moved = visitor.teleportTo(destination, x, y, z, Set.of(), yaw, pitch, false);
        if (moved) {
            CuteScaleController.refreshBodyScale(visitor);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
            AscarisPhysiologyEngine.clearClientPhysiology(visitor);

            if (visit != null) {
                ServerLevel body = server.getLevel(DIMENSION);
                if (body != null && !visit.isAscaris()) {
                    org.cneko.justarod.ascaris.BodyAscarisBridge.onVisitorExited(body, visit.slot(), visitor, destination);
                }
            }
            data.removeVisit(visitor.getUUID());
            server.overworld().getDataStorage().saveAndJoin();

            if (visit != null && visit.isAscaris()) {
                // 单人模式下传送回主世界后实体区块可能延迟 1~2 tick 重载，立即尝试同步并在未加载时挂起延迟同步！
                AscarisEntity syncedHost = liveAscaris != null ? liveAscaris : findAscarisHost(server, visit);
                if (syncedHost != null && syncedHost.isAlive()) {
                    syncedHost.setObsession(visit.hostObsession());
                    syncedHost.setHunger(visit.hostHunger());
                } else {
                    PENDING_HOST_SYNCS.put(visit.host(), new PendingHostSync(visit, visit.hostObsession(), visit.hostHunger()));
                }

                destination.playSound(null, visitor.blockPosition(), JRSounds.ASCARIS_SLITHER, SoundSource.PLAYERS, 0.9f, 1.05f);
                destination.sendParticles(PINK_DUST, visitor.getX(), visitor.getY() + 0.7, visitor.getZ(),
                        expelledByDewormer ? 26 : 14, 0.45, 0.4, 0.45, 0.06);
                destination.sendParticles(WHITE_DUST, visitor.getX(), visitor.getY() + 0.7, visitor.getZ(),
                        expelledByDewormer ? 18 : 8, 0.4, 0.35, 0.4, 0.05);
                if (expelledByDewormer) {
                    destination.sendParticles(ParticleTypes.CHERRY_LEAVES, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(),
                            12, 0.5, 0.4, 0.5, 0.04);
                    visitor.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, harshDewormer ? 80 : 50, harshDewormer ? 1 : 0, false, false));
                    ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                            AscarisVisualEventPayload.EVENT_EXPULSION_FINISH, visitor.getId(), harshDewormer ? 2 : 1, 0));
                } else {
                    // 正常离开她的温暖身体 -> 赋予 3 分钟「暖腹余温」增益！
                    visitor.addEffect(new MobEffectInstance(
                            JREffects.Companion.getWARM_BELLY_EFFECT(), 3600, 0, false, true, true));
                    destination.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(),
                            12, 0.4, 0.35, 0.4, 0.02);
                    visitor.sendOverlayMessage(Component.literal("§d带着她暖融融的体温回到了外界，获得了「暖腹余温」~♡"));
                }
            }

            if (messageKey != null) {
                visitor.sendSystemMessage(Component.translatable(messageKey));
            }
        }
        return moved;
    }

    public static boolean reset(MinecraftServer server, UUID host) {
        BodyRegionData data = BodyRegionData.get(server);
        if (data.currentRegion(host) == null) return false;
        try {
            data.reset(host);
        } catch (IllegalStateException e) {
            return false;
        }
        server.overworld().getDataStorage().saveAndJoin();
        for (var entry : data.visits().entrySet()) {
            if (!entry.getValue().host().equals(host)) continue;
            ServerPlayer visitor = server.getPlayerList().getPlayer(entry.getKey());
            if (visitor != null) {
                String msg = entry.getValue().isAscaris() ? "body.ascaris.exited" : "body.exited";
                forceExit(visitor, null, msg, false, false);
            }
        }
        return true;
    }

    private static void exitVisitorsOfHost(MinecraftServer server, UUID hostOwnerUuid,
                                           @Nullable AscarisEntity liveAscaris, @Nullable String reasonKey) {
        BodyRegionData data = BodyRegionData.get(server);
        for (var entry : data.visits().entrySet()) {
            if (!entry.getValue().host().equals(hostOwnerUuid)) continue;
            ServerPlayer visitor = server.getPlayerList().getPlayer(entry.getKey());
            if (visitor != null) {
                forceExit(visitor, liveAscaris, reasonKey, false, false);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (!PENDING_HOST_SYNCS.isEmpty()) {
            for (var entry : Map.copyOf(PENDING_HOST_SYNCS).entrySet()) {
                PendingHostSync sync = entry.getValue();
                AscarisEntity reloaded = findAscarisHost(server, sync.visit);
                if (reloaded != null && reloaded.isAlive()) {
                    reloaded.setObsession(sync.obsession);
                    reloaded.setHunger(sync.hunger);
                    PENDING_HOST_SYNCS.remove(entry.getKey());
                } else if (--sync.ttlTicks <= 0) {
                    PENDING_HOST_SYNCS.remove(entry.getKey());
                }
            }
        }
        BodyRegionData data = BodyRegionData.get(server);
        ServerLevel body = server.getLevel(DIMENSION);
        if (body != null && JRConfig.isInsideBodyEnabled()) {
            data.playerDigestion.tick(body);
        } else {
            data.playerDigestion.clear();
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive()) continue;
            BodyRegionData.Visit visit = data.visit(player.getUUID());
            if (player.level().dimension().equals(DIMENSION)) {
                if (!JRConfig.isInsideBodyEnabled() || visit == null
                        || !Long.valueOf(visit.slot()).equals(data.currentRegion(visit.host()))) {
                    forceExit(player, null, (visit != null && visit.isAscaris()) ? "body.ascaris.exited" : "body.exited", false, false);
                    continue;
                }
                if (visit.isAscaris()) {
                    AscarisEntity ascaris = findAscarisHost(server, visit);
                    if (ascaris != null && !ascaris.isAlive()) {
                        forceExit(player, ascaris, "body.ascaris.host_gone", false, false);
                        continue;
                    }
                    tickAscarisInsideAtmosphere(player, ascaris, visit);
                } else {
                    ServerPlayer hostPlayer = server.getPlayerList().getPlayer(visit.host());
                    if (hostPlayer == null) {
                        forceExit(player, null, "body.exited", false, false);
                        continue;
                    }
                    AscarisPhysiologyEngine.tickPlayerHostPhysiology(player, hostPlayer, visit);
                    if (data.hasPlayerReproductive(visit.slot())) {
                        PlayerBodyUterusTick.tickVisitor((ServerLevel) player.level(), player, hostPlayer, visit.slot());
                        // 若本 tick 已被再分娩宫缩或洪流冲出传送回外界，立刻结束本次体内维度 tick，绝不执行下方防越界拉回！
                        if (!player.level().dimension().equals(DIMENSION)) {
                            continue;
                        }
                    }
                    if (data.hasPlayerLungs(visit.slot())) {
                        PlayerBodyLungsTick.tickVisitor((ServerLevel) player.level(), player, hostPlayer, visit.slot());
                        if (!player.level().dimension().equals(DIMENSION)) {
                            continue;
                        }
                    }
                    if (data.hasPlayerBladder(visit.slot())) {
                        PlayerBodyBladderTick.tickVisitor((ServerLevel) player.level(), player, hostPlayer, visit.slot());
                        if (!player.level().dimension().equals(DIMENSION)) {
                            continue;
                        }
                    }
                    if (data.hasPlayerIntestines(visit.slot())) {
                        ServerLevel level = (ServerLevel) player.level();
                        var layout = data.playerLayout(visit.slot());
                        if (layout.vertical() && level.getGameTime() % 4 == 0
                                && PlayerBodyPylorus.center(visit.slot(), layout).distToCenterSqr(player.position()) < 32 * 32) {
                            PlayerBodyPylorus.synchronize(level, visit.slot(), layout, level.getGameTime());
                        }
                        PlayerBodyDigestion.tickVisitor(level, player, visit.slot(), layout);
                    }
                }
                if (!player.level().dimension().equals(DIMENSION)) {
                    continue;
                }
                boolean vertical = !visit.isAscaris() && data.hasVerticalPlayerAnatomy(visit.slot());
                if (!BodyRegionData.contains(visit.slot(), player.getX(), player.getZ())
                        || vertical && player.getY() < FLOOR_Y - 10) {
                    player.teleportTo(BodyRegionData.centerX(visit.slot()) + (vertical ? PlayerBodyAnatomy.MOUTH_ENTRY_X : 0) + 0.5,
                            (vertical ? PlayerBodyAnatomy.MOUTH_FLOOR_Y : FLOOR_Y) + 1,
                            BodyRegionData.centerZ(visit.slot()) + 0.5);
                }
            } else if (visit != null && !AscarisNeuralLinkController.isLinked(player.getUUID())
                    && !PlayerWombPeekController.isPeeking(player.getUUID())) {
                data.removeVisit(player.getUUID());
                AscarisBodyInteractions.clearPlayerState(player.getUUID());
                PlayerBodyUterusTick.clearVisitor(player.getUUID(), body);
                PlayerBodyLungsTick.clearVisitor(player.getUUID());
                PlayerBodyBladderTick.clearVisitor(player.getUUID());
                ServerPlayNetworking.send(player, new AscarisVisualEventPayload(
                        AscarisVisualEventPayload.EVENT_BODY_WARMTH, player.getId(), 0, 0));
                AscarisPhysiologyEngine.clearClientPhysiology(player);
            }
        }
    }

    /** Ambient warmth, live organ interactions & reverse-parasitism nutrition sharing while staying inside Ascaris-chan's body. */
    private static void tickAscarisInsideAtmosphere(ServerPlayer visitor, @Nullable AscarisEntity ascaris,
                                                    BodyRegionData.Visit visit) {
        AscarisBodyInteractions.tickVisitorOrgans(visitor, ascaris, visit);
        ServerLevel bodyLevel = (ServerLevel) visitor.level();
        int ticks = visitor.tickCount;

        // Floating pink-white motes inside her chamber
        if (ticks % 25 == 0) {
            bodyLevel.sendParticles((ticks % 50 == 0) ? PINK_DUST : WHITE_DUST,
                    visitor.getX() + (visitor.getRandom().nextDouble() - 0.5) * 4.5,
                    visitor.getY() + 0.8 + visitor.getRandom().nextDouble() * 2.5,
                    visitor.getZ() + (visitor.getRandom().nextDouble() - 0.5) * 4.5,
                    2, 0.25, 0.2, 0.25, 0.01);
        }

        // Gentle organic fluid murmur / pure heartbeat ambience (no bell chimes inside her body!)
        if (ticks % 220 == 0) {
            boolean highObs = JRConfig.isAscarisYandereEnabled()
                    && isOwnedByVisitor(ascaris, visit, visitor)
                    && getEffectiveObsession(ascaris, visit) >= YANDERE_LOCK_OBSESSION;
            if (highObs) {
                bodyLevel.playSound(null, visitor.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 0.35f, 0.95f);
            } else {
                bodyLevel.playSound(null, visitor.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, 0.22f, 1.15f);
            }
        }

        // Reverse parasitism: gently siphon sweet nutrition from Ascaris-chan when hungry or injured!
        boolean liveLoaded = ascaris != null && ascaris.isAlive();
        int interval = liveLoaded ? 160 : 240;
        if (ticks % interval == 0 && getEffectiveHunger(ascaris, visit) > 10) {
            boolean needsFood = visitor.getFoodData().getFoodLevel() < 20;
            boolean needsHeal = visitor.getHealth() < visitor.getMaxHealth();
            if (needsFood || needsHeal) {
                if (needsFood) {
                    visitor.getFoodData().eat(1, 0.25f);
                }
                if (needsHeal) {
                    visitor.heal(1.0f);
                }
                adjustHostStats(bodyLevel.getServer(), visitor, visit, 0, -3, 0);
                bodyLevel.sendParticles(ParticleTypes.HEART, visitor.getX(), visitor.getY() + 1.2, visitor.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
                bodyLevel.playSound(null, visitor.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 0.35f, 1.2f);
                if (liveLoaded && ascaris.level() instanceof ServerLevel hostLevel) {
                    hostLevel.sendParticles(PINK_DUST, ascaris.getX(), ascaris.getY() + 0.8, ascaris.getZ(), 5, 0.25, 0.25, 0.25, 0.02);
                }
                if (visitor.getRandom().nextInt(3) == 0) {
                    visitor.sendOverlayMessage(Component.literal("§d你悄悄吸收了粉白蛔虫娘体内的甜食营养~"));
                }
            }
        }
    }

    @Nullable
    public static AscarisEntity findAscarisHost(MinecraftServer server, BodyRegionData.Visit visit) {
        if (visit == null || !visit.isAscaris()) return null;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().equals(DIMENSION)) continue;
            Entity byRuntime = level.getEntity(visit.hostEntityUuid());
            if (byRuntime instanceof AscarisEntity a) return a;
            if (!visit.host().equals(visit.hostEntityUuid())) {
                Entity byOwner = level.getEntity(visit.host());
                if (byOwner instanceof AscarisEntity a) return a;
            }
        }
        return null;
    }

    /**
     * 在宿主周围 1 格内寻找可直接落脚的安全点（兼容草丛/地毯/台阶/水面/坡地）；
     * 若周围全是墙或宿主正悬空飞行，则直接回退到宿主当前精确位置，绝不把玩家误传到出生点！
     */
    static Vec3 findExitBesideHost(ServerLevel level, Entity host, double preferredDist) {
        float baseYaw = host.getYRot();
        float[] yawOffsets = {0f, 90f, -90f, 180f, 45f, -45f};
        double[] yOffsets = {0.05, 1.0, -1.0};
        for (float yawOff : yawOffsets) {
            Vec3 dir = Vec3.directionFromRotation(0f, baseYaw + yawOff).scale(preferredDist);
            double cx = host.getX() + dir.x;
            double cz = host.getZ() + dir.z;
            for (double dy : yOffsets) {
                double cy = host.getY() + dy;
                if (canStandAt(level, cx, cy, cz)) {
                    return new Vec3(cx, cy, cz);
                }
            }
        }
        return new Vec3(host.getX(), host.getY() + 0.05, host.getZ());
    }

    private static boolean canStandAt(ServerLevel level, double x, double y, double z) {
        BlockPos feet = BlockPos.containing(x, y, z);
        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) return false;
        if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return false;
        BlockPos below = feet.below();
        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                || !level.getFluidState(below).isEmpty();
    }

    static void preparePlayerRegion(ServerLevel level, BodyRegionData data, long slot) {
        if (data.isInitialized(slot)) return;
        BlockPos foundation = new BlockPos(BodyRegionData.centerX(slot), FLOOR_Y - 1, BodyRegionData.centerZ(slot));
        if (level.getBlockState(foundation).is(Blocks.BEDROCK)) {
            data.markInitialized(slot);
            return;
        }
        PlayerBodyAnatomy.build(level, slot);
        level.setBlock(foundation, Blocks.BEDROCK.defaultBlockState(), 3);
        data.markInitialized(slot);
        data.markPlayerAnatomy(slot);
        data.markExpandedPlayerAnatomy(slot);
    }

    /** True female Ascaris lumbricoides anatomical interior (pseudocoelom, triradiate pharynx, nerve ring, straight gut, paired uteri & coiled ovaries). */
    static void makeAscarisEntryRoom(ServerLevel level, long slot) {
        AscarisAnatomyBuilder.build(level, slot);
    }

    private static boolean fail(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable(key));
        return false;
    }
}

