package coreUtils.library.views;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.AppCompatTextView;

import com.tubeaio.R;

import coreUtils.base.BaseActivity;
import coreUtils.library.strings.StringHelper;

public final class MessageDialogBuilder {
	private final StylizedDialogBuilder dialogBuilder;
	
	public MessageDialogBuilder(@NonNull BaseActivity<?> activity, @StringRes int stringId) {
		this.dialogBuilder = new StylizedDialogBuilder(activity);
		this.dialogBuilder.setCustomContentView(R.layout.dialog_normal_message);
		this.setDialogMessage(stringId);
	}
	
	public MessageDialogBuilder(@NonNull BaseActivity<?> activity, String message) {
		this.dialogBuilder = new StylizedDialogBuilder(activity);
		this.dialogBuilder.setCustomContentView(R.layout.dialog_normal_message);
		this.setDialogMessage(message);
	}
	
	@Nullable
	public StylizedDialogBuilder getDialogBuilder() {
		return this.dialogBuilder;
	}
	
	public void close() {
		getDialogBuilder().close();
	}
	
	public void show() {
		getDialogBuilder().show();
	}
	
	@Nullable
	private StylizedDialogBuilder setDialogMessage(@StringRes int stringId) {
		View contentView = getDialogBuilder().getCustomContentView();
		AppCompatTextView dialogMessage = contentView.findViewById(R.id.tvDialogMessage);
		if (dialogMessage != null) {
			dialogMessage.setText(stringId);
		}
		return getDialogBuilder();
	}
	
	@Nullable
	private StylizedDialogBuilder setDialogMessage(String message) {
		View contentView = getDialogBuilder().getCustomContentView();
		AppCompatTextView dialogMessage = contentView.findViewById(R.id.tvDialogMessage);
		if (dialogMessage != null) dialogMessage.setText(StringHelper.text(dialogMessage, message));
		return getDialogBuilder();
	}
}
