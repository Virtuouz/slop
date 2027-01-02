package io.github.virtuouz.slop.magic.client;

import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.client.choice.ChoiceLooks;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.impl.BookPages;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.cast.Channel;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import io.github.virtuouz.slop.magic.impl.cast.GroundAim;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import io.github.virtuouz.slop.magic.impl.trace.Course;
import io.github.virtuouz.slop.magic.impl.trace.Follower;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.Judge;
import io.github.virtuouz.slop.magic.impl.trace.Pen;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import io.github.virtuouz.slop.magic.impl.trace.Verdict;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Casting in the player's own game. The mouse moves the pen as its movements come in, and nothing
 * waits for the server: this game judges the trace by the same rules to show the result at once,
 * and the server's own verdict is what counts.
 */
public final class Tracer {
    /** A click this long before the next bolt is ready still counts, as in Slop Combat. */
    private static final int REMEMBERED = 4;

    /** The sigil is done where the pen comes this near its end. */
    private static final double END = 0.08;

    /** The end counts from here on, however bad the rest was. */
    private static final double ALMOST = 0.9;

    /** How finely sigils are drawn. */
    static final double FINE = 0.02;

    static final int REFUSED_TICKS = 10;

    @Nullable private static Tracer instance;

    enum Phase {
        IDLE,
        TRACING,
        WAITING
    }

    /** What is traced or waits: the spell, its line and the pen. */
    static final class Sign {
        final MagicData.Known spell;
        final Course line;
        final Pen pen;
        final Follower way;
        final int number;
        final double begun;
        Grade grade = Grade.FAILED;
        Verdict.Reason reason = Verdict.Reason.NONE;
        List<TracePoint> drawn = List.of();
        double ended;

        Sign(MagicData.Known spell, int number, double begun, double reach) {
            this.spell = spell;
            this.number = number;
            this.begun = begun;
            line = spell.sigil().course(FINE);
            pen = new Pen(line);
            way = new Follower(line, reach);
        }
    }

    private record Cooldown(double until, int ticks) {}

    private final Map<ResourceLocation, Cooldown> cooldowns = new HashMap<>();
    @Nullable private LocalPlayer player;
    private long ticks;
    private Phase phase = Phase.IDLE;
    @Nullable private Sign sign;
    private int number;
    // Stays while the row is gone for a moment, such as in a boss's grip.
    @Nullable private ResourceLocation chosen;
    // The use key was let go since the last sigil.
    private boolean fresh = true;
    private double waitsUntil;
    private double viewBackFrom = -1000;
    private long boltAt;
    private long clickedAt = -1000;
    private long refusedAt = -1000;

    private Tracer() {}

