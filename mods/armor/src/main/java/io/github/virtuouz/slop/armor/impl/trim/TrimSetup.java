package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.api.trim.TrimRules;

/** Registers what trim files can name, and starts looking at what players wear. */
public final class TrimSetup {
    private TrimSetup() {}

    /** After the core's own conditions, before any data is read. */
    public static void register() {
        TrimConditions.register();
        TrimRules.register(Magnet.ID, Magnet.CODEC);
        TrimRules.register(UseWalk.ID, UseWalk.CODEC);
        TrimRules.register(Ward.ID, Ward.CODEC);
        TrimRules.register(Host.ID, Host.CODEC);
        TrimRules.register(NightEyes.ID, NightEyes.CODEC);
        TrimRules.register(PiglinFriend.ID, PiglinFriend.CODEC);
        TrimRules.register(WallPass.ID, WallPass.CODEC);
        TrimRules.register(WingBeat.ID, WingBeat.CODEC);
        TrimRules.register(WaterBorn.ID, WaterBorn.CODEC);
        Leap.register();
        LongRun.register();
        TreeFelling.register();
        TrimRules.register(SmeltedDrops.ID, SmeltedDrops.CODEC);
        OreSense.register();
        FieldHarvest.register();
        SculkKin.register();
        Wayfinder.register();
        BlackFire.register();
        LittleDoom.register();
        StepIn.register();
        TrimRules.register(LeftCloud.ID, LeftCloud.CODEC);
        TrimRules.register(ThirdHand.ID, ThirdHand.CODEC);
        CallHorse.register();
        KeyMessage.register();
        WornTrims.register();
    }
}
