package com.zionic.cosmic.fusion;

import com.zionic.core.blockentity.ZioSyncBlockEntity;
import com.zionic.core.energy.ZioLongEnergyStorage;
import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.registry.ZioBlockEntities;
import com.zionic.fx.camera.ZioCameraManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Server + Client state orchestrator for the ZioNic Fusion Core.
 * Scans nearby FusionInjectorBlockEntities (5-block horizontal, 2-block vertical radius),
 * drains FE transactionally, and synchronizes 3D beam offsets for Iris-compatible rendering.
 */
public class FusionCoreBlockEntity extends ZioSyncBlockEntity {
    public static final int SEARCH_RADIUS_XZ = 5;
    public static final int SEARCH_RADIUS_Y = 2;

    private boolean outputReady;
    private final net.neoforged.neoforge.transfer.item.ItemStackResourceHandler automation = new net.neoforged.neoforge.transfer.item.ItemStackResourceHandler() {
        protected ItemStack getStack() { return catalystStack; }
        protected void setStack(ItemStack stack) { catalystStack = stack; }
        protected int getCapacity(net.neoforged.neoforge.transfer.item.ItemResource resource) { return 1; }
        protected boolean isValid(net.neoforged.neoforge.transfer.item.ItemResource resource) {
            return !isCrafting() && !outputReady && FusionRecipeRegistry.getAll().stream().anyMatch(r -> resource.test(r.catalyst()::test));
        }
        public int extract(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount,
                           net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            java.util.Objects.checkIndex(index, size());
            net.neoforged.neoforge.transfer.TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return outputReady && !isCrafting() ? super.extract(index, resource, amount, transaction) : 0;
        }
        protected void onRootCommit(ItemStack original) {
            if (catalystStack.isEmpty()) outputReady = false;
            markDirtyAndSync();
        }
    };
    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> getItemHandler() { return automation; }

    private ItemStack catalystStack = ItemStack.EMPTY;
    private Identifier activeRecipeId = null;
    private ZioTier activeTier = ZioTier.PROTO_ZIO;
    private long energyInvested = 0L;
    private long totalEnergyTarget = 0L;
    private int progressTicks = 0;
    private int durationTarget = 100;
    private List<BlockPos> activeInjectorOffsets = Collections.emptyList();
    private boolean wasCraftingClient = false;

