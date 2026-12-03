package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;

import android.os.Handler;
import android.os.Looper;

/**
 * Where the director's delayed work is put.
 *
 * <p>Retrying needs a delay, and a delay needs somewhere to wait. Keeping that behind
 * an interface means the retry rules can be tested without waiting for real time to
 * pass.
 */
public interface Scheduler {

  void execute(@NonNull Runnable action);

  void executeDelayed(@NonNull Runnable action, long delayMs);

  /**
   * Runs the action again and again, until the returned handle is used to stop it.
   *
   * <p>This is the heartbeat. It is a seam of its own rather than another delayed
   * action, because the work that repeats and the work that waits for a retry are
   * counted separately, and mixing them makes both harder to reason about.
   */
  @NonNull
  Cancellable every(@NonNull Runnable action, long intervalMs);

  /**
   * Stops something that repeats.
   */
  interface Cancellable {

    void cancel();
  }

  /**
   * The scheduler that runs work on the main thread.
   */
  final class Main implements Scheduler {

    @NonNull private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void execute(@NonNull Runnable action) {
      if (Looper.myLooper() == Looper.getMainLooper()) {
        action.run();
        return;
      }
      handler.post(action);
    }

    @Override
    public void executeDelayed(@NonNull Runnable action, long delayMs) {
      handler.postDelayed(action, Math.max(delayMs, 0L));
    }

    @NonNull
    @Override
    public Cancellable every(@NonNull Runnable action, long intervalMs) {
      final long interval = Math.max(intervalMs, 1L);
      final boolean[] stopped = {false};
      final Runnable task = new Runnable() {
        @Override
        public void run() {
          if (stopped[0]) return;
          action.run();
          if (stopped[0]) return;
          handler.postDelayed(this, interval);
        }
      };
      handler.postDelayed(task, interval);
      return new Cancellable() {
        @Override
        public void cancel() {
          stopped[0] = true;
          handler.removeCallbacks(task);
        }
      };
    }
  }
}
