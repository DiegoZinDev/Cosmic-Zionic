package com.zionic.cosmic.fusion;

import com.zionic.core.blockentity.ZioSyncBlockEntity;
import com.zionic.core.energy.ZioLongEnergyStorage;
import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.registry.ZioBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * BlockEntity backing each 4-Tier Fusion Injector. Stores 1 reagent ItemStack and 64-bit ZioLongEnergyStorage.
 */
public class FusionInjectorBlockEntity extends ZioSyncBlockEntity {
    private final ZioTier tier;
    private final ZioLongEnergyStorage energyStorage;
    private final net.neoforged.neoforge.transfer.item.ItemStackResourceHandler automation = new net.neoforged.neoforge.transfer.item.ItemStackResourceHandler() {
        protected ItemStack getStack() { return heldStack; }
        protected void setStack(ItemStack stack) { heldStack = stack; }
        protected int getCapacity(net.neoforged.neoforge.transfer.item.ItemResource resource) { return 1; }
        protected boolean isValid(net.neoforged.neoforge.transfer.item.ItemResource resource) {
            return FusionRecipeRegistry.getAll().stream().anyMatch(r -> r.pedestalIngredients().stream().anyMatch(i -> resource.test(i::test)));
        }
        public int extract(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount,
                           net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            java.util.Objects.checkIndex(index, size());
            net.neoforged.neoforge.transfer.TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return 0;
        }
        protected void onRootCommit(ItemStack original) { markDirtyAndSync(); }
    };
    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> getItemHandler() { return automation; }

    private ItemStack heldStack = ItemStack.EMPTY;

    public FusionInjectorBlockEntity(BlockPos pos, BlockState state) {
        super(ZioBlockEntities.FUSION_INJECTOR.get(), pos, state);
        this.tier = (state.getBlock() instanceof FusionInjectorBlock fib) ? fib.getTier() : ZioTier.PROTO_ZIO;
        this.energyStorage = new ZioLongEnergyStorage(
            this.tier.getBaseBufferCapacity(),
            this.tier.getMaxTransferPerTick(),
            this.tier.getMaxTransferPerTick(),
            this::markDirtyAndSync
        );
    }

    public ZioTier getTier() {
        return tier;
    }

    public ZioLongEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public ItemStack getHeldStack() {
        return heldStack;
    }

    public void setHeldStack(ItemStack stack) {
        this.heldStack = stack == null ? ItemStack.EMPTY : stack;
        markDirtyAndSync();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public ItemStack extractHeldStack() {
        ItemStack current = this.heldStack;
        this.heldStack = ItemStack.EMPTY;
        markDirtyAndSync();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
        return current;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        this.energyStorage.serialize(out);
        if (!this.heldStack.isEmpty()) {
            out.store("pedestal_item", ItemStack.OPTIONAL_CODEC, this.heldStack);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        this.energyStorage.deserialize(in);
        this.heldStack = in.read("pedestal_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }
}
