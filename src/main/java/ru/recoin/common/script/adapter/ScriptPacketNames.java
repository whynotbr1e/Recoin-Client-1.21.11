package ru.recoin.common.script.adapter;

import lombok.experimental.UtilityClass;
import net.minecraft.network.packet.c2s.common.ClientOptionsC2SPacket;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.common.CookieResponseC2SPacket;
import net.minecraft.network.packet.c2s.common.CustomClickActionC2SPacket;
import net.minecraft.network.packet.c2s.common.CustomPayloadC2SPacket;
import net.minecraft.network.packet.c2s.common.KeepAliveC2SPacket;
import net.minecraft.network.packet.c2s.common.ResourcePackStatusC2SPacket;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.network.packet.s2c.common.*;
import net.minecraft.network.packet.s2c.play.*;

import java.util.HashMap;
import java.util.Map;

@UtilityClass
public class ScriptPacketNames {
    private final Map<Class<?>, String> NAMES = new HashMap<>();
    private final ClassValue<String> CACHE = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> type) {
            for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
                String name = NAMES.get(current);
                if (name != null) return name;
            }
            return type.getSimpleName().isEmpty() ? "Packet" : type.getSimpleName();
        }
    };

    static {
        put(TeleportConfirmC2SPacket.class, "ServerboundAcceptTeleportationPacket");
        put(QueryBlockNbtC2SPacket.class, "ServerboundBlockEntityTagQueryPacket");
        put(UpdateDifficultyC2SPacket.class, "ServerboundChangeDifficultyPacket");
        put(CommandExecutionC2SPacket.class, "ServerboundChatCommandPacket");
        put(ChatCommandSignedC2SPacket.class, "ServerboundChatCommandSignedPacket");
        put(ChangeGameModeC2SPacket.class, "ServerboundChangeGameModePacket");
        put(ClientTickEndC2SPacket.class, "ServerboundClientTickEndPacket");
        put(AcknowledgeChunksC2SPacket.class, "ServerboundChunkBatchReceivedPacket");
        put(AcknowledgeReconfigurationC2SPacket.class, "ServerboundConfigurationAcknowledgedPacket");
        put(ClientStatusC2SPacket.class, "ServerboundClientCommandPacket");
        put(ChatMessageC2SPacket.class, "ServerboundChatPacket");
        put(CloseHandledScreenC2SPacket.class, "ServerboundContainerClosePacket");
        put(RequestCommandCompletionsC2SPacket.class, "ServerboundCommandSuggestionPacket");
        put(SlotChangedStateC2SPacket.class, "ServerboundContainerSlotStateChangedPacket");
        put(BookUpdateC2SPacket.class, "ServerboundEditBookPacket");
        put(ClickSlotC2SPacket.class, "ServerboundContainerClickPacket");
        put(ButtonClickC2SPacket.class, "ServerboundContainerButtonClickPacket");
        put(JigsawGeneratingC2SPacket.class, "ServerboundJigsawGeneratePacket");
        put(UpdateDifficultyLockC2SPacket.class, "ServerboundLockDifficultyPacket");
        put(MessageAcknowledgmentC2SPacket.class, "ServerboundChatAckPacket");
        put(PlayerSessionC2SPacket.class, "ServerboundChatSessionUpdatePacket");
        put(QueryEntityNbtC2SPacket.class, "ServerboundEntityTagQueryPacket");
        put(PlayerInteractEntityC2SPacket.class, "ServerboundInteractPacket");
        put(VehicleMoveC2SPacket.class, "ServerboundMoveVehiclePacket");
        put(PickItemFromEntityC2SPacket.class, "ServerboundPickItemFromEntityPacket");
        put(PlayerMoveC2SPacket.class, "ServerboundMovePlayerPacket");
        put(PlayerMoveC2SPacket.Full.class, "ServerboundMovePlayerPacket.PosRot");
        put(PlayerMoveC2SPacket.PositionAndOnGround.class, "ServerboundMovePlayerPacket.Pos");
        put(PlayerMoveC2SPacket.LookAndOnGround.class, "ServerboundMovePlayerPacket.Rot");
        put(PlayerMoveC2SPacket.OnGroundOnly.class, "ServerboundMovePlayerPacket.StatusOnly");
        put(CraftRequestC2SPacket.class, "ServerboundPlaceRecipePacket");
        put(BoatPaddleStateC2SPacket.class, "ServerboundPaddleBoatPacket");
        put(ClientCommandC2SPacket.class, "ServerboundPlayerCommandPacket");
        put(PlayerActionC2SPacket.class, "ServerboundPlayerActionPacket");
        put(UpdatePlayerAbilitiesC2SPacket.class, "ServerboundPlayerAbilitiesPacket");
        put(PickItemFromBlockC2SPacket.class, "ServerboundPickItemFromBlockPacket");
        put(RecipeBookDataC2SPacket.class, "ServerboundRecipeBookSeenRecipePacket");
        put(RecipeCategoryOptionsC2SPacket.class, "ServerboundRecipeBookChangeSettingsPacket");
        put(BundleItemSelectedC2SPacket.class, "ServerboundSelectBundleItemPacket");
        put(RenameItemC2SPacket.class, "ServerboundRenameItemPacket");
        put(PlayerLoadedC2SPacket.class, "ServerboundPlayerLoadedPacket");
        put(SelectMerchantTradeC2SPacket.class, "ServerboundSelectTradePacket");
        put(PlayerInputC2SPacket.class, "ServerboundPlayerInputPacket");
        put(CreativeInventoryActionC2SPacket.class, "ServerboundSetCreativeModeSlotPacket");
        put(UpdateSelectedSlotC2SPacket.class, "ServerboundSetCarriedItemPacket");
        put(UpdateJigsawC2SPacket.class, "ServerboundSetJigsawBlockPacket");
        put(AdvancementTabC2SPacket.class, "ServerboundSeenAdvancementsPacket");
        put(UpdateCommandBlockC2SPacket.class, "ServerboundSetCommandBlockPacket");
        put(SpectatorTeleportC2SPacket.class, "ServerboundTeleportToEntityPacket");
        put(UpdateBeaconC2SPacket.class, "ServerboundSetBeaconPacket");
        put(UpdateCommandBlockMinecartC2SPacket.class, "ServerboundSetCommandMinecartPacket");
        put(PlayerInteractItemC2SPacket.class, "ServerboundUseItemPacket");
        put(UpdateStructureBlockC2SPacket.class, "ServerboundSetStructureBlockPacket");
        put(PlayerInteractBlockC2SPacket.class, "ServerboundUseItemOnPacket");
        put(UpdateSignC2SPacket.class, "ServerboundSignUpdatePacket");
        put(HandSwingC2SPacket.class, "ServerboundSwingPacket");
        put(KeepAliveC2SPacket.class, "ServerboundKeepAlivePacket");
        put(CommonPongC2SPacket.class, "ServerboundPongPacket");
        put(CustomPayloadC2SPacket.class, "ServerboundCustomPayloadPacket");
        put(ClientOptionsC2SPacket.class, "ServerboundClientInformationPacket");
        put(CustomClickActionC2SPacket.class, "ServerboundCustomClickActionPacket");
        put(ResourcePackStatusC2SPacket.class, "ServerboundResourcePackPacket");
        put(CookieResponseC2SPacket.class, "ServerboundCookieResponsePacket");

        put(EntityAnimationS2CPacket.class, "ClientboundAnimatePacket");
        put(BlockEventS2CPacket.class, "ClientboundBlockEventPacket");
        put(BlockEntityUpdateS2CPacket.class, "ClientboundBlockEntityDataPacket");
        put(EntitySpawnS2CPacket.class, "ClientboundAddEntityPacket");
        put(PlayerActionResponseS2CPacket.class, "ClientboundBlockChangedAckPacket");
        put(StatisticsS2CPacket.class, "ClientboundAwardStatsPacket");
        put(DifficultyS2CPacket.class, "ClientboundChangeDifficultyPacket");
        put(BlockBreakingProgressS2CPacket.class, "ClientboundBlockDestructionPacket");
        put(BundleS2CPacket.class, "ClientboundBundlePacket");
        put(StartChunkSendS2CPacket.class, "ClientboundChunkBatchStartPacket");
        put(ClearTitleS2CPacket.class, "ClientboundClearTitlesPacket");
        put(BlockUpdateS2CPacket.class, "ClientboundBlockUpdatePacket");
        put(BossBarS2CPacket.class, "ClientboundBossEventPacket");
        put(ChunkSentS2CPacket.class, "ClientboundChunkBatchFinishedPacket");
        put(ChunkBiomeDataS2CPacket.class, "ClientboundChunksBiomesPacket");
        put(CloseScreenS2CPacket.class, "ClientboundContainerClosePacket");
        put(InventoryS2CPacket.class, "ClientboundContainerSetContentPacket");
        put(ScreenHandlerSlotUpdateS2CPacket.class, "ClientboundContainerSetSlotPacket");
        put(CooldownUpdateS2CPacket.class, "ClientboundCooldownPacket");
        put(ChatSuggestionsS2CPacket.class, "ClientboundCustomChatCompletionsPacket");
        put(DebugSampleS2CPacket.class, "ClientboundDebugSamplePacket");
        put(EntityStatusS2CPacket.class, "ClientboundEntityEventPacket");
        put(RemoveMessageS2CPacket.class, "ClientboundDeleteChatPacket");
        put(CommandTreeS2CPacket.class, "ClientboundCommandsPacket");
        put(CommandSuggestionsS2CPacket.class, "ClientboundCommandSuggestionsPacket");
        put(ProfilelessChatMessageS2CPacket.class, "ClientboundDisguisedChatPacket");
        put(ScreenHandlerPropertyUpdateS2CPacket.class, "ClientboundContainerSetDataPacket");
        put(GameStateChangeS2CPacket.class, "ClientboundGameEventPacket");
        put(WorldBorderInitializeS2CPacket.class, "ClientboundInitializeBorderPacket");
        put(EntityDamageS2CPacket.class, "ClientboundDamageEventPacket");
        put(DamageTiltS2CPacket.class, "ClientboundHurtAnimationPacket");
        put(ChunkDataS2CPacket.class, "ClientboundLevelChunkWithLightPacket");
        put(UnloadChunkS2CPacket.class, "ClientboundForgetLevelChunkPacket");
        put(EntityPositionSyncS2CPacket.class, "ClientboundEntityPositionSyncPacket");
        put(WorldEventS2CPacket.class, "ClientboundLevelEventPacket");
        put(LightUpdateS2CPacket.class, "ClientboundLightUpdatePacket");
        put(ExplosionS2CPacket.class, "ClientboundExplodePacket");
        put(SetTradeOffersS2CPacket.class, "ClientboundMerchantOffersPacket");
        put(OpenMountScreenS2CPacket.class, "ClientboundMountScreenOpenPacket");
        put(GameJoinS2CPacket.class, "ClientboundLoginPacket");
        put(OpenWrittenBookS2CPacket.class, "ClientboundOpenBookPacket");
        put(EntityS2CPacket.class, "ClientboundMoveEntityPacket");
        put(EntityS2CPacket.MoveRelative.class, "ClientboundMoveEntityPacket.Pos");
        put(EntityS2CPacket.Rotate.class, "ClientboundMoveEntityPacket.Rot");
        put(EntityS2CPacket.RotateAndMoveRelative.class, "ClientboundMoveEntityPacket.PosRot");
        put(MapUpdateS2CPacket.class, "ClientboundMapItemDataPacket");
        put(ParticleS2CPacket.class, "ClientboundLevelParticlesPacket");
        put(SignEditorOpenS2CPacket.class, "ClientboundOpenSignEditorPacket");
        put(VehicleMoveS2CPacket.class, "ClientboundMoveVehiclePacket");
        put(CraftFailedResponseS2CPacket.class, "ClientboundPlaceGhostRecipePacket");
        put(MoveMinecartAlongTrackS2CPacket.class, "ClientboundMoveMinecartPacket");
        put(EnterCombatS2CPacket.class, "ClientboundPlayerCombatEnterPacket");
        put(PlayerAbilitiesS2CPacket.class, "ClientboundPlayerAbilitiesPacket");
        put(EndCombatS2CPacket.class, "ClientboundPlayerCombatEndPacket");
        put(PlayerRemoveS2CPacket.class, "ClientboundPlayerInfoRemovePacket");
        put(ChatMessageS2CPacket.class, "ClientboundPlayerChatPacket");
        put(PlayerPositionLookS2CPacket.class, "ClientboundPlayerPositionPacket");
        put(LookAtS2CPacket.class, "ClientboundPlayerLookAtPacket");
        put(ProjectilePowerS2CPacket.class, "ClientboundProjectilePowerPacket");
        put(RecipeBookRemoveS2CPacket.class, "ClientboundRecipeBookRemovePacket");
        put(EntitiesDestroyS2CPacket.class, "ClientboundRemoveEntitiesPacket");
        put(RecipeBookSettingsS2CPacket.class, "ClientboundRecipeBookSettingsPacket");
        put(OpenScreenS2CPacket.class, "ClientboundOpenScreenPacket");
        put(DeathMessageS2CPacket.class, "ClientboundPlayerCombatKillPacket");
        put(RecipeBookAddS2CPacket.class, "ClientboundRecipeBookAddPacket");
        put(ScoreboardScoreResetS2CPacket.class, "ClientboundResetScorePacket");
        put(EntitySetHeadYawS2CPacket.class, "ClientboundRotateHeadPacket");
        put(PlayerListS2CPacket.class, "ClientboundPlayerInfoUpdatePacket");
        put(SelectAdvancementTabS2CPacket.class, "ClientboundSelectAdvancementsTabPacket");
        put(RemoveEntityStatusEffectS2CPacket.class, "ClientboundRemoveMobEffectPacket");
        put(PlayerRotationS2CPacket.class, "ClientboundPlayerRotationPacket");
        put(PlayerRespawnS2CPacket.class, "ClientboundRespawnPacket");
        put(WorldBorderCenterChangedS2CPacket.class, "ClientboundSetBorderCenterPacket");
        put(OverlayMessageS2CPacket.class, "ClientboundSetActionBarTextPacket");
        put(ChunkDeltaUpdateS2CPacket.class, "ClientboundSectionBlocksUpdatePacket");
        put(ServerMetadataS2CPacket.class, "ClientboundServerDataPacket");
        put(WorldBorderSizeChangedS2CPacket.class, "ClientboundSetBorderSizePacket");
        put(SetCursorItemS2CPacket.class, "ClientboundSetCursorItemPacket");
        put(SetCameraEntityS2CPacket.class, "ClientboundSetCameraPacket");
        put(WorldBorderInterpolateSizeS2CPacket.class, "ClientboundSetBorderLerpSizePacket");
        put(EntityAttachS2CPacket.class, "ClientboundSetEntityLinkPacket");
        put(WorldBorderWarningTimeChangedS2CPacket.class, "ClientboundSetBorderWarningDelayPacket");
        put(WorldBorderWarningBlocksChangedS2CPacket.class, "ClientboundSetBorderWarningDistancePacket");
        put(ScoreboardDisplayS2CPacket.class, "ClientboundSetDisplayObjectivePacket");
        put(ChunkLoadDistanceS2CPacket.class, "ClientboundSetChunkCacheRadiusPacket");
        put(ChunkRenderDistanceCenterS2CPacket.class, "ClientboundSetChunkCacheCenterPacket");
        put(PlayerSpawnPositionS2CPacket.class, "ClientboundSetDefaultSpawnPositionPacket");
        put(HealthUpdateS2CPacket.class, "ClientboundSetHealthPacket");
        put(UpdateSelectedSlotS2CPacket.class, "ClientboundSetHeldSlotPacket");
        put(EntityTrackerUpdateS2CPacket.class, "ClientboundSetEntityDataPacket");
        put(EntityEquipmentUpdateS2CPacket.class, "ClientboundSetEquipmentPacket");
        put(ExperienceBarUpdateS2CPacket.class, "ClientboundSetExperiencePacket");
        put(EntityVelocityUpdateS2CPacket.class, "ClientboundSetEntityMotionPacket");
        put(EntityPassengersSetS2CPacket.class, "ClientboundSetPassengersPacket");
        put(SimulationDistanceS2CPacket.class, "ClientboundSetSimulationDistancePacket");
        put(SubtitleS2CPacket.class, "ClientboundSetSubtitleTextPacket");
        put(WorldTimeUpdateS2CPacket.class, "ClientboundSetTimePacket");
        put(ScoreboardScoreUpdateS2CPacket.class, "ClientboundSetScorePacket");
        put(TitleS2CPacket.class, "ClientboundSetTitleTextPacket");
        put(ScoreboardObjectiveUpdateS2CPacket.class, "ClientboundSetObjectivePacket");
        put(TeamS2CPacket.class, "ClientboundSetPlayerTeamPacket");
        put(StopSoundS2CPacket.class, "ClientboundStopSoundPacket");
        put(SetPlayerInventoryS2CPacket.class, "ClientboundSetPlayerInventoryPacket");
        put(TitleFadeS2CPacket.class, "ClientboundSetTitlesAnimationPacket");
        put(GameMessageS2CPacket.class, "ClientboundSystemChatPacket");
        put(EnterReconfigurationS2CPacket.class, "ClientboundStartConfigurationPacket");
        put(NbtQueryResponseS2CPacket.class, "ClientboundTagQueryPacket");
        put(PlaySoundFromEntityS2CPacket.class, "ClientboundSoundEntityPacket");
        put(TickStepS2CPacket.class, "ClientboundTickingStepPacket");
        put(PlaySoundS2CPacket.class, "ClientboundSoundPacket");
        put(PlayerListHeaderS2CPacket.class, "ClientboundTabListPacket");
        put(UpdateTickRateS2CPacket.class, "ClientboundTickingStatePacket");
        put(EntityPositionS2CPacket.class, "ClientboundTeleportEntityPacket");
        put(EntityAttributesS2CPacket.class, "ClientboundUpdateAttributesPacket");
        put(AdvancementUpdateS2CPacket.class, "ClientboundUpdateAdvancementsPacket");
        put(SynchronizeRecipesS2CPacket.class, "ClientboundUpdateRecipesPacket");
        put(ItemPickupAnimationS2CPacket.class, "ClientboundTakeItemEntityPacket");
        put(EntityStatusEffectS2CPacket.class, "ClientboundUpdateMobEffectPacket");
        put(CommonPingS2CPacket.class, "ClientboundPingPacket");
        put(KeepAliveS2CPacket.class, "ClientboundKeepAlivePacket");
        put(ServerLinksS2CPacket.class, "ClientboundServerLinksPacket");
        put(CustomPayloadS2CPacket.class, "ClientboundCustomPayloadPacket");
        put(StoreCookieS2CPacket.class, "ClientboundStoreCookiePacket");
        put(SynchronizeTagsS2CPacket.class, "ClientboundUpdateTagsPacket");
        put(ResourcePackSendS2CPacket.class, "ClientboundResourcePackPushPacket");
        put(ResourcePackRemoveS2CPacket.class, "ClientboundResourcePackPopPacket");
        put(DisconnectS2CPacket.class, "ClientboundDisconnectPacket");
        put(ServerTransferS2CPacket.class, "ClientboundTransferPacket");
        put(CookieRequestS2CPacket.class, "ClientboundCookieRequestPacket");
    }

    private void put(Class<?> type, String name) {
        NAMES.put(type, name);
    }

    public String of(Object packet) {
        if (packet == null) return "";
        if (packet instanceof PlayerInteractEntityC2SPacket interact && interact.type != null
                && interact.type.getType() == PlayerInteractEntityC2SPacket.InteractType.ATTACK) {
            return "ServerboundAttackPacket";
        }
        return CACHE.get(packet.getClass());
    }
}
