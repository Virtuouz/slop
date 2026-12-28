package io.github.virtuouz.slop.core.impl.choice;

import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate.View;
import java.util.Optional;

/** The player's game can be several key presses ahead of the server. */
public final class ChoicePrediction {
    private Optional<View> view = Optional.empty();
    private int number;
    private int pending;

    public Optional<View> view() {
        return view;
    }

    public Optional<ChoiceRequest> step(int direction) {
        return view.filter(v -> v.row().active() > 1)
                .map(v -> {
                    ChoiceRow next = v.row().step(direction);
                    view = Optional.of(new View(v.provider(), next, v.locked()));
                    pending = ++number;
                    return new ChoiceRequest(
                            pending, v.provider(), next.selected().orElseThrow(), Optional.empty());
                });
    }

    public ChoiceRequest swap(View shown, int left) {
        // The reply to a swap can also cover a selection from the same tick.
        pending = 0;
        var entries = shown.row().entries();
        return new ChoiceRequest(
                ++number,
                shown.provider(),
                entries.get(left).id(),
                Optional.of(entries.get(left + 1).id()));
    }

    public void receive(ChoiceUpdate update) {
        if (pending != 0 && pending != update.number() && update.view().isPresent()) {
            View actual = update.view().get();
            // Keep the latest press through earlier replies, but never keep a missing choice.
            var predicted =
                    view.filter(v -> v.provider().equals(actual.provider()))
                            .flatMap(v -> v.row().selected())
                            .filter(actual.row()::awake);
            if (predicted.isPresent()) {
                view =
                        Optional.of(
                                new View(
                                        actual.provider(),
                                        actual.row().choose(predicted.get()),
                                        actual.locked()));
                return;
            }
        }
        pending = 0;
        view = update.view();
    }
}
