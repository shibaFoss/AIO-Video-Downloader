package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The choices a source offers.
 *
 * <p>These are read-only and must never block: they are what a menu shows, and a menu
 * cannot wait for the network.
 */
public final class Options {

  /**
   * One choice the user can make.
   */
  public static final class Choice {

    @NonNull private final String value;
    @NonNull private final String label;

    public Choice(@NonNull String value, @NonNull String label) {
      this.value = value;
      this.label = label;
    }

    @NonNull
    public String value() {
      return value;
    }

    @NonNull
    public String label() {
      return label;
    }

    @NonNull
    @Override
    public String toString() {
      return label;
    }
  }

  @NonNull private static final Options EMPTY = new Options(new ArrayList<>());

  @NonNull private final List<Choice> choices;

  private Options(@NonNull List<Choice> choices) {
    this.choices = Collections.unmodifiableList(choices);
  }

  @NonNull
  public static Options of(@NonNull List<Choice> choices) {
    if (choices == null || choices.isEmpty()) return EMPTY;
    return new Options(new ArrayList<>(choices));
  }

  @NonNull
  public static Options empty() {
    return EMPTY;
  }

  @NonNull
  public List<Choice> choices() {
    return choices;
  }

  @NonNull
  public List<String> labels() {
    final List<String> labels = new ArrayList<>(choices.size());
    for (final Choice choice : choices) labels.add(choice.label);
    return labels;
  }

  public boolean isEmpty() {
    return choices.isEmpty();
  }
}
