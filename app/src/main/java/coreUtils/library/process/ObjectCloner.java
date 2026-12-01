package coreUtils.library.process;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

public final class ObjectCloner {
	private static final LoggerUtils logger = LoggerUtils.from(ObjectCloner.class);
	
	private ObjectCloner() {}
	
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