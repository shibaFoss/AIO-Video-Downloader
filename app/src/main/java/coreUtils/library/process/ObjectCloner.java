package coreUtils.library.process;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

/**
 * Utility class for performing deep copies of Serializable objects through
 * serialization and deserialization. This class provides a generic method
 * to create independent copies of object graphs without shared references.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Generic deep copy for any Serializable object type.</li>
 * <li>Byte stream serialization for complete object graph copying.</li>
 * <li>Error handling with logging for failed copy operations.</li>
 * </ul>
 *
 * <p>This method is useful for creating defensive copies of mutable objects,
 * saving state snapshots, and passing data between components safely.
 *
 * @see Serializable
 * @see ObjectOutputStream
 * @see ObjectInputStream
 */
public final class ObjectCloner {

  private static final LoggerUtils logger = LoggerUtils.from(ObjectCloner.class);

  private ObjectCloner() {}

  /**
   * Performs a deep copy of a Serializable object by serializing it to a byte
   * stream and then deserializing it back to a new object instance. This method
   * creates a complete independent copy of the object graph, avoiding shared
   * references between the original and the copy.
   *
   * <p>This is useful for creating immutable copies of complex objects without
   * modifying the original, particularly when passing data between components
   * or saving state.
   *
   * <p><strong>Limitations:</strong>
   * <ul>
   * <li>All objects in the graph must implement {@link Serializable}.</li>
   * <li>Transient fields are not copied.</li>
   * <li>Performance may be slower than manual cloning for large objects.</li>
   * <li>Objects with circular references may cause stack overflow.</li>
   * </ul>
   *
   * @param object The Serializable object to deep copy. Must not be null.
   * @param <T>    The type of the object being copied.
   * @return A deep copy of the object, or {@code null} if an error occurs.
   * @see ObjectOutputStream
   * @see ObjectInputStream
   * @see Serializable
   */
  @SuppressWarnings("unchecked")
  public static <T extends Serializable> T deepCopy(T object) {
    try {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
        oos.writeObject(object);
        oos.flush();
      }

      ByteArrayInputStream bis = new ByteArrayInputStream(bos.toByteArray());
      try (ObjectInputStream ois = new ObjectInputStream(bis)) {
        return (T) ois.readObject();
      }

    } catch (Exception error) {
      logger.error("Error while deep copying an object:", error);
      return null;
    }
  }
}