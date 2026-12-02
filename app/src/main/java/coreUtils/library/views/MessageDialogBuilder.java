package coreUtils.library.views;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.AppCompatTextView;

import com.tubeaio.R;

import coreUtils.base.BaseActivity;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.strings.StringHelper;

public final class MessageDialogBuilder {
	
	private static final LoggerUtils logger = LoggerUtils.from(MessageDialogBuilder.class);
	private final StylizedDialogBuilder dialogBuilder;
	
	public MessageDialogBuilder(@NonNull BaseActivity<?> activity, @StringRes int stringId) {
		logger.debug("MessageDialogBuilder", "Initializing MessageDialogBuilder with stringId");
		this.dialogBuilder = new StylizedDialogBuilder(activity);
		this.dialogBuilder.setCustomContentView(R.layout.dialog_normal_message);
		this.setDialogMessage(stringId);
	}
	
	public MessageDialogBuilder(@NonNull BaseActivity<?> activity, String message) {
		logger.debug("MessageDialogBuilder", "Initializing MessageDialogBuilder with message");
		this.dialogBuilder = new StylizedDialogBuilder(activity);
		this.dialogBuilder.setCustomContentView(R.layout.dialog_normal_message);
		this.setDialogMessage(message);
	}
	
	@Nullable
	public StylizedDialogBuilder getDialogBuilder() {
		return this.dialogBuilder;
	}
	
	public void close() {
		logger.debug("close", "Closing message dialog");
		if (dialogBuilder != null) dialogBuilder.close();
	}
	
	public void show() {
		logger.debug("show", "Showing message dialog");
		if (dialogBuilder != null) dialogBuilder.show();
	}
	
	@Nullable
	private StylizedDialogBuilder setDialogMessage(@StringRes int stringId) {
		StylizedDialogBuilder builder = getDialogBuilder();
		if (builder == null) return null;
		try {
			View contentView = builder.getCustomContentView();
			AppCompatTextView dialogMessage = contentView.findViewById(R.id.tvDialogMessage);
			if (dialogMessage != null) {
				dialogMessage.setText(stringId);
			}
		} catch (IllegalStateException error) {
			logger.error("Error setting dialog message", error);
		}
		return builder;
	}
	
	@Nullable
	private StylizedDialogBuilder setDialogMessage(String message) {
		StylizedDialogBuilder builder = getDialogBuilder();
		if (builder == null) return null;
		try {
			View contentView = builder.getCustomContentView();
			AppCompatTextView dialogMessage = contentView.findViewById(R.id.tvDialogMessage);
			if (dialogMessage != null) dialogMessage.setText(StringHelper.text(dialogMessage, message));
		} catch (IllegalStateException error) {
			logger.error("Error setting dialog message", error);
		}
		return builder;
	}
}
