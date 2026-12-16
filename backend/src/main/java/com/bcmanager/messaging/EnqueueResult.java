package com.bcmanager.messaging;

/** What happened to a batch of targets: queued, already queued before, or skipped for a reason. */
public record EnqueueResult(int queued, int duplicates, int skippedNoContact, int skippedChannelOff) {

    public static final EnqueueResult NONE = new EnqueueResult(0, 0, 0, 0);

    public EnqueueResult plus(EnqueueResult o) {
        return new EnqueueResult(queued + o.queued, duplicates + o.duplicates, skippedNoContact + o.skippedNoContact,
                skippedChannelOff + o.skippedChannelOff);
    }

    @Override
    public String toString() {
        return queued + " queued, " + duplicates + " already sent earlier, " + skippedNoContact + " skipped (no contact), "
                + skippedChannelOff + " skipped (channel off or not configured)";
    }
}
