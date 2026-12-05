package com.zionic.cosmic.energy;

import com.zionic.core.blockentity.ZioSyncBlockEntity;
import com.zionic.cosmic.armor.ZioModularArmorItem;
import com.zionic.cosmic.registry.ZioBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class EnergyRelayBlockEntity extends ZioSyncBlockEntity {
    private BlockPos corePos;
    private boolean output;
    private final int range;
    private final EnergyHandler handler = new EnergyHandler() {
        public long getAmountAsLong() { var c = core(); return c == null ? 0 : c.energy().getAmountAsLong(); }
        public long getCapacityAsLong() { var c = core(); return c == null ? 0 : c.energy().getCapacityAsLong(); }
        public int insert(int amount, TransactionContext tx) {
            if (amount < 0) throw new IllegalArgumentException("Negative transfer");
            var c = core(); return c == null || output ? 0 : c.energy().insert(amount, tx);
        }
        public int extract(int amount, TransactionContext tx) {
            if (amount < 0) throw new IllegalArgumentException("Negative transfer");
            var c = core(); return c == null || !output ? 0 : c.energy().extract(amount, tx);
        }
    };
    public EnergyRelayBlockEntity(BlockPos pos, BlockState state) {
        super(ZioBlockEntities.ENERGY_RELAY.get(), pos, state);
        range = ((EnergyRelayBlock) state.getBlock()).range();
    }
    public EnergyHandler handler() { return handler; }
    public boolean isOutput() { return output; }
    public void toggleOutput() { output = !output; markDirtyAndSync(); }
    public boolean link(BlockPos pos) {
        if (pos.distSqr(worldPosition) > (double) range * range || level == null || !level.hasChunkAt(pos)
            || !(level.getBlockEntity(pos) instanceof EnergyCoreBlockEntity)) return false;
        corePos = pos.immutable(); markDirtyAndSync(); return true;
    }
    private EnergyCoreBlockEntity core() {
        if (corePos == null || level == null || !level.hasChunkAt(corePos)
            || corePos.distSqr(worldPosition) > (double) range * range) return null;
        return level.getBlockEntity(corePos) instanceof EnergyCoreBlockEntity c && c.formed() ? c : null;
    }
    public void serverTick() {
        var core = core();
        if (output && core != null) {
            int budget = 4_000_000;
            for (Direction face : Direction.values()) {
                BlockPos adjacent = worldPosition.relative(face);
                if (budget <= 0 || !level.hasChunkAt(adjacent) || level.getBlockEntity(adjacent) instanceof EnergyRelayBlockEntity) continue;
                EnergyHandler target = level.getCapability(Capabilities.Energy.BLOCK, adjacent, face.getOpposite());
                if (target == null) continue;
                try (var tx = Transaction.openRoot()) {
                    int available = (int) Math.min(budget, handler.getAmountAsLong());
                    int inserted = target.insert(available, tx);
                    if (handler.extract(inserted, tx) == inserted) { tx.commit(); budget -= inserted; }
                }
            }
            chargeNearbyPlayerArmor(core);
        }
        flushPendingSync();
    }

    private void chargeNearbyPlayerArmor(EnergyCoreBlockEntity core) {
        if (level == null || core.energy().getAmountAsLong() <= 0L) return;
        AABB area = new AABB(worldPosition).inflate(16.0);
        var players = level.getEntitiesOfClass(Player.class, area,
            p -> p.isAlive() && p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 256.0);
        for (Player player : players) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack piece = player.getItemBySlot(slot);
                if (!(piece.getItem() instanceof ZioModularArmorItem)) continue;
                long needed = ZioModularArmorItem.getMaxEnergy(piece) - ZioModularArmorItem.getEnergy(piece);
                if (needed <= 0L) continue;
                long pull = core.energy().extractZio(Math.min(needed, 1_000_000L), false);
                if (pull > 0L) ZioModularArmorItem.insertEnergy(piece, pull, false);
            }
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out); out.putBoolean("output", output);
        if (corePos != null) out.putLong("linked_core", corePos.asLong());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in); output = in.getBooleanOr("output", false);
        corePos = in.getLong("linked_core").map(BlockPos::of).orElse(null);
    }
}