    public FusionCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ZioBlockEntities.FUSION_CORE.get(), pos, state);
    }

    public ItemStack getCatalystStack() {
        return catalystStack;
    }

    public void setCatalystStack(ItemStack stack) {
        this.outputReady = false;
        this.catalystStack = stack == null ? ItemStack.EMPTY : stack;
        markDirtyAndSync();
        flushImmediateUpdate();
    }

    public ItemStack extractCatalystStack() {
        this.outputReady = false;
        ItemStack out = this.catalystStack;
        this.catalystStack = ItemStack.EMPTY;
        resetCrafting();
        flushImmediateUpdate();
        return out;
    }

    public boolean isCrafting() {
        return activeRecipeId != null && durationTarget > 0;
    }

    public ZioTier getActiveTier() {
        return activeTier;
    }

    public float getProgressRatio() {
        if (!isCrafting() || durationTarget <= 0) return 0.0f;
        float tickRatio = (float) progressTicks / (float) durationTarget;
        float energyRatio = totalEnergyTarget <= 0L ? 1.0f : (float) ((double) energyInvested / (double) totalEnergyTarget);
        return Math.clamp(Math.min(tickRatio, energyRatio), 0.0f, 1.0f);
    }

    public List<BlockPos> getActiveInjectorOffsets() {
        return activeInjectorOffsets;
    }

    public void clientTick() {
        boolean nowCrafting = isCrafting();
        if (wasCraftingClient && !nowCrafting && !catalystStack.isEmpty()) {
            // Craft just completed on client — subtle cosmic shockwave shake!
            ZioCameraManager.addTrauma(0.35f + activeTier.getLevel() * 0.12f);
        }
        wasCraftingClient = nowCrafting;
    }

    public void serverTick(ServerLevel level) {
        if (!isCrafting()) {
            if (!outputReady && level.getGameTime() % 10L == 0L) tryStartFusion(null);
            flushPendingSync();
            return;
        }

        FusionRecipe recipe = FusionRecipeRegistry.getById(activeRecipeId);
        if (recipe == null) {
            resetCrafting();
            flushPendingSync();
            return;
        }

        List<FusionInjectorBlockEntity> candidates = new ArrayList<>();
        for (BlockPos offset : activeInjectorOffsets) {
            BlockPos pos = worldPosition.offset(offset);
            // Pause at chunk boundaries; unloading must not erase invested energy.
            if (!level.hasChunkAt(pos)) { flushPendingSync(); return; }
            if (level.getBlockEntity(pos) instanceof FusionInjectorBlockEntity injector) candidates.add(injector);
        }
        List<FusionInjectorBlockEntity> matched = recipe.matchInjectors(this.catalystStack, candidates);
        if (matched == null) {
            // Reagent removed mid-fusion -> abort safely without losing energy already inside injectors
            resetCrafting();
            flushPendingSync();
            return;
        }

        // Pull FE evenly across matched injectors
        long remainingFe = Math.max(0L, recipe.totalEnergyFe() - this.energyInvested);
        if (remainingFe > 0L) {
            long perTickBudget = Math.max(1L, recipe.totalEnergyFe() / Math.max(1, recipe.durationTicks() / 2));
            long maxToPullNow = Math.min(remainingFe, perTickBudget);
            long perInjectorShare = Math.max(1L, (maxToPullNow + matched.size() - 1) / matched.size());

            for (FusionInjectorBlockEntity inj : matched) {
                if (remainingFe <= 0L) break;
                long pull = Math.min(remainingFe, perInjectorShare);
                long extracted = inj.getEnergyStorage().extractZio(pull, false);
                if (extracted > 0L) {
                    this.energyInvested += extracted;
                    remainingFe -= extracted;
                }
            }
        }

        // Advance fusion progress once energy keeps pace with timeline
        double energyFraction = recipe.totalEnergyFe() <= 0L
            ? 1.0
            : (double) this.energyInvested / (double) recipe.totalEnergyFe();
        int maxAllowedTick = (int) Math.floor(energyFraction * recipe.durationTicks());
        if (this.progressTicks < maxAllowedTick) {
            this.progressTicks++;
        }

        if (level.getGameTime() % 5L == 0L) {
            markDirtyAndSync();
        }

        // Complete Cosmic Fusion!
        if (this.energyInvested >= recipe.totalEnergyFe() && this.progressTicks >= recipe.durationTicks()) {
            for (FusionInjectorBlockEntity inj : matched) {
                ItemStack s = inj.getHeldStack();
                s.shrink(1);
                inj.setHeldStack(s.isEmpty() ? ItemStack.EMPTY : s);
            }
            this.catalystStack = recipe.result();
            this.outputReady = true;
            level.sendParticles(
                ParticleTypes.END_ROD,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.65,
                worldPosition.getZ() + 0.5,
                45,
                0.6, 0.6, 0.6,
                0.15
            );
            level.playSound(
                null,
                worldPosition,
                SoundEvents.END_PORTAL_SPAWN,
                SoundSource.BLOCKS,
                0.85f,
                1.15f
            );
            resetCrafting();
            flushImmediateUpdate();
            return;
        }

        flushPendingSync();
    }

    public boolean tryStartFusion(Player initiator) {
        if (this.level == null || this.level.isClientSide() || this.catalystStack.isEmpty() || outputReady || isCrafting()) {
            return false;
        }

        List<FusionInjectorBlockEntity> candidates = scanNearbyInjectors();
        for (FusionRecipe recipe : FusionRecipeRegistry.getAll()) {
            List<FusionInjectorBlockEntity> matched = recipe.matchInjectors(this.catalystStack, candidates);
            if (matched != null) {
                this.activeRecipeId = recipe.id();
                this.activeTier = recipe.minimumTier();
                this.energyInvested = 0L;
                this.totalEnergyTarget = recipe.totalEnergyFe();
                this.progressTicks = 0;
                this.durationTarget = recipe.durationTicks();

                List<BlockPos> rels = new ArrayList<>(matched.size());
                for (FusionInjectorBlockEntity inj : matched) {
                    rels.add(inj.getBlockPos().subtract(this.worldPosition));
                }
                this.activeInjectorOffsets = rels;
                markDirtyAndSync();
                flushImmediateUpdate();

                if (initiator != null) {
                    initiator.sendOverlayMessage(
                        Component.literal("[ZioNic Fusion] Initiating ")
                            .withStyle(activeTier.getChatColor())
                            .append(recipe.result().getHoverName().copy().withStyle(ChatFormatting.WHITE))
                            .append(Component.literal(" (" + ZioLongEnergyStorage.formatCompactFe(recipe.totalEnergyFe()) + ")").withStyle(ChatFormatting.GRAY))
                    );
                }
                return true;
            }
        }
        return false;
    }

    public void sendStatusMessage(Player player) {
        if (isCrafting()) {
            int pct = Math.round(getProgressRatio() * 100.0f);
            player.sendOverlayMessage(
                Component.literal("[ZioNic Fusion: " + pct + "%] ")
                    .withStyle(activeTier.getChatColor())
                    .append(Component.literal(ZioLongEnergyStorage.formatCompactFe(energyInvested) + " / " + ZioLongEnergyStorage.formatCompactFe(totalEnergyTarget)).withStyle(ChatFormatting.WHITE))
            );
        } else {
            String cat = catalystStack.isEmpty() ? "Empty" : catalystStack.getHoverName().getString();
            int injectorsFound = scanNearbyInjectors().size();
            player.sendOverlayMessage(
                Component.literal("[ZioNic Fusion Core] ")
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
                    .append(Component.literal("Catalyst: " + cat + " | Nearby Injectors: " + injectorsFound + " (Shift+Right-Click to extract)").withStyle(ChatFormatting.GRAY))
            );
        }
    }

    private List<FusionInjectorBlockEntity> scanNearbyInjectors() {
        if (this.level == null) return Collections.emptyList();
        List<FusionInjectorBlockEntity> list = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = -SEARCH_RADIUS_Y; dy <= SEARCH_RADIUS_Y; dy++) {
            for (int dx = -SEARCH_RADIUS_XZ; dx <= SEARCH_RADIUS_XZ; dx++) {
                for (int dz = -SEARCH_RADIUS_XZ; dz <= SEARCH_RADIUS_XZ; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    cursor.set(worldPosition.getX() + dx, worldPosition.getY() + dy, worldPosition.getZ() + dz);
                    if (!this.level.hasChunkAt(cursor)) continue;
                    if (this.level.getBlockEntity(cursor) instanceof FusionInjectorBlockEntity inj) {
                        list.add(inj);
                    }
                }
            }
        }
        return list;
    }

    private void resetCrafting() {
        this.activeRecipeId = null;
        this.energyInvested = 0L;
        this.totalEnergyTarget = 0L;
        this.progressTicks = 0;
        this.durationTarget = 100;
        this.activeInjectorOffsets = Collections.emptyList();
        markDirtyAndSync();
    }

    private void flushImmediateUpdate() {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("output_ready", outputReady);
        if (!this.catalystStack.isEmpty()) {
            out.store("catalyst_item", ItemStack.OPTIONAL_CODEC, this.catalystStack);
        }
        if (this.activeRecipeId != null) {
            out.putString("active_recipe", this.activeRecipeId.toString());
            out.putInt("active_tier", this.activeTier.getLevel());
            out.putLong("energy_invested", this.energyInvested);
            out.putLong("energy_target", this.totalEnergyTarget);
            out.putInt("progress_ticks", this.progressTicks);
            out.putInt("duration_target", this.durationTarget);

            int[] packed = new int[this.activeInjectorOffsets.size() * 3];
            for (int i = 0; i < this.activeInjectorOffsets.size(); i++) {
                BlockPos p = this.activeInjectorOffsets.get(i);
                packed[i * 3] = p.getX();
                packed[i * 3 + 1] = p.getY();
                packed[i * 3 + 2] = p.getZ();
            }
            out.putIntArray("active_injectors", packed);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        outputReady = in.getBooleanOr("output_ready", false);
        this.catalystStack = in.read("catalyst_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        String recipeStr = in.getStringOr("active_recipe", "");
        if (!recipeStr.isEmpty()) {
            this.activeRecipeId = Identifier.tryParse(recipeStr);
            this.activeTier = ZioTier.byLevel(in.getIntOr("active_tier", 0));
            this.energyInvested = in.getLongOr("energy_invested", 0L);
            this.totalEnergyTarget = in.getLongOr("energy_target", 1L);
            this.progressTicks = in.getIntOr("progress_ticks", 0);
            this.durationTarget = in.getIntOr("duration_target", 100);

            int[] packed = in.getIntArray("active_injectors").orElse(new int[0]);
            List<BlockPos> offsets = new ArrayList<>(packed.length / 3);
            for (int i = 0; i + 2 < packed.length; i += 3) {
                offsets.add(new BlockPos(packed[i], packed[i + 1], packed[i + 2]));
            }
            this.activeInjectorOffsets = offsets;
        } else {
            this.activeRecipeId = null;
            this.activeInjectorOffsets = Collections.emptyList();
        }
    }
}
