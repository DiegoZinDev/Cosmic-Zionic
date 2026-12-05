package com.zionic.core.energy;
import java.math.BigInteger;
import net.neoforged.neoforge.transfer.transaction.Transaction;
public final class EnergyRegression {
    public static void main(String[] args) {
        int[] changes = {0};
        var storage = new ZioLongEnergyStorage(10, 100, 100, true, () -> changes[0]++);
        try (var tx = Transaction.openRoot()) {
            assert storage.insert(25, tx) == 25;
            assert storage.getBigEnergyStored().equals(BigInteger.valueOf(25));
        }
        assert storage.getBigEnergyStored().signum() == 0 : "Aborted overflow leaked energy";
        assert changes[0] == 0 : "Simulation triggered sync";
        try (var tx = Transaction.openRoot()) { storage.insert(25, tx); tx.commit(); }
        assert changes[0] == 1;
        try (var tx = Transaction.openRoot()) { assert storage.extract(20, tx) == 20; }
        assert storage.getBigEnergyStored().intValueExact() == 25;
        try (var tx = Transaction.openRoot()) { assert storage.extract(25, tx) == 25; tx.commit(); }
        assert storage.getBigEnergyStored().signum() == 0 : "Overflow inaccessible";
        storage.insertZio(Long.MAX_VALUE, false);
        storage.insertZio(100, false);
        assert storage.getAmountAsLong() == Long.MAX_VALUE;
        assert storage.extractZio(Long.MAX_VALUE, false) == Long.MAX_VALUE;
        assert storage.getBigEnergyStored().intValueExact() == 100;
        var finite = new ZioLongEnergyStorage(10, 5, 5, null);
        try (var tx = Transaction.openRoot()) { assert finite.insert(100, tx) == 5; tx.commit(); }
        assert finite.insertZio(100, true) == 5;
        assert finite.getAmountAsLong() == 5;
        assert !finite.consumeInternal(6);
        try { finite.consumeInternal(-1); throw new AssertionError("negative consumption"); }
        catch (IllegalArgumentException expected) {}
        System.out.println("Energy regression: rollback, commit, overflow, limits and simulation passed");
    }
}
