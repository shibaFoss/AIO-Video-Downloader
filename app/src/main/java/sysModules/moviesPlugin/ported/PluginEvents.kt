package sysModules.moviesPlugin.ported

/**
 * A thread-safe generic event that carries a value of type {@code T} and
 * notifies all registered observers when invoked. This class is useful for
 * decoupled communication between components where data needs to be passed
 * along with the event notification.
 *
 * <p>Observers are stored in a synchronized {@link MutableSet} to prevent
 * duplicate registrations. The class supports operator overloading for
 * convenient registration and invocation:
 * <ul>
 * <li>{@code event += observer} - Registers an observer.</li>
 * <li>{@code event -= observer} - Unregisters an observer.</li>
 * <li>{@code event(value)} - Notifies all registered observers with the given value.</li>
 * </ul>
 *
 * <p>All operations are thread-safe via synchronized blocks on the observer set.
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * val onMessage = Event&lt;String&gt;()
 * onMessage += { msg -> println("Received: $msg") }
 * onMessage += { msg -> saveToLog(msg) }
 * // Later, trigger the event
 * onMessage("Hello, World!") // Notifies both observers
 * </pre>
 *
 * @param T The type of the value passed to observers when the event is invoked.
 * @see EmptyEvent
 */
class Event<T> {
  private val observers = mutableSetOf<(T) -> Unit>()

  /**
   * Returns the number of currently registered observers.
   *
   * @return The size of the observer set.
   */
  val size: Int get() = observers.size

  /**
   * Registers an observer to be notified when this event is invoked.
   * This operator overload allows using {@code event += observer} syntax.
   * Duplicate observers (based on the same lambda) are ignored.
   *
   * @param observer The lambda to register. Must not be null.
   */
  operator fun plusAssign(observer: (T) -> Unit) {
    synchronized(observers) {
      observers.add(observer)
    }
  }

  /**
   * Unregisters a previously registered observer. This operator overload
   * allows using {@code event -= observer} syntax. If the observer was
   * not registered, this method has no effect.
   *
   * @param observer The lambda to unregister. Must not be null.
   */
  operator fun minusAssign(observer: (T) -> Unit) {
    synchronized(observers) {
      observers.remove(observer)
    }
  }

  /**
   * Invokes the event with the given value, notifying all registered
   * observers by calling their lambda with the provided value. Observers
   * are invoked in the order they are stored (set iteration order).
   *
   * <p>This operator overload allows using {@code event(value)} syntax to
   * trigger the event and propagate the data.
   *
   * @param value The value to pass to each observer.
   */
  operator fun invoke(value: T) {
    synchronized(observers) {
      for (observer in observers)
        observer(value)
    }
  }
}

/**
 * A thread-safe event that carries no data and notifies all registered observers
 * when invoked. This class is useful for decoupled communication between
 * components where only a signal (not data) needs to be sent.
 *
 * <p>Observers are stored in a synchronized {@link MutableSet} to prevent
 * duplicate registrations. The class supports operator overloading for
 * convenient registration and invocation:
 * <ul>
 * <li>{@code event += observer} - Registers an observer.</li>
 * <li>{@code event -= observer} - Unregisters an observer.</li>
 * <li>{@code event()} - Notifies all registered observers.</li>
 * </ul>
 *
 * <p>All operations are thread-safe via synchronized blocks on the observer set.
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * val onRefresh = EmptyEvent()
 * onRefresh += { refreshData() }
 * onRefresh += { updateUI() }
 * // Later, trigger the event
 * onRefresh() // Notifies both observers
 * </pre>
 *
 * @see Runnable
 */
class EmptyEvent {
  private val observers = mutableSetOf<Runnable>()

  /**
   * Returns the number of currently registered observers.
   *
   * @return The size of the observer set.
   */
  val size: Int get() = observers.size

  /**
   * Registers an observer to be notified when this event is invoked.
   * This operator overload allows using {@code event += observer} syntax.
   * Duplicate observers are ignored.
   *
   * @param observer The {@link Runnable} to register. Must not be null.
   */
  operator fun plusAssign(observer: Runnable) {
    synchronized(observers) {
      observers.add(observer)
    }
  }

  /**
   * Unregisters a previously registered observer. This operator overload
   * allows using {@code event -= observer} syntax. If the observer was
   * not registered, this method has no effect.
   *
   * @param observer The {@link Runnable} to unregister. Must not be null.
   */
  operator fun minusAssign(observer: Runnable) {
    synchronized(observers) {
      observers.remove(observer)
    }
  }

  /**
   * Invokes the event, notifying all registered observers by calling
   * their {@link Runnable#run()} methods. Observers are invoked in the
   * order they are stored (set iteration order).
   *
   * <p>This operator overload allows using {@code event()} syntax to
   * trigger the event.
   */
  operator fun invoke() {
    synchronized(observers) {
      for (observer in observers)
        observer.run()
    }
  }
}