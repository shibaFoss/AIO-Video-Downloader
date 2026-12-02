package coreUtils.library.networks;

import androidx.annotation.NonNull;

import okhttp3.CertificatePinner;

public final class CertificatePinning {
	
	private CertificatePinning() {}
	
	@NonNull
	public static CertificatePinner.Builder builder() {
		return new CertificatePinner.Builder();
	}
	
	@NonNull
	public static CertificatePinner pin(@NonNull String hostname, @NonNull String... pins) {
		CertificatePinner.Builder builder = new CertificatePinner.Builder();
		for (String pin : pins) builder.add(hostname, pin);
		return builder.build();
	}
}
