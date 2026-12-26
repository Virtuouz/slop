package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The code of an attack, which a boss's file refers to: how it is made, and what is true of it
 * whatever the numbers are. Describe it once with the methods here and hand it to {@link
 * AttackKinds#register}.
 *
 * @param <S> its own numbers
 */
public final class AttackKind<S> {
    /** What an attack reserves that moves the whole body. */
    public static final String BODY = "body";

    private static final int USUAL_LIMIT = 20 * 60;

    private final ResourceLocation id;
    private final Codec<S> settings;
    private final Function<Attack.Start<S>, Attack<S>> body;
    private Set<String> reserves = Set.of(BODY);
    private final Set<Ending> survives = EnumSet.noneOf(Ending.class);
    private boolean steadfast;
    private boolean resumes;
    private boolean needsTarget = true;
    private boolean holdsFollowers;
    private boolean overlaps;
    private boolean followsItself;
    private int lead;
    private int limit = USUAL_LIMIT;
    private List<ResourceLocation> damage = List.of();
    private BiPredicate<Boss, S> wants = (boss, numbers) -> true;
    private Function<S, String> check = numbers -> null;

    /**
     * @param settings reads its numbers. Every one has to have a default
     * @param body makes a new attack each time it is used
     */
    public AttackKind(
            ResourceLocation id, Codec<S> settings, Function<Attack.Start<S>, Attack<S>> body) {
        this.id = id;
        this.settings = settings;
        this.body = body;
    }

    /**
     * What it uses of the boss, such as a hand; {@link #BODY} if this isn't called. Two attacks
     * that share something never move at the same time. A clip moves all of the model, so whatever
     * plays one needs {@link #BODY} among them.
     */
    public AttackKind<S> reserves(String... names) {
        reserves = Set.of(names);
        return this;
    }

    /**
     * It goes on through these. Only a weak state, a new phase and vanishing can be survived. For
     * one that doesn't always, see {@link Attack#survives}.
     */
    public AttackKind<S> survives(Ending... endings) {
        for (Ending ending : endings) {
            if (!ending.canBeSurvived()) {
                throw new IllegalArgumentException(id + " can't survive " + ending);
            }
            survives.add(ending);
        }
        return this;
    }

    /** While it goes on, a full stagger bar doesn't bring the boss down. */
    public AttackKind<S> steadfast() {
        steadfast = true;
        return this;
    }

    /** After a restart it begins again, with {@link Attack#resume}. */
    public AttackKind<S> resumes() {
        resumes = true;
        return this;
    }

    /**
     * It can begin again while something of its last one is still there, but not before that one
     * has let go of the boss.
     */
    public AttackKind<S> overlaps() {
        overlaps = true;
        return this;
    }

    /**
     * It can begin again as soon as its last one has let go of the boss, and out of whatever that
     * one still keeps, such as a hand on its way down. The last one then ends.
     */
    public AttackKind<S> followsItself() {
        followsItself = true;
        return this;
    }

    /**
     * Its first sign comes this long after it begins, and the pause before it is counted to that
     * sign. So it begins this much before the pause is over.
     */
    public AttackKind<S> leadsIn(int ticks) {
        lead = ticks;
        return this;
    }

    /** It can also begin while the boss has nobody to turn to. */
    public AttackKind<S> withoutTarget() {
        needsTarget = false;
        return this;
    }

    /** The boss's followers don't attack until it lets go. */
    public AttackKind<S> holdsFollowers() {
        holdsFollowers = true;
        return this;
    }

    /** After this long it is broken off, so that a mistake can't stop a fight; 0 for never. */
    public AttackKind<S> limit(int ticks) {
        limit = ticks;
        return this;
    }

    /** The damage types it hurts with. Each needs its own death message, which a test asks for. */
    public AttackKind<S> hurtsWith(ResourceLocation... types) {
        damage = List.of(types);
        return this;
    }

    /**
     * Whether it is any use now, or what an attack with {@code first} waits for. Asked often, and
     * for explanations too: it must change nothing and draw no random number.
     */
    public AttackKind<S> when(BiPredicate<Boss, S> now) {
        wants = now;
        return this;
    }

    /** What is wrong with numbers that are each fine by themselves, or null. */
    public AttackKind<S> checked(Function<S, String> problem) {
        check = problem;
        return this;
    }

    public ResourceLocation id() {
        return id;
    }

    Codec<S> settings() {
        return settings;
    }

    Set<String> reserves() {
        return reserves;
    }

    boolean survives(Ending ending) {
        return survives.contains(ending);
    }

    boolean isSteadfast() {
        return steadfast;
    }

    boolean isResumed() {
        return resumes;
    }

    boolean needsTarget() {
        return needsTarget;
    }

    boolean isHoldingFollowers() {
        return holdsFollowers;
    }

    boolean isOverlapping() {
        return overlaps;
    }

    boolean isFollowingItself() {
        return followsItself;
    }

    int lead() {
        return lead;
    }

    int limit() {
        return limit;
    }

    public List<ResourceLocation> damage() {
        return damage;
    }

    // The settings of an entry were read by this kind's own codec.
    @SuppressWarnings("unchecked")
    private S own(Object numbers) {
        return (S) numbers;
    }

    boolean wants(Boss boss, Object numbers) {
        return wants.test(boss, own(numbers));
    }

    @Nullable
    String problem(Object numbers) {
        return check.apply(own(numbers));
    }

    Attack<S> make(Attacks attacks, AttackEntry entry) {
        return body.apply(new Attack.Start<>(attacks, entry, own(entry.settings())));
    }
}