    static Tracer register() {
        Tracer tracer = new Tracer();
        instance = tracer;
        ClientPreAttackCallback.EVENT.register(tracer::attackKey);
        ClientTickEvents.START_CLIENT_TICK.register(StaffView::walk);
        ClientTickEvents.END_CLIENT_TICK.register(StaffBody::tick);
        ClientTickEvents.END_CLIENT_TICK.register(tracer::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            tracer.cooldowns.clear();
            tracer.player = null;
        });
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Judged.TYPE, (message, context) -> tracer.judged(message));
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Ended.TYPE, (message, context) -> tracer.ended(message));
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Cooldowns.TYPE, (message, context) -> tracer.cooldowns(message));
        return tracer;
    }

    // For the mixins

    /** Whether the player draws just now: the mouse moves the pen and not the view. */
    public static boolean traces() {
        return instance != null && instance.phase == Phase.TRACING;
    }

    /** The mouse was moved, in its own counts. Called for every single movement. */
    public static void moved(double right, double down) {
        if (traces()) {
            instance.draw(right, down);
        }
    }

    /** How much of the mouse's movement turns the view. */
    public static double viewShare() {
        if (instance == null) {
            return 1;
        }
        if (instance.phase == Phase.TRACING) {
            return 0;
        }
        double back = ClientSettings.get().cameraReturnSeconds() * 20;
        double since = instance.now() - instance.viewBackFrom;
        if (since >= back) {
            return 1;
        }
        // Slowly at first, when the hand is still in its stroke.
        double part = Math.max(0, since / back);
        return part * part;
    }

    /** How fast the player walks, where 1 is normal. */
    public static double walkShare() {
        return traces() ? config().walkSpeed() : 1;
    }

    /** Whether the use key, still held since the sigil, is to do nothing else. */
    public static boolean holdsUseKey() {
        return instance != null && !instance.fresh;
    }

    /** A click of the use key that nothing else took. */
    public static void use(Minecraft client) {
        if (instance != null) {
            instance.begin(client);
        }
    }

    // For the HUD

    static MagicConfig config() {
        return Messages.settings().shown().config();
    }

    /** The time in ticks of the game, so that everything here slows down with it. */
    double now() {
        return ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    Phase phase() {
        return phase;
    }

    /** The sigil being traced, the one whose spell waits, or the last one. */
    @Nullable
    Sign sign() {
        return sign;
    }

    /** What is left of the waiting time, from 1 to 0. */
    double waitLeft() {
        return Math.clamp((waitsUntil - now()) / (config().waitSeconds() * 20), 0, 1);
    }

    /** From 0, just cast, to 1, ready. */
    double recharged(ResourceLocation spell) {
        Cooldown cooldown = cooldowns.get(spell);
        return cooldown == null
                ? 1
                : Math.clamp(1 - (cooldown.until - now()) / Math.max(1, cooldown.ticks), 0, 1);
    }

    /** Ticks since a spell was refused for its cooldown. */
    double sinceRefused() {
        return now() - refusedAt;
    }

    int page(List<ResourceLocation> pages) {
        ChoiceLooks.row(BookPages.ID).flatMap(ChoiceRow::selected).ifPresent(id -> chosen = id);
        return Math.max(0, pages.indexOf(chosen));
    }

    /** The core's keys go from page to page, and the HUD here shows them as ever. */
    ChoiceLooks.Look look(MagicHud hud) {
        return new ChoiceLooks.Look() {
            @Override
            public void icon(GuiGraphics graphics, ChoiceEntry entry, int x, int y) {
                hud.icon(graphics, entry.id(), x + 8, y + 8);
            }

            @Override
            public boolean ownHud() {
                return true;
            }

            @Override
            public boolean free() {
                return phase == Phase.IDLE;
            }

            @Override
            public void stepped() {
                sound(SoundEvents.BOOK_PAGE_TURN, 0.7F, 1.2F);
            }
        };
    }

    // The keys

    private boolean attackKey(Minecraft client, LocalPlayer player, int clicks) {
        if (!MagicItems.holdsWand(player)
                || player.isSpectator()
                || !ClientPlayNetworking.canSend(Messages.Attack.TYPE)) {
            return false;
        }
        // A click while tracing, in a roll or long before the next bolt does nothing.
        if (clicks > 0
                && !Channel.active(player)
                && phase != Phase.TRACING
                && !Rolling.is(player)) {
            if (phase == Phase.WAITING) {
                release(player);
            } else {
                clickedAt = ticks;
                bolt(player);
            }
        }
        // The wand never strikes or mines.
        return true;
    }

    private void bolt(LocalPlayer player) {
        if (ticks < boltAt
                || ticks - clickedAt
                        > (ForceStaff.isForceStaff(player.getMainHandItem()) ? 6 : REMEMBERED)
                || phase != Phase.IDLE) {
            return;
        }
        clickedAt = -1000;
        boltAt = ticks + Focus.interval(player, config());
        attack(player);
    }

    private void release(LocalPlayer player) {
        Optional<Component> obstacle = obstacle(player, 1);
        if (obstacle.isPresent()) {
            player.displayClientMessage(obstacle.get(), true);
            return;
        }
        phase = Phase.IDLE;
        boltAt = ticks + Focus.interval(player, config());
        attack(player);
    }

    /** Where the spell in the hand is aimed, if it is one for a place. */
    Optional<Vec3> place(LocalPlayer player, float part) {
        Spell spell = sign.spell.spell();
        return spell.aim()
                .map(range ->
                        GroundAim.find(
                                player,
                                player.getEyePosition(part),
                                player.getViewVector(part),
                                spell.grown(config().strength(sign.grade)).of(Grows.RANGE, range)));
    }

    Optional<Component> obstacle(LocalPlayer player, float part) {
        return sign.spell
                .spell()
                .obstacle(player.level(), place(player, part).orElse(player.position()));
    }

    private static void attack(LocalPlayer player) {
        ClientPlayNetworking.send(new Messages.Attack());
        if (!ForceStaff.isForceStaff(player.getMainHandItem()))
            player.swing(InteractionHand.MAIN_HAND);
    }

    private void tick(Minecraft client) {
        if (client.player != player) {
            // Joined, died or changed dimension.
            player = client.player;
            phase = Phase.IDLE;
            sign = null;
        }
        if (player == null || client.isPaused()) {
            return;
        }
        ticks++;
        if (StaffView.casting()) player.setSprinting(false);
        if (!client.options.keyUse.isDown()) {
            fresh = true;
        }
        List<ResourceLocation> pages = MagicItems.pages(player);
        if (phase == Phase.TRACING) {
            player.setSprinting(false);
            if (client.screen != null
                    || !player.isAlive()
                    || Rolling.is(player)
                    || !pages.contains(sign.spell.id())) {
                stop();
            } else if (fresh) {
                // Freehand strokes can end away from the ring. Letting go early still cancels.
                if (verdict(sign.pen.trace()).passed()) {
                    finish();
                } else {
                    stop();
                }
            } else if (now() - sign.begun > config().traceSeconds() * 20) {
                finish();
            }
        } else if (phase == Phase.WAITING && ticks > waitsUntil + REMEMBERED) {
            // The server says so before, unless its message is late.
            phase = Phase.IDLE;
        }
        if (client.screen == null
                && client.options.keyAttack.isDown()
                && !player.isSpectator()
                && !player.isUsingItem()
                && ForceStaff.isForceStaff(player.getMainHandItem())) clickedAt = ticks;
        if (clickedAt >= 0 && MagicItems.holdsWand(player) && !Rolling.is(player)) {
            bolt(player);
        }
    }

    private void begin(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || player != this.player || phase != Phase.IDLE || !fresh) {
            return;
        }
        List<ResourceLocation> pages = MagicItems.pages(player);
        if (pages.isEmpty()
                || client.screen != null
                || !client.options.keyUse.isDown()
                || player.isSpectator()
                || player.isUsingItem()
                || Channel.active(player)
                || Rolling.is(player)
                || !ClientPlayNetworking.canSend(Messages.Begin.TYPE)) {
            return;
        }
        ResourceLocation page = pages.get(page(pages));
        Optional<MagicData.Known> spell = MagicData.spell(player.registryAccess(), page);
        fresh = false;
        if (spell.isEmpty() || recharged(page) < 1) {
            refusedAt = ticks;
            sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.6F);
            return;
        }
        phase = Phase.TRACING;
        sign = new Sign(spell.get(), ++number, now(), config().judging().reach());
        player.setSprinting(false);
        ClientPlayNetworking.send(new Messages.Begin(number, page));
        sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5F, 1.4F);
    }

    // The trace

    private void draw(double right, double down) {
        double now = now();
        ClientSettings settings = ClientSettings.get();
        if (now - sign.begun < settings.settleSeconds() * 20) {
            return;
        }
        double perCount =
                Pen.perCount(
                        Minecraft.getInstance().options.sensitivity().get(), settings.penSpeed());
        boolean set = sign.pen.move(right * perCount, down * perCount, (int) Math.round(now * 50));
        sign.way.move(sign.pen.x(), sign.pen.y());
        if (set && done()) {
            finish();
        }
    }

    /** Whether the pen is at the end, and not only passes by it on its way there. */
    private boolean done() {
        Course line = sign.line;
        if (line.distance(line.size() - 1, sign.pen.x(), sign.pen.y()) > END) {
            // A quick stroke can pass beside the ring and overshoot before Use comes up.
            return sign.way.share() == 1 && verdict(sign.pen.trace()).passed();
        }
        return sign.way.share() >= ALMOST || verdict(sign.pen.trace()).passed();
    }

    private Verdict verdict(List<TracePoint> trace) {
        return Judge.judge(sign.spell.sigil(), trace, config().judging());
    }

    private void finish() {
        List<TracePoint> trace = sign.pen.trace();
        Verdict verdict = verdict(trace);
        ClientPlayNetworking.send(new Messages.Trace(sign.number, trace));
        sign.drawn = trace;
        sign.reason = verdict.reason();
        viewBackFrom = now();
        show(verdict.grade());
    }

    private void show(Grade grade) {
        sign.grade = grade;
        sign.ended = now();
        if (grade == Grade.FAILED) {
            phase = Phase.IDLE;
            sound(SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.7F);
            return;
        }
        phase = Phase.WAITING;
        waitsUntil = now() + config().waitSeconds() * 20;
        switch (grade) {
            case ROUGH -> sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.6F);
            case CLEAN -> sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.1F);
            default -> {
                sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.5F);
                sound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F, 1.5F);
            }
        }
    }

    private void stop() {
        ClientPlayNetworking.send(new Messages.Stop(sign.number));
        phase = Phase.IDLE;
        sign = null;
        viewBackFrom = now();
    }

    // The server's word

    private void judged(Messages.Judged message) {
        if (sign == null || sign.number != message.number() || message.grade() == sign.grade) {
            return;
        }
        // Only with settings that changed a moment ago.
        show(message.grade());
    }

    private void ended(Messages.Ended message) {
        if (sign == null || sign.number != message.number() || phase == Phase.IDLE) {
            return;
        }
        if (phase == Phase.TRACING) {
            viewBackFrom = now();
            sign = null;
        } else {
            sound(SoundEvents.FIRE_EXTINGUISH, 0.4F, 1.2F);
        }
        phase = Phase.IDLE;
    }

    private void cooldowns(Messages.Cooldowns message) {
        cooldowns.clear();
        for (Messages.Cooldown cooldown : message.running()) {
            cooldowns.put(
                    cooldown.spell(), new Cooldown(ticks + cooldown.left(), cooldown.ticks()));
        }
    }

    private static void sound(SoundEvent sound, float volume, float pitch) {
        Minecraft.getInstance()
                .getSoundManager()
                .play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }
}
