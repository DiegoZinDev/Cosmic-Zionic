package com.zionic.core.energy;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.math.BigInteger;

/**
 * Transaction-safe 64-bit long (up to 9.22 Quintillion FE) + optional BigInteger Sgardian overflow
 * energy container built natively on NeoForge 26.1.2's SnapshotJournal and ValueInput/ValueOutput.
 */
public class ZioLongEnergyStorage extends SnapshotJournal<BigInteger> implements IZioEnergyStorage, ValueIOSerializable {
    private long energy;
    private long capacity;
    private final int maxInsert;
    private final int maxExtract;
    private final Runnable onChangedCallback;
    private BigInteger sgardianOverflow = BigInteger.ZERO;
    private final boolean allowUnboundedOverflow;

    public ZioLongEnergyStorage(long capacity, int maxInsert, int maxExtract, Runnable onChangedCallback) {
        this(capacity, maxInsert, maxExtract, false, onChangedCallback);
    }

    public ZioLongEnergyStorage(
        long capacity,
        int maxInsert,
        int maxExtract,
        boolean allowUnboundedOverflow,
        Runnable onChangedCallback
    ) {
        this.capacity = Math.max(0L, capacity);
        this.maxInsert = Math.max(0, maxInsert);
        this.maxExtract = Math.max(0, maxExtract);
        this.allowUnboundedOverflow = allowUnboundedOverflow;
        this.onChangedCallback = onChangedCallback != null ? onChangedCallback : () -> {};
    }

    @Override
    protected BigInteger createSnapshot() { return getBigEnergyStored(); }

    private void assign(BigInteger total) {
        total = total.max(BigInteger.ZERO).min(getBigMaxCapacity());
        this.energy = total.min(BigInteger.valueOf(capacity)).longValue();
        this.sgardianOverflow = total.subtract(BigInteger.valueOf(energy));
    }

    @Override
    protected void revertToSnapshot(BigInteger snapshot) { assign(snapshot); }

    @Override
    protected void onRootCommit(BigInteger originalState) {
        if (!originalState.equals(getBigEnergyStored())) onChangedCallback.run();
    }

    @Override
    public long getAmountAsLong() { return getBigEnergyStored().min(BigInteger.valueOf(Long.MAX_VALUE)).longValue(); }

    @Override
    public long getCapacityAsLong() { return allowUnboundedOverflow ? Long.MAX_VALUE : capacity; }

    public void restoreEnergy(BigInteger value) {
        assign(value);
        onChangedCallback.run();
    }

    public void setEnergyDirect(long value) {
        BigInteger before = getBigEnergyStored();
        assign(BigInteger.valueOf(value));
        if (!before.equals(getBigEnergyStored())) onChangedCallback.run();
    }

    public void setCapacity(long newCapacity) {
        BigInteger total = getBigEnergyStored();
        this.capacity = Math.max(0L, newCapacity);
        assign(total);
        onChangedCallback.run();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (amount < 0) throw new IllegalArgumentException("Negative energy transfer");
        int accepted = (int) Math.min(Math.min(amount, maxInsert), insertZio(amount, true));
        if (accepted > 0) {
            updateSnapshots(transaction);
            assign(getBigEnergyStored().add(BigInteger.valueOf(accepted)));
        }
        return accepted;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        if (amount < 0) throw new IllegalArgumentException("Negative energy transfer");
        int extracted = (int) Math.min(Math.min(amount, maxExtract), extractZio(amount, true));
        if (extracted > 0) {
            updateSnapshots(transaction);
            assign(getBigEnergyStored().subtract(BigInteger.valueOf(extracted)));
        }
        return extracted;
    }

    @Override
    public long insertZio(long maxReceive, boolean simulate) {
        if (maxReceive <= 0) return 0;
        long accepted = getBigMaxCapacity().subtract(getBigEnergyStored()).min(BigInteger.valueOf(maxReceive)).longValue();
        if (accepted > 0 && !simulate) {
            assign(getBigEnergyStored().add(BigInteger.valueOf(accepted)));
            onChangedCallback.run();
        }
        return accepted;
    }

    @Override
    public long extractZio(long maxPull, boolean simulate) {
        if (maxPull <= 0) return 0;
        long extracted = getBigEnergyStored().min(BigInteger.valueOf(maxPull)).longValue();
        if (extracted > 0 && !simulate) {
            assign(getBigEnergyStored().subtract(BigInteger.valueOf(extracted)));
            onChangedCallback.run();
        }
        return extracted;
    }

    public boolean consumeInternal(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative energy consumption");
        if (extractZio(amount, true) != amount) return false;
        extractZio(amount, false);
        return true;
    }

    @Override
    public BigInteger getBigEnergyStored() {
        return BigInteger.valueOf(this.energy).add(this.sgardianOverflow);
    }

    @Override
    public BigInteger getBigMaxCapacity() {
        // shortcut: Tier 9 uses a finite 9.22e24 FE ceiling, add an explicit infinity contract before removing it.
        return allowUnboundedOverflow
            ? BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(1_000_000L))
            : BigInteger.valueOf(this.capacity);
    }

    @Override
    public void serialize(ValueOutput out) {
        out.putLong("zio_energy", this.energy);
        out.putLong("zio_capacity", this.capacity);
        if (allowUnboundedOverflow && !sgardianOverflow.equals(BigInteger.ZERO)) {
            out.putString("zio_overflow", sgardianOverflow.toString());
        }
    }

    @Override
    public void deserialize(ValueInput in) {
        // Capacity is defined by the machine, never by untrusted saved data.
        BigInteger overflow = BigInteger.ZERO;
        if (allowUnboundedOverflow) {
            try { overflow = new BigInteger(in.getStringOr("zio_overflow", "0")).max(BigInteger.ZERO); }
            catch (NumberFormatException ignored) { overflow = BigInteger.ZERO; }
        }
        assign(BigInteger.valueOf(Math.max(0L, in.getLongOr("zio_energy", 0L))).add(overflow));
    }

    public static String formatCompactFe(long fe) {
        if (fe >= 1_000_000_000_000_000_000L) return String.format("%.2f EFE", fe / 1e18);
        if (fe >= 1_000_000_000_000_000L) return String.format("%.2f PFE", fe / 1e15);
        if (fe >= 1_000_000_000_000L) return String.format("%.2f TFE", fe / 1e12);
        if (fe >= 1_000_000_000L) return String.format("%.2f GFE", fe / 1e9);
        if (fe >= 1_000_000L) return String.format("%.2f MFE", fe / 1e6);
        if (fe >= 1_000L) return String.format("%.1f kFE", fe / 1e3);
        return fe + " FE";
    }
}
