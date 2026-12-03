package sysModules.moviesPlugin.ported

import java.util.concurrent.CopyOnWriteArraySet

/**
 * An event bus class for managing home screen reload events. This class
 * provides a simple publish-subscribe mechanism where components can
 * register to be notified when a reload event is triggered.
 *
 * <p>The event bus uses a companion object to hold the event instance and
 * listener set, ensuring singleton behavior across the application.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>{@link #registerReloadListener((Boolean) -> Unit)} - Subscribe to
 *     reload events.</li>
 * <li>{@link #unregisterReloadListener((Boolean) -> Unit)} - Unsubscribe
 *     from reload events.</li>
 * <li>{@link #notifyReload(Boolean)} - Trigger a reload event and notify
 *     all registered listeners.</li>
 * </ul>
 *
 * <p>Listeners are stored in a thread-safe mutable set, ensuring that
 * registration and unregistration operations are safe in concurrent
 * environments.
 *
 * @see Event
 * @see #registerReloadListener((Boolean) -> Unit)
 * @see #unregisterReloadListener((Boolean) -> Unit)
 * @see #notifyReload(Boolean)
 */
class HomeReloadNotifier {
  companion object {
    val reloadHomeEvent = Event<Boolean>()

    /**
     * Listeners notified on reload. Backed by a CopyOnWriteArraySet so
     * register/unregister/notify are safe from any thread — notifyReload
     * runs on background threads (plugin sync/load), while UI components
     * register from the main thread.
     */
    private val listeners = CopyOnWriteArraySet<(Boolean) -> Unit>()

    /**
     * Registers a reload listener to be notified when a reload event occurs.
     * The listener will be invoked with a boolean value indicating the reload
     * state or trigger.
     *
     * @param listener The callback function to register. Must not be null.
     * @see #unregisterReloadListener((Boolean) -> Unit)
     * @see #notifyReload(Boolean)
     */
    @JvmStatic
    fun registerReloadListener(listener: (Boolean) -> Unit) {
      listeners.add(listener)
    }

    /**
     * Unregisters a previously registered reload listener. After unregistration,
     * the listener will no longer receive reload notifications.
     *
     * @param listener The callback function to unregister. Must not be null.
     * @see #registerReloadListener((Boolean) -> Unit)
     * @see #notifyReload(Boolean)
     */
    @JvmStatic
    fun unregisterReloadListener(listener: (Boolean) -> Unit) {
      listeners.remove(listener)
    }

    /**
     * Notifies all registered reload listeners that a reload event has occurred.
     * This method invokes the {@code reloadHomeEvent} function with the provided
     * value and then calls each registered listener with the same value.
     *
     * @param value The boolean value to pass to the listeners, typically
     *              indicating the reload state or trigger source.
     * @see #registerReloadListener((Boolean) -> Unit)
     * @see #unregisterReloadListener((Boolean) -> Unit)
     */
    @JvmStatic
    fun notifyReload(value: Boolean) {
      reloadHomeEvent.invoke(value)
      listeners.forEach { it(value) }
    }
  }
}