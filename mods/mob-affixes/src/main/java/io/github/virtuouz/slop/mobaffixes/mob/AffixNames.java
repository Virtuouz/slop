package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Kind;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Builds names such as "Ancient Swift Zombie of Blinking and Fortune, the Gravelord". */
public final class AffixNames {
    private AffixNames() {}

    public static Component build(Component mobName, MobAffixes affixes) {
        ChatFormatting color = affixes.tier().color();
        MutableComponent name = Component.empty().withStyle(ChatFormatting.WHITE);
        for (Kind kind : List.of(Kind.MINIBOSS_PREFIX, Kind.PREFIX)) {
            for (Keyword prefix : ofKind(affixes, kind)) {
                name.append(prefix.displayName().withStyle(color)).append(" ");
            }
        }
        name.append(mobName);

        List<Keyword> suffixes = ofKind(affixes, Kind.SUFFIX);
        for (int index = 0; index < suffixes.size(); index++) {
            String joiner = index == 0 ? " of " : index == suffixes.size() - 1 ? " and " : ", ";
            name.append(Component.literal(joiner).withStyle(color))
                    .append(suffixes.get(index).displayName().withStyle(color));
        }
        for (Keyword ending : ofKind(affixes, Kind.MINIBOSS_ENDING)) {
            name.append(Component.literal(", ").withStyle(color))
                    .append(ending.displayName().withStyle(color));
        }
        return name;
    }

    private static List<Keyword> ofKind(MobAffixes affixes, Kind kind) {
        return affixes.keywords().stream().filter(keyword -> keyword.kind() == kind).toList();
    }
}
