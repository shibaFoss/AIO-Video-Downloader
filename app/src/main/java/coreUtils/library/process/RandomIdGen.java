package coreUtils.library.process;

import java.security.SecureRandom;

public final class RandomIdGen {
	private static final String CHARS =
		"ABCDEFGHIJKLMNOPQRSTUVWXYZ" +
			"abcdefghijklmnopqrstuvwxyz" +
			"0123456789-_";
	
	private static final SecureRandom RANDOM = new SecureRandom();
	
	public static String generateRandomVideoId() {
		StringBuilder sb = new StringBuilder(11);
		
		for (int i = 0; i < 11; i++) {
			sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
		}
		
		return sb.toString();
	}
}